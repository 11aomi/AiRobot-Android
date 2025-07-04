package app.web.drjackycv.presentation.mainpage

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton
import app.web.drjackycv.presentation.chat.ChatViewModel
import app.web.drjackycv.presentation.chat.ChatState
import app.web.drjackycv.presentation.chat.ChatMessage
import app.web.drjackycv.presentation.chat.MessageType
import app.web.drjackycv.presentation.chassis.ChassisViewModel
import app.web.drjackycv.presentation.chassis.ChassisControlState
import app.web.drjackycv.presentation.animation.RiveAnimationController
import app.web.drjackycv.presentation.animation.AnimationControllerState
import app.web.drjackycv.presentation.animation.ReactionTrigger
import app.web.drjackycv.presentation.animation.AnimationQueueItem
import app.web.drjackycv.presentation.animation.AnimationPriority
import app.web.drjackycv.presentation.animation.RiveAnimationType
import android.util.Log

/**
 * ViewModel桥接服务 - 通过ViewModelProvider间接访问其他ViewModel
 * 避免直接依赖注入，符合Hilt最佳实践
 */
@Singleton
class ViewModelBridge @Inject constructor() {
    
    private var chatViewModel: ChatViewModel? = null
    private var chassisViewModel: ChassisViewModel? = null
    private var animationController: RiveAnimationController? = null
    
    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()
    
    /**
     * 初始化桥接 - 通过ViewModelProvider获取ViewModel实例
     * 在Activity/Fragment中调用此方法
     */
    fun initializeBridge(viewModelStoreOwner: ViewModelStoreOwner) {
        try {
            Log.d("ViewModelBridge", "开始初始化Bridge...")
            val provider = ViewModelProvider(viewModelStoreOwner)
            
            chatViewModel = provider[ChatViewModel::class.java]
            chassisViewModel = provider[ChassisViewModel::class.java]
            animationController = provider[RiveAnimationController::class.java]
            
            _isInitialized.value = true
            Log.d("ViewModelBridge", "Bridge初始化成功！ChatViewModel: ${chatViewModel != null}, animationController: ${animationController != null}")
        } catch (e: Exception) {
            Log.e("ViewModelBridge", "Bridge初始化失败", e)
            // 处理初始化失败
            _isInitialized.value = false
        }
    }
    
    // ============ ChatViewModel 桥接方法 ============
    
    fun getChatState(): StateFlow<ChatState>? {
        Log.d("ViewModelBridge", "getChatState() 被调用")
        return chatViewModel?.chatState
    }
    
    fun sendUserMessage(content: String) {
        Log.d("ViewModelBridge", "sendUserMessage() 被调用: $content")
        chatViewModel?.sendUserMessage(content)
    }
    
    fun sendVoiceMessage(content: String) {
        Log.d("ViewModelBridge", "sendVoiceMessage() 被调用: $content")
        chatViewModel?.sendVoiceMessage(content)
    }
    
    fun addMessage(message: ChatMessage) {
        Log.d("ViewModelBridge", "addMessage() 被调用: ${message.content} (来自用户: ${message.isFromUser})")
        chatViewModel?.addMessage(message)
    }
    
    fun toggleListening() {
        Log.d("ViewModelBridge", "toggleListening() 被调用")
        chatViewModel?.toggleListening()
    }
    
    fun updateCurrentMessage(message: String) {
        Log.d("ViewModelBridge", "updateCurrentMessage() 被调用: $message")
        chatViewModel?.updateCurrentMessage(message)
    }
    
    fun clearMessages() {
        Log.d("ViewModelBridge", "clearMessages() 被调用")
        chatViewModel?.clearMessages()
    }
    
    fun getRecentContext(limit: Int = 5): List<ChatMessage> {
        val context = chatViewModel?.getRecentContext(limit) ?: emptyList()
        Log.d("ViewModelBridge", "getRecentContext() 被调用，返回 ${context.size} 条消息")
        return context
    }
    
    /**
     * 获取聊天消息列表
     */
    fun getChatMessages(): List<ChatMessage> {
        Log.d("ViewModelBridge", "getChatMessages() 被调用")
        val messages = chatViewModel?.chatState?.value?.messages ?: emptyList()
        Log.d("ViewModelBridge", "返回消息数: ${messages.size}")
        return messages
    }
    
    /**
     * 获取ChatViewModel实例
     */
    fun getChatViewModel(): ChatViewModel {
        Log.d("ViewModelBridge", "getChatViewModel() 被调用")
        return chatViewModel ?: throw IllegalStateException("ChatViewModel尚未初始化")
    }
    
    // ============ ChassisViewModel 桥接方法 ============
    
    fun getChassisState(): StateFlow<ChassisControlState>? {
        return chassisViewModel?.controlState
    }
    
    fun updateJoystickPosition(x: Float, y: Float) {
        chassisViewModel?.updateJoystickPosition(x, y)
    }
    
    fun updateAngle(newAngle: Int) {
        chassisViewModel?.updateAngle(newAngle)
    }
    
    fun toggleHeadlight() {
        chassisViewModel?.toggleHeadlight()
    }
    
    fun updateSensorStatus(
        leftFrontCliff: Boolean? = null,
        rightFrontCliff: Boolean? = null,
        leftArmour: Boolean? = null,
        rightArmour: Boolean? = null,
        leftRearCliff: Boolean? = null,
        rightRearCliff: Boolean? = null
    ) {
        chassisViewModel?.updateSensorStatus(
            leftFrontCliff, rightFrontCliff, leftArmour, 
            rightArmour, leftRearCliff, rightRearCliff
        )
    }
    
    fun updateDistance(newDistance: Float) {
        chassisViewModel?.updateDistance(newDistance)
    }
    
    fun resetControl() {
        chassisViewModel?.resetControl()
    }
    
    fun getChassisControlState(): ChassisControlState? {
        return chassisViewModel?.controlState?.value
    }
    
    // ============ RiveAnimationController 桥接方法 ============
    
    fun getAnimationState(): StateFlow<AnimationControllerState>? {
        return animationController?.controllerState
    }
    
    fun queueAnimation(item: AnimationQueueItem) {
        animationController?.queueAnimation(item)
    }
    
    fun triggerReaction(trigger: ReactionTrigger) {
        animationController?.triggerReaction(trigger)
    }
    
    fun getCurrentAnimationType(): RiveAnimationType? {
        return animationController?.currentAnimationType?.value
    }
    
    fun getAnimationControllerState(): AnimationControllerState? {
        return animationController?.controllerState?.value
    }
    
    // ============ 组合操作方法 ============
    
    /**
     * 执行语音交互的完整流程
     */
    fun executeVoiceInteraction(voiceInput: String) {
        // 发送到聊天模块处理
        sendVoiceMessage(voiceInput)
        
        // 分析语音命令并执行底盘操作
        analyzeAndExecuteVoiceCommand(voiceInput)
        
        // 只有在非底盘控制命令时才触发语音交互动画
        val command = voiceInput.lowercase()
        val isChassisCommand = command.contains("前进") || command.contains("向前") || 
                              command.contains("后退") || command.contains("向后") ||
                              command.contains("左转") || command.contains("右转") ||
                              command.contains("停止")
        
        if (!isChassisCommand) {
            // 只有非底盘控制命令才触发满意表情
            triggerReaction(ReactionTrigger.VoiceInteraction)
        }
    }
    
    /**
     * 分析语音命令并执行相应的底盘操作
     */
    private fun analyzeAndExecuteVoiceCommand(voiceInput: String) {
        val command = voiceInput.lowercase()
        
        when {
            command.contains("前进") || command.contains("向前") -> {
                updateJoystickPosition(0f, 1f)
                // 向前按钮触发向左看动画
                queueAnimation(
                    AnimationQueueItem(
                        animationType = RiveAnimationType.LookLeft,
                        priority = AnimationPriority.NORMAL
                    )
                )
            }
            command.contains("后退") || command.contains("向后") -> {
                updateJoystickPosition(0f, -1f)
//                triggerReaction(ReactionTrigger.ChassisMovement)
            }
            command.contains("左转") -> {
                updateJoystickPosition(-1f, 0f)
//                triggerReaction(ReactionTrigger.ChassisMovement)
            }
            command.contains("右转") -> {
                updateJoystickPosition(1f, 0f)
//                triggerReaction(ReactionTrigger.ChassisMovement)
            }
            command.contains("停止") -> {
                resetControl()
                // 停止按钮触发向右看动画
                queueAnimation(
                    AnimationQueueItem(
                        animationType = RiveAnimationType.LookRight,
                        priority = AnimationPriority.NORMAL
                    )
                )
            }
            command.contains("开灯") || command.contains("头灯") -> {
                toggleHeadlight()
//                triggerReaction(ReactionTrigger.Success)
            }
            command.contains("你好") || command.contains("hi") -> {
//                triggerGreeting()
            }
            command.contains("再见") || command.contains("拜拜") -> {
                triggerFarewell()
            }
        }
    }
    
    /**
     * 触发问候动画和消息
     */
    fun triggerGreeting() {
//        triggerReaction(ReactionTrigger.Greeting) // todo unmute after animation is ready
        addMessage(
            ChatMessage(
                content = "你好！很高兴见到你！",
                isFromUser = false,
                type = MessageType.REACTION
            )
        )
    }
    
    /**
     * 触发告别动画和消息
     */
    fun triggerFarewell() {
        triggerReaction(ReactionTrigger.Farewell)
        addMessage(
            ChatMessage(
                content = "再见！期待下次见面！",
                isFromUser = false,
                type = MessageType.REACTION
            )
        )
    }
    
    /**
     * 触发成功动画
     */
    fun triggerSuccess() {
        triggerReaction(ReactionTrigger.Success)
    }
    
    /**
     * 触发向左看动画
     */
    fun triggerHandsUp() {
        queueAnimation(
            AnimationQueueItem(
                animationType = RiveAnimationType.LookLeft,
                priority = AnimationPriority.NORMAL
            )
        )
    }
    
    /**
     * 获取所有状态的组合信息
     */
    fun getCombinedStateInfo(): String {
        val chatMessages = getChatMessages().size
        val chassisConnected = getChassisControlState()?.isConnected ?: false
        val animationQueueSize = getAnimationControllerState()?.animationQueue?.size ?: 0
        
        return "Chat: ${chatMessages}条消息, " +
                "底盘: ${if (chassisConnected) "已连接" else "断开"}, " +
                "动画: 队列${animationQueueSize}项"
    }
    
    /**
     * 测试命令处理器类型，验证依赖注入是否正确
     */
    fun testCommandProcessor(testCommand: String): String {
        return try {
            // 通过ChatViewModel访问命令处理器
            val chatViewModel = getChatViewModel()
            if (chatViewModel != null) {
                // 这里我们可以通过日志来检查依赖注入
                Log.d("ViewModelBridge", "ChatViewModel已注入")
                "ChatViewModel可用，准备测试命令: $testCommand"
            } else {
                Log.e("ViewModelBridge", "ChatViewModel未注入")
                "错误：ChatViewModel未注入"
            }
        } catch (e: Exception) {
            Log.e("ViewModelBridge", "测试命令处理器失败", e)
            "测试失败: ${e.message}"
        }
    }
} 