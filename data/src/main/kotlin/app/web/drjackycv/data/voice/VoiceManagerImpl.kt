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
    private var isTtsSpeaking = false // 标志位：TTS是否正在播放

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
            isTtsSpeaking = false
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
        
        try {
            Timber.d("开始处理语音命令: $text")
            _state.value = VoiceState.Processing
            
            // 暂停静默检测
            silenceJob?.cancel()
            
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
            
            // 暂停语音识别
            speechRecognizer.stopListening()
            needRestartRecognition = true
            
            // 设置TTS播放标志，阻止处理识别结果
            isTtsSpeaking = true
            _state.value = VoiceState.Speaking
            
            val result = textToSpeechManager.speak(text)
            if (result.isFailure) {
                throw result.exceptionOrNull() ?: Exception("语音合成失败")
            }
            
            Timber.d("语音播报完成")
            // 播放完成，回到唤醒状态
            _state.value = VoiceState.WakeWordDetected
            
        } catch (e: Exception) {
            Timber.e(e, "语音合成异常: ${e.message}")
            _state.value = VoiceState.Error(VoiceError.SynthesisFailed)
        } finally {
            // 清除TTS播放标志
            isTtsSpeaking = false
            Timber.d("TTS播放结束，恢复识别结果处理")
            
            // 如果之前暂停了语音识别，现在恢复
            if (needRestartRecognition) {
                try {
                    speechRecognizer.startListening()
                    // 重新启动静音检测
                    startSilenceDetection()
                } catch (e: Exception) {
                    Timber.e(e, "恢复语音识别失败")
                    _state.value = VoiceState.Error(VoiceError.RecognitionFailed)
                }
            }
        }
    }

    private fun startSilenceDetection() {
        silenceJob?.cancel()
        silenceJob = voiceScope.launch {
            while (isActive) {
                delay(1000) // 每秒检查一次
                
                // 如果TTS正在播放，跳过静默检测
                if (isTtsSpeaking) {
                    Timber.d("TTS正在播放，跳过静默检测")
                    continue
                }
                
                val currentTime = System.currentTimeMillis()
                val silenceDuration = currentTime - lastActivityTime
                
                if (isWakeWordDetectedFlag && silenceDuration > SILENCE_TIMEOUT) {
                    Timber.d("检测到长时间静音(${silenceDuration}ms)，重置唤醒状态")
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
            
            // 重置状态
            isWakeWordDetectedFlag = false
            // 不重置isTtsSpeaking，让正在进行的语音合成完成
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
            
            // 如果需要语音播报，调用speakResponse
            if (response.shouldSpeak && response.text.isNotEmpty()) {
                speakResponse(response.text)
            }
            
            Result.success(response)
        } catch (e: Exception) {
            Timber.e(e, "处理文本命令失败")
            // 播放错误提示
            speakResponse("抱歉，我没有理解您的意思")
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
            isTtsSpeaking = false
            
        } catch (e: Exception) {
            Timber.e(e, "释放语音管理器资源失败")
        }
    }
}

 