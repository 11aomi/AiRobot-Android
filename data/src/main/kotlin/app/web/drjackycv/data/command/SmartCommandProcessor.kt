package app.web.drjackycv.data.command

import app.web.drjackycv.domain.command.*
import app.web.drjackycv.domain.voice.CommandProcessor
import app.web.drjackycv.domain.voice.VoiceCommand
import app.web.drjackycv.domain.voice.VoiceResponse
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 智能指令处理器 - 集成新的指令系统
 * 这个类作为新旧系统的桥梁，逐步迁移到新的指令系统
 */
@Singleton
class SmartCommandProcessor @Inject constructor(
    private val commandSystem: CommandSystem,
    private val legacyProcessor: app.web.drjackycv.data.voice.SimpleCommandProcessor
) : CommandProcessor {

    override fun parseCommand(text: String): VoiceCommand {
        // 首先尝试使用新的指令系统
        try {
            Timber.d("SmartCommandProcessor开始解析: $text")
            val context = CommandContext()
            val bestMatch = (commandSystem as? DefaultCommandSystem)?.registry?.getBestMatch(text, context)
            
            if (bestMatch != null && bestMatch.second.matched) {
                val command = bestMatch.first
                Timber.d("新指令系统匹配成功: ${command.code.fullCode} - ${command.name}, 置信度: ${bestMatch.second.confidence}")
                
                // 根据指令类型返回相应的VoiceCommand
                return when (command.code.category) {
                    CommandCategory.QUERY -> {
                        when (command.code.id) {
                            "0101" -> VoiceCommand.TimeQuery(text)
                            "0102" -> VoiceCommand.WeatherQuery(text)
                            else -> VoiceCommand.SimpleQuery(text)
                        }
                    }
                    CommandCategory.INTERACTION -> {
                        Timber.d("识别为交互指令: ${command.code.fullCode}")
                        VoiceCommand.SimpleQuery(text)
                    }
                    CommandCategory.FUNCTION -> {
                        Timber.d("识别为功能指令: ${command.code.fullCode}")
                        // 小车控制指令使用VehicleControl类型
                        when {
                            command.code.id.startsWith("04") -> {
                                Timber.d("识别为小车控制指令: ${command.code.fullCode}")
                                VoiceCommand.VehicleControl(text)
                            }
                            command.code.id == "0110" -> {
                                Timber.d("识别为视觉摄像头指令: ${command.code.fullCode}")
                                VoiceCommand.VehicleControl(text) // 视觉摄像头也归为VehicleControl
                            }
                            else -> VoiceCommand.Unknown(text)
                        }
                    }
                }
            } else {
                Timber.d("新指令系统匹配失败，bestMatch=$bestMatch")
            }
        } catch (e: Exception) {
            Timber.e(e, "新指令系统解析失败，回退到旧系统")
        }
        
        // 回退到原有的简单处理器
        Timber.d("回退到SimpleCommandProcessor处理: $text")
        return legacyProcessor.parseCommand(text)
    }

    override suspend fun processCommand(command: VoiceCommand): VoiceResponse {
        // 首先尝试使用新的指令系统处理
        try {
            Timber.d("SmartCommandProcessor开始处理: ${command::class.simpleName}")
            val context = CommandContext()
            val result = commandSystem.processInput(command.getCommandText(), context)
            
            Timber.d("新指令系统处理结果: success=${result.success}, response=${result.response}")
            
            if (result.success) {
                Timber.d("新指令系统处理成功: ${result.response}")
                
                // 处理NextAction
                result.nextAction?.let { nextAction ->
                    handleNextAction(nextAction, command.getCommandText())
                }
                
                return VoiceResponse(
                    text = result.response,
                    shouldSpeak = result.shouldSpeak
                )
            } else {
                Timber.w("新指令系统处理失败，回退到旧系统")
            }
        } catch (e: Exception) {
            Timber.e(e, "新指令系统处理异常，回退到旧系统")
        }
        
        // 回退到原有的处理器
        Timber.d("使用SimpleCommandProcessor处理: ${command::class.simpleName}")
        return legacyProcessor.processCommand(command)
    }
    
    /**
     * 从VoiceCommand中提取文本
     */
    private fun VoiceCommand.getCommandText(): String {
        return when (this) {
            is VoiceCommand.SimpleQuery -> this.text
            is VoiceCommand.TimeQuery -> this.text
            is VoiceCommand.WeatherQuery -> this.text
            is VoiceCommand.VehicleControl -> this.text
            is VoiceCommand.Unknown -> this.text
        }
    }

    /**
     * 处理NextAction
     */
    private fun handleNextAction(nextAction: NextAction, originalCommand: String) {
        try {
            Timber.d("处理NextAction: $nextAction")
            
            when (nextAction) {
                is NextAction.ExecuteFunction -> {
                    handleExecuteFunction(nextAction, originalCommand)
                }
                is NextAction.ContinueListening -> {
                    Timber.d("继续监听语音")
                }
                is NextAction.EndConversation -> {
                    Timber.d("结束对话")
                }
                is NextAction.SwitchMode -> {
                    Timber.d("切换模式: ${nextAction.mode}")
                }
                is NextAction.None -> {
                    Timber.d("无需额外动作")
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "处理NextAction失败")
        }
    }

    /**
     * 处理ExecuteFunction类型的NextAction
     */
    private fun handleExecuteFunction(action: NextAction.ExecuteFunction, originalCommand: String) {
        try {
            Timber.d("执行函数: ${action.function}, 参数: ${action.params}")
            
            when (action.function) {
                "startVisionDetection" -> {
                    val detectionType = action.params["detectionType"] as? String ?: "face"
                    Timber.d("启动视觉检测: $detectionType")
                    // 这里可以通过事件总线或回调通知MainPageViewModel启动视觉检测
                    // 或者直接通过依赖注入获取相关服务
                }
                "startPatrol" -> {
                    val duration = action.params["duration"] as? Long ?: 30000L
                    val speed = action.params["speed"] as? Float ?: 0.5f
                    Timber.d("启动巡逻: 时长=${duration}ms, 速度=$speed")
                    // 启动巡逻逻辑
                }
                "returnToCharge" -> {
                    val urgency = action.params["urgency"] as? String ?: "normal"
                    Timber.d("返回充电: 紧急程度=$urgency")
                    // 返回充电逻辑
                }
                "startFollowMode" -> {
                    val followDistance = action.params["followDistance"] as? Float ?: 1.0f
                    val followSpeed = action.params["followSpeed"] as? Float ?: 0.5f
                    Timber.d("启动跟随模式: 距离=${followDistance}米, 速度=$followSpeed")
                    // 启动跟随模式逻辑
                }
                "camera" -> {
                    val cameraAction = action.params["action"] as? String ?: "open"
                    Timber.d("相机控制: $cameraAction")
                    // 相机控制逻辑
                }
                else -> {
                    Timber.w("未知的执行函数: ${action.function}")
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "执行函数失败: ${action.function}")
        }
    }
}

/**
 * 默认指令系统实现
 */
@Singleton
class DefaultCommandSystem @Inject constructor(
    val registry: CommandRegistry
) : CommandSystem {

    override suspend fun processInput(input: String, context: CommandContext?): CommandResult {
        val actualContext = context ?: CommandContext()
        
        try {
            // 查找最佳匹配指令
            val bestMatch = registry.getBestMatch(input, actualContext)
                ?: return CommandResult(
                    success = false,
                    response = "未识别的指令",
                    shouldSpeak = false
                )
            
            val (command, matchResult) = bestMatch
            
            Timber.d("匹配到指令: ${command.code.fullCode} - ${command.name}, 置信度: ${matchResult.confidence}")
            
            // 获取对应的处理器
            val handler = registry.getHandler(command)
                ?: return CommandResult(
                    success = false,
                    response = "找不到指令处理器",
                    shouldSpeak = false
                )
            
            // 执行指令处理
            return handler.handle(command, input, actualContext)
            
        } catch (e: Exception) {
            Timber.e(e, "指令处理异常")
            return CommandResult(
                success = false,
                response = "指令处理失败: ${e.message}",
                shouldSpeak = true
            )
        }
    }

    override fun getAvailableCommands(): List<Command> {
        return try {
            // 这里应该从注册表获取所有已注册的指令
            // 为了简化示例，返回一个基本列表
            listOf(
                TimeQueryCommand(),
                WeatherQueryCommand(),
                BatteryQueryCommand(),
                GreetingCommand(),
                FarewellCommand(),
                ThankYouCommand(),
                CameraCommand(),
                VisionCameraCommand(),
                VolumeUpCommand(),
                VolumeDownCommand(),
                // 小车控制指令
                RobotMoveForwardCommand(),
                RobotMoveBackwardCommand(),
                RobotTurnLeftCommand(),
                RobotTurnRightCommand(),
                RobotStopCommand(),
                RobotHeadlightCommand(),
                RobotStatusQueryCommand(),
                RobotPatrolCommand(),
                RobotReturnToChargeCommand(),
                RobotFollowModeCommand()
            )
        } catch (e: Exception) {
            Timber.e(e, "获取可用指令失败")
            emptyList()
        }
    }

    override fun getCommandHelp(commandCode: String): String? {
        return try {
            val code = CommandCode.parse(commandCode) ?: return null
            val commands = getAvailableCommands()
            val command = commands.find { it.code == code }
            
            command?.let {
                buildString {
                    appendLine("指令: ${it.code.fullCode} - ${it.name}")
                    appendLine("描述: ${it.description}")
                    appendLine("触发词: ${it.triggerPatterns.joinToString(", ")}")
                    if (it.contextKeywords.isNotEmpty()) {
                        appendLine("相关词汇: ${it.contextKeywords.joinToString(", ")}")
                    }
                    if (it.requiredPermissions.isNotEmpty()) {
                        appendLine("所需权限: ${it.requiredPermissions.joinToString(", ")}")
                    }
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "获取指令帮助失败")
            null
        }
    }
} 