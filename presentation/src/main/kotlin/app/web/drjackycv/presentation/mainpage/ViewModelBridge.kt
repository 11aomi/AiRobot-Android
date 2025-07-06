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
     * 注意：小车控制命令现在主要由ChatViewModel.processVoiceCommand()直接处理
     * 这里主要负责协调聊天和动画
     */
    fun executeVoiceInteraction(voiceInput: String) {
        // 发送到聊天模块处理（ChatViewModel会直接处理小车控制命令）
        sendVoiceMessage(voiceInput)
        
        // 根据语音内容触发相应的UI动画（不重复执行小车控制）
        triggerVoiceInteractionAnimation(voiceInput)
    }
    
    /**
     * 根据语音命令触发相应的UI动画
     * 注意：实际的小车控制由ChatViewModel处理，这里只处理动画
     */
    private fun triggerVoiceInteractionAnimation(voiceInput: String) {
        val command = voiceInput.lowercase()
        
        when {
            // 小车控制命令的动画反馈
            command.contains("前进") || command.contains("向前") -> {
                // 前进命令触发向左看动画
                queueAnimation(
                    AnimationQueueItem(
                        animationType = RiveAnimationType.LookLeft,
                        priority = AnimationPriority.NORMAL
                    )
                )
            }
            command.contains("后退") || command.contains("向后") -> {
                // 后退命令触发轻微反应动画
                triggerReaction(ReactionTrigger.ChassisMovement)
            }
            command.contains("左转") -> {
                // 左转命令触发向左看动画
                queueAnimation(
                    AnimationQueueItem(
                        animationType = RiveAnimationType.LookLeft,
                        priority = AnimationPriority.NORMAL
                    )
                )
            }
            command.contains("右转") -> {
                // 右转命令触发向右看动画
                queueAnimation(
                    AnimationQueueItem(
                        animationType = RiveAnimationType.LookRight,
                        priority = AnimationPriority.NORMAL
                    )
                )
            }
            command.contains("停止") -> {
                // 停止命令触发向右看动画
                queueAnimation(
                    AnimationQueueItem(
                        animationType = RiveAnimationType.LookRight,
                        priority = AnimationPriority.NORMAL
                    )
                )
            }
            command.contains("开灯") || command.contains("头灯") -> {
                // 头灯控制触发成功动画
                triggerReaction(ReactionTrigger.Success)
            }
            command.contains("你好") || command.contains("hi") -> {
                triggerGreeting()
            }
            command.contains("再见") || command.contains("拜拜") -> {
                triggerFarewell()
            }
            else -> {
                // 其他语音交互触发通用语音交互动画
                triggerReaction(ReactionTrigger.VoiceInteraction)
            }
        }
    }
    
    /**
     * @deprecated 此方法已废弃，小车控制现在由ChatViewModel.processVoiceCommand()直接处理
     * 保留此方法仅为兼容性，建议使用ChatViewModel的语音控制功能
     */
    @Deprecated(
        message = "小车控制现在由ChatViewModel直接处理，这个方法仅用于兼容性",
        replaceWith = ReplaceWith("ChatViewModel.processVoiceCommand()"),
        level = DeprecationLevel.WARNING
    )
    private fun analyzeAndExecuteVoiceCommand(voiceInput: String) {
        val command = voiceInput.lowercase()
        
        when {
            command.contains("前进") || command.contains("向前") -> {
                updateJoystickPosition(0f, 1f)
            }
            command.contains("后退") || command.contains("向后") -> {
                updateJoystickPosition(0f, -1f)
            }
            command.contains("左转") -> {
                updateJoystickPosition(-1f, 0f)
            }
            command.contains("右转") -> {
                updateJoystickPosition(1f, 0f)
            }
            command.contains("停止") -> {
                resetControl()
            }
            command.contains("开灯") || command.contains("头灯") -> {
                toggleHeadlight()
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
    
    // ============ 直接的小车控制方法（用于手动控制和测试） ============
    
    /**
     * 直接控制小车前进
     * 注意：这是通过摇杆位置间接控制，建议直接使用ChatViewModel的语音控制
     */
    fun directMoveForward(speed: Float = 0.6f) {
        updateJoystickPosition(0f, speed)
    }
    
    /**
     * 直接控制小车后退
     */
    fun directMoveBackward(speed: Float = 0.6f) {
        updateJoystickPosition(0f, -speed)
    }
    
    /**
     * 直接控制小车左转
     */
    fun directTurnLeft(speed: Float = 0.5f) {
        updateJoystickPosition(-speed, 0f)
    }
    
    /**
     * 直接控制小车右转
     */
    fun directTurnRight(speed: Float = 0.5f) {
        updateJoystickPosition(speed, 0f)
    }
    
    /**
     * 直接停止小车
     */
    fun directStop() {
        resetControl()
    }
} 