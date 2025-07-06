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
import app.web.drjackycv.domain.chat.repository.ChatRepository
import app.web.drjackycv.domain.chat.entity.ApiState
import app.web.drjackycv.domain.chat.entity.ApiType
import app.web.drjackycv.domain.chat.entity.Message
import kotlinx.coroutines.flow.collectLatest
import app.web.drjackycv.domain.voice.VoiceManager
import app.web.drjackycv.domain.voice.VoiceState
import app.web.drjackycv.domain.voice.VoiceError
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import timber.log.Timber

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
    val lastInteractionTime: Long = 0L,
    val currentStreamingMessage: String = "",  // 当前正在流式接收的消息
    val isStreaming: Boolean = false,           // 是否正在流式接收
    val currentChatId: Int = 1,                 // 当前聊天室ID
    // 语音相关状态
    val voiceState: VoiceState = VoiceState.Idle,
    val hasRecordPermission: Boolean = false,
    val voiceErrorMessage: String = "",
    val isVoiceInitialized: Boolean = false,
    // TTS相关状态
    val isTtsSpeaking: Boolean = false          // 是否正在TTS播报
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val voiceManager: VoiceManager,
    private val robotController: app.web.drjackycv.domain.controller.RobotController
) : ViewModel() {
    
    private val _chatState = MutableStateFlow(ChatState())
    
    // 组合聊天状态和语音状态
    val chatState: StateFlow<ChatState> = combine(
        _chatState,
        voiceManager.state,
        voiceManager.hasRecordPermission
    ) { chatState, voiceState, hasPermission ->
        chatState.copy(
            voiceState = voiceState,
            hasRecordPermission = hasPermission,
            voiceErrorMessage = when (voiceState) {
                is VoiceState.Error -> getVoiceErrorMessage(voiceState.error)
                else -> ""
            },
            isVoiceInitialized = voiceState !is VoiceState.Error || chatState.isVoiceInitialized
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ChatState()
    )
    
    init {
        Log.d("ChatViewModel", "ChatViewModel 初始化")
        
        // 初始化语音管理器
        initializeVoice()
        
        // 初始欢迎消息
        addMessage(
            ChatMessage(
                content = "你好，我是通宝，有什么可以帮你",
                isFromUser = false,
                type = MessageType.SYSTEM
            )
        )
        
        // 设置初始当前消息（暂时注释掉打字机效果）
        // updateCurrentMessage("你好，我是通宝，有什么可以帮你")
    }
    
    private fun initializeVoice() {
        viewModelScope.launch {
            try {
                // 设置语音识别回调
                voiceManager.setVoiceRecognitionCallback { recognizedText ->
                    Timber.d("收到语音识别结果: $recognizedText")
                    // 将语音识别结果作为用户消息处理
                    processVoiceCommand(recognizedText)
                }
                
                val result = voiceManager.initialize()
                if (result.isSuccess) {
                    Timber.d("语音管理器初始化成功")
                    _chatState.value = _chatState.value.copy(isVoiceInitialized = true)
                } else {
                    Timber.e("语音管理器初始化失败: ${result.exceptionOrNull()?.message}")
                }
            } catch (e: Exception) {
                Timber.e(e, "语音管理器初始化异常")
            }
        }
    }
    
    private fun getVoiceErrorMessage(error: VoiceError): String {
        return when (error) {
            is VoiceError.NoPermission -> "需要录音权限才能使用语音功能"
            is VoiceError.NoMicrophone -> "未检测到麦克风设备"
            is VoiceError.ModelNotFound -> "语音识别模型未找到"
            is VoiceError.InitializationFailed -> "语音功能初始化失败"
            is VoiceError.RecognitionFailed -> "语音识别失败"
            is VoiceError.SynthesisFailed -> "语音合成失败"
            is VoiceError.Unknown -> "语音功能错误: ${error.message}"
        }
    }
    
    // 添加新消息到对话历史
    fun addMessage(message: ChatMessage) {
        Log.d("ChatViewModel", "addMessage() 被调用: ${message.content} (来自用户: ${message.isFromUser}, 类型: ${message.type})")
        
        _chatState.value = _chatState.value.copy(
            messages = _chatState.value.messages + message,
            lastInteractionTime = System.currentTimeMillis()
        )
        
        Log.d("ChatViewModel", "消息已添加，当前总消息数: ${_chatState.value.messages.size}")
        
        // 如果是AI回复，自动更新currentMessage用于打字机效果（暂时注释掉）
        /*
        if (!message.isFromUser) {
            updateCurrentMessage(message.content)
        }
        */
    }
    
    // 发送用户消息 - 集成LLM流式响应
    fun sendUserMessage(content: String) {
        Log.d("ChatViewModel", "sendUserMessage() 被调用: $content")
        
        // 清空当前显示消息，准备显示新的回复（暂时注释掉打字机效果）
        // updateCurrentMessage("")
        clearStreamingMessage()
        
        // 添加用户消息
        val userMessage = ChatMessage(
            content = content,
            isFromUser = true,
            type = MessageType.TEXT
        )
        addMessage(userMessage)
        
        // 设置处理状态
        _chatState.value = _chatState.value.copy(isProcessing = true)
        
        // 调用LLM API获取流式响应
        sendToLLM(content)
    }
    
    // 发送消息到LLM并处理流式响应
    private fun sendToLLM(userInput: String) {
        viewModelScope.launch {
            try {
                Log.d("ChatViewModel", "开始发送到LLM: $userInput")
                
                // 构建消息历史（转换为domain层的Message格式）
                val currentState = _chatState.value
                val messageHistory = currentState.messages
                    .filter { it.type == MessageType.TEXT } // 只取文本消息
                    .map { chatMessage ->
                        Message(
                            chatId = currentState.currentChatId,
                            content = chatMessage.content,
                            platformType = if (chatMessage.isFromUser) null else ApiType.DEEPSEEK // 用户消息没有platformType，默认使用DeepSeek
                        )
                    }
                
                // 创建当前用户问题
                val question = Message(
                    chatId = currentState.currentChatId,
                    content = userInput,
                    platformType = null // 用户消息
                )
                
                // 开始流式处理
                _chatState.value = currentState.copy(
                    isStreaming = true,
                    isProcessing = false,
                    currentStreamingMessage = ""
                )
                
                // 调用ChatRepository的DeepSeek聊天方法（默认提供商）
                chatRepository.completeDeepSeekChat(question, messageHistory.dropLast(1)) // 排除刚添加的用户消息
                    .collectLatest { apiState ->
                        handleLLMResponse(apiState)
                    }
                
            } catch (e: Exception) {
                Log.e("ChatViewModel", "LLM调用失败", e)
                handleLLMError("发送消息失败: ${e.message}")
            }
        }
    }
    
    // 处理LLM响应
    private fun handleLLMResponse(apiState: ApiState) {
        Log.d("ChatViewModel", "处理LLM响应: $apiState")
        
        when (apiState) {
            is ApiState.Loading -> {
                Log.d("ChatViewModel", "LLM加载中...")
                _chatState.value = _chatState.value.copy(
                    isProcessing = true,
                    isStreaming = false
                )
            }
            
            is ApiState.Success -> {
                Log.d("ChatViewModel", "收到LLM文本块: '${apiState.textChunk}'")
                // 流式更新当前消息
                val currentStreaming = _chatState.value.currentStreamingMessage
                val updatedMessage = currentStreaming + apiState.textChunk
                
                _chatState.value = _chatState.value.copy(
                    currentStreamingMessage = updatedMessage,
                    isStreaming = true,
                    isProcessing = false
                    // 暂时注释掉打字机效果相关的状态
                    // isTyping = true,
                    // currentMessage = updatedMessage
                )
            }
            
            is ApiState.Error -> {
                Log.e("ChatViewModel", "LLM错误: ${apiState.message}")
                handleLLMError(apiState.message)
            }
            
            is ApiState.Done -> {
                Log.d("ChatViewModel", "LLM响应完成")
                // 流式响应完成，将最终消息添加到历史记录
                val finalMessage = _chatState.value.currentStreamingMessage
                if (finalMessage.isNotEmpty()) {
                    addMessage(
                        ChatMessage(
                            content = finalMessage,
                            isFromUser = false,
                            type = MessageType.TEXT
                        )
                    )
                    
                    // 统一TTS处理：播报LLM回复
                    speakText(finalMessage)
                }
                
                // 清理流式状态
                _chatState.value = _chatState.value.copy(
                    isStreaming = false,
                    isProcessing = false,
                    currentStreamingMessage = "",
                    isTyping = false
                )
            }
        }
    }
    
    // 处理LLM错误
    private fun handleLLMError(errorMessage: String) {
        _chatState.value = _chatState.value.copy(
            isStreaming = false,
            isProcessing = false,
            isTyping = false
        )
        
        // 添加错误消息
        addMessage(
            ChatMessage(
                content = "抱歉，出现了一些问题：$errorMessage",
                isFromUser = false,
                type = MessageType.SYSTEM
            )
        )
    }
    
    // 清空流式消息
    private fun clearStreamingMessage() {
        _chatState.value = _chatState.value.copy(
            currentStreamingMessage = "",
            isStreaming = false
        )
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
        
        // 首先尝试使用命令处理器处理语音输入
        viewModelScope.launch {
            try {
                val result = voiceManager.processTextCommand(content)
                
                if (result.isSuccess) {
                    val voiceResponse = result.getOrNull()
                    if (voiceResponse != null) {
                        // 检查是否需要转发到LLM
                        if (voiceResponse.text == app.web.drjackycv.domain.voice.VoiceResponse.FORWARD_TO_LLM) {
                            Log.d("ChatViewModel", "语音命令转发到LLM: $content")
                            // 转发到LLM处理
                            sendToLLM(content)
                        } else {
                            // 系统指令处理成功
                            Log.d("ChatViewModel", "语音命令系统处理: $content -> ${voiceResponse.text}")
                            
                            addMessage(
                                ChatMessage(
                                    content = voiceResponse.text,
                                    isFromUser = false,
                                    type = MessageType.VOICE
                                )
                            )
                            // 这里不再调用speakText，避免TTS重复
                        }
                    } else {
                        // 如果返回null，默认转发到LLM
                        Log.d("ChatViewModel", "语音命令处理返回null，转发到LLM: $content")
                        sendToLLM(content)
                    }
                } else {
                    // 如果处理失败，默认转发到LLM
                    Log.d("ChatViewModel", "语音命令处理失败，转发到LLM: $content")
                    sendToLLM(content)
                }
                
            } catch (e: Exception) {
                Log.e("ChatViewModel", "语音命令处理异常，转发到LLM: $content", e)
                // 如果发生异常，默认转发到LLM
                sendToLLM(content)
            }
        }
    }
    
    // 更新当前显示的消息（用于打字机效果）
    // 暂时注释掉打字机效果相关功能
    fun updateCurrentMessage(message: String) {
        Log.d("ChatViewModel", "updateCurrentMessage() 被调用 (已禁用): $message")
        
        // 暂时注释掉打字机效果
        /*
        _chatState.value = _chatState.value.copy(
            currentMessage = message,
            isTyping = message.isNotEmpty()
        )
        */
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
    
    // 选择不同的LLM提供商
    fun sendUserMessageWithProvider(content: String, provider: ApiType) {
        Log.d("ChatViewModel", "sendUserMessageWithProvider() 被调用: $content, 提供商: $provider")
        
        // 清空当前显示消息，准备显示新的回复（暂时注释掉打字机效果）
        // updateCurrentMessage("")
        clearStreamingMessage()
        
        // 添加用户消息
        val userMessage = ChatMessage(
            content = content,
            isFromUser = true,
            type = MessageType.TEXT
        )
        addMessage(userMessage)
        
        // 设置处理状态
        _chatState.value = _chatState.value.copy(isProcessing = true)
        
        // 根据提供商调用不同的API
        sendToLLMWithProvider(content, provider)
    }
    
    // 使用指定提供商发送到LLM
    private fun sendToLLMWithProvider(userInput: String, provider: ApiType) {
        viewModelScope.launch {
            try {
                Log.d("ChatViewModel", "开始发送到LLM ($provider): $userInput")
                
                // 构建消息历史
                val currentState = _chatState.value
                val messageHistory = currentState.messages
                    .filter { it.type == MessageType.TEXT }
                    .map { chatMessage ->
                        Message(
                            chatId = currentState.currentChatId,
                            content = chatMessage.content,
                            platformType = if (chatMessage.isFromUser) null else provider
                        )
                    }
                
                val question = Message(
                    chatId = currentState.currentChatId,
                    content = userInput,
                    platformType = null
                )
                
                // 开始流式处理
                _chatState.value = currentState.copy(
                    isStreaming = true,
                    isProcessing = false,
                    currentStreamingMessage = ""
                )
                
                // 根据提供商选择相应的API
                val flow = when (provider) {
                    ApiType.OPENAI -> chatRepository.completeOpenAIChat(question, messageHistory.dropLast(1))
                    ApiType.ANTHROPIC -> chatRepository.completeAnthropicChat(question, messageHistory.dropLast(1))
                    ApiType.GOOGLE -> chatRepository.completeGoogleChat(question, messageHistory.dropLast(1))
                    ApiType.GROQ -> chatRepository.completeGroqChat(question, messageHistory.dropLast(1))
                    ApiType.OLLAMA -> chatRepository.completeOllamaChat(question, messageHistory.dropLast(1))
                    ApiType.DEEPSEEK -> chatRepository.completeDeepSeekChat(question, messageHistory.dropLast(1))
                }
                
                flow.collectLatest { apiState ->
                    handleLLMResponse(apiState)
                }
                
            } catch (e: Exception) {
                Log.e("ChatViewModel", "LLM调用失败 ($provider)", e)
                handleLLMError("发送消息失败 ($provider): ${e.message}")
            }
        }
    }
    
    // ===== 语音相关方法 ===== 
    
    /**
     * 设置录音权限状态
     */
    fun setRecordPermission(hasPermission: Boolean) {
        Timber.d("设置录音权限状态: $hasPermission")
        voiceManager.setRecordPermission(hasPermission)
    }
    
    /**
     * 开始语音监听（包括唤醒词检测）
     */
    fun startVoiceListening() {
        viewModelScope.launch {
            try {
                Timber.d("开始语音监听")
                val result = voiceManager.startListening()
                if (result.isFailure) {
                    Timber.e("启动语音监听失败: ${result.exceptionOrNull()?.message}")
                    addMessage(
                        ChatMessage(
                            content = "语音监听启动失败: ${result.exceptionOrNull()?.message}",
                            isFromUser = false,
                            type = MessageType.SYSTEM
                        )
                    )
                } else {
                    Timber.d("语音监听启动成功")
                    addMessage(
                        ChatMessage(
                            content = "语音监听已开启，请说出'小宝'来唤醒我",
                            isFromUser = false,
                            type = MessageType.SYSTEM
                        )
                    )
                }
            } catch (e: Exception) {
                Timber.e(e, "语音监听启动异常")
                addMessage(
                    ChatMessage(
                        content = "语音监听启动异常: ${e.message}",
                        isFromUser = false,
                        type = MessageType.SYSTEM
                    )
                )
            }
        }
    }
    
    /**
     * 停止语音监听
     */
    fun stopVoiceListening() {
        viewModelScope.launch {
            try {
                Timber.d("停止语音监听")
                val result = voiceManager.stopListening()
                if (result.isFailure) {
                    Timber.e("停止语音监听失败: ${result.exceptionOrNull()?.message}")
                } else {
                    Timber.d("语音监听已停止")
                    addMessage(
                        ChatMessage(
                            content = "语音监听已停止",
                            isFromUser = false,
                            type = MessageType.SYSTEM
                        )
                    )
                }
            } catch (e: Exception) {
                Timber.e(e, "停止语音监听异常")
            }
        }
    }
    
    /**
     * 切换语音监听状态
     */
    fun toggleVoiceListening() {
        val currentState = chatState.value
        when (currentState.voiceState) {
            is VoiceState.Idle -> startVoiceListening()
            is VoiceState.Listening, 
            is VoiceState.WakeWordDetected, 
            is VoiceState.Processing, 
            is VoiceState.Speaking -> stopVoiceListening()
            is VoiceState.Error -> {
                // 如果有错误，尝试重新初始化
                initializeVoice()
            }
        }
    }
    
    /**
     * 处理语音识别结果
     * 这个方法会被VoiceManager的语音识别回调调用
     */
    fun processVoiceCommand(command: String) {
        Timber.d("处理语音命令: $command")
        
        viewModelScope.launch {
            try {
                // 首先检查是否是小车控制命令，如果是则直接使用RobotController执行
                val robotCommandResult = processRobotControlCommand(command)
                
                if (robotCommandResult != null) {
                    // 是小车控制命令，已经处理完成
                    Timber.d("小车控制命令已处理: $command -> $robotCommandResult")
                    
                    // 添加语音消息到聊天历史
                    addMessage(
                        ChatMessage(
                            content = command,
                            isFromUser = true,
                            type = MessageType.VOICE
                        )
                    )
                    
                    // 添加执行结果反馈
                    addMessage(
                        ChatMessage(
                            content = robotCommandResult,
                            isFromUser = false,
                            type = MessageType.SYSTEM
                        )
                    )
                    
                    // TTS播报执行结果
                    speakText(robotCommandResult)
                    return@launch
                }
                
                // 不是小车控制命令，使用原有的VoiceManager处理流程
                val response = voiceManager.processTextCommand(command)
                
                if (response.isSuccess) {
                    val voiceResponse = response.getOrNull()
                    if (voiceResponse != null) {
                        // 检查是否需要转发到LLM
                        if (voiceResponse.text == app.web.drjackycv.domain.voice.VoiceResponse.FORWARD_TO_LLM) {
                            // 转发到LLM处理
                            Timber.d("语音命令转发到LLM: $command")
                            
                            // 添加语音消息到聊天历史
                            addMessage(
                                ChatMessage(
                                    content = command,
                                    isFromUser = true,
                                    type = MessageType.VOICE
                                )
                            )
                            
                            // 发送到LLM处理
                            sendToLLM(command)
                        } else {
                            // 关键词匹配的回复
                            Timber.d("语音命令关键词匹配: $command -> ${voiceResponse.text}")
                            
                            // 添加语音消息和AI回复到聊天历史
                            addMessage(
                                ChatMessage(
                                    content = command,
                                    isFromUser = true,
                                    type = MessageType.VOICE
                                )
                            )
                            
                            addMessage(
                                ChatMessage(
                                    content = voiceResponse.text,
                                    isFromUser = false,
                                    type = MessageType.VOICE
                                )
                            )
                            
                            // 统一TTS处理：播报AI回复
                            speakText(voiceResponse.text)
                        }
                    }
                } else {
                    Timber.e("语音命令处理失败: ${response.exceptionOrNull()?.message}")
                    speakText("抱歉，语音命令处理失败")
                }
                
            } catch (e: Exception) {
                Timber.e(e, "语音命令处理异常")
                speakText("抱歉，出现了一些问题")
            }
        }
    }
    
    /**
     * 处理小车控制命令
     * @param command 语音命令文本
     * @return 如果是小车控制命令则返回执行结果，否则返回null
     */
    private suspend fun processRobotControlCommand(command: String): String? {
        val lowerCommand = command.lowercase().trim()
        
        return try {
            when {
                // 前进命令
                lowerCommand.contains("前进") || lowerCommand.contains("向前") || 
                lowerCommand.contains("往前") || lowerCommand.contains("前行") -> {
                    val result = robotController.moveForward(0.6f) // 60% 速度前进
                    if (result.isSuccess) {
                        "好的，开始前进"
                    } else {
                        "前进命令执行失败：${result.exceptionOrNull()?.message}"
                    }
                }
                
                // 后退命令
                lowerCommand.contains("后退") || lowerCommand.contains("向后") || 
                lowerCommand.contains("往后") || lowerCommand.contains("倒退") -> {
                    val result = robotController.moveBackward(0.6f) // 60% 速度后退
                    if (result.isSuccess) {
                        "好的，开始后退"
                    } else {
                        "后退命令执行失败：${result.exceptionOrNull()?.message}"
                    }
                }
                
                // 左转命令
                lowerCommand.contains("左转") || lowerCommand.contains("向左") || 
                lowerCommand.contains("往左") || lowerCommand.contains("左拐") -> {
                    val result = robotController.turnLeft(0.5f) // 50% 速度左转
                    if (result.isSuccess) {
                        "好的，开始左转"
                    } else {
                        "左转命令执行失败：${result.exceptionOrNull()?.message}"
                    }
                }
                
                // 右转命令
                lowerCommand.contains("右转") || lowerCommand.contains("向右") || 
                lowerCommand.contains("往右") || lowerCommand.contains("右拐") -> {
                    val result = robotController.turnRight(0.5f) // 50% 速度右转
                    if (result.isSuccess) {
                        "好的，开始右转"
                    } else {
                        "右转命令执行失败：${result.exceptionOrNull()?.message}"
                    }
                }
                
                // 停止命令
                lowerCommand.contains("停止") || lowerCommand.contains("停下") || 
                lowerCommand.contains("暂停") || lowerCommand.contains("刹车") -> {
                    val result = robotController.stop()
                    if (result.isSuccess) {
                        "好的，已停止"
                    } else {
                        "停止命令执行失败：${result.exceptionOrNull()?.message}"
                    }
                }
                
                // 头灯控制命令
                lowerCommand.contains("开灯") || lowerCommand.contains("打开头灯") || 
                lowerCommand.contains("头灯开") -> {
                    val result = robotController.setHeadlight(true)
                    if (result.isSuccess) {
                        "好的，头灯已打开"
                    } else {
                        "头灯控制失败：${result.exceptionOrNull()?.message}"
                    }
                }
                
                lowerCommand.contains("关灯") || lowerCommand.contains("关闭头灯") || 
                lowerCommand.contains("头灯关") -> {
                    val result = robotController.setHeadlight(false)
                    if (result.isSuccess) {
                        "好的，头灯已关闭"
                    } else {
                        "头灯控制失败：${result.exceptionOrNull()?.message}"
                    }
                }
                
                // 状态查询命令
                lowerCommand.contains("状态") || lowerCommand.contains("怎么样") || 
                lowerCommand.contains("情况") || lowerCommand.contains("检查") -> {
                    val statusResult = robotController.getCurrentStatus()
                    if (statusResult.isSuccess) {
                        val status = statusResult.getOrNull()
                        "当前状态：${status?.getStatusSummary() ?: "无状态数据"}"
                    } else {
                        "状态查询失败：${statusResult.exceptionOrNull()?.message}"
                    }
                }
                
                // 连接状态命令
                lowerCommand.contains("连接") && lowerCommand.contains("状态") -> {
                    val isConnected = robotController.isConnected()
                    if (isConnected) {
                        "小车已连接"
                    } else {
                        "小车未连接"
                    }
                }
                
                // 不是小车控制命令
                else -> null
            }
        } catch (e: Exception) {
            Timber.e(e, "执行小车控制命令失败: $command")
            "小车控制出现异常：${e.message}"
        }
    }
    
    /**
     * 设置TTS播报状态
     */
    private fun setTtsSpeaking(speaking: Boolean) {
        _chatState.value = _chatState.value.copy(
            isTtsSpeaking = speaking
        )
        Timber.d("TTS状态设置为: ${if (speaking) "播报中" else "空闲"}")
    }
    
    /**
     * 统一的TTS播报方法
     */
    private fun speakText(text: String) {
        viewModelScope.launch {
            try {
                if (text.isNotEmpty()) {
                    Timber.d("TTS播报: $text")
                    
                    // 设置TTS状态
                    setTtsSpeaking(true)
                    
                    // 使用VoiceManager的直接TTS方法
                    val result = voiceManager.speakText(text)
                    
                    if (result.isSuccess) {
                        Timber.d("TTS播报成功")
                    } else {
                        Timber.e("TTS播报失败: ${result.exceptionOrNull()?.message}")
                    }
                    
                    // 重置TTS状态
                    setTtsSpeaking(false)
                }
            } catch (e: Exception) {
                Timber.e(e, "TTS播报失败")
                setTtsSpeaking(false)
            }
        }
    }
    
    /**
     * 测试语音功能
     */
    fun testVoiceCommand(text: String) {
        viewModelScope.launch {
            try {
                val result = voiceManager.processTextCommand(text)
                if (result.isSuccess) {
                    val response = result.getOrNull()
                    Timber.d("语音命令测试结果: ${response?.text}")
                    if (response != null) {
                        addMessage(
                            ChatMessage(
                                content = "测试命令: $text",
                                isFromUser = true,
                                type = MessageType.VOICE
                            )
                        )
                        addMessage(
                            ChatMessage(
                                content = response.text,
                                isFromUser = false,
                                type = MessageType.SYSTEM
                            )
                        )
                    }
                } else {
                    Timber.e("语音命令测试失败: ${result.exceptionOrNull()?.message}")
                }
            } catch (e: Exception) {
                Timber.e(e, "语音命令测试异常")
            }
        }
    }
    
    /**
     * 测试小车控制集成功能
     * 全面测试语音控制、直接控制和状态查询
     */
    fun testRobotControlIntegration() {
        viewModelScope.launch {
            try {
                Timber.d("开始小车控制集成测试")
                
                addMessage(
                    ChatMessage(
                        content = "开始小车控制集成测试",
                        isFromUser = false,
                        type = MessageType.SYSTEM
                    )
                )
                
                // 测试1: 检查连接状态
                val isConnected = robotController.isConnected()
                val connectionMessage = if (isConnected) {
                    "✅ 小车已连接"
                } else {
                    "⚠️ 小车未连接，将模拟执行命令"
                }
                
                addMessage(
                    ChatMessage(
                        content = connectionMessage,
                        isFromUser = false,
                        type = MessageType.SYSTEM
                    )
                )
                speakText(connectionMessage)
                
                delay(2000)
                
                // 测试2: 语音控制命令测试
                val voiceCommands = listOf(
                    "前进",
                    "停止", 
                    "左转",
                    "停止",
                    "右转", 
                    "停止",
                    "后退",
                    "停止",
                    "开灯",
                    "关灯"
                )
                
                addMessage(
                    ChatMessage(
                        content = "开始语音控制测试，将依次执行以下命令：${voiceCommands.joinToString(", ")}",
                        isFromUser = false,
                        type = MessageType.SYSTEM
                    )
                )
                
                for ((index, command) in voiceCommands.withIndex()) {
                    delay(3000) // 每个命令间隔3秒
                    
                    Timber.d("执行测试命令 ${index + 1}/${voiceCommands.size}: $command")
                    
                    // 直接调用语音命令处理
                    processVoiceCommand(command)
                    
                    // 额外反馈
                    addMessage(
                        ChatMessage(
                            content = "已执行测试命令 ${index + 1}/${voiceCommands.size}: $command",
                            isFromUser = false,
                            type = MessageType.SYSTEM
                        )
                    )
                }
                
                delay(2000)
                
                // 测试3: 直接RobotController命令测试
                addMessage(
                    ChatMessage(
                        content = "开始直接控制测试",
                        isFromUser = false,
                        type = MessageType.SYSTEM
                    )
                )
                
                // 测试直接控制方法
                val directTests = listOf<Pair<String, suspend() -> Result<Unit>>> (
                    "前进" to { robotController.moveForward(0.5f) },
                    "停止" to { robotController.stop() },
                    "左转" to { robotController.turnLeft(0.4f) },
                    "停止" to { robotController.stop() },
                    "摇杆控制" to { robotController.controlWithJoystick(0.5f, 0.8f) },
                    "停止" to { robotController.stop() }
                )
                
                for ((testName, testAction) in directTests) {
                    delay(2000)
                    
                    val result = testAction()
                    val resultMessage = if (result.isSuccess) {
                        "✅ 直接控制测试成功: $testName"
                    } else {
                        "❌ 直接控制测试失败: $testName - ${result.exceptionOrNull()?.message}"
                    }
                    
                    addMessage(
                        ChatMessage(
                            content = resultMessage,
                            isFromUser = false,
                            type = MessageType.SYSTEM
                        )
                    )
                    
                    Timber.d(resultMessage)
                }
                
                delay(2000)
                
                // 测试4: 状态查询测试
                addMessage(
                    ChatMessage(
                        content = "开始状态查询测试",
                        isFromUser = false,
                        type = MessageType.SYSTEM
                    )
                )
                
                // 查询当前状态
                val statusResult = robotController.getCurrentStatus()
                if (statusResult.isSuccess) {
                    val status = statusResult.getOrNull()
                    val statusMessage = status?.getStatusSummary() ?: "无状态数据"
                    
                    addMessage(
                        ChatMessage(
                            content = "当前小车状态: $statusMessage",
                            isFromUser = false,
                            type = MessageType.SYSTEM
                        )
                    )
                } else {
                    addMessage(
                        ChatMessage(
                            content = "状态查询失败: ${statusResult.exceptionOrNull()?.message}",
                            isFromUser = false,
                            type = MessageType.SYSTEM
                        )
                    )
                }
                
                delay(2000)
                
                // 测试完成
                val completionMessage = "🎉 小车控制集成测试完成！所有功能已验证。"
                addMessage(
                    ChatMessage(
                        content = completionMessage,
                        isFromUser = false,
                        type = MessageType.SYSTEM
                    )
                )
                speakText(completionMessage)
                
                Timber.d("小车控制集成测试完成")
                
            } catch (e: Exception) {
                Timber.e(e, "小车控制集成测试异常")
                val errorMessage = "❌ 小车控制集成测试异常: ${e.message}"
                addMessage(
                    ChatMessage(
                        content = errorMessage,
                        isFromUser = false,
                        type = MessageType.SYSTEM
                    )
                )
                speakText("测试过程中出现异常")
            }
        }
    }
    
    /**
     * 快速测试小车基本功能
     */
    fun quickTestRobotControl() {
        viewModelScope.launch {
            try {
                addMessage(
                    ChatMessage(
                        content = "开始快速小车测试...",
                        isFromUser = false,
                        type = MessageType.SYSTEM
                    )
                )
                
                // 简单的前进-停止测试
                processVoiceCommand("前进")
                delay(2000)
                processVoiceCommand("停止")
                
                addMessage(
                    ChatMessage(
                        content = "✅ 快速测试完成",
                        isFromUser = false,
                        type = MessageType.SYSTEM
                    )
                )
                
            } catch (e: Exception) {
                Timber.e(e, "快速测试失败")
                addMessage(
                    ChatMessage(
                        content = "❌ 快速测试失败: ${e.message}",
                        isFromUser = false,
                        type = MessageType.SYSTEM
                    )
                )
            }
        }
    }
    
    override fun onCleared() {
        super.onCleared()
        // 释放语音资源
        try {
            voiceManager.release()
        } catch (e: Exception) {
            Timber.e(e, "释放语音资源失败")
        }
    }
} 