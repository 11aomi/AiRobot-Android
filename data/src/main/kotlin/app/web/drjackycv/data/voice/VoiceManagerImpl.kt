package app.web.drjackycv.data.voice

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import app.web.drjackycv.domain.voice.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import java.util.concurrent.atomic.AtomicBoolean

@Singleton
class VoiceManagerImpl @Inject constructor(
    private val speechRecognizer: SpeechRecognizer,
    private val textToSpeechManager: TextToSpeechManager,
    private val wakeWordDetector: WakeWordDetector,
    private val commandProcessor: CommandProcessor
) : VoiceManager {

    private val _state = MutableStateFlow<VoiceState>(VoiceState.Idle)
    override val state: StateFlow<VoiceState> = _state.asStateFlow()

    private val _hasRecordPermission = MutableStateFlow(false)
    override val hasRecordPermission: StateFlow<Boolean> = _hasRecordPermission.asStateFlow()
    
    // 对话事件流
    private val _dialogEvents = MutableSharedFlow<DialogEvent>()
    override val dialogEvents: SharedFlow<DialogEvent> = _dialogEvents.asSharedFlow()

    // 语音识别回调
    private var voiceRecognitionCallback: ((String) -> Unit)? = null

    private val voiceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var recognitionJob: Job? = null
    private var silenceJob: Job? = null
    private var audioRecordJob: Job? = null
    
    private var isWakeWordDetectedFlag = false
    private var lastActivityTime = 0L
    private var isTtsSpeaking = false // 标志位：TTS是否正在播放
    private var lastProcessedCommand = "" // 最后处理的命令，防止重复处理
    private var commandProcessingLock = AtomicBoolean(false) // 命令处理锁，防止并发处理
    private var lastRecognitionResult = "" // 最新的语音识别结果
    
    // 静音检测相关变量
    private var lastSpeechTime = 0L // 上次检测到语音的时间
    private var isSpeaking = false // 是否正在说话
    private var consecutiveSilenceFrames = 0 // 连续静音帧数
    private var consecutiveSpeechFrames = 0 // 连续语音帧数

    // 音频录制相关变量
    private var audioRecord: AudioRecord? = null
    private val audioSource = MediaRecorder.AudioSource.MIC
    private val sampleRateInHz = 16000
    private val channelConfig = AudioFormat.CHANNEL_IN_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_16BIT
    private val bufferSize = AudioRecord.getMinBufferSize(
        sampleRateInHz, channelConfig, audioFormat
    ) * 2 // 2倍缓冲区大小

    // 用于防止并发释放的标志
    private val isReleasing = AtomicBoolean(false)

    companion object {
        private const val TAG = "VoiceManager"
        
        // 静音超时相关配置
        private const val SILENCE_TIMEOUT = 8000L // 8秒无活动自动重置
        private const val WAKE_SILENCE_TIMEOUT = 16000L // 唤醒状态下16秒无活动自动重置
        
        // TTS相关配置
        private const val TTS_END_DELAY = 200L // TTS播放结束后的延迟   500 to 200
        private const val TTS_STATE_RESTORE_DELAY = 200L // TTS状态恢复前的延迟
        
        // 语音识别相关配置
        private const val RECOGNITION_RESTART_DELAY = 300L // 重启语音识别前的延迟
        private const val AUDIO_FRAME_INTERVAL_MS = 200 // 调整音频帧间隔，平衡灵敏度和稳定性
        
        // 命令处理相关配置
        private const val MIN_COMMAND_LENGTH = 3 // 最小有效命令长度
        private const val SILENCE_DETECTION_THRESHOLD = 600L // 静音检测阈值(毫秒)，超过此时间无语音输入视为语音输入完成
    }

    override suspend fun initialize(): Result<Unit> {
        return try {
            Timber.d("初始化语音管理器")
            
            // 如果已经初始化，直接返回成功
            if (_state.value !is VoiceState.Error && 
                speechRecognizer.isInitialized() && 
                textToSpeechManager.isInitialized()) {
                Timber.d("语音管理器已初始化，跳过重复初始化")
                _state.value = VoiceState.Idle
                return Result.success(Unit)
            }
            
            // 并行初始化所有组件
            val speechResult = voiceScope.async { speechRecognizer.initialize() }
            val ttsResult = voiceScope.async { textToSpeechManager.initialize() }
            
            val speechInitResult = speechResult.await()
            val ttsInitResult = ttsResult.await()
            
            when {
                speechInitResult.isFailure -> {
                    _state.value = VoiceState.Error(VoiceError.InitializationFailed)
                    Timber.e(speechInitResult.exceptionOrNull(), "语音识别初始化失败")
                    speechInitResult
                }
                ttsInitResult.isFailure -> {
                    _state.value = VoiceState.Error(VoiceError.InitializationFailed)
                    Timber.e(ttsInitResult.exceptionOrNull(), "语音合成初始化失败")
                    ttsInitResult
                }
                else -> {
                    Timber.d("语音管理器初始化成功")
                    
                    // 重置所有状态变量
                    resetState()
                    
                    // 确保设置为空闲状态
                    _state.value = VoiceState.Idle
                    
                    Result.success(Unit)
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "语音管理器初始化失败")
            _state.value = VoiceState.Error(VoiceError.InitializationFailed)
            Result.failure(e)
        }
    }

    override suspend fun startListening(): Result<Unit> {
        return try {
            // 检查权限
            if (!_hasRecordPermission.value) {
                _state.value = VoiceState.Error(VoiceError.NoPermission)
                return Result.failure(Exception("没有录音权限"))
            }

            // 检查是否已初始化
            if (!speechRecognizer.isInitialized() || !textToSpeechManager.isInitialized()) {
                Timber.d("语音系统未完全初始化，尝试初始化")
                val initResult = initialize()
                if (initResult.isFailure) {
                    return initResult
                }
            }

            // 检查当前状态
            if (_state.value is VoiceState.Listening) {
                Timber.d("已经在监听中")
                return Result.success(Unit)
            }

            Timber.d("开始语音监听")
            _state.value = VoiceState.Listening

            // 重置状态
            isWakeWordDetectedFlag = false
            isTtsSpeaking = false
            lastActivityTime = System.currentTimeMillis()

            // 启动语音识别
            val recognitionResult = speechRecognizer.startListening()
            if (recognitionResult.isFailure) {
                _state.value = VoiceState.Error(VoiceError.RecognitionFailed)
                return recognitionResult
            }

            // 检查是否使用Sherpa识别器
            if (speechRecognizer is SherpaRecognizer) {
                // 启动音频录制和处理
                startAudioRecording()
            } else {
                // 使用传统方式处理识别结果
                startRecognitionProcessing()
            }

            // 启动静音检测
            startSilenceDetection()

            Result.success(Unit)

        } catch (e: Exception) {
            Timber.e(e, "启动语音监听失败")
            _state.value = VoiceState.Error(VoiceError.RecognitionFailed)
            Result.failure(e)
        }
    }

    private fun startAudioRecording() {
        try {
            // 初始化AudioRecord
            audioRecord = AudioRecord(
                audioSource,
                sampleRateInHz,
                channelConfig,
                audioFormat,
                bufferSize
            )
            
            if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
                Timber.e("AudioRecord初始化失败")
                _state.value = VoiceState.Error(VoiceError.NoMicrophone)
                return
            }
            
            // 启动录音
            audioRecord?.startRecording()
            
            // 启动处理识别结果的协程
            startRecognitionProcessing()
            
            // 启动音频处理协程
            audioRecordJob?.cancel()
            audioRecordJob = voiceScope.launch(Dispatchers.IO) {
                // 增加帧大小，确保每次提供足够的数据
                val frameSize = (AUDIO_FRAME_INTERVAL_MS * sampleRateInHz / 1000).toInt()
                val buffer = ShortArray(frameSize)
                
                // 错误处理变量
                var errorCount = 0 // 错误计数
                val maxErrors = 3 // 最大连续错误次数
                
                try {
                    while (isActive) {
                        val readSize = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                        if (readSize > 0) {
                            // 确保读取的数据足够长
                            if (readSize >= frameSize * 0.5) { // 要求至少读取到预期长度的50%
                                // 计算当前音频帧的平均振幅，用于日志记录
                                var sumAmplitude = 0.0f
                                var maxAmplitude = 0.0f
                                for (i in 0 until readSize) {
                                    val amplitude = Math.abs(buffer[i] / 32768.0f)
                                    sumAmplitude += amplitude
                                    if (amplitude > maxAmplitude) {
                                        maxAmplitude = amplitude
                                    }
                                }
                                val avgAmplitude = sumAmplitude / readSize
                                
                                // 每隔10帧(约2秒)记录一次音频统计信息
                                if (Math.random() < 0.1) {
                                    Timber.d("音频帧统计: 平均振幅=${avgAmplitude.format(4)}, 最大振幅=${maxAmplitude.format(4)}, 帧大小=$readSize")
                                }
                                
                                // 将short转换为float，范围从[-32768, 32767]转换为[-1.0, 1.0]
                                val samples = FloatArray(readSize) { buffer[it] / 32768.0f }
                                
                                // 处理音频样本 - 将静音检测完全交给SherpaRecognizer处理
                                if (speechRecognizer is SherpaRecognizer) {
                                    try {
                                        val result = speechRecognizer.processAudioSamples(samples)
                                        
                                        // 如果有识别结果，更新最后活动时间和说话状态
                                        if (result != null && result.isNotEmpty()) {
                                            lastActivityTime = System.currentTimeMillis()
                                            lastSpeechTime = System.currentTimeMillis()
                                            errorCount = 0 // 重置错误计数
                                            
                                            // 更新说话状态
                                            if (!isSpeaking && isWakeWordDetectedFlag) {
                                                isSpeaking = true
                                                Timber.d("检测到用户开始说话")
                                            }
                                            
                                            // 如果处于唤醒状态，重置静音检测
                                            if (isWakeWordDetectedFlag) {
                                                silenceJob?.cancel()
                                                startSilenceDetection()
                                                Timber.d("唤醒状态下收到识别结果，重置静音检测: $result")
                                            }
                                            
                                            Timber.d("实时识别结果: $result")
                                        } else {
                                            // 如果没有识别结果，可能是静音
                                            val currentTime = System.currentTimeMillis()
                                            if (isSpeaking && isWakeWordDetectedFlag && 
                                                (currentTime - lastSpeechTime > SILENCE_DETECTION_THRESHOLD)) {
                                                
                                                Timber.d("检测到语音输入结束，静音时间: ${currentTime - lastSpeechTime}ms")
                                                
                                                // 如果有正在处理的命令且命令处理锁未被占用，尝试处理命令
                                                if (!commandProcessingLock.get() && lastRecognitionResult.length >= MIN_COMMAND_LENGTH) {
                                                    val commandToProcess = lastRecognitionResult
                                                    
                                                    // 确保不重复处理相同命令
                                                    if (commandToProcess != lastProcessedCommand) {
                                                        // 设置命令处理锁
                                                        if (commandProcessingLock.compareAndSet(false, true)) {
                                                            lastProcessedCommand = commandToProcess
                                                            
                                                            // 在主线程中处理命令
                                                            voiceScope.launch(Dispatchers.Main) {
                                                                try {
                                                                    _state.value = VoiceState.Processing
                                                                    Timber.d("静音检测触发命令处理: $commandToProcess")
                                                                    // 添加短暂延迟，确保获取到最终识别结果
                                                                    delay(100)
                                                                    processVoiceCommand(commandToProcess)
                                                                } catch (e: Exception) {
                                                                    Timber.e(e, "静音检测命令处理失败: ${e.message}")
                                                                    _state.value = VoiceState.WakeWordDetected
                                                                } finally {
                                                                    // 释放命令处理锁
                                                                    commandProcessingLock.set(false)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                
                                                // 重置说话状态
                                                isSpeaking = false
                                            }
                                        }
                                    } catch (e: Exception) {
                                        Timber.e(e, "处理音频样本异常: ${e.message}")
                                        errorCount++
                                        
                                        // 如果连续错误次数过多，暂停一段时间
                                        if (errorCount >= maxErrors) {
                                            Timber.w("连续错误次数过多，暂停处理1秒")
                                            delay(1000)
                                            errorCount = 0
                                        }
                                    }
                                }
                            } else {
                                Timber.d("读取的音频数据不足，跳过处理 (读取: $readSize, 预期: $frameSize)")
                            }
                        } else if (readSize < 0) {
                            Timber.e("AudioRecord.read返回错误: $readSize")
                            delay(100) // 避免CPU占用过高
                        }
                        
                        // 添加短暂延迟，避免过于频繁地处理音频
                        delay(20) // 适当的延迟，平衡响应速度和CPU占用
                    }
                } catch (e: Exception) {
                    Timber.e(e, "音频处理异常: ${e.message}")
                    if (_state.value !is VoiceState.Error) {
                        _state.value = VoiceState.Error(VoiceError.RecognitionFailed)
                    }
                } finally {
                    // 确保资源被释放
                    try {
                        audioRecord?.stop()
                    } catch (e: Exception) {
                        Timber.e(e, "停止AudioRecord失败")
                    }
                }
            }
            
        } catch (e: Exception) {
            Timber.e(e, "启动音频录制失败: ${e.message}")
            _state.value = VoiceState.Error(VoiceError.NoMicrophone)
        }
    }

    private fun startRecognitionProcessing() {
        recognitionJob?.cancel()
        recognitionJob = voiceScope.launch {
            speechRecognizer.getRecognitionResults()
                .catch { e ->
                    Timber.e(e, "识别结果流异常")
                    _state.emit(VoiceState.Error(VoiceError.RecognitionFailed))
                }
                .collect { result ->
                    processRecognitionResult(result)
                }
        }
    }


    private suspend fun processRecognitionResult(result: RecognitionResult) {
        try {
            // TTS播放期间忽略识别结果，防止自录
            if (isTtsSpeaking) {
                Timber.d("TTS播放中，忽略识别结果: ${result.text} (置信度: ${result.confidence})")
                return
            }

            // 更新最后活动时间
            lastActivityTime = System.currentTimeMillis()
            
            // 忽略空文本
            if (result.text.isEmpty()) {
                Timber.d("识别结果为空，跳过处理")
                return
            }
            
            Timber.d("处理识别结果 - 文本: ${result.text}, 置信度: ${result.confidence}, 是否最终结果: ${result.isFinal}, 当前状态: ${_state.value}")

            if (!isWakeWordDetectedFlag) {
                // 检测唤醒词
                if (wakeWordDetector.detectWakeWord(result.text, result.confidence)) {
                    Timber.d("检测到唤醒词，切换到唤醒状态")
                    isWakeWordDetectedFlag = true
                    _state.value = VoiceState.WakeWordDetected
                    
                    // 重置静音检测相关变量
                    lastSpeechTime = 0L
                    isSpeaking = false
                    lastRecognitionResult = ""
                    
                    // 重置静音检测
                    silenceJob?.cancel()
                    startSilenceDetection()
                    
                    // 发送唤醒事件
                    _dialogEvents.emit(DialogEvent.UserSpeech("唤醒词: ${result.text}"))
                    
                    // 语音反馈，使用协程确保不阻塞当前处理
                    voiceScope.launch {
                        speakResponse("我在，请说")
                    }
                    return
                } else {
                    Timber.d("未检测到唤醒词，继续监听")
                }
            } else {
                // 已唤醒，处理命令
                Timber.d("唤醒状态下收到识别结果: ${result.text}")
                
                // 更新最新的识别结果
                if (result.text.length >= MIN_COMMAND_LENGTH) {
                    lastRecognitionResult = result.text
                }
                
                // 重置静音检测，无论是否是最终结果
                silenceJob?.cancel()
                startSilenceDetection()
                
                if (result.isFinal) {
                    // 检查命令长度是否足够
                    if (result.text.length >= MIN_COMMAND_LENGTH) {
                        // 检查是否与上次处理的命令相同
                        if (result.text == lastProcessedCommand) {
                            Timber.d("检测到重复命令，忽略: ${result.text}")
                            return
                        }
                        
                        // 检查命令处理锁，防止并发处理
                        if (commandProcessingLock.getAndSet(true)) {
                            Timber.d("命令处理锁已被占用，跳过处理")
                            return
                        }
                        
                        Timber.d("收到最终识别结果，但不立即处理，等待静音检测触发")
                        
                        // 释放命令处理锁，让静音检测机制处理
                        commandProcessingLock.set(false)
                    } else {
                        Timber.d("最终识别结果过短，忽略: ${result.text}")
                    }
                } else {
                    Timber.d("收到中间识别结果，等待最终结果: ${result.text}")
                    // 更新最后活动时间，防止静音超时
                    lastActivityTime = System.currentTimeMillis()
                }
            }
            
        } catch (e: Exception) {
            Timber.e(e, "处理识别结果失败: ${e.message}")
            // 发生错误时，尝试恢复到安全状态
            if (_state.value !is VoiceState.Error) {
                _state.value = VoiceState.Error(VoiceError.RecognitionFailed)
                // 延迟后尝试恢复到监听状态
                voiceScope.launch {
                    delay(1000)
                    if (_state.value is VoiceState.Error) {
                        _state.value = VoiceState.Listening
                    }
                }
            }
        }
    }

    private suspend fun processVoiceCommand(text: String) {
        // 保存当前状态，以便在错误时恢复
        val previousState = _state.value
        var wasListening = false
        
        try {
            Timber.d("开始处理语音命令: $text")
            
            // 调用语音识别回调
            voiceRecognitionCallback?.invoke(text)
            
            _state.value = VoiceState.Processing
            
            // 发送用户语音事件
            _dialogEvents.emit(DialogEvent.UserSpeech(text))
            
            // 暂停静默检测
            silenceJob?.cancel()
            
            // 如果正在进行语音识别，暂停它
            if (speechRecognizer.isListening()) {
                wasListening = true
                speechRecognizer.stopListening()
            }
            
            // 在IO线程处理命令
            val response = withContext(Dispatchers.IO) {
                commandProcessor.processText(text)
            }
            
            Timber.d("命令处理结果: shouldSpeak=${response.shouldSpeak}, text=${response.text}")
            
            // 发送助手回复事件
            if (response.text.isNotEmpty()) {
                _dialogEvents.emit(DialogEvent.AssistantResponse(response.text))
            }
            
            if (response.shouldSpeak) {
                if (response.text.isNotEmpty()) {
                    speakResponse(response.text)
                } else {
                    Timber.w("响应文本为空")
                    _state.value = VoiceState.WakeWordDetected
                    speakResponse("抱歉，我没有合适的回答")
                }
            } else {
                // 处理完成，回到唤醒状态
                _state.value = VoiceState.WakeWordDetected
                
                // 确保重新启动语音识别
                if (!speechRecognizer.isListening()) {
                    try {
                        speechRecognizer.startListening()
                        Timber.d("命令处理后重新启动语音识别成功")
                    } catch (e: Exception) {
                        Timber.e(e, "命令处理后重新启动语音识别失败: ${e.message}")
                    }
                }
                
                // 重新启动静默检测
                startSilenceDetection()
            }
            
        } catch (e: Exception) {
            Timber.e(e, "处理语音命令失败: ${e.message}")
            
            // 发送错误回复事件
            _dialogEvents.emit(DialogEvent.AssistantResponse("抱歉，我没有理解您的意思"))
            
            // 恢复到唤醒状态
            isWakeWordDetectedFlag = true
            _state.value = VoiceState.WakeWordDetected
            
            // 播放错误提示
            speakResponse("抱歉，我没有理解您的意思")
            
            // 确保重新启动语音识别
            if (!speechRecognizer.isListening()) {
                try {
                    speechRecognizer.startListening()
                    Timber.d("错误恢复后重新启动语音识别成功")
                } catch (e2: Exception) {
                    Timber.e(e2, "错误恢复后重新启动语音识别失败: ${e2.message}")
                }
            }
            
            // 重新启动静默检测
            startSilenceDetection()
        }
    }

    private suspend fun speakResponse(text: String) {
        if (text.isEmpty()) {
            Timber.d("语音播报文本为空，跳过")
            return
        }

        // 保存当前状态
        val previousState = _state.value
        
        try {
            Timber.d("开始语音播报: $text")
            
            // 检查TTS是否已初始化
            if (!textToSpeechManager.isInitialized()) {
                Timber.e("TTS未初始化，尝试重新初始化")
                val initResult = textToSpeechManager.initialize()
                if (initResult.isFailure) {
                    Timber.e("TTS重新初始化失败")
                    _state.value = VoiceState.Error(VoiceError.SynthesisFailed)
                    return
                }
            }
            
            // 如果当前正在进行语音识别，暂停它
            var wasListening = false
            if (speechRecognizer.isListening()) {
                wasListening = true
                speechRecognizer.stopListening()
                Timber.d("暂停语音识别以进行TTS播报")
            }
            
            // 设置TTS播放标志，阻止处理识别结果
            isTtsSpeaking = true
            _state.value = VoiceState.Speaking
            
            val result = textToSpeechManager.speak(text)
            if (result.isFailure) {
                throw result.exceptionOrNull() ?: Exception("语音合成失败")
            }
            
            Timber.d("语音播报完成")
            
            // 添加延迟，确保TTS完全结束
            kotlinx.coroutines.delay(TTS_END_DELAY)
            Timber.d("TTS播放完成延迟结束")
            
            // 清除TTS播放标志
            isTtsSpeaking = false
            
            // 清除最后处理的命令，允许处理新命令
            lastProcessedCommand = ""
            
            // 释放命令处理锁
            commandProcessingLock.set(false)
            
            // 添加状态恢复前的延迟
            kotlinx.coroutines.delay(TTS_STATE_RESTORE_DELAY)
            Timber.d("TTS状态恢复延迟结束")
            
            // 恢复到唤醒状态（如果之前是唤醒或处理状态）
            if (previousState == VoiceState.WakeWordDetected || previousState == VoiceState.Processing) {
                isWakeWordDetectedFlag = true
                _state.value = VoiceState.WakeWordDetected
                Timber.d("TTS播报后恢复到唤醒状态")
            } else {
                _state.value = previousState
                Timber.d("TTS播报后恢复到之前状态: $previousState")
            }
            
            // 重新启动语音识别
            if (!speechRecognizer.isListening()) {
                try {
                    // 添加短暂延迟，确保TTS完全结束后再启动语音识别
                    kotlinx.coroutines.delay(RECOGNITION_RESTART_DELAY)
                    Timber.d("准备重新启动语音识别")
                    
                    speechRecognizer.startListening()
                    Timber.d("语音识别已重新启动")
                } catch (e: Exception) {
                    Timber.e(e, "恢复语音识别失败: ${e.message}")
                }
            }

            // 重新启动静音检测
            Timber.d("准备重新启动静音检测")
            startSilenceDetection()
            Timber.d("静音检测已重新启动")
            
        } catch (e: Exception) {
            Timber.e(e, "语音合成异常: ${e.message}")
            
            // 清除TTS播放标志
            isTtsSpeaking = false
            
            // 清除最后处理的命令，允许处理新命令
            lastProcessedCommand = ""
            
            // 释放命令处理锁
            commandProcessingLock.set(false)
            
            // 恢复到唤醒状态（如果之前是唤醒或处理状态）
            if (previousState == VoiceState.WakeWordDetected || previousState == VoiceState.Processing) {
                isWakeWordDetectedFlag = true
                _state.value = VoiceState.WakeWordDetected
            } else {
                _state.value = previousState
            }
            
            // 重新启动语音识别和静音检测
            try {
                if (!speechRecognizer.isListening()) {
                    speechRecognizer.startListening()
                }
                startSilenceDetection()
            } catch (ex: Exception) {
                Timber.e(ex, "恢复语音识别失败: ${ex.message}")
            }
        }
    }

    private fun startSilenceDetection() {
        // 如果TTS正在播放，不启动静音检测
        if (isTtsSpeaking) {
            Timber.d("TTS正在播放，不启动静音检测")
            return
        }

        // 取消之前的静音检测任务
        silenceJob?.cancel()

        // 更新最后活动时间
        lastActivityTime = System.currentTimeMillis()
        
        // 设置超时时间，根据不同状态使用不同的超时时间
        val timeoutMs = when (_state.value) {
            VoiceState.WakeWordDetected -> WAKE_SILENCE_TIMEOUT // 唤醒状态下使用更长的超时时间
            VoiceState.Processing -> 5000L // 处理状态下使用5秒超时
            else -> SILENCE_TIMEOUT
        }
        
        silenceJob = voiceScope.launch {
            try {
                Timber.d("启动静音检测，超时时间: ${timeoutMs}ms, 当前状态: ${_state.value}, 唤醒状态: $isWakeWordDetectedFlag")
                delay(timeoutMs)
                
                // 检查当前状态
                when (_state.value) {
                    VoiceState.WakeWordDetected -> {
                        Timber.d("唤醒状态下检测到静音超时，重置到监听状态")
                        isWakeWordDetectedFlag = false
                        _state.value = VoiceState.Listening
                        
                        // 确保语音识别在运行
                        if (!speechRecognizer.isListening()) {
                            try {
                                speechRecognizer.startListening()
                                Timber.d("静音超时后重新启动语音识别成功")
                            } catch (e: Exception) {
                                Timber.e(e, "静音超时后重新启动语音识别失败")
                            }
                        }
                        
                        // 播放提示音或语音提示
                        voiceScope.launch {
                            try {
                                speakResponse("没有听到指令，已退出")
                            } catch (e: Exception) {
                                Timber.e(e, "播放静音超时提示失败")
                            }
                        }
                    }
                    VoiceState.Processing -> {
                        Timber.w("处理状态下检测到超时，可能卡住了，强制恢复到唤醒状态")
                        
                        // 强制恢复到唤醒状态
                        isWakeWordDetectedFlag = true
                        _state.value = VoiceState.WakeWordDetected
                        
                        // 确保语音识别在运行
                        if (!speechRecognizer.isListening()) {
                            try {
                                speechRecognizer.startListening()
                                Timber.d("处理超时后重新启动语音识别成功")
                            } catch (e: Exception) {
                                Timber.e(e, "处理超时后重新启动语音识别失败")
                            }
                        }
                        
                        // 重新启动静音检测
                        startSilenceDetection()
                        
                        // 播放提示音或语音提示
                        voiceScope.launch {
                            try {
                                speakResponse("处理超时，请重新说出指令")
                            } catch (e: Exception) {
                                Timber.e(e, "播放处理超时提示失败")
                            }
                        }
                    }
                    VoiceState.Listening -> {
                        Timber.d("监听状态下检测到静音超时，保持当前状态")
                        // 确保语音识别在运行
                        if (!speechRecognizer.isListening()) {
                            try {
                                speechRecognizer.startListening()
                                Timber.d("静音超时后重新启动语音识别成功")
                            } catch (e: Exception) {
                                Timber.e(e, "静音超时后重新启动语音识别失败")
                            }
                        }
                    }
                    VoiceState.Speaking -> {
                        Timber.d("语音播报状态下不处理静音超时")
                    }
                    else -> {
                        Timber.d("其他状态(${_state.value})下不处理静音超时")
                    }
                }
            } catch (e: CancellationException) {
                Timber.d("静音检测被取消")
            } catch (e: Exception) {
                Timber.e(e, "静音检测异常: ${e.message}")
                // 发生异常时尝试恢复到安全状态
                try {
                    if (_state.value == VoiceState.WakeWordDetected || _state.value == VoiceState.Processing) {
                        isWakeWordDetectedFlag = true
                        _state.value = VoiceState.WakeWordDetected
                        
                        if (!speechRecognizer.isListening()) {
                            speechRecognizer.startListening()
                        }
                        
                        Timber.d("静音检测异常后恢复到唤醒状态")
                    } else if (_state.value == VoiceState.Listening) {
                        if (!speechRecognizer.isListening()) {
                            speechRecognizer.startListening()
                        }
                    }
                } catch (ex: Exception) {
                    Timber.e(ex, "恢复状态失败")
                }
            }
        }
    }

    override suspend fun stopListening(): Result<Unit> {
        return try {
            if (_state.value !is VoiceState.Listening && _state.value !is VoiceState.WakeWordDetected && 
                _state.value !is VoiceState.Processing && _state.value !is VoiceState.Speaking) {
                Timber.d("未在监听状态，无需停止")
                return Result.success(Unit)
            }
            
            Timber.d("停止语音监听，当前状态: ${_state.value}")
            
            // 取消所有正在进行的任务
            silenceJob?.cancel()
            silenceJob = null
            recognitionJob?.cancel()
            recognitionJob = null
            audioRecordJob?.cancel()
            audioRecordJob = null
            
            // 停止音频录制
            stopAudioRecording()
            
            // 停止语音识别
            val result = speechRecognizer.stopListening()
            if (result.isFailure) {
                Timber.e(result.exceptionOrNull(), "停止语音识别失败")
            }
            
            // 重置状态
            isWakeWordDetectedFlag = false
            _state.value = VoiceState.Idle
            
            Result.success(Unit)
            
        } catch (e: Exception) {
            Timber.e(e, "停止语音监听失败: ${e.message}")
            
            // 即使发生错误，也尝试重置状态
            try {
                stopAudioRecording()
                isWakeWordDetectedFlag = false
                _state.value = VoiceState.Idle
            } catch (ex: Exception) {
                Timber.e(ex, "重置状态失败")
            }
            
            Result.failure(e)
        }
    }
    
    private fun stopAudioRecording() {
        try {
            Timber.d("停止录音")
            
            // 取消音频处理协程
            audioRecordJob?.cancel()
            audioRecordJob = null
            
            if (audioRecord == null) {
                Timber.d("AudioRecord已经是null，无需停止")
                return
            }
            
            // 停止录音
            try {
                audioRecord?.stop()
                Timber.d("AudioRecord已停止")
            } catch (e: Exception) {
                Timber.e(e, "停止AudioRecord失败: ${e.message}")
            }
            
            // 释放资源
            try {
                audioRecord?.release()
                Timber.d("AudioRecord已释放")
            } catch (e: Exception) {
                Timber.e(e, "释放AudioRecord资源失败: ${e.message}")
            } finally {
                audioRecord = null
            }
        } catch (e: Exception) {
            Timber.e(e, "停止录音失败: ${e.message}")
        }
    }

    override suspend fun processTextCommand(text: String): Result<VoiceResponse> {
        // 记录当前语音识别状态
        val wasListening = _state.value == VoiceState.Listening || _state.value == VoiceState.WakeWordDetected
        
        return try {
            Timber.d("处理文本命令: $text")
            
            // 发送用户文本事件
            _dialogEvents.emit(DialogEvent.UserSpeech(text))
            
            val response = commandProcessor.processText(text)
            
            // 如果需要语音播报，调用speakResponse
            if (response.shouldSpeak && response.text.isNotEmpty()) {
                // 暂时保存当前状态
                val previousState = _state.value
                
                // 发送助手回复事件
                _dialogEvents.emit(DialogEvent.AssistantResponse(response.text))
                
                // 执行语音播报
                speakResponse(response.text)
                
                // 如果之前在监听状态，恢复到之前的状态
                if (wasListening) {
                    _state.value = previousState
                    if (!speechRecognizer.isListening()) {
                        speechRecognizer.startListening()
                        startSilenceDetection()
                    }
                }
            } else if (response.text.isNotEmpty()) {
                // 如果不需要语音播报但有文本回复，也发送事件
                _dialogEvents.emit(DialogEvent.AssistantResponse(response.text))
            }
            
            Result.success(response)
        } catch (e: Exception) {
            Timber.e(e, "处理文本命令失败")
            
            // 发送错误回复事件
            _dialogEvents.emit(DialogEvent.AssistantResponse("抱歉，我没有理解您的意思"))
            
            // 播放错误提示
            speakResponse("抱歉，我没有理解您的意思")
            
            // 如果之前在监听状态，恢复语音识别
            if (wasListening && !speechRecognizer.isListening()) {
                try {
                    _state.value = VoiceState.Listening
                    speechRecognizer.startListening()
                    startSilenceDetection()
                } catch (ex: Exception) {
                    Timber.e(ex, "恢复语音识别失败")
                }
            }
            
            Result.failure(e)
        }
    }

    override fun setRecordPermission(hasPermission: Boolean) {
        _hasRecordPermission.value = hasPermission
        Timber.d("设置录音权限: $hasPermission")
        
        if (!hasPermission && _state.value is VoiceState.Listening) {
            voiceScope.launch {
                stopListening()
                _state.value = VoiceState.Error(VoiceError.NoPermission)
            }
        }
    }

    override fun setVoiceRecognitionCallback(callback: (String) -> Unit) {
        voiceRecognitionCallback = callback
        Timber.d("设置语音识别回调")
    }

    override suspend fun speakText(text: String): Result<Unit> {
        return try {
            Timber.d("TTS播报文本: $text")
            
            if (text.isEmpty()) {
                return Result.success(Unit)
            }
            
            // 设置TTS状态
            isTtsSpeaking = true
            
            // 调用TTS播报
            val result = textToSpeechManager.speak(text)
            
            if (result.isSuccess) {
                Timber.d("TTS播报成功")
                
                // 等待TTS播放完成
                delay(TTS_END_DELAY)
                
                // 重置TTS状态
                isTtsSpeaking = false
                
                Result.success(Unit)
            } else {
                Timber.e("TTS播报失败: ${result.exceptionOrNull()?.message}")
                isTtsSpeaking = false
                result
            }
        } catch (e: Exception) {
            Timber.e(e, "TTS播报异常")
            isTtsSpeaking = false
            Result.failure(e)
        }
    }

    override fun release() {
        try {
            // 设置一个标志，指示正在执行释放操作，避免并发调用
            val wasReleasing = isReleasing.getAndSet(true)
            if (wasReleasing) {
                Timber.d("已经在执行资源释放，跳过")
                return
            }
            
            Timber.d("开始释放语音管理器资源")
            
            // 确保停止所有正在进行的操作
            try {
                runBlocking {
                    stopListening()
                }
            } catch (e: Exception) {
                Timber.e(e, "停止监听失败")
            }
            
            // 取消所有协程
            voiceScope.cancel()
            
            // 释放组件资源
            try {
                textToSpeechManager.release()
                Timber.d("TTS资源已释放")
            } catch (e: Exception) {
                Timber.e(e, "释放TTS资源失败")
            }
            
            try {
                speechRecognizer.release()
                Timber.d("语音识别资源已释放")
            } catch (e: Exception) {
                Timber.e(e, "释放语音识别资源失败")
            }
            
            // 停止音频录制
            try {
                stopAudioRecording()
                Timber.d("音频录制已停止")
            } catch (e: Exception) {
                Timber.e(e, "停止音频录制失败")
            }
            
            // 重置状态
            resetState()
            
            Timber.d("语音管理器资源已完全释放")
            
            // 释放完成后，允许再次调用release
            isReleasing.set(false)
        } catch (e: Exception) {
            Timber.e(e, "释放语音管理器资源失败")
            isReleasing.set(false)
        }
    }
    
    private fun resetState() {
        _state.value = VoiceState.Idle
        isWakeWordDetectedFlag = false
        isTtsSpeaking = false
        lastActivityTime = 0L
        lastProcessedCommand = ""
        commandProcessingLock.set(false)
        lastRecognitionResult = ""
        
        // 重置静音检测相关变量
        lastSpeechTime = 0L
        isSpeaking = false
        
        // 清空任务引用
        recognitionJob = null
        silenceJob = null
        audioRecordJob = null
        audioRecord = null
    }

    /**
     * Float格式化为指定小数位数的字符串
     */
    private fun Float.format(digits: Int) = String.format("%.${digits}f", this)
}

 