package app.web.drjackycv.presentation.chat

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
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
        Log.d("ChatViewModel", "ChatViewModel 初始化")
        // 初始欢迎消息
        addMessage(
            ChatMessage(
                content = "你好，我是通宝，有什么可以帮你",
                isFromUser = false,
                type = MessageType.SYSTEM
            )
        )
        
        // 设置初始当前消息
        updateCurrentMessage("你好，我是通宝，有什么可以帮你")
    }
    
    // 添加新消息到对话历史
    fun addMessage(message: ChatMessage) {
        Log.d("ChatViewModel", "addMessage() 被调用: ${message.content} (来自用户: ${message.isFromUser}, 类型: ${message.type})")
        
        _chatState.value = _chatState.value.copy(
            messages = _chatState.value.messages + message,
            lastInteractionTime = System.currentTimeMillis()
        )
        
        Log.d("ChatViewModel", "消息已添加，当前总消息数: ${_chatState.value.messages.size}")
        
        // 如果是AI回复，自动更新currentMessage用于打字机效果
        if (!message.isFromUser) {
            updateCurrentMessage(message.content)
        }
    }
    
    // 发送用户消息
    fun sendUserMessage(content: String) {
        Log.d("ChatViewModel", "sendUserMessage() 被调用: $content")
        
        // 清空当前显示消息，准备显示新的回复
        updateCurrentMessage("")
        
        // 添加用户消息
        addMessage(
            ChatMessage(
                content = content,
                isFromUser = true,
                type = MessageType.TEXT
            )
        )
        
        // 设置处理状态
        _chatState.value = _chatState.value.copy(isProcessing = true)
        
        // 这里可以添加AI回复逻辑
        // 暂时添加一个简单的回复
        viewModelScope.launch {
            delay(1000) // 模拟处理时间
            val aiReply = generateAIReply(content)
            addMessage(
                ChatMessage(
                    content = aiReply,
                    isFromUser = false,
                    type = MessageType.TEXT
                )
            )
            _chatState.value = _chatState.value.copy(isProcessing = false)
        }
    }
    
    // 发送语音消息
    fun sendVoiceMessage(content: String) {
        Log.d("ChatViewModel", "sendVoiceMessage() 被调用: $content")
        
        addMessage(
            ChatMessage(
                content = content,
                isFromUser = true,
                type = MessageType.VOICE
            )
        )
    }
    
    // 更新当前显示的消息（用于打字机效果）
    fun updateCurrentMessage(message: String) {
        Log.d("ChatViewModel", "updateCurrentMessage() 被调用: $message")
        
        _chatState.value = _chatState.value.copy(
            currentMessage = message,
            isTyping = message.isNotEmpty()
        )
    }
    
    // 切换语音监听状态
    fun toggleListening() {
        Log.d("ChatViewModel", "toggleListening() 被调用")
        
        _chatState.value = _chatState.value.copy(
            isListening = !_chatState.value.isListening
        )
    }
    
    // 清空所有消息
    fun clearMessages() {
        Log.d("ChatViewModel", "clearMessages() 被调用")
        
        _chatState.value = ChatState()
    }
    
    // 获取最近的上下文消息
    fun getRecentContext(limit: Int = 5): List<ChatMessage> {
        val recent = _chatState.value.messages.takeLast(limit)
        Log.d("ChatViewModel", "getRecentContext() 被调用，limit: $limit, 返回: ${recent.size} 条消息")
        return recent
    }
    
    // 简单的AI回复生成器
    private fun generateAIReply(userMessage: String): String {
        val replies = listOf(
            "我明白了，让我来帮助你。",
            "这是一个很好的问题！",
            "好的，我会按照你的要求执行。",
            "没问题，让我们开始吧！",
            "收到指令，正在执行中..."
        )
        return replies.random()
    }
    
    // 添加一个公共方法用于外部发送系统消息
    fun sendSystemMessage(content: String) {
        addMessage(
            ChatMessage(
                content = content,
                isFromUser = false,
                type = MessageType.SYSTEM
            )
        )
    }
    
    // 添加一个公共方法用于外部发送反应消息
    fun sendReactionMessage(content: String) {
        addMessage(
            ChatMessage(
                content = content,
                isFromUser = false,
                type = MessageType.REACTION
            )
        )
    }
} 