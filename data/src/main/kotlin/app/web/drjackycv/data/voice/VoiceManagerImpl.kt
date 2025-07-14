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
        private const val SILENCE_TIMEOUT = 5000L // 5秒无活动自动重置
        private const val WAKE_SILENCE_TIMEOUT = 8000L // 唤醒状态下8秒无活动自动重置
        
        // TTS相关配置
        private const val TTS_END_DELAY = 100L // TTS播放结束后的延迟，增加到300ms确保TTS完全结束
        private const val TTS_STATE_RESTORE_DELAY = 100L // TTS状态恢复前的延迟，增加到200ms
        
        // 语音识别相关配置
        private const val RECOGNITION_RESTART_DELAY = 100L // 重启语音识别前的延迟，增加到200ms
        private const val AUDIO_FRAME_INTERVAL_MS = 100 // 调整为100ms，与MainActivity.kt一致
        
        // 命令处理相关配置
        private const val MIN_COMMAND_LENGTH = 2 // 最小有效命令长度
        private const val SILENCE_DETECTION_THRESHOLD = 500L // 静音检测阈值(毫秒)，调整为0.5秒，更接近MainActivity.kt中的设置
    }

    override suspend fun initialize(): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                Timber.d("初始化语音管理器")
                
                // 如果已经初始化，直接返回成功
                if (_state.value !is VoiceState.Error && 
                    speechRecognizer.isInitialized() && 
                    textToSpeechManager.isInitialized()) {
                    Timber.d("语音管理器已初始化，跳过重复初始化")
                    withContext(Dispatchers.Main) {
                        _state.value = VoiceState.Idle
                    }
                    return@withContext Result.success(Unit)
                }
                
                // 并行初始化所有组件
                val speechResult = voiceScope.async { speechRecognizer.initialize() }
                val ttsResult = voiceScope.async { textToSpeechManager.initialize() }
                
                val speechInitResult = speechResult.await()
                val ttsInitResult = ttsResult.await()
                
                when {
                    speechInitResult.isFailure -> {
                        withContext(Dispatchers.Main) {
                            _state.value = VoiceState.Error(VoiceError.InitializationFailed)
                        }
                        Timber.e(speechInitResult.exceptionOrNull(), "语音识别初始化失败")
                        speechInitResult
                    }
                    ttsInitResult.isFailure -> {
                        withContext(Dispatchers.Main) {
                            _state.value = VoiceState.Error(VoiceError.InitializationFailed)
                        }
                        Timber.e(ttsInitResult.exceptionOrNull(), "语音合成初始化失败")
                        ttsInitResult
                    }
                    else -> {
                        Timber.d("语音管理器初始化成功")
                        
                        // 重置所有状态变量
                        resetState()
                        
                        // 确保设置为空闲状态
                        withContext(Dispatchers.Main) {
                            _state.value = VoiceState.Idle
                        }
                        
                        Result.success(Unit)
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "语音管理器初始化失败")
                withContext(Dispatchers.Main) {
                    _state.value = VoiceState.Error(VoiceError.InitializationFailed)
                }
                Result.failure(e)
            }
        }
    }

    override suspend fun startListening(): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                // 检查权限
                if (!_hasRecordPermission.value) {
                    withContext(Dispatchers.Main) {
                        _state.value = VoiceState.Error(VoiceError.NoPermission)
                    }
                    return@withContext Result.failure(Exception("没有录音权限"))
                }

                // 检查是否已初始化
                if (!speechRecognizer.isInitialized() || !textToSpeechManager.isInitialized()) {
                    Timber.d("语音系统未完全初始化，尝试初始化")
                    val initResult = initialize()
                    if (initResult.isFailure) {
                        return@withContext initResult
                    }
                }

                // 检查当前状态
                if (_state.value is VoiceState.Listening) {
                    Timber.d("已经在监听中")
                    return@withContext Result.success(Unit)
                }

                Timber.d("开始语音监听")
                withContext(Dispatchers.Main) {
                    _state.value = VoiceState.Listening
                }

                // 重置状态
                isWakeWordDetectedFlag = false
                isTtsSpeaking = false
                lastActivityTime = System.currentTimeMillis()

                // 启动语音识别
                val recognitionResult = speechRecognizer.startListening()
                if (recognitionResult.isFailure) {
                    withContext(Dispatchers.Main) {
                        _state.value = VoiceState.Error(VoiceError.RecognitionFailed)
                    }
                    return@withContext recognitionResult
                }

                // 启动音频录制和处理
                startAudioRecording()

                // 启动静音检测
                startSilenceDetection()

                Result.success(Unit)

            } catch (e: Exception) {
                Timber.e(e, "启动语音监听失败")
                withContext(Dispatchers.Main) {
                    _state.value = VoiceState.Error(VoiceError.RecognitionFailed)
                }
                Result.failure(e)
            }
        }
    }

    private fun startAudioRecording() {
        voiceScope.launch(Dispatchers.IO) {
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
                    withContext(Dispatchers.Main) {
                        _state.value = VoiceState.Error(VoiceError.NoMicrophone)
                    }
                    return@launch
                }
                
                // 启动录音
                audioRecord?.startRecording()
                
                // 启动处理识别结果的协程
                startRecognitionProcessing()
                
                // 启动音频处理协程，与MainActivity.processSamples()方法保持一致
                audioRecordJob?.cancel()
                audioRecordJob = voiceScope.launch(Dispatchers.IO) {
                    // 与MainActivity.kt中保持一致的缓冲区大小
                    val bufferSize = 512 // 与MainActivity.kt中相同
                    val buffer = ShortArray(bufferSize)
                    
                    try {
                        while (isActive) {
                            // 读取音频数据
                            val ret = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                            if (ret > 0) {
                                // 将short转换为float，范围从[-32768, 32767]转换为[-1.0, 1.0]
                                val samples = FloatArray(ret) { buffer[it] / 32768.0f }
                                
                                // 处理音频样本 - 直接传递给SherpaRecognizer处理
                                if (speechRecognizer is SherpaRecognizer) {
                                    try {
                                        val result = speechRecognizer.processAudioSamples(samples)
                                        
                                        // 更新最后活动时间
                                        if (result != null) {
                                            lastActivityTime = System.currentTimeMillis()
                                            lastSpeechTime = System.currentTimeMillis()
                                            
                                            // 更新说话状态
                                            if (!isSpeaking && isWakeWordDetectedFlag) {
                                                isSpeaking = true
                                                Timber.d("检测到用户开始说话")
                                            }
                                            
                                            // 如果处于唤醒状态，重置静音检测
                                            if (isWakeWordDetectedFlag) {
                                                silenceJob?.cancel()
                                                startSilenceDetection()
                                            }
                                        }
                                    } catch (e: Exception) {
                                        Timber.e(e, "处理音频样本异常: ${e.message}")
                                        delay(100) // 出错时短暂延迟
                                    }
                                }
                            } else if (ret < 0) {
                                Timber.e("AudioRecord.read返回错误: $ret")
                                delay(100) // 避免CPU占用过高
                            }
                            
                            // 添加短暂延迟，避免过于频繁地处理音频
                            delay(20) // 适当的延迟，平衡响应速度和CPU占用
                        }
                    } catch (e: Exception) {
                        Timber.e(e, "音频处理异常: ${e.message}")
                        withContext(Dispatchers.Main) {
                            if (_state.value !is VoiceState.Error) {
                                _state.value = VoiceState.Error(VoiceError.RecognitionFailed)
                            }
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
                withContext(Dispatchers.Main) {
                    _state.value = VoiceState.Error(VoiceError.NoMicrophone)
                }
            }
        }
    }

    private fun startRecognitionProcessing() {
        recognitionJob?.cancel()
        recognitionJob = voiceScope.launch(Dispatchers.IO) {
            speechRecognizer.getRecognitionResults()
                .catch { e ->
                    Timber.e(e, "识别结果流异常")
                    withContext(Dispatchers.Main) {
                        _state.emit(VoiceState.Error(VoiceError.RecognitionFailed))
                    }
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
                Timber.d("TTS播放中，忽略识别结果: ${result.text}")
                return
            }

            // 更新最后活动时间
            lastActivityTime = System.currentTimeMillis()
            lastSpeechTime = System.currentTimeMillis()
            
            // 忽略空文本
            if (result.text.isEmpty()) {
                Timber.d("识别结果为空，跳过处理")
                return
            }
            
            Timber.d("处理识别结果 - 文本: ${result.text}, 置信度: ${result.confidence}, 是否最终结果: ${result.isFinal}")

            if (!isWakeWordDetectedFlag) {
                // 检测唤醒词
                if (wakeWordDetector.detectWakeWord(result.text, result.confidence)) {
                    Timber.d("检测到唤醒词，切换到唤醒状态")
                    isWakeWordDetectedFlag = true
                    withContext(Dispatchers.Main) {
                        _state.value = VoiceState.WakeWordDetected
                    }
                    
                    // 重置静音检测相关变量
                    lastSpeechTime = System.currentTimeMillis()
                    isSpeaking = false
                    lastRecognitionResult = ""
                    
                    // 重置最后活动时间
                    lastActivityTime = System.currentTimeMillis()
                    
                    // 重置静音检测
                    silenceJob?.cancel()
                    startSilenceDetection()
                    
                    // 发送唤醒事件
                    _dialogEvents.emit(DialogEvent.UserSpeech("唤醒词: ${result.text}"))
                    
                    // 语音反馈，使用协程确保不阻塞当前处理
                    voiceScope.launch(Dispatchers.IO) {
                        speakResponse("我在，请说")
                    }
                    return
                }
            } else {
                // 已唤醒，处理命令
                Timber.d("唤醒状态下收到识别结果: ${result.text}")
                
                // 更新最新的识别结果
                if (result.text.length >= MIN_COMMAND_LENGTH) {
                    lastRecognitionResult = result.text
                    
                    // 如果处于唤醒状态且识别结果为最终结果，处理命令
                    if (result.isFinal && !commandProcessingLock.get()) {
                        // 设置命令处理锁
                        if (commandProcessingLock.compareAndSet(false, true)) {
                            lastProcessedCommand = result.text
                            
                            // 更新状态为处理中
                            withContext(Dispatchers.Main) {
                                _state.value = VoiceState.Processing
                            }
                            
                            // 处理命令
                            processVoiceCommand(result.text)
                        }
                    }
                }
                
                // 重置静音检测
                silenceJob?.cancel()
                startSilenceDetection()
            }
            
        } catch (e: Exception) {
            Timber.e(e, "处理识别结果失败: ${e.message}")
            
            // 发生错误时，尝试恢复到安全状态
            if (_state.value !is VoiceState.Error) {
                withContext(Dispatchers.Main) {
                    _state.value = VoiceState.Error(VoiceError.RecognitionFailed)
                }
                // 延迟后尝试恢复到监听状态
                voiceScope.launch(Dispatchers.IO) {
                    delay(1000)
                    if (_state.value is VoiceState.Error) {
                        withContext(Dispatchers.Main) {
                            _state.value = VoiceState.Listening
                        }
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

            withContext(Dispatchers.Main) {
                _state.value = VoiceState.Processing
            }
            
            // 发送用户语音事件
            _dialogEvents.emit(DialogEvent.UserSpeech(text))
            

            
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
                    // 暂停静默检测
                    silenceJob?.cancel()
                    speakResponse(response.text)
                } else {
                    Timber.w("响应文本为空")
                    withContext(Dispatchers.Main) {
                        _state.value = VoiceState.WakeWordDetected
                    }
                    speakResponse("抱歉，我没有合适的回答")
                }
            } else {
                // 处理完成，回到唤醒状态
                withContext(Dispatchers.Main) {
                    _state.value = VoiceState.WakeWordDetected
                }
                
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
            withContext(Dispatchers.Main) {
                _state.value = VoiceState.WakeWordDetected
            }
            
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
            
            // 取消任何正在进行的静音检测
            silenceJob?.cancel()
            silenceJob = null
            
            // 检查TTS是否已初始化
            if (!textToSpeechManager.isInitialized()) {
                Timber.e("TTS未初始化，尝试重新初始化")
                val initResult = textToSpeechManager.initialize()
                if (initResult.isFailure) {
                    Timber.e("TTS重新初始化失败")
                    withContext(Dispatchers.Main) {
                        _state.value = VoiceState.Error(VoiceError.SynthesisFailed)
                    }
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
            withContext(Dispatchers.Main) {
                _state.value = VoiceState.Speaking
            }
            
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
                withContext(Dispatchers.Main) {
                    _state.value = VoiceState.WakeWordDetected
                }
                Timber.d("TTS播报后恢复到唤醒状态")
            } else {
                withContext(Dispatchers.Main) {
                    _state.value = previousState
                }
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

            // 重置最后活动时间，确保用户有完整的5秒时间进行响应
            lastActivityTime = System.currentTimeMillis()
            Timber.d("TTS播报后重置最后活动时间: $lastActivityTime")
            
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
                withContext(Dispatchers.Main) {
                    _state.value = VoiceState.WakeWordDetected
                }
            } else {
                withContext(Dispatchers.Main) {
                    _state.value = previousState
                }
            }
            
            // 重置最后活动时间
            lastActivityTime = System.currentTimeMillis()
            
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
            VoiceState.WakeWordDetected -> WAKE_SILENCE_TIMEOUT // 唤醒状态下使用5秒超时时间
            else -> SILENCE_TIMEOUT
        }
        
        silenceJob = voiceScope.launch(Dispatchers.IO) {
            try {
                Timber.d("启动静音检测，超时时间: ${timeoutMs}ms, 当前状态: ${_state.value}, 唤醒状态: $isWakeWordDetectedFlag")
                
                // 计算实际等待时间
                val startTime = lastActivityTime
                val targetTime = startTime + timeoutMs
                val remainingTime = targetTime - System.currentTimeMillis()
                
                if (remainingTime <= 0) {
                    Timber.w("检测到静音超时时间已过，立即处理")
                } else {
                    Timber.d("等待静音超时: ${remainingTime}ms")
                    delay(remainingTime)
                }
                
                // 再次检查是否有新的活动发生
                if (lastActivityTime > startTime) {
                    Timber.d("在等待期间检测到新活动，取消当前静音检测")
                    return@launch
                }
                
                // 检查当前状态
                when (_state.value) {
                    VoiceState.WakeWordDetected -> {
                        Timber.d("唤醒状态下检测到静音超时，重置到监听状态")
                        isWakeWordDetectedFlag = false
                        withContext(Dispatchers.Main) {
                            _state.value = VoiceState.Listening
                        }
                        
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
                        voiceScope.launch(Dispatchers.IO) {
                            try {
                                speakResponse("没有听到指令，已退出")
                            } catch (e: Exception) {
                                Timber.e(e, "播放静音超时提示失败")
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
                        // TTS播放结束后会自动重新启动静音检测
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
                        withContext(Dispatchers.Main) {
                            _state.value = VoiceState.WakeWordDetected
                        }
                        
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
        return withContext(Dispatchers.IO) {
            try {
                if (_state.value !is VoiceState.Listening && _state.value !is VoiceState.WakeWordDetected && 
                    _state.value !is VoiceState.Processing && _state.value !is VoiceState.Speaking) {
                    Timber.d("未在监听状态，无需停止")
                    return@withContext Result.success(Unit)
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
                withContext(Dispatchers.Main) {
                    _state.value = VoiceState.Idle
                }
                
                Result.success(Unit)
                
            } catch (e: Exception) {
                Timber.e(e, "停止语音监听失败: ${e.message}")
                
                // 即使发生错误，也尝试重置状态
                try {
                    stopAudioRecording()
                    isWakeWordDetectedFlag = false
                    withContext(Dispatchers.Main) {
                        _state.value = VoiceState.Idle
                    }
                } catch (ex: Exception) {
                    Timber.e(ex, "重置状态失败")
                }
                
                Result.failure(e)
            }
        }
    }
    
    private fun stopAudioRecording() {
        voiceScope.launch(Dispatchers.IO) {
            try {
                Timber.d("停止音频录制")
                audioRecordJob?.cancel()
                audioRecordJob = null
                
                audioRecord?.let {
                    if (it.state == AudioRecord.STATE_INITIALIZED) {
                        it.stop()
                        it.release()
                        Timber.d("AudioRecord已停止并释放")
                    }
                }
                audioRecord = null
                
            } catch (e: Exception) {
                Timber.e(e, "停止音频录制失败: ${e.message}")
            }
        }
    }

    override suspend fun processTextCommand(text: String): Result<VoiceResponse> {
        // 记录当前语音识别状态
        val wasListening = _state.value == VoiceState.Listening || _state.value == VoiceState.WakeWordDetected
        
        return withContext(Dispatchers.IO) {
            try {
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
                        withContext(Dispatchers.Main) {
                            _state.value = previousState
                            if (!speechRecognizer.isListening()) {
                                speechRecognizer.startListening()
                                startSilenceDetection()
                            }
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
                        withContext(Dispatchers.Main) {
                            _state.value = VoiceState.Listening
                            speechRecognizer.startListening()
                            startSilenceDetection()
                        }
                    } catch (ex: Exception) {
                        Timber.e(ex, "恢复语音识别失败")
                    }
                }
                
                Result.failure(e)
            }
        }
    }

    override fun setRecordPermission(hasPermission: Boolean) {
        _hasRecordPermission.value = hasPermission
        Timber.d("设置录音权限: $hasPermission")
        
        if (!hasPermission && _state.value is VoiceState.Listening) {
            voiceScope.launch(Dispatchers.IO) {
                stopListening()
                withContext(Dispatchers.Main) {
                    _state.value = VoiceState.Error(VoiceError.NoPermission)
                }
            }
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
            
            // 重置状态 - 使用runBlocking调用suspend函数
            runBlocking {
                resetState()
            }
            
            Timber.d("语音管理器资源已完全释放")
            
            // 释放完成后，允许再次调用release
            isReleasing.set(false)
        } catch (e: Exception) {
            Timber.e(e, "释放语音管理器资源失败")
            isReleasing.set(false)
        }
    }
    
    private suspend fun resetState() {
        withContext(Dispatchers.Main) {
            _state.value = VoiceState.Idle
        }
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
     * 设置语音识别回调
     */
    override fun setVoiceRecognitionCallback(callback: (String) -> Unit) {
        // 可以在这里存储回调并在识别结果时调用
        voiceRecognitionCallback = callback
        Timber.d("设置语音识别回调")
    }
    
    /**
     * 直接播放TTS语音
     */
    override suspend fun speakText(text: String): Result<Unit> {
        return try {
            Timber.d("播放TTS语音: $text")
            textToSpeechManager.speak(text)
            Result.success(Unit)
        } catch (e: Exception) {
            Timber.e(e, "TTS播放失败")
            Result.failure(e)
        }
    }
}

 