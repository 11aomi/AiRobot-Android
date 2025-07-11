package app.web.drjackycv.presentation.mainpage

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import app.web.drjackycv.presentation.chat.ChatMessage
import app.web.drjackycv.presentation.chat.MessageType
import app.web.drjackycv.presentation.chassis.ChassisControlState
import app.web.drjackycv.presentation.animation.AnimationControllerState
import app.web.drjackycv.presentation.animation.ReactionTrigger
import app.web.drjackycv.presentation.animation.AnimationQueueItem
import app.web.drjackycv.presentation.animation.AnimationPriority
import app.web.drjackycv.presentation.animation.RiveAnimationType
import app.web.drjackycv.domain.usecase.settings.SettingsUseCase
import app.web.drjackycv.domain.controller.RobotController
import app.web.drjackycv.domain.controller.RobotConnectionState
import app.web.drjackycv.presentation.chat.ChatViewModel
import app.web.drjackycv.domain.service.VisionService
import timber.log.Timber

// 全局交互类型
enum class InteractionType {
    VOICE,          // 语音交互
    TOUCH,          // 触摸交互
    GESTURE,        // 手势交互
    FACE_DETECTION, // 人脸识别
    ENVIRONMENT,    // 环境变化
    SYSTEM         // 系统事件
}

// 机器人整体状态
data class RobotGlobalState(
    val isActive: Boolean = true,
    val currentMode: RobotMode = RobotMode.NORMAL,
    val batteryLevel: Int = 100,
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val lastInteractionTime: Long = 0L,
    val errorMessage: String? = null
)

enum class RobotMode {
    SLEEP,      // 睡眠模式
    NORMAL,     // 正常模式
    ROAM,       // 漫游模式
    GUARD       // 守护模式
}

enum class ConnectionStatus {
    CONNECTED,      // 已连接
    DISCONNECTED,   // 断开连接
    CONNECTING,     // 连接中
    ERROR          // 连接错误
}

// 主页面状态
data class MainPageState(
    val robotState: RobotGlobalState = RobotGlobalState(),
    val recentInteractions: List<InteractionEvent> = emptyList(),
    val isProcessingCommand: Boolean = false,
    val currentTask: String? = null,
    val debugInfo: String = ""
)

// 交互事件
data class InteractionEvent(
    val id: String = java.util.UUID.randomUUID().toString(),
    val type: InteractionType,
    val description: String,
    val timestamp: Long = System.currentTimeMillis(),
    val triggerSource: String = "user"
)

@HiltViewModel
class MainPageViewModel @Inject constructor (
    private val robotCoordinator: RobotCoordinator,
    private val viewModelBridge: ViewModelBridge,
    private val settingsUseCase: SettingsUseCase,
    private val robotController: RobotController,
    private val visionService: VisionService
) : ViewModel() {
    
    private val _mainPageState = MutableStateFlow(MainPageState())
    val mainPageState: StateFlow<MainPageState> = _mainPageState.asStateFlow()
    
    // 暴露ViewModelBridge的初始化状态
    val isViewModelBridgeInitialized: StateFlow<Boolean> = viewModelBridge.isInitialized
    
    // 整合协调器状态、子ViewModel状态和设置状态
    val combinedState = combine(
        robotCoordinator.state,
        viewModelBridge.isInitialized,
        settingsUseCase.isBluetoothConnected(),
        _mainPageState
    ) { coordinatorState, bridgeInitialized, bluetoothConnected, mainState ->
        val bridgeInfo = if (bridgeInitialized) {
            viewModelBridge.getCombinedStateInfo()
        } else {
            "Bridge未初始化"
        }
        
        // 根据蓝牙状态映射连接状态
        val connectionStatus = mapBluetoothToConnectionStatus(bluetoothConnected, coordinatorState.connectionStatus)
        
        mainState.copy(
            robotState = RobotGlobalState(
                isActive = coordinatorState.isActive,
                currentMode = coordinatorState.currentMode,
                batteryLevel = coordinatorState.batteryLevel,
                connectionStatus = connectionStatus,
                lastInteractionTime = coordinatorState.lastInteractionTime,
                errorMessage = coordinatorState.errorMessage
            ),
            recentInteractions = coordinatorState.recentInteractions,
            isProcessingCommand = coordinatorState.isProcessingCommand,
            currentTask = coordinatorState.currentTask,
            debugInfo = "模式: ${coordinatorState.currentMode}, " +
                    "任务: ${coordinatorState.currentTask ?: "无"}, " +
                    "交互: ${coordinatorState.recentInteractions.size}次, " +
                    "蓝牙: ${if (bluetoothConnected) "已连接" else "未连接"}, " +
                    bridgeInfo
        )
    }
    
    init {
        // 监听协调器状态变化
        viewModelScope.launch {
            robotCoordinator.state.collect { state ->
                // 可以在这里处理状态变化逻辑
                _mainPageState.value = _mainPageState.value.copy(
                    robotState = RobotGlobalState(
                        isActive = state.isActive,
                        currentMode = state.currentMode,
                        batteryLevel = state.batteryLevel,
                        connectionStatus = state.connectionStatus,
                        lastInteractionTime = state.lastInteractionTime,
                        errorMessage = state.errorMessage
                    ),
                    recentInteractions = state.recentInteractions,
                    isProcessingCommand = state.isProcessingCommand,
                    currentTask = state.currentTask
                )
            }
        }
        
        // 监听 RobotController 连接状态
        viewModelScope.launch {
            robotController.connectionState.collect { state ->
                val newStatus = when (state) {
                    is RobotConnectionState.Connected -> ConnectionStatus.CONNECTED
                    is RobotConnectionState.Connecting, is RobotConnectionState.Scanning -> ConnectionStatus.CONNECTING
                    is RobotConnectionState.Disconnected -> ConnectionStatus.DISCONNECTED
                    is RobotConnectionState.Error -> ConnectionStatus.ERROR
                }

                robotCoordinator.updateConnectionStatus(newStatus)

                // 记录交互事件
                recordInteraction(
                    InteractionEvent(
                        type = InteractionType.SYSTEM,
                        description = "蓝牙状态变化: $newStatus",
                        triggerSource = "controller"
                    )
                )

                // 在成功连接时发送欢迎消息
                if (newStatus == ConnectionStatus.CONNECTED) {
                    sendChatMessage("蓝牙连接成功，机器人已就绪！", false)
                    triggerAnimation(RiveAnimationType.Satisfied)
                }

                // 同步持久化设置
                settingsUseCase.setBluetoothConnected(newStatus == ConnectionStatus.CONNECTED)
            }
        }
    }
    
    /**
     * 将蓝牙连接状态映射到机器人连接状态
     */
    private fun mapBluetoothToConnectionStatus(
        bluetoothConnected: Boolean, 
        currentStatus: ConnectionStatus
    ): ConnectionStatus {
        return when {
            bluetoothConnected -> ConnectionStatus.CONNECTED
            currentStatus == ConnectionStatus.CONNECTING -> ConnectionStatus.CONNECTING
            currentStatus == ConnectionStatus.ERROR -> ConnectionStatus.ERROR
            else -> ConnectionStatus.DISCONNECTED
        }
    }
    
    // 处理语音交互
    fun handleVoiceInteraction(voiceInput: String) {
        recordInteraction(
            InteractionEvent(
                type = InteractionType.VOICE,
                description = "语音输入: $voiceInput"
            )
        )
        
        Log.d("MainPageViewModel", "语音交互: $voiceInput")
        
        // 通过Bridge执行完整的语音交互流程
        viewModelBridge.executeVoiceInteraction(voiceInput)
        
        // 同时更新协调器状态
        robotCoordinator.executeCommand(
            RobotCommand.SendChatMessage(voiceInput, true)
        )
        
        // 根据语音内容触发相应动画
//        when {
//            voiceInput.contains("你好") || voiceInput.contains("hello") -> {
//                triggerAnimation(RiveAnimationType.Satisfied, AnimationPriority.HIGH)
//            }
//            voiceInput.contains("成功") || voiceInput.contains("好的") -> {
//                triggerAnimation(RiveAnimationType.Satisfied, AnimationPriority.HIGH)
//            }
//            voiceInput.contains("失败") || voiceInput.contains("错误") -> {
//                triggerAnimation(RiveAnimationType.Panic, AnimationPriority.HIGH)
//            }
//            else -> {
//                // 默认监听动画
//                triggerAnimation(RiveAnimationType.LookRight, AnimationPriority.NORMAL)
//            }
//        }
    }
    
    // 处理触摸交互
    fun handleTouchInteraction(touchPoint: String) {
        recordInteraction(
            InteractionEvent(
                type = InteractionType.TOUCH,
                description = "触摸: $touchPoint"
            )
        )

        Log.d("MainPageViewModel", "触摸交互: $touchPoint")
        
        // 根据触摸位置执行不同操作，直接触发动画
        when (touchPoint.lowercase()) {
            "head" -> {
                viewModelBridge.triggerGreeting()
                robotCoordinator.executeCommand(RobotCommand.TriggerAnimation("greeting"))
                // 直接触发Rive动画
                triggerAnimation(RiveAnimationType.Satisfied, AnimationPriority.HIGH)
            }
            "chest" -> {
                viewModelBridge.triggerSuccess()
                robotCoordinator.executeCommand(RobotCommand.TriggerAnimation("success"))
                // 直接触发Rive动画
                triggerAnimation(RiveAnimationType.LookLeft, AnimationPriority.HIGH)
            }
            "screen" -> {
                // 屏幕其他区域的点击 - 添加这个处理
                Log.d("MainPageViewModel", "屏幕点击 - 触发问候动画")
                triggerAnimation(RiveAnimationType.LookRight, AnimationPriority.HIGH)
                sendChatMessage("你好！点击了屏幕", false)
            }
            else -> {
                // todo : 处理其他触摸点
//                viewModelBridge.triggerHandsUp()
//                robotCoordinator.executeCommand(RobotCommand.TriggerAnimation("handsup"))
                // 直接触发Rive动画
                triggerAnimation(RiveAnimationType.Blink, AnimationPriority.NORMAL)
            }
        }
    }
    
    // 处理人脸识别
    fun handleFaceDetection(faceInfo: String) {
        recordInteraction(
            InteractionEvent(
                type = InteractionType.FACE_DETECTION,
                description = "检测到人脸: $faceInfo"
            )
        )
        
        // 通过Bridge触发人脸检测反应动画
        viewModelBridge.triggerReaction(ReactionTrigger.FaceDetected)
        
        // 发送问候消息
        viewModelBridge.addMessage(
            ChatMessage(
                content = "检测到有人，你好！",
                isFromUser = false,
                type = MessageType.REACTION
            )
        )
        
        robotCoordinator.executeCommand(RobotCommand.TriggerAnimation("face_detected"))
    }
    
    // 处理环境变化
    fun handleEnvironmentChange(environmentInfo: String) {
        recordInteraction(
            InteractionEvent(
                type = InteractionType.ENVIRONMENT,
                description = "环境变化: $environmentInfo"
            )
        )
        
        // 通过Bridge触发环境反应动画
        viewModelBridge.triggerReaction(ReactionTrigger.EnvironmentChange)
        
        robotCoordinator.executeCommand(RobotCommand.TriggerAnimation("environment"))
    }
    
    // 切换机器人模式
    fun switchRobotMode(mode: RobotMode) {
        robotCoordinator.executeCommand(RobotCommand.SwitchMode(mode))
        
        val modeMessage = when (mode) {
            RobotMode.SLEEP -> "进入睡眠模式"
            RobotMode.NORMAL -> "切换到正常模式"
            RobotMode.ROAM -> "开始漫游模式"
            RobotMode.GUARD -> "进入守护模式"
        }
        
        robotCoordinator.executeCommand(
            RobotCommand.SendChatMessage(modeMessage, false)
        )
    }
    // 完成当前任务
    fun completeCurrentTask() {
        viewModelScope.launch {
            delay(3000) // 等待3秒
            robotCoordinator.completeCurrentTask()
        }
    }
    
    // 获取机器人状态摘要
    fun getRobotStatusSummary(): String {
        return robotCoordinator.getRobotStatusSummary()
    }
    
    // 清除错误状态
    fun clearError() {
        robotCoordinator.clearError()
    }
    
    // 更新连接状态
    fun updateConnectionStatus(status: ConnectionStatus) {
        robotCoordinator.updateConnectionStatus(status)
    }
    
    // 更新电池电量
    fun updateBatteryLevel(level: Int) {
        robotCoordinator.updateBatteryLevel(level)
    }
    
    // ============ 新增：桥接初始化方法 ============
    
    /**
     * 初始化ViewModel桥接 - 必须在UI层调用
     */
    fun initializeViewModelBridge(viewModelStoreOwner: androidx.lifecycle.ViewModelStoreOwner) {
        viewModelBridge.initializeBridge(viewModelStoreOwner)
    }
    
    // ============ 新增：辅助方法 ============
    
    /**
     * 记录交互事件
     */
    private fun recordInteraction(event: InteractionEvent) {
        robotCoordinator.recordInteraction(event)
        
        // 更新本地状态
        _mainPageState.value = _mainPageState.value.copy(
            recentInteractions = (_mainPageState.value.recentInteractions + event).takeLast(10)
        )
    }
    
    // ============ 新增：直接访问子ViewModel的方法 ============
    
    /**
     * 获取聊天消息列表
     */
    fun getChatMessages(): List<ChatMessage> {
        val messages = viewModelBridge.getChatMessages()
        Log.d("MainPageViewModel", "getChatMessages() 被调用，返回消息数: ${messages.size}")
        messages.forEachIndexed { index, message ->
            Log.d("MainPageViewModel", "  消息[$index]: ${message.content} (来自用户: ${message.isFromUser})")
        }
        return messages
    }
    
    /**
     * 获取底盘控制状态
     */
    fun getChassisState(): ChassisControlState? {
        return viewModelBridge.getChassisControlState()
    }
    
    /**
     * 获取动画控制器状态
     */
    fun getAnimationState(): AnimationControllerState? {
        return viewModelBridge.getAnimationControllerState()
    }
    
    /**
     * 直接控制底盘移动
     */
    fun controlChassisMovement(x: Float, y: Float) {
        viewModelBridge.updateJoystickPosition(x, y)
        viewModelBridge.triggerReaction(ReactionTrigger.ChassisMovement)
        
        recordInteraction(
            InteractionEvent(
                type = InteractionType.SYSTEM,
                description = "底盘控制: x=$x, y=$y"
            )
        )
    }
    
    /**
     * 发送聊天消息
     */
    fun sendChatMessage(message: String, isFromUser: Boolean = true) {
        Log.d("MainPageViewModel", "sendChatMessage() 被调用 - 消息: '$message', 来自用户: $isFromUser")
        
        if (isFromUser) {
            viewModelBridge.sendUserMessage(message)
        } else {
            viewModelBridge.addMessage(
                ChatMessage(
                    content = message,
                    isFromUser = false,
                    type = MessageType.SYSTEM
                )
            )
        }
        
        Log.d("MainPageViewModel", "聊天消息已添加到Bridge")
        
        // 记录交互事件
        recordInteraction(
            InteractionEvent(
                type = if (isFromUser) InteractionType.VOICE else InteractionType.SYSTEM,
                description = message
            )
        )
    }
    
    /**
     * 切换聊天监听状态
     */
    fun toggleChatListening() {
        viewModelBridge.toggleListening()
    }
    
    /**
     * 重置底盘控制
     */
    fun resetChassisControl() {
        viewModelBridge.resetControl()
    }
    
    /**
     * 切换头灯
     */
    fun toggleHeadlight() {
        viewModelBridge.toggleHeadlight()
        
        recordInteraction(
            InteractionEvent(
                type = InteractionType.SYSTEM,
                description = "切换头灯"
            )
        )
    }
    
    /**
     * 触发特定动画
     */
    fun triggerAnimation(animationType: RiveAnimationType, priority: AnimationPriority = AnimationPriority.NORMAL) {
        Log.d("MainPageViewModel", "触发动画: $animationType, 优先级: $priority")
        viewModelBridge.queueAnimation(
            AnimationQueueItem(
                animationType = animationType,
                priority = priority
            )
        )
    }
    
    /**
     * 测试动画序列 - 用于验证动画是否工作
     */
    fun testAnimationSequence() {
        Log.d("MainPageViewModel", "开始测试动画序列")
        
        viewModelScope.launch {
            // 依次触发不同动画，每个间隔2秒
            triggerAnimation(RiveAnimationType.LookLeft, AnimationPriority.HIGH)
            delay(2000)
            
            triggerAnimation(RiveAnimationType.LookRight, AnimationPriority.HIGH)
            delay(2000)

            triggerAnimation(RiveAnimationType.Satisfied, AnimationPriority.HIGH)
            delay(2000)
            
            triggerAnimation(RiveAnimationType.Panic, AnimationPriority.HIGH)
            delay(2000)
            
            triggerAnimation(RiveAnimationType.Blink, AnimationPriority.NORMAL)
            
            Log.d("MainPageViewModel", "动画序列测试完成")
        }
    }
    
    /**
     * 获取桥接初始化状态
     */
    fun isBridgeInitialized(): Boolean {
        return viewModelBridge.isInitialized.value
    }
    
    // ============ 新增：蓝牙相关控制方法 ============
    
    /**
     * 连接蓝牙设备
     */
    fun connectBluetooth() {
        viewModelScope.launch {
            robotCoordinator.updateConnectionStatus(ConnectionStatus.CONNECTING)

            recordInteraction(
                InteractionEvent(
                    type = InteractionType.SYSTEM,
                    description = "开始连接蓝牙设备"
                )
            )

            val result = robotController.scanAndConnectToOpenBot()
            if (result.isFailure) {
                val msg = result.exceptionOrNull()?.message ?: "连接失败"
                robotCoordinator.updateConnectionStatus(ConnectionStatus.ERROR)
                sendChatMessage("蓝牙连接失败：$msg", false)
            }
        }
    }
    
    /**
     * 断开蓝牙连接
     */
    fun disconnectBluetooth() {
        viewModelScope.launch {
            try {
                robotController.disconnect()
                sendChatMessage("蓝牙连接已断开", false)

                recordInteraction(
                    InteractionEvent(
                        type = InteractionType.SYSTEM,
                        description = "蓝牙连接已断开"
                    )
                )
            } catch (e: Exception) {
                Log.e("MainPageViewModel", "断开蓝牙失败", e)
                robotCoordinator.updateConnectionStatus(ConnectionStatus.ERROR)
            }
        }
    }
    
    /**
     * 切换蓝牙连接状态
     */
    fun toggleBluetoothConnection() {
        val currentlyConnected = _mainPageState.value.robotState.connectionStatus == ConnectionStatus.CONNECTED
        
        if (currentlyConnected) {
            disconnectBluetooth()
        } else {
            connectBluetooth()
        }
    }
    
    /**
     * 获取ChatViewModel实例用于状态监听
     */
    fun getChatViewModel(): ChatViewModel {
        Log.d("MainPageViewModel", "getChatViewModel() 被调用")
        return viewModelBridge.getChatViewModel()
    }
    
    // ============ 新增：Vision相关控制方法 ============
    
    /**
     * 设置摄像头权限状态
     */
    fun setCameraPermission(hasPermission: Boolean) {
        visionService.setCameraPermission(hasPermission)
        Timber.d("摄像头权限状态更新: $hasPermission")
        
        recordInteraction(
            InteractionEvent(
                type = InteractionType.SYSTEM,
                description = "摄像头权限: ${if (hasPermission) "已授予" else "未授予"}"
            )
        )
    }
    
    /**
     * 获取摄像头权限状态
     */
    fun hasCameraPermission(): StateFlow<Boolean> {
        return visionService.hasCameraPermission
    }
    
    /**
     * 初始化Vision服务
     */
    fun initializeVision() {
        viewModelScope.launch {
            try {
                val result = visionService.initialize()
                if (result.isSuccess) {
                    Timber.i("🔍 Vision服务初始化成功")
                    sendChatMessage("视觉系统已启动，开始检测", false)
                } else {
                    val error = result.exceptionOrNull()?.message ?: "未知错误"
                    Timber.w("⚠️ Vision服务初始化失败: $error")
                    sendChatMessage("视觉系统启动失败: $error", false)
                }
            } catch (e: Exception) {
                Timber.e(e, "❌ Vision服务初始化异常")
                sendChatMessage("视觉系统异常: ${e.message}", false)
            }
        }
    }
    
    /**
     * 开始人脸检测
     */
    fun startFaceDetection() {
        viewModelScope.launch {
            try {
                val result = visionService.startFaceDetection()
                if (result.isSuccess) {
                    Timber.i("👤 人脸检测已开始")
                    sendChatMessage("开始人脸检测", false)
                    
                    recordInteraction(
                        InteractionEvent(
                            type = InteractionType.FACE_DETECTION,
                            description = "人脸检测已启动"
                        )
                    )
                } else {
                    val error = result.exceptionOrNull()?.message ?: "启动失败"
                    Timber.w("人脸检测启动失败: $error")
                    sendChatMessage("人脸检测启动失败: $error", false)
                }
            } catch (e: Exception) {
                Timber.e(e, "人脸检测启动异常")
                sendChatMessage("人脸检测异常: ${e.message}", false)
            }
        }
    }
    
    /**
     * 开始手势识别
     */
    fun startGestureRecognition() {
        viewModelScope.launch {
            try {
                val result = visionService.startGestureRecognition()
                if (result.isSuccess) {
                    Timber.i("👋 手势识别已开始")
                    sendChatMessage("开始手势识别", false)
                    
                    recordInteraction(
                        InteractionEvent(
                            type = InteractionType.GESTURE,
                            description = "手势识别已启动"
                        )
                    )
                } else {
                    val error = result.exceptionOrNull()?.message ?: "启动失败"
                    Timber.w("手势识别启动失败: $error")
                    sendChatMessage("手势识别启动失败: $error", false)
                }
            } catch (e: Exception) {
                Timber.e(e, "手势识别启动异常")
                sendChatMessage("手势识别异常: ${e.message}", false)
            }
        }
    }
    
    /**
     * 开始物体检测
     */
    fun startObjectDetection() {
        viewModelScope.launch {
            try {
                val result = visionService.startObjectDetection()
                if (result.isSuccess) {
                    Timber.i("📦 物体检测已开始")
                    sendChatMessage("开始物体检测", false)
                    
                    recordInteraction(
                        InteractionEvent(
                            type = InteractionType.ENVIRONMENT,
                            description = "物体检测已启动"
                        )
                    )
                } else {
                    val error = result.exceptionOrNull()?.message ?: "启动失败"
                    Timber.w("物体检测启动失败: $error")
                    sendChatMessage("物体检测启动失败: $error", false)
                }
            } catch (e: Exception) {
                Timber.e(e, "物体检测启动异常")
                sendChatMessage("物体检测异常: ${e.message}", false)
            }
        }
    }
    
    /**
     * 停止所有视觉检测
     */
    fun stopAllVisionDetection() {
        viewModelScope.launch {
            try {
                visionService.stopDetection()
                Timber.i("🛑 所有视觉检测已停止")
                sendChatMessage("视觉检测已停止", false)
                
                recordInteraction(
                    InteractionEvent(
                        type = InteractionType.SYSTEM,
                        description = "所有视觉检测已停止"
                    )
                )
            } catch (e: Exception) {
                Timber.e(e, "停止视觉检测异常")
                sendChatMessage("停止视觉检测异常: ${e.message}", false)
            }
        }
    }

    /**
     * 检查机器人是否已连接
     */
    fun isRobotConnected(): Boolean {
        val connectionStatus = _mainPageState.value.robotState.connectionStatus
        return connectionStatus == ConnectionStatus.CONNECTED
    }
    
    // ============ 新增：系统恢复和TTS测试方法 ============
    
    /**
     * 触发系统恢复测试
     * 模拟系统异常后的恢复过程，包括TTS发声提示
     */
    fun triggerSystemRecovery() {
        Log.d("MainPageViewModel", "触发系统恢复测试")
        
        viewModelScope.launch {
            try {
                // 记录交互事件
                recordInteraction(
                    InteractionEvent(
                        type = InteractionType.SYSTEM,
                        description = "触发系统恢复测试"
                    )
                )
                
                // 模拟系统错误状态
                sendChatMessage("系统检测到异常，正在进行恢复...", false)
                robotCoordinator.updateConnectionStatus(ConnectionStatus.ERROR)
                
                // 触发错误动画
                triggerAnimation(RiveAnimationType.Panic, AnimationPriority.HIGH)
                
                // 延迟2秒模拟恢复过程
                delay(2000)
                
                // 恢复正常状态
                robotCoordinator.updateConnectionStatus(ConnectionStatus.CONNECTED)
                
                // 系统恢复成功的TTS提示（这会自动触发TTS发声）
                val recoveryMessage = "系统恢复完成，所有功能正常"
                sendChatMessage(recoveryMessage, false)
                
                // 同时通过语音管理器直接播放TTS，确保有语音提示
                viewModelBridge.executeVoiceInteraction("系统恢复成功，我又回来了！")
                
                // 触发成功动画
                triggerAnimation(RiveAnimationType.Satisfied, AnimationPriority.HIGH)
                
                Log.d("MainPageViewModel", "系统恢复测试完成")
                
            } catch (e: Exception) {
                Log.e("MainPageViewModel", "系统恢复测试失败", e)
                sendChatMessage("系统恢复测试失败: ${e.message}", false)
            }
        }
    }
    
    /**
     * 测试TTS功能
     * 直接测试语音合成功能，验证TTS是否正常工作
     */
    fun testTtsFunction() {
        Log.d("MainPageViewModel", "开始TTS功能测试")
        
        viewModelScope.launch {
            try {
                // 记录交互事件
                recordInteraction(
                    InteractionEvent(
                        type = InteractionType.SYSTEM,
                        description = "TTS功能测试"
                    )
                )
                
                // 添加测试消息到聊天
                sendChatMessage("开始TTS功能测试...", false)
                
                // 测试各种语音提示
                val testMessages = listOf(
                    "TTS功能测试开始",
                    "正在检测语音合成引擎",
                    "语音合成正常工作",
                    "TTS功能测试完成"
                )
                
                // 依次播放测试消息，每个间隔2秒
                testMessages.forEachIndexed { index, message ->
                    if (index > 0) {
                        delay(2000) // 间隔2秒
                    }
                    
                    // 添加到聊天记录
                    sendChatMessage(message, false)
                    
                    // 同时触发语音播报
                    viewModelBridge.executeVoiceInteraction(message)
                    
                    // 根据进度触发不同动画
                    when (index) {
                        0 -> triggerAnimation(RiveAnimationType.LookLeft, AnimationPriority.NORMAL)
                        1 -> triggerAnimation(RiveAnimationType.LookRight, AnimationPriority.NORMAL)
                        2 -> triggerAnimation(RiveAnimationType.Satisfied, AnimationPriority.NORMAL)
                        3 -> triggerAnimation(RiveAnimationType.Blink, AnimationPriority.NORMAL)
                    }
                }
                
                Log.d("MainPageViewModel", "TTS功能测试完成")
                
            } catch (e: Exception) {
                Log.e("MainPageViewModel", "TTS功能测试失败", e)
                sendChatMessage("TTS功能测试失败: ${e.message}", false)
                triggerAnimation(RiveAnimationType.Panic, AnimationPriority.HIGH)
            }
        }
    }
    
    /**
     * 测试新的语音指令系统
     * 专门用于测试F/G/H系列指令的识别和处理
     */
    fun testVoiceCommandSystem(command: String) {
        Log.d("MainPageViewModel", "测试语音指令系统: $command")
        
        viewModelScope.launch {
            try {
                // 记录交互事件
                recordInteraction(
                    InteractionEvent(
                        type = InteractionType.VOICE,
                        description = "测试语音指令: $command"
                    )
                )
                
                // 添加测试命令到聊天
                sendChatMessage("测试指令: $command", true)
                
                // 直接测试命令处理器类型
                Log.d("MainPageViewModel", "开始测试指令处理器...")
                val testResult = viewModelBridge.testCommandProcessor(command)
                Log.d("MainPageViewModel", "指令处理器测试结果: $testResult")
                
                // 执行语音交互，这会通过新的SmartCommandProcessor处理
                viewModelBridge.executeVoiceInteraction(command)
                
                // 根据指令类型触发相应动画
                when {
                    command.lowercase().contains("f") -> {
                        triggerAnimation(RiveAnimationType.LookLeft, AnimationPriority.HIGH)
                    }
                    command.lowercase().contains("g") -> {
                        triggerAnimation(RiveAnimationType.LookRight, AnimationPriority.HIGH)
                    }
                    command.lowercase().contains("h") -> {
                        triggerAnimation(RiveAnimationType.Blink, AnimationPriority.HIGH)
                    }
                    else -> {
                        triggerAnimation(RiveAnimationType.Satisfied, AnimationPriority.NORMAL)
                    }
                }
                
            } catch (e: Exception) {
                Log.e("MainPageViewModel", "语音指令系统测试失败", e)
                sendChatMessage("语音指令系统测试失败: ${e.message}", false)
            }
        }
    }
    
    // ============ 新增：小车控制集成测试方法 ============
    
    /**
     * 测试小车控制集成功能
     * 全面测试joystick和语音控制小车功能
     */
    fun testRobotControlIntegration() {
        Log.d("MainPageViewModel", "开始小车控制集成测试")
        
        viewModelScope.launch {
            try {
                // 记录交互事件
                recordInteraction(
                    InteractionEvent(
                        type = InteractionType.SYSTEM,
                        description = "小车控制集成测试"
                    )
                )
                
                // 调用ChatViewModel的完整测试
                val chatViewModel = viewModelBridge.getChatViewModel()
                chatViewModel.testRobotControlIntegration()
                
                // 触发测试动画
                triggerAnimation(RiveAnimationType.Satisfied, AnimationPriority.HIGH)
                
                Log.d("MainPageViewModel", "小车控制集成测试已启动")
                
            } catch (e: Exception) {
                Log.e("MainPageViewModel", "小车控制集成测试启动失败", e)
                sendChatMessage("测试启动失败: ${e.message}", false)
                triggerAnimation(RiveAnimationType.Panic, AnimationPriority.HIGH)
            }
        }
    }
    
    /**
     * 快速测试小车基本功能
     */
    fun quickTestRobotControl() {
        Log.d("MainPageViewModel", "开始快速小车测试")
        
        viewModelScope.launch {
            try {
                // 记录交互事件
                recordInteraction(
                    InteractionEvent(
                        type = InteractionType.SYSTEM,
                        description = "快速小车测试"
                    )
                )
                
                // 调用ChatViewModel的快速测试
                val chatViewModel = viewModelBridge.getChatViewModel()
                chatViewModel.quickTestRobotControl()
                
                Log.d("MainPageViewModel", "快速小车测试已启动")
                
            } catch (e: Exception) {
                Log.e("MainPageViewModel", "快速小车测试启动失败", e)
                sendChatMessage("快速测试启动失败: ${e.message}", false)
            }
        }
    }
    
    /**
     * 测试摇杆控制功能
     */
    fun testJoystickControl() {
        Log.d("MainPageViewModel", "开始摇杆控制测试")
        
        viewModelScope.launch {
            try {
                // 记录交互事件
                recordInteraction(
                    InteractionEvent(
                        type = InteractionType.SYSTEM,
                        description = "摇杆控制测试"
                    )
                )
                
                sendChatMessage("开始摇杆控制测试", false)
                
                // 模拟摇杆操作序列
                val joystickTests = listOf(
                    "前进" to Pair(0f, 1f),
                    "停止" to Pair(0f, 0f),
                    "后退" to Pair(0f, -1f),
                    "停止" to Pair(0f, 0f),
                    "左转" to Pair(-1f, 0f),
                    "停止" to Pair(0f, 0f),
                    "右转" to Pair(1f, 0f),
                    "停止" to Pair(0f, 0f)
                )
                
                for ((testName, position) in joystickTests) {
                    Log.d("MainPageViewModel", "执行摇杆测试: $testName (${position.first}, ${position.second})")
                    
                    // 通过ViewModelBridge控制摇杆
                    controlChassisMovement(position.first, position.second)
                    
                    sendChatMessage("摇杆测试: $testName", false)
                    
                    // 等待2秒
                    delay(2000)
                }
                
                sendChatMessage("✅ 摇杆控制测试完成", false)
                triggerAnimation(RiveAnimationType.Satisfied, AnimationPriority.HIGH)
                
                Log.d("MainPageViewModel", "摇杆控制测试完成")
                
            } catch (e: Exception) {
                Log.e("MainPageViewModel", "摇杆控制测试失败", e)
                sendChatMessage("摇杆控制测试失败: ${e.message}", false)
                triggerAnimation(RiveAnimationType.Panic, AnimationPriority.HIGH)
            }
        }
    }
    
    /**
     * 测试语音控制功能
     */
    fun testVoiceControl() {
        Log.d("MainPageViewModel", "开始语音控制测试")
        
        viewModelScope.launch {
            try {
                // 记录交互事件
                recordInteraction(
                    InteractionEvent(
                        type = InteractionType.VOICE,
                        description = "语音控制测试"
                    )
                )
                
                sendChatMessage("开始语音控制测试", false)
                
                // 测试语音命令
                val voiceCommands = listOf(
                    "前进",
                    "停止",
                    "后退", 
                    "停止",
                    "左转",
                    "停止",
                    "右转",
                    "停止",
                    "开灯",
                    "关灯"
                )
                
                for (command in voiceCommands) {
                    Log.d("MainPageViewModel", "执行语音测试命令: $command")
                    
                    // 通过语音交互处理
                    handleVoiceInteraction(command)
                    
                    // 等待3秒
                    delay(3000)
                }
                
                sendChatMessage("✅ 语音控制测试完成", false)
                triggerAnimation(RiveAnimationType.Satisfied, AnimationPriority.HIGH)
                
                Log.d("MainPageViewModel", "语音控制测试完成")
                
            } catch (e: Exception) {
                Log.e("MainPageViewModel", "语音控制测试失败", e)
                sendChatMessage("语音控制测试失败: ${e.message}", false)
                triggerAnimation(RiveAnimationType.Panic, AnimationPriority.HIGH)
            }
        }
    }
} 