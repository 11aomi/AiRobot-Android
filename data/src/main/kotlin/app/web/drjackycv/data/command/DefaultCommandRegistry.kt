package app.web.drjackycv.data.command

import app.web.drjackycv.domain.command.*
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import java.util.concurrent.ConcurrentHashMap

/**
 * 默认指令注册表实现
 */
@Singleton
class DefaultCommandRegistry @Inject constructor(
    private val systemCommandHandler: SystemCommandHandler,
    private val volumeCommandHandler: VolumeCommandHandler,
    private val robotControlCommandHandler: RobotControlCommandHandler,
    private val cameraCommandHandler: CameraCommandHandler
) : CommandRegistry {
    
    private val commands = mutableListOf<Command>()
    private val handlers = ConcurrentHashMap<Class<*>, CommandHandler<*>>()
    
    init {
        // 自动注册所有基础指令
        registerDefaultCommands()
        registerDefaultHandlers()
    }
    
    override fun registerCommand(command: Command) {
        commands.removeAll { it.code == command.code } // 避免重复注册
        commands.add(command)
        Timber.d("注册指令: ${command.code.fullCode} - ${command.name}")
    }
    
    override fun <T : Command> registerHandler(commandClass: Class<T>, handler: CommandHandler<T>) {
        handlers[commandClass] = handler
        Timber.d("注册处理器: ${commandClass.simpleName}")
    }
    
    override fun findMatchingCommands(input: String, context: CommandContext?): List<Pair<Command, MatchResult>> {
        Timber.d("查找匹配指令，输入: '$input', 已注册指令数: ${commands.size}")
        
        val matches = commands.mapNotNull { command ->
            val result = command.matches(input, context)
//            Timber.d("测试指令 ${command.code.fullCode} (${command.name}): matched=${result.matched}, confidence=${result.confidence}")
            if (result.matched) {
                command to result
            } else null
        }.sortedByDescending { it.second.confidence }
        
        Timber.d("找到 ${matches.size} 个匹配指令")
        matches.forEach { (command, result) ->
            Timber.d("匹配: ${command.code.fullCode} - ${command.name}, 置信度: ${result.confidence}")
        }
        
        return matches
    }
    
    override fun getBestMatch(input: String, context: CommandContext?): Pair<Command, MatchResult>? {
        val bestMatch = findMatchingCommands(input, context).firstOrNull()
        if (bestMatch != null) {
            Timber.d("最佳匹配: ${bestMatch.first.code.fullCode} - ${bestMatch.first.name}")
        } else {
            Timber.d("没有找到匹配的指令")
        }
        return bestMatch
    }
    
    @Suppress("UNCHECKED_CAST")
    override fun <T : Command> getHandler(command: T): CommandHandler<T>? {
        return handlers[command::class.java] as? CommandHandler<T>
    }
    
    /**
     * 注册默认指令
     */
    private fun registerDefaultCommands() {
        // F01xx - 基础功能指令
        registerCommand(CameraCommand())
        registerCommand(VisionCameraCommand())
        registerCommand(StopVisionCameraCommand())
        
        // F02xx - 音量控制指令
        registerCommand(VolumeUpCommand())
        registerCommand(VolumeDownCommand())
        registerCommand(VolumeMuteCommand())
        registerCommand(VolumeUnMuteCommand())
        registerCommand(VolumeSetCommand())
        
        // F03xx - 系统控制指令
        // 亮度控制指令 (F0301-F0304)
        registerCommand(BrightnessUpCommand())
        registerCommand(BrightnessDownCommand())
        registerCommand(BrightnessSetCommand())
        registerCommand(AutoBrightnessCommand())
        // 其他系统控制指令
        registerCommand(WiFiControlCommand())
        registerCommand(BluetoothControlCommand())
        registerCommand(SilentModeCommand())
        registerCommand(AirplaneModeCommand())
        registerCommand(FlashlightCommand())
        registerCommand(AutoRotateCommand())
        registerCommand(MobileDataCommand())
        registerCommand(HotspotCommand())
        registerCommand(SystemRebootCommand())
        
        // F04xx - 小车控制指令
        registerCommand(RobotMoveForwardCommand())
        registerCommand(RobotMoveBackwardCommand())
        registerCommand(RobotTurnLeftCommand())
        registerCommand(RobotTurnRightCommand())
        registerCommand(RobotStopCommand())
        registerCommand(RobotHeadlightCommand())
        registerCommand(RobotStatusQueryCommand())
        registerCommand(RobotPatrolCommand())
        registerCommand(RobotReturnToChargeCommand())
        registerCommand(RobotFollowModeCommand())
        
        // G系列 - 交互性指令
        registerCommand(GreetingCommand())
        registerCommand(FarewellCommand())
        registerCommand(ThankYouCommand())
        
        // H系列 - 查询性指令
        registerCommand(TimeQueryCommand())
        registerCommand(WeatherQueryCommand())
        registerCommand(BatteryQueryCommand())
    }
    
    /**
     * 注册默认处理器
     */
    private fun registerDefaultHandlers() {
        val interactionHandler = InteractionCommandHandler()
        val queryHandler = QueryCommandHandler()
        
        // 基础功能指令处理器 (F01xx) - 使用专门的相机处理器
        handlers[CameraCommand::class.java] = cameraCommandHandler
        handlers[VisionCameraCommand::class.java] = cameraCommandHandler
        handlers[StopVisionCameraCommand::class.java] = cameraCommandHandler
        
        // 音量控制指令处理器 (F02xx) - 使用专门的音量处理器
        handlers[VolumeUpCommand::class.java] = volumeCommandHandler
        handlers[VolumeDownCommand::class.java] = volumeCommandHandler
        handlers[VolumeMuteCommand::class.java] = volumeCommandHandler
        handlers[VolumeUnMuteCommand::class.java] = volumeCommandHandler
        handlers[VolumeSetCommand::class.java] = volumeCommandHandler
        
        // 系统控制指令处理器 (F03xx) - 使用注入的systemCommandHandler
        // 亮度控制指令 (F0301-F0304)
        handlers[BrightnessUpCommand::class.java] = systemCommandHandler
        handlers[BrightnessDownCommand::class.java] = systemCommandHandler
        handlers[BrightnessSetCommand::class.java] = systemCommandHandler
        handlers[AutoBrightnessCommand::class.java] = systemCommandHandler
        // 其他系统控制指令
        handlers[WiFiControlCommand::class.java] = systemCommandHandler
        handlers[BluetoothControlCommand::class.java] = systemCommandHandler
        handlers[SilentModeCommand::class.java] = systemCommandHandler
        handlers[AirplaneModeCommand::class.java] = systemCommandHandler
        handlers[FlashlightCommand::class.java] = systemCommandHandler
        handlers[AutoRotateCommand::class.java] = systemCommandHandler
        handlers[MobileDataCommand::class.java] = systemCommandHandler
        handlers[HotspotCommand::class.java] = systemCommandHandler
        handlers[SystemRebootCommand::class.java] = systemCommandHandler
        
        // 小车控制指令处理器 (F04xx) - 使用注入的robotControlCommandHandler
        handlers[RobotMoveForwardCommand::class.java] = robotControlCommandHandler
        handlers[RobotMoveBackwardCommand::class.java] = robotControlCommandHandler
        handlers[RobotTurnLeftCommand::class.java] = robotControlCommandHandler
        handlers[RobotTurnRightCommand::class.java] = robotControlCommandHandler
        handlers[RobotStopCommand::class.java] = robotControlCommandHandler
        handlers[RobotHeadlightCommand::class.java] = robotControlCommandHandler
        handlers[RobotStatusQueryCommand::class.java] = robotControlCommandHandler
        handlers[RobotPatrolCommand::class.java] = robotControlCommandHandler
        handlers[RobotReturnToChargeCommand::class.java] = robotControlCommandHandler
        handlers[RobotFollowModeCommand::class.java] = robotControlCommandHandler
        
        // 交互指令处理器
        handlers[GreetingCommand::class.java] = interactionHandler
        handlers[FarewellCommand::class.java] = interactionHandler
        handlers[ThankYouCommand::class.java] = interactionHandler
        
        // 查询指令处理器
        handlers[TimeQueryCommand::class.java] = queryHandler
        handlers[WeatherQueryCommand::class.java] = queryHandler
        handlers[BatteryQueryCommand::class.java] = queryHandler
    }
}



/**
 * 交互指令处理器
 */
class InteractionCommandHandler : CommandHandler<Command> {
    
    override suspend fun handle(command: Command, input: String, context: CommandContext): CommandResult {
        return when (command.code.fullCode) {
            "G0101" -> handleGreetingCommand(command, input, context)
            "G0102" -> handleFarewellCommand(command, input, context)
            "G0103" -> handleThankYouCommand(command, input, context)
            else -> CommandResult(false, "未知的交互指令: ${command.code.fullCode}")
        }
    }
    
    override fun canHandle(command: Command): Boolean {
        return command.code.category == CommandCategory.INTERACTION
    }
    
    private suspend fun handleGreetingCommand(command: Command, input: String, context: CommandContext): CommandResult {
        val responses = listOf(
            "你好！我是小宝，很高兴为您服务！",
            "您好！有什么可以帮助您的吗？",
            "你好！今天过得怎么样？"
        )
        return CommandResult(
            success = true,
            response = responses.random(),
            shouldSpeak = true,
            nextAction = NextAction.ContinueListening
        )
    }
    
    private suspend fun handleFarewellCommand(command: Command, input: String, context: CommandContext): CommandResult {
        val responses = listOf(
            "再见！期待下次为您服务！",
            "拜拜！有需要随时叫我哦！",
            "再见！祝您生活愉快！"
        )
        return CommandResult(
            success = true,
            response = responses.random(),
            shouldSpeak = true,
            nextAction = NextAction.EndConversation
        )
    }
    
    private suspend fun handleThankYouCommand(command: Command, input: String, context: CommandContext): CommandResult {
        val responses = listOf(
            "不客气！很高兴能帮助您！",
            "不用谢！这是我应该做的！",
            "我的荣幸！还有其他需要帮助的吗？"
        )
        return CommandResult(
            success = true,
            response = responses.random(),
            shouldSpeak = true,
            nextAction = NextAction.ContinueListening
        )
    }
}

/**
 * 查询指令处理器
 */
class QueryCommandHandler : CommandHandler<Command> {
    
    override suspend fun handle(command: Command, input: String, context: CommandContext): CommandResult {
        return when (command.code.fullCode) {
            "H0101" -> handleTimeQuery(command, input, context)
            "H0102" -> handleWeatherQuery(command, input, context)
            "H0103" -> handleBatteryQuery(command, input, context)
            else -> CommandResult(false, "未知的查询指令: ${command.code.fullCode}")
        }
    }
    
    override fun canHandle(command: Command): Boolean {
        return command.code.category == CommandCategory.QUERY
    }
    
    private suspend fun handleTimeQuery(command: Command, input: String, context: CommandContext): CommandResult {
        val currentTime = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date())
        return CommandResult(
            success = true,
            response = "现在时间是 $currentTime",
            shouldSpeak = true,
            nextAction = NextAction.ContinueListening
        )
    }
    
    private suspend fun handleWeatherQuery(command: Command, input: String, context: CommandContext): CommandResult {
        // 这里可以集成真实的天气API
        val responses = listOf(
            "今天天气晴朗，温度25度",
            "今天多云，温度22度，适合出行",
            "今天有小雨，记得带伞哦",
            "今天天气不错，温度宜人"
        )
        return CommandResult(
            success = true,
            response = responses.random(),
            shouldSpeak = true,
            nextAction = NextAction.ContinueListening
        )
    }
    
    private suspend fun handleBatteryQuery(command: Command, input: String, context: CommandContext): CommandResult {
        // 这里可以集成真实的电量查询
        val batteryLevel = (50..95).random() // 模拟电量
        val needDetail = context.systemState["needDetail"] as? Boolean ?: false
        
        val response = if (needDetail) {
            "当前电量 $batteryLevel%，预计还能使用 ${(batteryLevel * 0.1).toInt()} 小时"
        } else {
            "当前电量 $batteryLevel%"
        }
        
        return CommandResult(
            success = true,
            response = response,
            shouldSpeak = true,
            nextAction = NextAction.ContinueListening
        )
    }
} 