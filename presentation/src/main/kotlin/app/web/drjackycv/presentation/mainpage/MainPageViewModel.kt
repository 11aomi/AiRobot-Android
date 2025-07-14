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
import app.web.drjackycv.domain.voice.VoiceManager
import app.web.drjackycv.domain.chat.repository.ChatRepository
import com.airobot.aivision.core.VisionResult
import timber.log.Timber
import android.app.Application
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
// import app.web.drjackycv.domain.animation.RiveAnimationType
// import app.web.drjackycv.domain.animation.AnimationPriority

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
    private val visionService: VisionService,
    private val voiceManager: VoiceManager,
    private val chatRepository: ChatRepository,
    private val application: Application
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
        
        // TODO: 监听 VisionService 检测结果 - 暂时禁用，使用现有的aivision流程
         viewModelScope.launch {
             visionService.detectionResults.collect { domainResult ->
                 try {
                     Timber.tag("MainPageViewModel")
                         .d("🔍 收到VisionService检测结果: ${domainResult.detections.size}个目标")
                     handleVisionDetectionResultFromDomain(domainResult)
                 } catch (e: Exception) {
                     Log.e("MainPageViewModel", "处理VisionService检测结果失败", e)
                 }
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
        
        // 检查是否是视觉识别摄像头指令
        if (isVisionCameraCommand(voiceInput)) {
            handleVisionCameraCommand(voiceInput)
            return
        }
        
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
                // 创建和初始化人脸检测器
                createAndSetupFaceDetector()
                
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
     * 创建并设置人脸检测器
     * 确保检测结果能传递给handleVisionDetectionResult方法
     */
    private fun createAndSetupFaceDetector() {
        try {
            Timber.d("开始创建和设置人脸检测器")
            
            // 释放旧的检测器（如果存在）
            faceDetector?.let {
                viewModelScope.launch {
                    try {
                        it.release()
                        Timber.d("旧的人脸检测器已释放")
                    } catch (e: Exception) {
                        Timber.e(e, "释放旧的人脸检测器失败")
                    }
                }
            }
            
            // 创建人脸检测器
            val newDetector = com.airobot.aivision.detectors.FaceDetector.create(
                context = application,
                confidence = 0.5f,
                delegateType = com.airobot.aivision.core.DelegateType.GPU,
                runningMode = com.airobot.aivision.core.RunningMode.LIVE_STREAM
            )
            
            // 设置检测结果监听器 - 确保结果传递给handleVisionDetectionResult
            newDetector.setListener(object : com.airobot.aivision.core.DetectorListener {
                override fun onResults(result: com.airobot.aivision.core.VisionResult) {
                    Timber.tag("MainPageViewModel").d("🎯 人脸检测器收到结果: ${result.detections.size}个人脸")
                    // 直接调用处理方法，确保在主线程中执行
                    viewModelScope.launch {
                        handleVisionDetectionResult(result)
                    }
                }
                
                override fun onError(error: String, cause: Throwable?) {
                    Timber.e("❌ 人脸检测器错误: $error")
                    viewModelScope.launch {
                        sendChatMessage("人脸检测错误: $error", false)
                    }
                }
                
                override fun onStateChanged(state: com.airobot.aivision.core.DetectorState) {
                    Timber.d("👁️ 人脸检测器状态变化: $state")
                }
            })
            
            // 初始化检测器
            viewModelScope.launch {
                try {
                    val initResult = newDetector.initialize()
                    if (initResult.isSuccess) {
                        Timber.i("✅ 人脸检测器初始化成功")
                        // 保存检测器实例
                        faceDetector = newDetector
                    } else {
                        Timber.e("❌ 初始化人脸检测器失败: ${initResult.exceptionOrNull()?.message}")
                        sendChatMessage("初始化人脸检测器失败: ${initResult.exceptionOrNull()?.message}", false)
                    }
                } catch (e: Exception) {
                    Timber.e(e, "❌ 初始化人脸检测器异常")
                    sendChatMessage("初始化人脸检测器异常: ${e.message}", false)
                }
            }
            
            Timber.i("✅ 人脸检测器创建和设置成功")
            
        } catch (e: Exception) {
            Timber.e(e, "❌ 创建和设置人脸检测器失败")
            sendChatMessage("初始化人脸检测器失败: ${e.message}", false)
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
                // 释放人脸检测器
                faceDetector?.let {
                    try {
                        it.release()
                        Timber.d("人脸检测器已释放")
                    } catch (e: Exception) {
                        Timber.e(e, "释放人脸检测器失败")
                    }
                }
                faceDetector = null
                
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

    // ============ 新增：人脸检测智能交互功能 ============
    
    // 后台人脸检测协程作业
    private var backgroundDetectionJob: Job? = null

    // 人脸追踪状态
    data class FaceTrackingState(
        val isTracking: Boolean = false,
        val facePosition: FacePosition? = null,
        val lastDetectionTime: Long = 0L,
        val trackingDuration: Long = 0L,
        val hasGreeted: Boolean = false,
        val faceCount: Int = 0,
        val hasMovedForward: Boolean = false,  // 新增：标记是否已经前进过
        val hasTriggeredCenteredAnimation: Boolean = false  // 新增：标记是否已触发居中动画
    )

    // 人脸位置数据
    data class FacePosition(
        val centerX: Float,
        val centerY: Float,
        val width: Float,
        val height: Float,
        val confidence: Float,
        val boundingBox: android.graphics.RectF,
        // 相对于图像中心的偏移（-1到1之间）
        val horizontalOffset: Float,
        val verticalOffset: Float,
        // 人脸大小相对于图像的比例
        val sizeRatio: Float
    )

    // 人脸追踪状态流
    private val _faceTrackingState = MutableStateFlow(FaceTrackingState())
    val faceTrackingState: StateFlow<FaceTrackingState> = _faceTrackingState.asStateFlow()

    // 人脸检测设置
    data class FaceDetectionSettings(
        val centeringThreshold: Float = 0.2f,  // 居中阈值（相对于图像宽度）- 增大阈值，降低灵敏度
        val greetingDelay: Long = 0L,            // 检测到人脸后多久问候（毫秒）(0 = 立即问候)
        val trackingTimeout: Long = 5000L,       // 人脸丢失多久后停止追踪（毫秒）
        val sizeCenteredThreshold: Float = 0.2f, // 认为人脸大小合适的阈值
        val maxAdjustmentSpeed: Float = 0.45f,    // 最大调整速度 - 降低速度，使运动更平滑
        val enableAutoGreeting: Boolean = true,  // 是否自动问候
        val enableFaceCentering: Boolean = true,  // 是否自动居中
        val detectionInterval: Long = 1000L      // 人脸检测间隔（毫秒）
    )

    private val faceDetectionSettings = FaceDetectionSettings()
    
    // 保存人脸检测器实例
    private var faceDetector: com.airobot.aivision.detectors.FaceDetector? = null

    // 上次处理检测结果的时间
    private var lastDetectionProcessTime = 0L

    /**
     * 处理来自VisionService的domain模型检测结果
     */
    fun handleVisionDetectionResultFromDomain(domainResult: app.web.drjackycv.domain.service.VisionDetectionResult) {
        viewModelScope.launch {
            val currentTime = System.currentTimeMillis()
            
            // 检查是否需要跳过此次检测（基于时间间隔）
//            if (currentTime - lastDetectionProcessTime < faceDetectionSettings.detectionInterval) {
//                Timber.tag("MainPageViewModel").d("⏱️ 跳过检测处理：间隔过短 (${currentTime - lastDetectionProcessTime}ms < ${faceDetectionSettings.detectionInterval}ms)")
//                return@launch
//            }
            
            // 更新最后处理时间
            lastDetectionProcessTime = currentTime
            
            Timber.tag("MainPageViewModel").d("handleVisionDetectionResultFromDomain called, detections: ${domainResult.detections.size}")
            
            if (domainResult.detections.isNotEmpty()) {
                val bestDetection = domainResult.detections.maxByOrNull { it.score }
                Timber.tag("MainPageViewModel").d("bestDetection: $bestDetection")
                
                if (bestDetection != null && bestDetection.boundingBox != null) {
                    val facePosition = calculateFacePositionFromDomain(bestDetection, domainResult)
                    
                    Timber.tag("MainPageViewModel").d("""
                        🎯 人脸检测详情(Domain):
                        - 位置: (${facePosition.centerX}, ${facePosition.centerY})
                        - 大小: ${facePosition.width} x ${facePosition.height}
                        - 置信度: ${facePosition.confidence}
                        - 水平偏移: ${String.format("%.2f", facePosition.horizontalOffset)}
                        - 垂直偏移: ${String.format("%.2f", facePosition.verticalOffset)}
                        - 大小比例: ${String.format("%.2f", facePosition.sizeRatio)}
                    """.trimIndent())
                    
                    // 更新追踪状态
                    val currentTrackingState = _faceTrackingState.value
                    val currentTime = System.currentTimeMillis()
                    
                    // 检查是否是新的检测会话（超过5秒没有检测到人脸）
                    val isNewDetectionSession = !currentTrackingState.isTracking || 
                        (currentTime - currentTrackingState.lastDetectionTime > faceDetectionSettings.trackingTimeout)
                    
                    val newTrackingState = currentTrackingState.copy(
                        isTracking = true,
                        facePosition = facePosition,
                        lastDetectionTime = currentTime,
                        trackingDuration = if (currentTrackingState.isTracking) {
                            currentTrackingState.trackingDuration + (currentTime - currentTrackingState.lastDetectionTime)
                        } else {
                            0L
                        },
                        faceCount = domainResult.detections.size,
                        // 如果是新的检测会话，重置相关标志
                        hasMovedForward = if (isNewDetectionSession) false else currentTrackingState.hasMovedForward,
                        hasTriggeredCenteredAnimation = if (isNewDetectionSession) false else currentTrackingState.hasTriggeredCenteredAnimation
                    )
                    
                    // 立即更新状态
                    _faceTrackingState.value = newTrackingState
                    Timber.tag("MainPageViewModel").d("人脸追踪状态已更新(Domain): isTracking=${newTrackingState.isTracking}, faceCount=${newTrackingState.faceCount}")
                    
                    // 执行人脸居中逻辑
                    if (faceDetectionSettings.enableFaceCentering) {
                        performFaceCentering(facePosition)
                    }
                    
                    // 执行自动问候逻辑
                    if (faceDetectionSettings.enableAutoGreeting && 
                        !newTrackingState.hasGreeted && 
                        newTrackingState.trackingDuration >= faceDetectionSettings.greetingDelay) {
                        
                        performAutoGreeting(facePosition)
                        _faceTrackingState.value = newTrackingState.copy(hasGreeted = true)
                    }
                    
                    // 记录详细的交互事件
                    recordInteraction(
                        InteractionEvent(
                            type = InteractionType.FACE_DETECTION,
                            description = "人脸追踪(Domain): ${domainResult.detections.size}人, 置信度${String.format("%.2f", facePosition.confidence)}, 偏移(${String.format("%.2f", facePosition.horizontalOffset)}, ${String.format("%.2f", facePosition.verticalOffset)})"
                        )
                    )
                }
            } else {
                Timber.tag("MainPageViewModel").d("⚠️ 人脸检测结果为空(Domain)，检查是否需要重置追踪状态")
                
                // 如果当前正在追踪，但检测结果为空，可能需要处理丢失逻辑
                val currentTrackingState = _faceTrackingState.value
                if (currentTrackingState.isTracking) {
                    val timeSinceLastDetection = System.currentTimeMillis() - currentTrackingState.lastDetectionTime
                    
                    // 如果超过5秒没有检测到人脸，停止追踪
                    if (timeSinceLastDetection > faceDetectionSettings.trackingTimeout) {
                        Timber.tag("MainPageViewModel").d("人脸丢失超时，停止追踪(Domain)")
                        _faceTrackingState.value = FaceTrackingState()
                        stopRobotMovement()
                    }
                }
            }
        }
    }

    /**
     * 从domain模型计算人脸位置数据
     */
    private fun calculateFacePositionFromDomain(
        detection: app.web.drjackycv.domain.service.Detection, 
        result: app.web.drjackycv.domain.service.VisionDetectionResult
    ): FacePosition {
        val boundingBox = detection.boundingBox!!
        // 假设图像尺寸为640x480（标准摄像头分辨率）
        val imageWidth = 640f
        val imageHeight = 480f
        
        // 计算人脸中心点
        val centerX = (boundingBox.left + boundingBox.right) / 2f
        val centerY = (boundingBox.top + boundingBox.bottom) / 2f
        
        // 计算人脸尺寸
        val faceWidth = boundingBox.right - boundingBox.left
        val faceHeight = boundingBox.bottom - boundingBox.top
        
        // 计算相对于图像中心的偏移（归一化到-1到1之间）
        val imageCenterX = imageWidth / 2f
        val imageCenterY = imageHeight / 2f
        
        val horizontalOffset = (centerX - imageCenterX) / (imageWidth / 2f)
        val verticalOffset = (centerY - imageCenterY) / (imageHeight / 2f)
        
        // 计算人脸大小相对于图像的比例
        val sizeRatio = (faceWidth * faceHeight) / (imageWidth * imageHeight)
        
        // 转换为Android的RectF格式
        val rectF = android.graphics.RectF(
            boundingBox.left,
            boundingBox.top,
            boundingBox.right,
            boundingBox.bottom
        )
        
        return FacePosition(
            centerX = centerX,
            centerY = centerY,
            width = faceWidth,
            height = faceHeight,
            confidence = detection.score,
            boundingBox = rectF,
            horizontalOffset = horizontalOffset,
            verticalOffset = verticalOffset,
            sizeRatio = sizeRatio
        )
    }

    /**
     * 处理人脸检测结果 - 增强版本，包含智能交互和居中逻辑
     */
    fun handleVisionDetectionResult(result: com.airobot.aivision.core.VisionResult) {
        viewModelScope.launch {
            val currentTime = System.currentTimeMillis()
            
            // 检查是否需要跳过此次检测（基于时间间隔）
//            if (currentTime - lastDetectionProcessTime < faceDetectionSettings.detectionInterval) {
//                Timber.tag("MainPageViewModel").d("⏱️ 跳过检测处理：间隔过短 (${currentTime - lastDetectionProcessTime}ms < ${faceDetectionSettings.detectionInterval}ms)")
//                return@launch
//            }
            
            // 更新最后处理时间
            lastDetectionProcessTime = currentTime
            
            Timber.tag("MainPageViewModel").d("handleVisionDetectionResult called, detections: ${result.detections.size}")
            
            if (result.detections.isNotEmpty()) {
                val bestDetection = result.detections.maxByOrNull { it.confidence }
                Timber.tag("MainPageViewModel").d("bestDetection: $bestDetection")
                
                if (bestDetection != null) {
                    val facePosition = calculateFacePosition(bestDetection, result)
                    
                    Timber.tag("MainPageViewModel").d("""
                        🎯 人脸检测详情:
                        - 位置: (${facePosition.centerX}, ${facePosition.centerY})
                        - 大小: ${facePosition.width} x ${facePosition.height}
                        - 置信度: ${facePosition.confidence}
                        - 水平偏移: ${String.format("%.2f", facePosition.horizontalOffset)}
                        - 垂直偏移: ${String.format("%.2f", facePosition.verticalOffset)}
                        - 大小比例: ${String.format("%.2f", facePosition.sizeRatio)}
                    """.trimIndent())
                    
                    // 更新追踪状态
                    val currentTrackingState = _faceTrackingState.value
                    val currentTime = System.currentTimeMillis()
                    
                    // 检查是否是新的检测会话（超过5秒没有检测到人脸）
                    val isNewDetectionSession = !currentTrackingState.isTracking || 
                        (currentTime - currentTrackingState.lastDetectionTime > faceDetectionSettings.trackingTimeout)
                    
                    val newTrackingState = currentTrackingState.copy(
                        isTracking = true,
                        facePosition = facePosition,
                        lastDetectionTime = currentTime,
                        trackingDuration = if (currentTrackingState.isTracking) {
                            currentTrackingState.trackingDuration + (currentTime - currentTrackingState.lastDetectionTime)
                        } else {
                            0L
                        },
                        faceCount = result.detections.size,
                        // 如果是新的检测会话，重置hasMovedForward标志
                        hasMovedForward = if (isNewDetectionSession) false else currentTrackingState.hasMovedForward
                    )
                    
                    // 立即更新状态
                    _faceTrackingState.value = newTrackingState
                    Timber.tag("MainPageViewModel").d("人脸追踪状态已更新: isTracking=${newTrackingState.isTracking}, faceCount=${newTrackingState.faceCount}")
                    
                    // 执行人脸居中逻辑
                    if (faceDetectionSettings.enableFaceCentering) {
                        performFaceCentering(facePosition)
                    }
                    
                    // 执行自动问候逻辑
                    if (faceDetectionSettings.enableAutoGreeting && 
                        !newTrackingState.hasGreeted && 
                        newTrackingState.trackingDuration >= faceDetectionSettings.greetingDelay) {
                        
                        performAutoGreeting(facePosition)
                        _faceTrackingState.value = newTrackingState.copy(hasGreeted = true)
                    }
                    
                    // 记录详细的交互事件
                    recordInteraction(
                        InteractionEvent(
                            type = InteractionType.FACE_DETECTION,
                            description = "人脸追踪: ${result.detections.size}人, 置信度${String.format("%.2f", facePosition.confidence)}, 偏移(${String.format("%.2f", facePosition.horizontalOffset)}, ${String.format("%.2f", facePosition.verticalOffset)})"
                        )
                    )
                }
            } else {
                Timber.tag("MainPageViewModel").d("⚠️ 人脸检测结果为空，检查是否需要重置追踪状态")
                
                // 如果当前正在追踪，但检测结果为空，可能需要处理丢失逻辑
                val currentTrackingState = _faceTrackingState.value
                if (currentTrackingState.isTracking) {
                    val timeSinceLastDetection = System.currentTimeMillis() - currentTrackingState.lastDetectionTime
                    
                    // 如果超过5秒没有检测到人脸，停止追踪
                    if (timeSinceLastDetection > faceDetectionSettings.trackingTimeout) {
                        Timber.tag("MainPageViewModel").d("人脸丢失超时，停止追踪")
                        _faceTrackingState.value = FaceTrackingState()
                        stopRobotMovement()
                    }
                }
            }
        }
    }



    /**
     * 计算人脸位置数据
     */
    private fun calculateFacePosition(
        detection: com.airobot.aivision.core.Detection, 
        result: com.airobot.aivision.core.VisionResult
    ): FacePosition {
        val boundingBox = detection.boundingBox
        val imageWidth = result.inputImageWidth.toFloat()
        val imageHeight = result.inputImageHeight.toFloat()
        
        // 计算人脸中心点
        val centerX = boundingBox.centerX()
        val centerY = boundingBox.centerY()
        
        // 计算人脸尺寸
        val faceWidth = boundingBox.width()
        val faceHeight = boundingBox.height()
        
        // 计算相对于图像中心的偏移（归一化到-1到1之间）
        val imageCenterX = imageWidth / 2f
        val imageCenterY = imageHeight / 2f
        
        val horizontalOffset = (centerX - imageCenterX) / (imageWidth / 2f)
        val verticalOffset = (centerY - imageCenterY) / (imageHeight / 2f)
        
        // 计算人脸大小相对于图像的比例
        val sizeRatio = (faceWidth * faceHeight) / (imageWidth * imageHeight)
        
        return FacePosition(
            centerX = centerX,
            centerY = centerY,
            width = faceWidth,
            height = faceHeight,
            confidence = detection.confidence,
            boundingBox = boundingBox,
            horizontalOffset = horizontalOffset,
            verticalOffset = verticalOffset,
            sizeRatio = sizeRatio
        )
    }

    // 用于平滑人脸偏移值，减少抖动
    private var lastHorizontalOffsets = mutableListOf<Float>()
    private val MAX_OFFSET_HISTORY = 5 // 保留最近5次的偏移值
    
    /**
     * 执行人脸居中逻辑
     */
    private fun performFaceCentering(facePosition: FacePosition) {
        val horizontalOffset = facePosition.horizontalOffset
        val threshold = faceDetectionSettings.centeringThreshold
        
        // 添加当前偏移值到历史记录
        lastHorizontalOffsets.add(horizontalOffset)
        // 保持历史记录不超过指定长度
        if (lastHorizontalOffsets.size > MAX_OFFSET_HISTORY) {
            lastHorizontalOffsets.removeAt(0)
        }
        
        // 计算平滑后的偏移值（简单移动平均）
        val smoothedOffset = if (lastHorizontalOffsets.size >= 3) {
            lastHorizontalOffsets.average().toFloat()
        } else {
            horizontalOffset
        }
        
        Log.d("MainPageViewModel", "🎯 人脸居中分析: 原始偏移=${String.format("%.3f", horizontalOffset)}, 平滑偏移=${String.format("%.3f", smoothedOffset)}, 阈值=$threshold")
        
        // 检查是否需要调整机器人朝向 - 使用平滑后的偏移值
        when {
            smoothedOffset > threshold -> {
                // 人脸在右侧，机器人需要左转来面向人脸
                val turnSpeed = kotlin.math.min(
                    kotlin.math.abs(smoothedOffset) * faceDetectionSettings.maxAdjustmentSpeed,
                    faceDetectionSettings.maxAdjustmentSpeed
                )
                
                Log.d("MainPageViewModel", "👉 人脸在右侧，机器人左转来面向人脸 (速度: ${String.format("%.2f", turnSpeed)})")
                
                // 实际执行小车左转
                viewModelScope.launch {
                    try {
                        Log.d("MainPageViewModel", "🤖 执行小车左转命令")
                        robotController.turnLeft(turnSpeed)
                    } catch (e: Exception) {
                        Log.e("MainPageViewModel", "❌ 小车左转命令失败", e)
                    }
                }
                
                // 减少消息频率，只在偏移较大时发送
                if (smoothedOffset > threshold * 3) {
                    sendChatMessage("正在调整朝向，面向您", false)
                    triggerAnimation(RiveAnimationType.LookLeft, AnimationPriority.HIGH)
                }
            }
            smoothedOffset < -threshold -> {
                // 人脸在左侧，机器人需要右转来面向人脸
                val turnSpeed = kotlin.math.min(
                    kotlin.math.abs(smoothedOffset) * faceDetectionSettings.maxAdjustmentSpeed,
                    faceDetectionSettings.maxAdjustmentSpeed
                )
                
                Log.d("MainPageViewModel", "👈 人脸在左侧，机器人右转来面向人脸 (速度: ${String.format("%.2f", turnSpeed)})")
                
                // 实际执行小车右转
                viewModelScope.launch {
                    try {
                        Log.d("MainPageViewModel", "🤖 执行小车右转命令")
                        robotController.turnRight(turnSpeed)
                    } catch (e: Exception) {
                        Log.e("MainPageViewModel", "❌ 小车右转命令失败", e)
                    }
                }
                
                // 减少消息频率，只在偏移较大时发送
                if (smoothedOffset < -threshold * 3) {
                    sendChatMessage("正在调整朝向，面向您", false)
                    triggerAnimation(RiveAnimationType.LookRight, AnimationPriority.HIGH)
                }
            }
            else -> {
                // 人脸已居中，停止移动
                Log.d("MainPageViewModel", "✅ 人脸已居中，停止调整")
                stopRobotMovement()
                
                // 获取当前状态
                val currentState = _faceTrackingState.value
                
                // 只有在尚未前进过的情况下，才向前移动
                if (!currentState.hasMovedForward) {
                    moveForwardSlightly()
                    // 更新状态，标记已经前进过
                    _faceTrackingState.value = currentState.copy(hasMovedForward = true)
                }
                
                // 只在刚刚居中时触发一次动画，避免重复
                if (currentState.trackingDuration > 1000L && !currentState.hasTriggeredCenteredAnimation) { // 追踪超过1秒且未触发过居中动画
                    triggerAnimation(RiveAnimationType.Satisfied, AnimationPriority.NORMAL)
                    // 标记已触发居中动画，避免重复触发
                    _faceTrackingState.value = currentState.copy(hasTriggeredCenteredAnimation = true)
                }
            }
        }
    }

    /**
     * 执行自动问候逻辑
     */
    private fun performAutoGreeting(facePosition: FacePosition) {
        Log.d("MainPageViewModel", "👋 执行自动问候逻辑")
        
        // 问候语固定为"你好啊"
        val greetingMessage = "你好啊"
        
        // 播放问候语音
        viewModelScope.launch {
            try {
                Log.d("MainPageViewModel", "🔊 播放问候语音: $greetingMessage")
                voiceManager.speakText(greetingMessage)
            } catch (e: Exception) {
                Log.e("MainPageViewModel", "❌ 播放问候语音失败", e)
            }
        }
        
        // 触发惊喜表情动画
        triggerAnimation(app.web.drjackycv.presentation.animation.RiveAnimationType.Surprise, app.web.drjackycv.presentation.animation.AnimationPriority.HIGH)
        
        // 记录交互事件
//        recordInteraction(
//            InteractionEvent(
//                type = InteractionType.GREETING,
//                description = "自动问候: $greetingMessage"
//            )
//        )
    }

    /**
     * 停止机器人移动
     */
    private fun stopRobotMovement() {
        viewModelScope.launch {
            try {
                Log.d("MainPageViewModel", "🛑 停止机器人移动")
                robotController.stop()
            } catch (e: Exception) {
                Log.e("MainPageViewModel", "❌ 停止机器人移动失败", e)
            }
        }
        Log.d("MainPageViewModel", "🛑 机器人移动已停止")
    }
    
    /**
     * 启动后台人脸检测服务（模拟真实摄像头检测）
     */
    fun startBackgroundFaceDetection() {
        stopBackgroundFaceDetection() // 先停止之前的任务
        
        backgroundDetectionJob = viewModelScope.launch {
            Log.i("MainPageViewModel", "🎥 启动后台人脸检测服务")
            
            try {
                // 创建人脸检测器  
                val faceDetector = com.airobot.aivision.detectors.FaceDetector.create(
                    context = application,
                    confidence = 0.5f,
                    delegateType = com.airobot.aivision.core.DelegateType.GPU,
                    runningMode = com.airobot.aivision.core.RunningMode.LIVE_STREAM
                )
                
                // 设置检测结果监听器
                faceDetector.setListener(object : com.airobot.aivision.core.DetectorListener {
                    override fun onResults(result: com.airobot.aivision.core.VisionResult) {
                        // 处理检测结果
                        handleVisionDetectionResult(result)
                    }
                    
                    override fun onError(error: String, cause: Throwable?) {
                        Log.e("MainPageViewModel", "后台人脸检测错误: $error", cause)
                        sendChatMessage("人脸检测错误: $error", false)
                    }
                })
                
                // 启动相机权限检查和初始化
                delay(1000) // 给界面一点时间响应
                
                // 模拟开始检测流程
                Log.i("MainPageViewModel", "🎯 开始监听人脸检测结果...")
                sendChatMessage("人脸检测系统已就绪，正在搜索人脸...", false)
                
                // 这里可以根据实际需要扩展，比如：
                // 1. 启动真实的相机服务
                // 2. 连接到外部摄像头API
                // 3. 使用测试数据进行模拟
                
            } catch (e: Exception) {
                Log.e("MainPageViewModel", "启动后台人脸检测失败", e)
                sendChatMessage("启动人脸检测失败: ${e.message}", false)
            }
        }
    }
    
    /**
     * 停止后台人脸检测服务
     */
    fun stopBackgroundFaceDetection() {
        backgroundDetectionJob?.cancel()
        backgroundDetectionJob = null
        Log.i("MainPageViewModel", "🛑 后台人脸检测服务已停止")
    }
    
    /**
     * 模拟人脸检测数据（用于测试）
     */
    fun simulateFaceDetection(
        centerX: Float = 0.5f,
        centerY: Float = 0.5f,
        width: Float = 0.3f,
        height: Float = 0.4f,
        confidence: Float = 0.95f
    ) {
        viewModelScope.launch {
            try {
                // 创建模拟的检测结果
                val detectionResult = createMockVisionResult(centerX, centerY, width, height, confidence)
                
                Log.d("MainPageViewModel", "🎭 模拟人脸检测: centerX=$centerX, centerY=$centerY, confidence=$confidence")
                
                // 处理模拟检测结果
                handleVisionDetectionResult(detectionResult)
                
            } catch (e: Exception) {
                Log.e("MainPageViewModel", "模拟人脸检测失败", e)
            }
        }
    }
    
    /**
     * 创建模拟的视觉检测结果
     */
    private fun createMockVisionResult(
        centerX: Float,
        centerY: Float,
        width: Float, 
        height: Float,
        confidence: Float
    ): com.airobot.aivision.core.VisionResult {
        // 创建边界框
        val boundingBox = android.graphics.RectF(
            centerX - width/2,
            centerY - height/2,
            centerX + width/2,
            centerY + height/2
        )
        
        // 创建检测结果
        val detection = com.airobot.aivision.core.Detection(
            boundingBox = boundingBox,
            categories = listOf(
                com.airobot.aivision.core.Category(
                    label = "face",
                    score = confidence,
                    displayName = "face"
                )
            ),
            keyPoints = emptyList(),
            confidence = confidence
        )
        
        return com.airobot.aivision.core.VisionResult(
            detections = listOf(detection),
            inferenceTime = 50L,
            inputImageWidth = 1920,
            inputImageHeight = 1080
        )
    }

    /**
     * 启动智能交互模式
     * 显示惊喜表情并播放问候语音
     */
    fun startIntelligentInteractionMode() {
        viewModelScope.launch {
            try {
                Timber.tag("MainPageViewModel").d("🚀 启动智能交互模式")
                
                // 播放惊喜表情
                triggerAnimation(app.web.drjackycv.presentation.animation.RiveAnimationType.Surprise, app.web.drjackycv.presentation.animation.AnimationPriority.HIGH)
                
                // 延迟200ms后播放问候语音
                delay(200)
                
                // 播放问候语音
                voiceManager.speakText("你好啊，我看到你了")
                
                // 记录交互事件
                recordInteraction(
                    InteractionEvent(
                        type = InteractionType.SYSTEM,
                        description = "启动智能交互模式：显示惊喜表情并播放问候语音"
                    )
                )
            } catch (e: Exception) {
                Timber.e(e, "启动智能交互模式失败")
            }
        }
    }
    
    /**
     * 停止智能交互模式
     */
    fun stopIntelligentInteractionMode() {
        viewModelScope.launch {
            try {
                Timber.tag("MainPageViewModel").d("🛑 停止智能交互模式")
                
                // 停止语音播放
                try {
                    voiceManager.speakText("")
                } catch (e: Exception) {
                    Timber.e(e, "停止语音播放失败")
                }
                
                // 重置人脸追踪状态
                resetFaceTracking()
                
                // 记录交互事件
                recordInteraction(
                    InteractionEvent(
                        type = InteractionType.SYSTEM,
                        description = "停止智能交互模式"
                    )
                )
            } catch (e: Exception) {
                Timber.e(e, "停止智能交互模式失败")
            }
        }
    }
    
    /**
     * 启动人脸检测测试序列
     */
    fun startFaceDetectionTest(scenarios: List<Triple<Float, Float, String>>) {
        viewModelScope.launch {
            try {
                scenarios.forEach { (centerX, centerY, position) ->
                    sendChatMessage("🧪 测试模式: 模拟人脸在$position", false)
                    simulateFaceDetection(
                        centerX = centerX,
                        centerY = centerY,
                        confidence = 0.95f
                    )
                    delay(3000) // 等待3秒观察反应
                }
                sendChatMessage("✅ 智能交互测试完成", false)
            } catch (e: Exception) {
                Log.e("MainPageViewModel", "人脸检测测试失败", e)
            }
        }
    }

    /**
     * 处理人脸识别 - 保持向后兼容（旧版本接口）
     */
    fun handleFaceDetectionLegacy(faceInfo: String) {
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

    /**
     * 获取人脸检测统计信息
     */
    fun getFaceDetectionStats(): String {
        val state = _faceTrackingState.value
        return if (state.isTracking) {
            """
            人脸追踪状态: 
            - 检测到 ${state.faceCount} 个人脸
            - 追踪时长: ${state.trackingDuration / 1000}秒
            - 已问候: ${if (state.hasGreeted) "是" else "否"}
            - 位置偏移: ${state.facePosition?.let { 
                "(${String.format("%.2f", it.horizontalOffset)}, ${String.format("%.2f", it.verticalOffset)})"
            } ?: "未知"}
            """.trimIndent()
        } else {
            "当前未检测到人脸"
        }
    }

    /**
     * 手动重置人脸追踪状态
     */
    fun resetFaceTracking() {
        _faceTrackingState.value = FaceTrackingState()
        stopRobotMovement()
        Log.d("MainPageViewModel", "🔄 人脸追踪状态已重置")
        sendChatMessage("人脸追踪已重置", false)
    }

    /**
     * 测试人脸居中功能
     */
    fun testFaceCenteringFunction() {
        Log.d("MainPageViewModel", "🧪 开始测试人脸居中功能")
        
        viewModelScope.launch {
            try {
                sendChatMessage("开始测试人脸居中功能", false)
                
                // 模拟人脸在不同位置的场景
                val testScenarios = listOf(
                    "右侧" to 0.5f,    // 人脸在右侧
                    "左侧" to -0.5f,   // 人脸在左侧  
                    "居中" to 0.0f     // 人脸居中
                )
                
                for ((position, offset) in testScenarios) {
                    sendChatMessage("模拟人脸在${position}: 偏移$offset", false)
                    
                    // 创建模拟人脸位置
                    val mockFacePosition = FacePosition(
                        centerX = 320f + offset * 300f,
                        centerY = 240f,
                        width = 100f,
                        height = 120f,
                        confidence = 0.9f,
                        boundingBox = android.graphics.RectF(270f, 180f, 370f, 300f),
                        horizontalOffset = offset,
                        verticalOffset = 0f,
                        sizeRatio = 0.25f
                    )
                    
                    // 执行居中逻辑
                    performFaceCentering(mockFacePosition)
                    
                    // 等待2秒观察效果
                    delay(2000)
                    
                    // 停止移动
                    stopRobotMovement()
                    delay(1000)
                }
                
                sendChatMessage("✅ 人脸居中功能测试完成", false)
                triggerAnimation(RiveAnimationType.Satisfied, AnimationPriority.HIGH)
                
            } catch (e: Exception) {
                Log.e("MainPageViewModel", "人脸居中功能测试失败", e)
                sendChatMessage("测试失败: ${e.message}", false)
            }
        }
    }

    /**
     * 人脸居中后，小车向前移动一小段距离
     */
    private fun moveForwardSlightly() {
        viewModelScope.launch {
            try {
                Log.d("MainPageViewModel", "🚶 小车向前移动一小段距离")
                
                // 发送提示消息
                sendChatMessage("我看到你了，向你靠近一点", false)
                
                // 使用低速向前移动
                val forwardSpeed = 30f
                
                // 使用定时前进，移动0.5秒
                robotController.moveForwardTimed(500L, forwardSpeed)
                
                Log.d("MainPageViewModel", "✅ 小车向前移动完成")
                
                // 移动完成后触发满意表情
                triggerAnimation(RiveAnimationType.Satisfied, AnimationPriority.HIGH)
                
            } catch (e: Exception) {
                Log.e("MainPageViewModel", "❌ 小车向前移动失败", e)
            }
        }
    }
    
    // ============ 新增：视觉识别摄像头指令处理 ============
    
    /**
     * 检查是否是视觉识别摄像头指令
     */
    private fun isVisionCameraCommand(voiceInput: String): Boolean {
        val normalizedInput = voiceInput.lowercase().trim()
        
        val visionCameraTriggers = listOf(
            "打开摄像头",
            "开启摄像头",
            "启动摄像头",
            "你能看到我吗",
            "你看到我了吗",
            "看到我了吗",
            "能看到我吗",
            "看到",
            "看看我",
            "识别我",
            "检测人脸",
            "人脸识别",
            "开始识别",
            "视觉检测",
            "摄像头检测",
            "相机检测",
            "启动视觉",
            "开启视觉",
            "你看我",
            "看一下"
        )
        
        return visionCameraTriggers.any { trigger ->
            normalizedInput.contains(trigger.lowercase())
        }
    }
    
    /**
     * 处理视觉识别摄像头指令
     */
    private fun handleVisionCameraCommand(voiceInput: String) {
        viewModelScope.launch {
            try {
                Log.d("MainPageViewModel", "🎯 处理视觉识别摄像头指令: $voiceInput")
                
                // 记录交互事件
                recordInteraction(
                    InteractionEvent(
                        type = InteractionType.VOICE,
                        description = "语音唤醒摄像头: $voiceInput"
                    )
                )
                
                // 检查是否是问句
                val isQuestion = voiceInput.contains("吗") || voiceInput.contains("?") || voiceInput.contains("？")
                
                // 回应用户
                val responseMessage = if (isQuestion) {
                    "我现在启动摄像头来看看你"
                } else {
                    "好的，正在启动摄像头进行视觉识别"
                }
                
                sendChatMessage(responseMessage, false)
                
                // 触发惊喜表情
                triggerAnimation(RiveAnimationType.Surprise, AnimationPriority.HIGH)
                
                // 延迟500ms后启动摄像头
                delay(500)
                
                // 启动人脸检测
                startFaceDetection()
                
                // 延迟200ms后播放问候语音
                delay(200)
                
                // 播放问候语音
                voiceManager.speakText("我看到你了，你好")
                
                Log.d("MainPageViewModel", "✅ 视觉识别摄像头指令处理完成")
                
            } catch (e: Exception) {
                Log.e("MainPageViewModel", "❌ 处理视觉识别摄像头指令失败", e)
                sendChatMessage("摄像头启动失败: ${e.message}", false)
                triggerAnimation(RiveAnimationType.Panic, AnimationPriority.HIGH)
            }
        }
    }
} 