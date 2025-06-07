package app.web.drjackycv.presentation.voice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.web.drjackycv.domain.voice.VoiceCommand
import app.web.drjackycv.domain.voice.VoiceCommandProcessor
import app.web.drjackycv.domain.voice.VoiceAssistantRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

data class VoiceAssistantUiState(
    val isRecognizerInitialized: Boolean = false,
    val isSynthesizerInitialized: Boolean = false,
    val isListening: Boolean = false,
    val isWakeWordDetected: Boolean = false,
    val recognizedText: String = "",
    val response: String = "",
    val error: String = "",
    val hasRecordPermission: Boolean = false,
    val shouldShowPermissionRationale: Boolean = false
)

@HiltViewModel
class VoiceAssistantViewModel @Inject constructor(
    private val voiceCommandProcessor: VoiceCommandProcessor,
    private val voiceAssistantRepository: VoiceAssistantRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(VoiceAssistantUiState())
    val uiState: StateFlow<VoiceAssistantUiState> = _uiState.asStateFlow()

    private var recognitionJob: kotlinx.coroutines.Job? = null

    init {
        initializeRecognizerAndSynthesizer()
    }

    private fun initializeRecognizerAndSynthesizer() {
        viewModelScope.launch {
            try {
                _uiState.value = _uiState.value.copy(
                    isRecognizerInitialized = true,
                    isSynthesizerInitialized = true
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "初始化失败: ${e.message}"
                )
                Timber.e(e, "初始化失败")
            }
        }
    }

    fun updatePermissionState(hasPermission: Boolean, shouldShowRationale: Boolean) {
        Timber.d("更新权限状态: hasPermission=$hasPermission, shouldShowRationale=$shouldShowRationale")
        voiceAssistantRepository.setRecordPermission(hasPermission)
        _uiState.value = _uiState.value.copy(
            hasRecordPermission = hasPermission,
            shouldShowPermissionRationale = shouldShowRationale,
            error = if (!hasPermission && shouldShowRationale) 
                "需要录音权限才能使用语音助手，请在系统设置中授予权限" 
            else if (!hasPermission) 
                "需要录音权限才能使用语音助手" 
            else ""
        )
    }

    fun startListening() {
        if (_uiState.value.isListening) {
            Timber.d("已经在录音中，忽略开始录音请求")
            return
        }

        if (!_uiState.value.hasRecordPermission) {
            Timber.d("没有录音权限，无法开始录音")
            _uiState.value = _uiState.value.copy(
                error = "需要录音权限才能使用语音助手"
            )
            return
        }

        Timber.d("开始录音")
        recognitionJob?.cancel()
        recognitionJob = null

        _uiState.value = _uiState.value.copy(
            isListening = true,
            error = "",
            recognizedText = "",
            response = "",
            isWakeWordDetected = false
        )

        recognitionJob = viewModelScope.launch(Dispatchers.IO + kotlinx.coroutines.SupervisorJob()) {
            try {
                voiceAssistantRepository.startVoiceRecognition()
                    .catch { e ->
                        if (e is kotlinx.coroutines.CancellationException) {
                            Timber.d("录音任务被取消")
                            return@catch
                        }
                        Timber.e(e, "语音识别错误")
                        _uiState.value = _uiState.value.copy(
                            isListening = false,
                            error = "语音识别错误: ${e.message}"
                        )
                    }
                    .collect { text ->
                        when {
                            text.startsWith("已唤醒：") -> {
                                Timber.d("检测到唤醒词")
                                _uiState.value = _uiState.value.copy(
                                    isWakeWordDetected = true,
                                    recognizedText = text,
                                    response = "我在，请说"
                                )
                                voiceCommandProcessor.synthesizeSpeech("我在，请说")
                            }
                            text.startsWith("静音超时") -> {
                                Timber.d("检测到静音超时")
                                _uiState.value = _uiState.value.copy(
                                    isWakeWordDetected = false,
                                    recognizedText = "",
                                    response = ""
                                )
                            }
                            text.startsWith("需要录音权限") -> {
                                Timber.d("需要录音权限")
                                _uiState.value = _uiState.value.copy(
                                    error = text,
                                    isListening = false
                                )
                            }
                            text.startsWith("语音识别出错") || text.startsWith("识别超时") -> {
                                Timber.e("语音识别错误或超时: $text")
                                _uiState.value = _uiState.value.copy(
                                    error = text,
                                    isListening = false
                                )
                            }
                            text.isNotEmpty() && _uiState.value.isWakeWordDetected -> {
                                Timber.d("处理语音命令: $text")
                                processVoiceCommand(text)
                            }
                        }
                    }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) {
                    Timber.d("录音任务被取消")
                    return@launch
                }
                Timber.e(e, "启动语音识别失败")
                _uiState.value = _uiState.value.copy(
                    isListening = false,
                    error = "启动语音识别失败: ${e.message}"
                )
            }
        }
    }

    fun stopListening() {
        if (!_uiState.value.isListening) {
            return
        }
        
        Timber.d("停止录音")
        recognitionJob?.cancel()
        recognitionJob = null
        
        viewModelScope.launch {
            try {
                voiceAssistantRepository.stopVoiceRecognition()
            } catch (e: Exception) {
                if (e !is kotlinx.coroutines.CancellationException) {
                    Timber.e(e, "停止语音识别失败")
                }
            } finally {
                _uiState.value = _uiState.value.copy(
                    isListening = false,
                    isWakeWordDetected = false,
                    error = ""
                )
            }
        }
    }

    private fun processVoiceCommand(command: String) {
        viewModelScope.launch {
            voiceCommandProcessor.processCommand(command)
                .catch { e ->
                    if (e is kotlinx.coroutines.CancellationException) {
                        Timber.d("命令处理被取消")
                        return@catch
                    }
                    Timber.e(e, "处理命令失败")
                    _uiState.value = _uiState.value.copy(
                        error = "处理命令失败: ${e.message}"
                    )
                }
                .collect { voiceCommand ->
                    when (voiceCommand) {
                        is VoiceCommand.Response -> {
                            _uiState.value = _uiState.value.copy(
                                response = voiceCommand.text,
                                recognizedText = command,
                                error = ""
                            )
                            voiceCommandProcessor.synthesizeSpeech(voiceCommand.text)
                        }
                        is VoiceCommand.Error -> {
                            _uiState.value = _uiState.value.copy(
                                error = voiceCommand.message
                            )
                            Timber.e("命令处理错误: ${voiceCommand.message}")
                        }
                        else -> {
                            // 处理其他类型的命令
                        }
                    }
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        recognitionJob?.cancel()
        recognitionJob = null
        stopListening()
    }
} 
