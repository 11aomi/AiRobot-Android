package app.web.drjackycv.presentation.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

data class ChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val content: String,
    val isFromUser: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
    val type: MessageType = MessageType.TEXT
)

enum class MessageType {
    TEXT,           // 普通文本消息
    VOICE,          // 语音消息
    SYSTEM,         // 系统消息
    REACTION        // 反应/情感消息
}

data class ChatState(
    val messages: List<ChatMessage> = emptyList(),
    val isListening: Boolean = false,
    val isProcessing: Boolean = false,
    val currentMessage: String = "",
    val isTyping: Boolean = false,
    val lastInteractionTime: Long = 0L
)

@HiltViewModel
class ChatViewModel @Inject constructor() : ViewModel() {
    
    private val _chatState = MutableStateFlow(ChatState())
    val chatState: StateFlow<ChatState> = _chatState.asStateFlow()
    
    init {
        // 初始欢迎消息
        addMessage(
            ChatMessage(
                content = "你好，我是通宝，有什么可以帮你",
                isFromUser = false,
                type = MessageType.SYSTEM
            )
        )
    }
    
    // 添加新消息到对话历史
    fun addMessage(message: ChatMessage) {
        _chatState.value = _chatState.value.copy(
            messages = _chatState.value.messages + message,
            lastInteractionTime = System.currentTimeMillis()
        )
    }
    
    // 用户发送消息
    fun sendUserMessage(content: String) {
        if (content.isBlank()) return
        
        addMessage(
            ChatMessage(
                content = content,
                isFromUser = true,
                type = MessageType.TEXT
            )
        )
        
        // 模拟AI处理
        processUserMessage(content)
    }
    
    // 用户语音输入
    fun sendVoiceMessage(content: String) {
        addMessage(
            ChatMessage(
                content = content,
                isFromUser = true,
                type = MessageType.VOICE
            )
        )
        
        processUserMessage(content)
    }
    
    // 开始/停止语音监听
    fun toggleListening() {
        _chatState.value = _chatState.value.copy(
            isListening = !_chatState.value.isListening
        )
    }
    
    // 更新当前显示的消息（打字机效果）
    fun updateCurrentMessage(message: String) {
        _chatState.value = _chatState.value.copy(
            currentMessage = message,
            isTyping = message.isNotEmpty()
        )
    }
    
    // 清空对话历史
    fun clearMessages() {
        _chatState.value = _chatState.value.copy(
            messages = emptyList()
        )
    }
    
    // 获取最近的对话上下文（用于AI理解）
    fun getRecentContext(limit: Int = 5): List<ChatMessage> {
        return _chatState.value.messages.takeLast(limit)
    }
    
    // 处理用户消息（模拟AI回复）
    private fun processUserMessage(userInput: String) {
        _chatState.value = _chatState.value.copy(isProcessing = true)
        
        viewModelScope.launch {
            // 模拟处理延迟
            kotlinx.coroutines.delay(1000)
            
            // 简单的回复逻辑（后续可以接入实际的AI模型）
            val reply = generateReply(userInput)
            
            addMessage(
                ChatMessage(
                    content = reply,
                    isFromUser = false,
                    type = MessageType.TEXT
                )
            )
            
            _chatState.value = _chatState.value.copy(isProcessing = false)
        }
    }
    
    // 简单的回复生成逻辑
    private fun generateReply(userInput: String): String {
        return when {
            userInput.contains("你好") || userInput.contains("hi") -> "你好！很高兴见到你！"
            userInput.contains("谢谢") -> "不客气，随时为你服务！"
            userInput.contains("再见") -> "再见！期待下次与你对话！"
            userInput.contains("帮助") -> "我可以和你聊天，控制机器人移动，或者执行其他任务。有什么需要帮助的吗？"
            userInput.contains("移动") || userInput.contains("前进") || userInput.contains("后退") -> "好的，我来控制机器人移动！"
            else -> "我听懂了你的话，让我想想怎么回应..."
        }
    }
} 