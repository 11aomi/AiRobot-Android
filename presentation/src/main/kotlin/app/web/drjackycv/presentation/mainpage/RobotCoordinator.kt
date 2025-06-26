package app.web.drjackycv.presentation.mainpage

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

// 机器人协调器状态
data class RobotCoordinatorState(
    val isActive: Boolean = true,
    val currentMode: RobotMode = RobotMode.NORMAL,
    val batteryLevel: Int = 100,
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val lastInteractionTime: Long = 0L,
    val errorMessage: String? = null,
    val isProcessingCommand: Boolean = false,
    val currentTask: String? = null,
    val recentInteractions: List<InteractionEvent> = emptyList()
)

// 机器人命令
sealed class RobotCommand {
    object MoveForward : RobotCommand()
    object MoveBackward : RobotCommand()
    object TurnLeft : RobotCommand()
    object TurnRight : RobotCommand()
    object Stop : RobotCommand()
    object ToggleHeadlight : RobotCommand()
    data class SwitchMode(val mode: RobotMode) : RobotCommand()
    data class SendChatMessage(val message: String, val isFromUser: Boolean) : RobotCommand()
    data class TriggerAnimation(val trigger: String) : RobotCommand()
}

// 协调器接口
interface IRobotCoordinator {
    val state: StateFlow<RobotCoordinatorState>
    
    fun executeCommand(command: RobotCommand)
    fun recordInteraction(event: InteractionEvent)
    fun updateConnectionStatus(status: ConnectionStatus)
    fun clearError()
    fun getRobotStatusSummary(): String
}

/**
 * 机器人协调器 - 负责协调各个模块之间的交互
 * 不依赖ViewModel，可以被ViewModel安全注入
 */
@Singleton
class RobotCoordinator @Inject constructor() : IRobotCoordinator {
    
    private val _state = MutableStateFlow(RobotCoordinatorState())
    override val state: StateFlow<RobotCoordinatorState> = _state.asStateFlow()
    
    // 执行机器人命令
    override fun executeCommand(command: RobotCommand) {
        _state.value = _state.value.copy(isProcessingCommand = true)
        
        when (command) {
            is RobotCommand.MoveForward -> {
                _state.value = _state.value.copy(currentTask = "前进移动")
                // 这里只是更新状态，具体的执行由ViewModel处理
            }
            is RobotCommand.MoveBackward -> {
                _state.value = _state.value.copy(currentTask = "后退移动")
            }
            is RobotCommand.TurnLeft -> {
                _state.value = _state.value.copy(currentTask = "左转")
            }
            is RobotCommand.TurnRight -> {
                _state.value = _state.value.copy(currentTask = "右转")
            }
            is RobotCommand.Stop -> {
                _state.value = _state.value.copy(currentTask = "停止移动")
            }
            is RobotCommand.ToggleHeadlight -> {
                _state.value = _state.value.copy(currentTask = "控制头灯")
            }
            is RobotCommand.SwitchMode -> {
                _state.value = _state.value.copy(
                    currentMode = command.mode,
                    currentTask = "切换到${command.mode}模式"
                )
            }
            is RobotCommand.SendChatMessage -> {
                // 聊天消息处理
                _state.value = _state.value.copy(currentTask = "处理消息")
            }
            is RobotCommand.TriggerAnimation -> {
                _state.value = _state.value.copy(currentTask = "播放动画")
                Log.d(">>>>> RobotCoordinator", "触发动画: $command")
            }
        }
        
        recordInteraction(
            InteractionEvent(
                type = InteractionType.SYSTEM,
                description = "执行命令: ${command::class.simpleName}",
                triggerSource = "coordinator"
            )
        )
    }
    
    // 记录交互事件
    override fun recordInteraction(event: InteractionEvent) {
        val currentInteractions = _state.value.recentInteractions
        val newInteractions = (currentInteractions + event).takeLast(10) // 只保留最近10个交互
        
        _state.value = _state.value.copy(
            recentInteractions = newInteractions,
            lastInteractionTime = event.timestamp
        )
    }
    
    // 更新连接状态
    override fun updateConnectionStatus(status: ConnectionStatus) {
        _state.value = _state.value.copy(connectionStatus = status)
    }
    
    // 清除错误状态
    override fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }
    
    // 获取机器人状态摘要
    override fun getRobotStatusSummary(): String {
        val state = _state.value
        return "模式: ${state.currentMode}, 状态: ${if (state.isActive) "活跃" else "空闲"}, " +
                "连接: ${state.connectionStatus}, 电量: ${state.batteryLevel}%"
    }
    
    // 分析语音命令并返回对应的机器人命令
    fun analyzeVoiceCommand(voiceInput: String): RobotCommand? {
        val command = voiceInput.lowercase()
        
        return when {
            command.contains("前进") || command.contains("向前") -> RobotCommand.MoveForward
            command.contains("后退") || command.contains("向后") -> RobotCommand.MoveBackward
            command.contains("左转") -> RobotCommand.TurnLeft
            command.contains("右转") -> RobotCommand.TurnRight
            command.contains("停止") -> RobotCommand.Stop
            command.contains("开灯") || command.contains("头灯") -> RobotCommand.ToggleHeadlight
            command.contains("睡眠") -> RobotCommand.SwitchMode(RobotMode.SLEEP)
            command.contains("漫游") -> RobotCommand.SwitchMode(RobotMode.ROAM)
            command.contains("守护") -> RobotCommand.SwitchMode(RobotMode.GUARD)
            command.contains("正常") -> RobotCommand.SwitchMode(RobotMode.NORMAL)
            else -> null
        }
    }
    
    // 完成任务处理
    fun completeCurrentTask() {
        _state.value = _state.value.copy(
            isProcessingCommand = false,
            currentTask = null
        )
    }
    
    // 更新电池电量
    fun updateBatteryLevel(level: Int) {
        _state.value = _state.value.copy(batteryLevel = level.coerceIn(0, 100))
    }
    
    // 设置错误消息
    fun setError(message: String) {
        _state.value = _state.value.copy(errorMessage = message)
    }
} 