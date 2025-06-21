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

    private val voiceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var recognitionJob: Job? = null
    private var silenceJob: Job? = null
    private var audioRecordJob: Job? = null
    
    private var isWakeWordDetectedFlag = false
    private var lastActivityTime = 0L
    private var isTtsSpeaking = false // 标志位：TTS是否正在播放

    // 音频录制相关变量
    private var audioRecord: AudioRecord? = null
    private val audioSource = MediaRecorder.AudioSource.MIC
    private val sampleRateInHz = 16000
    private val channelConfig = AudioFormat.CHANNEL_IN_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_16BIT
    private val bufferSize = AudioRecord.getMinBufferSize(
        sampleRateInHz, channelConfig, audioFormat
    ) * 2 // 2倍缓冲区大小

    companion object {
        private const val TAG = "VoiceManager"
        
        // 静音超时相关配置
        private const val SILENCE_TIMEOUT = 8000L // 8秒无活动自动重置
        
        // TTS相关配置
        private const val TTS_END_DELAY = 500L // TTS播放结束后的延迟
        private const val TTS_STATE_RESTORE_DELAY = 200L // TTS状态恢复前的延迟
        
        // 语音识别相关配置
        private const val RECOGNITION_RESTART_DELAY = 300L // 重启语音识别前的延迟
        private const val AUDIO_FRAME_INTERVAL_MS = 100 // 音频帧间隔，100ms
    }

    override suspend fun initialize(): Result<Unit> {
        return try {
            Timber.d("初始化语音管理器")
            
            // 并行初始化所有组件
            val speechResult = voiceScope.async { speechRecognizer.initialize() }
            val ttsResult = voiceScope.async { textToSpeechManager.initialize() }
            
            val speechInitResult = speechResult.await()
            val ttsInitResult = ttsResult.await()
            
            when {
                speechInitResult.isFailure -> {
                    _state.value = VoiceState.Error(VoiceError.InitializationFailed)
                    speechInitResult
                }
                ttsInitResult.isFailure -> {
                    _state.value = VoiceState.Error(VoiceError.InitializationFailed)
                    ttsInitResult
                }
                else -> {
                    Timber.d("语音管理器初始化成功")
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
            if (!_hasRecordPermission.value) {
                _state.value = VoiceState.Error(VoiceError.NoPermission)
                return Result.failure(Exception("没有录音权限"))
            }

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
                val frameSize = (AUDIO_FRAME_INTERVAL_MS * sampleRateInHz / 1000).toInt()
                val buffer = ShortArray(frameSize)
                
                try {
                    while (isActive) {
                        val readSize = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                        if (readSize > 0) {
                            // 将short转换为float，范围从[-32768, 32767]转换为[-1.0, 1.0]
                            val samples = FloatArray(readSize) { buffer[it] / 32768.0f }
                            
                            // 处理音频样本
                            if (speechRecognizer is SherpaRecognizer) {
                                speechRecognizer.processAudioSamples(samples)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Timber.e(e, "音频处理异常")
                    if (_state.value !is VoiceState.Error) {
                        _state.value = VoiceState.Error(VoiceError.RecognitionFailed)
                    }
                }
            }
            
        } catch (e: Exception) {
            Timber.e(e, "启动音频录制失败")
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
                if (result.isFinal) {
                    if (result.text.length > 1) {
                        Timber.d("收到最终识别结果，开始处理命令")
                        processVoiceCommand(result.text)
                    } else {
                        Timber.d("最终识别结果过短，忽略")
                    }
                } else {
                    Timber.d("收到中间识别结果，等待最终结果")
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
            _state.value = VoiceState.Processing
            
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
                // 如果之前在监听，恢复语音识别
                if (wasListening && !speechRecognizer.isListening()) {
                    speechRecognizer.startListening()
                }
                // 重新启动静默检测
                if (!isTtsSpeaking) {
                    startSilenceDetection()
                }
            }
            
        } catch (e: Exception) {
            Timber.e(e, "处理语音命令失败: ${e.message}")
            _state.value = VoiceState.Error(VoiceError.RecognitionFailed)
            
            // 播放错误提示
            speakResponse("抱歉，我没有理解您的意思")
            
            // 延迟后恢复到之前的状态
            voiceScope.launch {
                delay(2000)
                if (_state.value is VoiceState.Error) {
                    _state.value = previousState
                    // 如果之前在监听，恢复语音识别
                    if (wasListening && !speechRecognizer.isListening()) {
                        speechRecognizer.startListening()
                    }
                    // 重新启动静默检测
                    if (!isTtsSpeaking) {
                        startSilenceDetection()
                    }
                }
            }
        }
    }

    private suspend fun speakResponse(text: String) {
        if (text.isEmpty()) {
            Timber.d("语音播报文本为空，跳过")
            return
        }

        // 保存当前状态
        val previousState = _state.value
        var needRestartRecognition = false
        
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
            if (previousState == VoiceState.Listening || previousState == VoiceState.WakeWordDetected) {
                speechRecognizer.stopListening()
                needRestartRecognition = true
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
            
        } catch (e: Exception) {
            Timber.e(e, "语音合成异常: ${e.message}")
            _state.value = VoiceState.Error(VoiceError.SynthesisFailed)
            return
        } finally {
            // 清除TTS播放标志
            isTtsSpeaking = false
            Timber.d("TTS播放结束，准备恢复识别结果处理")
            
            // 添加状态恢复前的延迟
            kotlinx.coroutines.delay(TTS_STATE_RESTORE_DELAY)
            Timber.d("TTS状态恢复延迟结束")
        }

        // 在finally块之外处理状态恢复，避免在异常情况下错误恢复状态
        try {
            // 默认恢复到唤醒状态，除非之前是在Listening状态
            val stateToRestore = if (previousState == VoiceState.Listening) {
                VoiceState.Listening
            } else {
                VoiceState.WakeWordDetected
            }
            
            _state.value = stateToRestore
            Timber.d("恢复到状态: $stateToRestore")

            // 如果之前暂停了语音识别，现在恢复
            if (needRestartRecognition) {
                try {
                    // 添加短暂延迟，确保TTS完全结束后再启动语音识别
                    kotlinx.coroutines.delay(RECOGNITION_RESTART_DELAY)
                    Timber.d("准备重新启动语音识别")
                    
                    speechRecognizer.startListening()
                    Timber.d("语音识别已重新启动")
                } catch (e: Exception) {
                    Timber.e(e, "恢复语音识别失败: ${e.message}")
                    _state.value = VoiceState.Error(VoiceError.RecognitionFailed)
                    return
                }
            }

            // 重新启动静音检测
            Timber.d("准备重新启动静音检测")
            startSilenceDetection()
            Timber.d("静音检测已重新启动")
            
        } catch (e: Exception) {
            Timber.e(e, "恢复状态失败: ${e.message}")
            _state.value = VoiceState.Error(VoiceError.RecognitionFailed)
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
        
        silenceJob = voiceScope.launch {
            try {
                Timber.d("启动静音检测，超时时间: ${SILENCE_TIMEOUT}ms")
                delay(SILENCE_TIMEOUT)
                
                // 检查当前状态
                when (_state.value) {
                    VoiceState.WakeWordDetected -> {
                        Timber.d("唤醒状态下检测到静音超时，重置到监听状态")
                        isWakeWordDetectedFlag = false
                        _state.value = VoiceState.Listening
                        // 确保语音识别在运行
                        if (!speechRecognizer.isListening()) {
                            speechRecognizer.startListening()
                        }
                    }
                    VoiceState.Listening -> {
                        Timber.d("监听状态下检测到静音超时，保持当前状态")
                        // 确保语音识别在运行
                        if (!speechRecognizer.isListening()) {
                            speechRecognizer.startListening()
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
            }
        }
    }

    override suspend fun stopListening(): Result<Unit> {
        return try {
            if (_state.value !is VoiceState.Listening && _state.value !is VoiceState.WakeWordDetected) {
                Timber.d("未在监听状态，无需停止")
                return Result.success(Unit)
            }
            
            Timber.d("停止语音监听")
            
            // 停止音频录制
            stopAudioRecording()
            
            // 停止语音识别
            val result = speechRecognizer.stopListening()
            
            // 取消相关任务
            recognitionJob?.cancel()
            recognitionJob = null
            silenceJob?.cancel()
            silenceJob = null
            
            // 重置状态
            isWakeWordDetectedFlag = false
            _state.value = VoiceState.Idle
            
            result
            
        } catch (e: Exception) {
            Timber.e(e, "停止语音监听失败")
            _state.value = VoiceState.Error(VoiceError.RecognitionFailed)
            Result.failure(e)
        }
    }
    
    private fun stopAudioRecording() {
        try {
            audioRecordJob?.cancel()
            audioRecordJob = null
            
            audioRecord?.let {
                if (it.state == AudioRecord.STATE_INITIALIZED) {
                    it.stop()
                    it.release()
                }
            }
            audioRecord = null
            
        } catch (e: Exception) {
            Timber.e(e, "停止音频录制失败")
        }
    }

    override suspend fun processTextCommand(text: String): Result<VoiceResponse> {
        // 记录当前语音识别状态
        val wasListening = _state.value == VoiceState.Listening || _state.value == VoiceState.WakeWordDetected
        
        return try {
            Timber.d("处理文本命令: $text")
            
            val response = commandProcessor.processText(text)
            
            // 如果需要语音播报，调用speakResponse
            if (response.shouldSpeak && response.text.isNotEmpty()) {
                // 暂时保存当前状态
                val previousState = _state.value
                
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
            }
            
            Result.success(response)
        } catch (e: Exception) {
            Timber.e(e, "处理文本命令失败")
            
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

    override fun release() {
        try {
            voiceScope.launch {
                stopListening()
            }
            
            voiceScope.cancel()
            textToSpeechManager.release()
            speechRecognizer.release()
            
            Timber.d("语音管理器资源已释放")
        } catch (e: Exception) {
            Timber.e(e, "释放语音管理器资源失败")
        }
    }
}

 