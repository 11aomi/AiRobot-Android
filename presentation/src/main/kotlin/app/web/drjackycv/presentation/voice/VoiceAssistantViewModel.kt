package app.web.drjackycv.presentation.voice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.web.drjackycv.domain.voice.VoiceError
import app.web.drjackycv.domain.voice.VoiceManager
import app.web.drjackycv.domain.voice.VoiceState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * 简化的UI状态
 */
data class VoiceAssistantUiState(
    val isInitialized: Boolean = false,
    val isListening: Boolean = false,
    val isWakeWordDetected: Boolean = false,
    val isProcessing: Boolean = false,
    val isSpeaking: Boolean = false,
    val hasRecordPermission: Boolean = false,
    val errorMessage: String = "",
    val statusMessage: String = "准备就绪"
)

@HiltViewModel
class VoiceAssistantViewModel @Inject constructor(
    private val voiceManager: VoiceManager
) : ViewModel() {

    // 组合UI状态
    val uiState: StateFlow<VoiceAssistantUiState> = combine(
        voiceManager.state,
        voiceManager.hasRecordPermission
    ) { voiceState, hasPermission ->
        mapToUiState(voiceState, hasPermission)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VoiceAssistantUiState()
    )

    init {
        initialize()
    }

    private fun initialize() {
        viewModelScope.launch {
            val result = voiceManager.initialize()
            if (result.isFailure) {
                Timber.e("语音管理器初始化失败: ${result.exceptionOrNull()?.message}")
            }
        }
    }

    private fun mapToUiState(voiceState: VoiceState, hasPermission: Boolean): VoiceAssistantUiState {
        return when (voiceState) {
            is VoiceState.Idle -> VoiceAssistantUiState(
                isInitialized = true,
                hasRecordPermission = hasPermission,
                statusMessage = "准备就绪"
            )
            is VoiceState.Listening -> VoiceAssistantUiState(
                isInitialized = true,
                isListening = true,
                hasRecordPermission = hasPermission,
                statusMessage = "正在监听..."
            )
            is VoiceState.WakeWordDetected -> VoiceAssistantUiState(
                isInitialized = true,
                isListening = true,
                isWakeWordDetected = true,
                hasRecordPermission = hasPermission,
                statusMessage = "已唤醒，请说出您的指令"
            )
            is VoiceState.Processing -> VoiceAssistantUiState(
                isInitialized = true,
                isListening = true,
                isWakeWordDetected = true,
                isProcessing = true,
                hasRecordPermission = hasPermission,
                statusMessage = "正在处理您的指令..."
            )
            is VoiceState.Speaking -> VoiceAssistantUiState(
                isInitialized = true,
                isListening = true,
                isWakeWordDetected = true,
                isSpeaking = true,
                hasRecordPermission = hasPermission,
                statusMessage = "正在回复..."
            )
            is VoiceState.Error -> VoiceAssistantUiState(
                isInitialized = true,
                hasRecordPermission = hasPermission,
                errorMessage = getErrorMessage(voiceState.error),
                statusMessage = "发生错误"
            )
        }
    }

    private fun getErrorMessage(error: VoiceError): String {
        return when (error) {
            is VoiceError.NoPermission -> "需要录音权限才能使用语音助手"
            is VoiceError.NoMicrophone -> "未检测到麦克风设备"
            is VoiceError.ModelNotFound -> "语音识别模型未找到"
            is VoiceError.InitializationFailed -> "语音功能初始化失败"
            is VoiceError.RecognitionFailed -> "语音识别失败"
            is VoiceError.SynthesisFailed -> "语音合成失败"
            is VoiceError.Unknown -> "未知错误: ${error.message}"
        }
    }

    fun updatePermissionState(hasPermission: Boolean) {
        Timber.d("更新权限状态: $hasPermission")
        voiceManager.setRecordPermission(hasPermission)
    }

    fun startListening() {
        viewModelScope.launch {
            val result = voiceManager.startListening()
            if (result.isFailure) {
                Timber.e("启动语音监听失败: ${result.exceptionOrNull()?.message}")
            }
        }
    }

    fun stopListening() {
        viewModelScope.launch {
            val result = voiceManager.stopListening()
            if (result.isFailure) {
                Timber.e("停止语音监听失败: ${result.exceptionOrNull()?.message}")
            }
        }
    }

    fun testTextCommand(text: String) {
        viewModelScope.launch {
            val result = voiceManager.processTextCommand(text)
            if (result.isSuccess) {
                val response = result.getOrNull()
                Timber.d("文本命令处理结果: ${response?.text}")
            } else {
                Timber.e("文本命令处理失败: ${result.exceptionOrNull()?.message}")
            }
        }
    }

    fun clearError() {
        // 错误会通过状态流自动清理，这里可以根据需要添加额外逻辑
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
    }
}
