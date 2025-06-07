package app.web.drjackycv.data.voice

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
    
    private var isWakeWordDetectedFlag = false
    private var lastActivityTime = 0L

    companion object {
        private const val TAG = "VoiceManager"
        private const val SILENCE_TIMEOUT = 8000L // 8秒无活动自动重置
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
            lastActivityTime = System.currentTimeMillis()
            
            // 启动语音识别
            val recognitionResult = speechRecognizer.startListening()
            if (recognitionResult.isFailure) {
                _state.value = VoiceState.Error(VoiceError.RecognitionFailed)
                return recognitionResult
            }

            // 开始处理识别结果
            startRecognitionProcessing()
            
            // 启动静音检测
            startSilenceDetection()

            Result.success(Unit)
            
        } catch (e: Exception) {
            Timber.e(e, "启动语音监听失败")
            _state.value = VoiceState.Error(VoiceError.RecognitionFailed)
            Result.failure(e)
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
            lastActivityTime = System.currentTimeMillis()
            
            if (result.text.isEmpty()) return
            
            Timber.d("处理识别结果: ${result.text}, 置信度: ${result.confidence}")

            if (!isWakeWordDetectedFlag) {
                // 检测唤醒词
                if (wakeWordDetector.detectWakeWord(result.text, result.confidence)) {
                    isWakeWordDetectedFlag = true
                    _state.value = VoiceState.WakeWordDetected
                    
                    // 语音反馈
                    speakResponse("我在，请说")
                    return
                }
            } else {
                // 已唤醒，处理命令
                if (result.isFinal && result.text.length > 1) {
                    processVoiceCommand(result.text)
                }
            }
            
        } catch (e: Exception) {
            Timber.e(e, "处理识别结果失败")
        }
    }

    private suspend fun processVoiceCommand(text: String) {
        try {
            _state.value = VoiceState.Processing
            
            val response = commandProcessor.processText(text)
            
            if (response.shouldSpeak) {
                speakResponse(response.text)
            } else {
                // 处理完成，回到唤醒状态
                _state.value = VoiceState.WakeWordDetected
            }
            
        } catch (e: Exception) {
            Timber.e(e, "处理语音命令失败")
            speakResponse("抱歉，我没有理解您的意思")
        }
    }

    private suspend fun speakResponse(text: String) {
        try {
            _state.value = VoiceState.Speaking
            
            val result = textToSpeechManager.speak(text)
            if (result.isFailure) {
                Timber.e("语音合成失败")
                _state.value = VoiceState.Error(VoiceError.SynthesisFailed)
            } else {
                // 播放完成，回到唤醒状态
                _state.value = VoiceState.WakeWordDetected
            }
            
        } catch (e: Exception) {
            Timber.e(e, "语音合成异常")
            _state.value = VoiceState.Error(VoiceError.SynthesisFailed)
        }
    }

    private fun startSilenceDetection() {
        silenceJob?.cancel()
        silenceJob = voiceScope.launch {
            while (isActive) {
                delay(1000) // 每秒检查一次
                
                val currentTime = System.currentTimeMillis()
                val silenceDuration = currentTime - lastActivityTime
                
                if (isWakeWordDetectedFlag && silenceDuration > SILENCE_TIMEOUT) {
                    Timber.d("检测到长时间静音，重置唤醒状态")
                    isWakeWordDetectedFlag = false
                    _state.value = VoiceState.Listening
                }
            }
        }
    }

    override suspend fun stopListening(): Result<Unit> {
        return try {
            Timber.d("停止语音监听")
            
            // 取消所有任务
            recognitionJob?.cancel()
            silenceJob?.cancel()
            
            // 停止语音识别
            speechRecognizer.stopListening().getOrNull()
            
            // 停止语音合成
            textToSpeechManager.stop()
            
            // 重置状态
            isWakeWordDetectedFlag = false
            wakeWordDetector.reset()
            _state.value = VoiceState.Idle
            
            Result.success(Unit)
            
        } catch (e: Exception) {
            Timber.e(e, "停止语音监听失败")
            Result.failure(e)
        }
    }

    override suspend fun processTextCommand(text: String): Result<VoiceResponse> {
        return try {
            Timber.d("处理文本命令: $text")
            val response = commandProcessor.processText(text)
            Result.success(response)
        } catch (e: Exception) {
            Timber.e(e, "处理文本命令失败")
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
            Timber.d("释放语音管理器资源")
            
            // 取消所有协程
            voiceScope.cancel()
            
            // 释放组件资源
            speechRecognizer.release()
            textToSpeechManager.release()
            wakeWordDetector.reset()
            
            // 重置状态
            _state.value = VoiceState.Idle
            _hasRecordPermission.value = false
            isWakeWordDetectedFlag = false
            
        } catch (e: Exception) {
            Timber.e(e, "释放语音管理器资源失败")
        }
    }
}

 