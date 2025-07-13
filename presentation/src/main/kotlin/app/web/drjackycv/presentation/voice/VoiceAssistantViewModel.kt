package app.web.drjackycv.presentation.voice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.web.drjackycv.domain.emotion.EmotionAnalyzer
import app.web.drjackycv.domain.emotion.EmotionManager
import app.web.drjackycv.domain.voice.DialogEvent
import app.web.drjackycv.domain.voice.VoiceError
import app.web.drjackycv.domain.voice.VoiceManager
import app.web.drjackycv.domain.voice.VoiceState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * 对话项数据类
 */
data class DialogItem(
    val id: Long = System.currentTimeMillis(), // 使用时间戳作为唯一ID
    val isUser: Boolean, // true表示用户的语音，false表示助手的回复
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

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
    val statusMessage: String = "准备就绪",
    val dialogHistory: List<DialogItem> = emptyList()
)

@HiltViewModel
class VoiceAssistantViewModel @Inject constructor(
    private val voiceManager: VoiceManager,
    private val emotionManager: EmotionManager,
    private val emotionAnalyzer: EmotionAnalyzer
) : ViewModel() {
    
    // 对话历史记录
    private val _dialogHistory = MutableStateFlow<List<DialogItem>>(emptyList())
    
    // 组合UI状态
    val uiState: StateFlow<VoiceAssistantUiState> = combine(
        voiceManager.state,
        voiceManager.hasRecordPermission,
        _dialogHistory
    ) { voiceState, hasPermission, dialogHistory ->
        mapToUiState(voiceState, hasPermission, dialogHistory)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VoiceAssistantUiState()
    )

    // 初始化标志，避免重复初始化
    private var isInitializing = false
    private var isInitialized = false

    init {
        // 监听权限状态
        viewModelScope.launch {
            voiceManager.hasRecordPermission.collect { hasPermission ->
                if (hasPermission && !isInitialized && !isInitializing) {
                    // 有权限且未初始化，开始初始化
                    initialize()
                }
            }
        }
        
        // 监听初始化状态
        viewModelScope.launch {
            voiceManager.state.collect { state ->
                // 当状态变为Idle时，表示初始化完成并准备好了
                if (state is VoiceState.Idle && !isInitializing) {
                    isInitialized = true
                    Timber.d("语音管理器已初始化完成并处于空闲状态")
                }
            }
        }
        
        // 监听对话事件
        viewModelScope.launch {
            voiceManager.dialogEvents.collect { event ->
                when (event) {
                    is DialogEvent.UserSpeech -> {
                        addUserDialogItem(event.text)
                    }
                    is DialogEvent.AssistantResponse -> {
                        addAssistantDialogItem(event.text)
                    }
                }
            }
        }
    }

    private fun initialize() {
        if (isInitializing || isInitialized) return
        
        isInitializing = true
        viewModelScope.launch {
            Timber.d("准备初始化语音管理器")
            val result = voiceManager.initialize()
            if (result.isFailure) {
                val error = result.exceptionOrNull()
                Timber.e(error, "语音管理器初始化失败: ${error?.message}")
                isInitializing = false
            } else {
                Timber.d("语音管理器初始化成功")
                isInitialized = true
                isInitializing = false
            }
        }
    }

    private fun mapToUiState(voiceState: VoiceState, hasPermission: Boolean, dialogHistory: List<DialogItem>): VoiceAssistantUiState {
        return when (voiceState) {
            is VoiceState.Idle -> VoiceAssistantUiState(
                isInitialized = true,
                hasRecordPermission = hasPermission,
                statusMessage = "准备就绪",
                dialogHistory = dialogHistory
            )
            is VoiceState.Listening -> VoiceAssistantUiState(
                isInitialized = true,
                isListening = true,
                hasRecordPermission = hasPermission,
                statusMessage = "正在监听...",
                dialogHistory = dialogHistory
            )
            is VoiceState.WakeWordDetected -> VoiceAssistantUiState(
                isInitialized = true,
                isListening = true,
                isWakeWordDetected = true,
                hasRecordPermission = hasPermission,
                statusMessage = "已唤醒，请说出您的指令",
                dialogHistory = dialogHistory
            )
            is VoiceState.Processing -> VoiceAssistantUiState(
                isInitialized = true,
                isListening = true,
                isWakeWordDetected = true,
                isProcessing = true,
                hasRecordPermission = hasPermission,
                statusMessage = "正在处理您的指令...",
                dialogHistory = dialogHistory
            )
            is VoiceState.Speaking -> VoiceAssistantUiState(
                isInitialized = true,
                isListening = true,
                isWakeWordDetected = true,
                isSpeaking = true,
                hasRecordPermission = hasPermission,
                statusMessage = "正在回复...",
                dialogHistory = dialogHistory
            )
            is VoiceState.Error -> VoiceAssistantUiState(
                isInitialized = true,
                hasRecordPermission = hasPermission,
                errorMessage = getErrorMessage(voiceState.error),
                statusMessage = "发生错误",
                dialogHistory = dialogHistory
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
        
        // 如果权限被授予但语音系统尚未初始化，则进行初始化
        if (hasPermission && !isInitialized && !isInitializing) {
            initialize()
        }
    }

    fun startListening() {
        // 如果未初始化，先初始化
        if (!isInitialized && !isInitializing && uiState.value.hasRecordPermission) {
            initialize()
        }
        
        // 已经在监听中，无需重复启动
        if (uiState.value.isListening) return
        
        viewModelScope.launch {
            if (!isInitialized) {
                // 等待初始化完成
                Timber.d("等待初始化完成后启动语音监听")
                return@launch
            }
            
            Timber.d("启动语音监听")
            val result = voiceManager.startListening()
            if (result.isFailure) {
                Timber.e("启动语音监听失败: ${result.exceptionOrNull()?.message}")
            }
        }
    }

    fun stopListening() {
        // 未在监听中，无需停止
        if (!uiState.value.isListening) return
        
        viewModelScope.launch {
            Timber.d("停止语音监听")
            val result = voiceManager.stopListening()
            if (result.isFailure) {
                Timber.e("停止语音监听失败: ${result.exceptionOrNull()?.message}")
            }
        }
    }

    fun testTextCommand(text: String) {
        viewModelScope.launch {
            try {
                Timber.d("处理语音测试命令: $text")
                
                // 1. 使用EmotionAnalyzer分析语音输入
                val voiceAnalysis = emotionAnalyzer.analyzeVoiceInput(text)
                Timber.d("语音分析结果: ${voiceAnalysis.category}, 表情: ${voiceAnalysis.emotion.displayName}")
                
                // 2. 根据分析结果切换表情
                emotionManager.changeEmotion(voiceAnalysis.emotion, "voice_test_${voiceAnalysis.category}")
                
                // 3. 处理语音命令
                val result = voiceManager.processTextCommand(text)
                if (result.isSuccess) {
                    val response = result.getOrNull()
                    Timber.d("文本命令处理结果: ${response?.text}")
                    
                    // 不再直接添加助手回复，依赖事件机制处理
                    // if (response != null && response.text.isNotEmpty()) {
                    //     addAssistantDialogItem(response.text)
                    // }
                } else {
                    Timber.e("文本命令处理失败: ${result.exceptionOrNull()?.message}")
                    // 错误处理仍需手动添加，因为事件机制中没有处理错误回复
                    addAssistantDialogItem("处理命令时出现错误，请重试")
                }
            } catch (e: Exception) {
                Timber.e(e, "语音测试命令处理异常")
                addAssistantDialogItem("处理命令时出现异常，请重试")
            }
        }
    }

    fun clearError() {
        // 错误会通过状态流自动清理，这里可以根据需要添加额外逻辑
    }
    
    /**
     * 添加用户对话项
     */
    fun addUserDialogItem(text: String) {
        val newItem = DialogItem(isUser = true, text = text)
        _dialogHistory.update { currentList -> currentList + newItem }
    }
    
    /**
     * 添加助手对话项
     */
    fun addAssistantDialogItem(text: String) {
        val newItem = DialogItem(isUser = false, text = text)
        _dialogHistory.update { currentList -> currentList + newItem }
    }
    
    /**
     * 清空对话历史
     */
    fun clearDialogHistory() {
        _dialogHistory.value = emptyList()
    }

    override fun onCleared() {
        Timber.d("VoiceAssistantViewModel被销毁，释放资源")
        
        // 确保在VM销毁前停止所有操作
        viewModelScope.launch {
            try {
                val stopResult = voiceManager.stopListening()
                if (stopResult.isFailure) {
                    Timber.e(stopResult.exceptionOrNull(), "停止语音监听失败")
                }
            } catch (e: Exception) {
                Timber.e(e, "停止语音监听时发生异常")
            } finally {
                // 释放资源
                voiceManager.release()
            }
        }
        
        super.onCleared()
    }
}
