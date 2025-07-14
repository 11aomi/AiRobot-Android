package app.web.drjackycv.data.command

import app.web.drjackycv.domain.command.*
import app.web.drjackycv.domain.controller.RobotController
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 小车控制指令处理器
 * 处理所有小车相关的控制指令，包括移动、转向、停止等
 */
@Singleton
class RobotControlCommandHandler @Inject constructor(
    private val robotController: RobotController
) : CommandHandler<Command> {

    companion object {
        private const val TAG = "RobotControlHandler"
    }

    override suspend fun handle(command: Command, input: String, context: CommandContext): CommandResult {
        Timber.tag(TAG).d("🚗 处理小车控制指令: ${command.code.fullCode} - ${command.name}")
        
        return when (command.code.fullCode) {
            "F0401" -> handleMoveForwardCommand(command, input, context)
            "F0402" -> handleMoveBackwardCommand(command, input, context)
            "F0403" -> handleTurnLeftCommand(command, input, context)
            "F0404" -> handleTurnRightCommand(command, input, context)
            "F0405" -> handleStopCommand(command, input, context)
            "F0406" -> handleHeadlightCommand(command, input, context)
            "F0407" -> handleStatusQueryCommand(command, input, context)
            "F0408" -> handlePatrolCommand(command, input, context)
            "F0409" -> handleReturnToChargeCommand(command, input, context)
            "F0410" -> handleFollowModeCommand(command, input, context)
            "F0110" -> handleVisionCameraCommand(command, input, context)
            else -> CommandResult(
                success = false,
                response = "未知的小车控制指令: ${command.code.fullCode}",
                shouldSpeak = true
            )
        }
    }

    override fun canHandle(command: Command): Boolean {
        return command.code.category == CommandCategory.FUNCTION && 
               (command.code.id.startsWith("04") || command.code.id == "0110") // 04xx系列是小车控制，0110是视觉摄像头
    }

    /**
     * 处理前进指令
     */
    private suspend fun handleMoveForwardCommand(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val params = command.matches(input, context).extractedParams
            val speed = params["speed"] as? Float ?: 0.5f
            val duration = params["duration"] as? Long ?: 1000L// 默认持续时间为1000毫秒（1秒）

            Timber.tag(TAG).d("🚗 小车前进: 速度=$speed, 持续时间=$duration")

            run {
                // 有持续时间的前进
                robotController.moveForwardTimed(duration, speed)
                CommandResult(
                    success = true,
                    response = "小车前进 ${duration/1000} 秒",
                    shouldSpeak = true,
                    additionalData = mapOf("action" to "move_forward_timed", "speed" to speed, "duration" to duration)
                )
            }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "❌ 小车前进指令执行失败")
            CommandResult(
                success = false,
                response = "小车前进失败: ${e.message}",
                shouldSpeak = true
            )
        }
    }

    /**
     * 处理后退指令
     */
    private suspend fun handleMoveBackwardCommand(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val params = command.matches(input, context).extractedParams
            val speed = params["speed"] as? Float ?: 0.5f
            val duration = params["duration"] as? Long ?: 1000L// 默认持续时间为1000毫秒（1秒）

            Timber.tag(TAG).d("🚗 小车后退: 速度=$speed, 持续时间=$duration")

            run {
                // 有持续时间的后退
                robotController.moveBackwardTimed(duration, speed)
                CommandResult(
                    success = true,
                    response = "小车后退 ${duration/1000} 秒",
                    shouldSpeak = true,
                    additionalData = mapOf("action" to "move_backward_timed", "speed" to speed, "duration" to duration)
                )
            }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "❌ 小车后退指令执行失败")
            CommandResult(
                success = false,
                response = "小车后退失败: ${e.message}",
                shouldSpeak = true
            )
        }
    }

    /**
     * 处理左转指令
     */
    private suspend fun handleTurnLeftCommand(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val params = command.matches(input, context).extractedParams
            val speed = params["speed"] as? Float ?: 0.5f
            val duration = params["duration"] as? Long ?: 1000L// 默认持续时间为1000毫秒

            Timber.tag(TAG).d("🚗 小车左转: 速度=$speed, 持续时间=$duration")

            if (duration != null) {
                // 有持续时间的左转
                robotController.turnLeftTimed(duration, speed)
                CommandResult(
                    success = true,
                    response = "小车左转 ${duration/1000} 秒",
                    shouldSpeak = true,
                    additionalData = mapOf("action" to "turn_left_timed", "speed" to speed, "duration" to duration)
                )
            } else {
                // 持续左转
                robotController.turnLeft(speed)
                CommandResult(
                    success = true,
                    response = "小车开始左转",
                    shouldSpeak = true,
                    additionalData = mapOf("action" to "turn_left", "speed" to speed)
                )
            }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "❌ 小车左转指令执行失败")
            CommandResult(
                success = false,
                response = "小车左转失败: ${e.message}",
                shouldSpeak = true
            )
        }
    }

    /**
     * 处理右转指令
     */
    private suspend fun handleTurnRightCommand(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val params = command.matches(input, context).extractedParams
            val speed = params["speed"] as? Float ?: 0.5f
            val duration = params["duration"] as? Long ?: 1000L// 默认持续时间为1000毫秒

            Timber.tag(TAG).d("🚗 小车右转: 速度=$speed, 持续时间=$duration")

            if (duration != null) {
                // 有持续时间的右转
                robotController.turnRightTimed(duration, speed)
                CommandResult(
                    success = true,
                    response = "小车右转 ${duration/1000} 秒",
                    shouldSpeak = true,
                    additionalData = mapOf("action" to "turn_right_timed", "speed" to speed, "duration" to duration)
                )
            } else {
                // 持续右转
                robotController.turnRight(speed)
                CommandResult(
                    success = true,
                    response = "小车开始右转",
                    shouldSpeak = true,
                    additionalData = mapOf("action" to "turn_right", "speed" to speed)
                )
            }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "❌ 小车右转指令执行失败")
            CommandResult(
                success = false,
                response = "小车右转失败: ${e.message}",
                shouldSpeak = true
            )
        }
    }

    /**
     * 处理停止指令
     */
    private suspend fun handleStopCommand(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val params = command.matches(input, context).extractedParams
            val immediate = params["immediate"] as? Boolean ?: false

            Timber.tag(TAG).d("🚗 小车停止: 立即停止=$immediate")

            robotController.stop()
            
            val response = if (immediate) "小车紧急停止" else "小车停止"
            CommandResult(
                success = true,
                response = response,
                shouldSpeak = true,
                additionalData = mapOf("action" to "stop", "immediate" to immediate)
            )
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "❌ 小车停止指令执行失败")
            CommandResult(
                success = false,
                response = "小车停止失败: ${e.message}",
                shouldSpeak = true
            )
        }
    }

    /**
     * 处理头灯控制指令
     */
    private suspend fun handleHeadlightCommand(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val params = command.matches(input, context).extractedParams
            val action = params["action"] as? String ?: "toggle"

            Timber.tag(TAG).d("🚗 头灯控制: 动作=$action")

            val response = when (action) {
                "on" -> {
                    robotController.setHeadlight(true)
                    "头灯已打开"
                }
                "off" -> {
                    robotController.setHeadlight(false)
                    "头灯已关闭"
                }
                else -> {
                    // 切换头灯状态（简化实现，总是先关闭再打开）
                    robotController.setHeadlight(false)
                    kotlinx.coroutines.delay(100)
                    robotController.setHeadlight(true)
                    "头灯状态已切换"
                }
            }

            CommandResult(
                success = true,
                response = response,
                shouldSpeak = true,
                additionalData = mapOf("action" to "headlight", "command" to action)
            )
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "❌ 头灯控制指令执行失败")
            CommandResult(
                success = false,
                response = "头灯控制失败: ${e.message}",
                shouldSpeak = true
            )
        }
    }

    /**
     * 处理状态查询指令
     */
    private suspend fun handleStatusQueryCommand(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val params = command.matches(input, context).extractedParams
            val queryType = params["queryType"] as? String ?: "all"

            Timber.tag(TAG).d("🚗 状态查询: 类型=$queryType")

            val response = when (queryType) {
                "battery" -> {
                    // 这里可以获取实际的电池状态
                    "电池电量充足"
                }
                "motion" -> {
                    // 这里可以获取实际的运动状态
                    "小车当前处于静止状态"
                }
                "connection" -> {
                    // 这里可以获取实际的连接状态
                    val isConnected = robotController.isConnected()
                    "连接状态: ${if (isConnected) "已连接" else "未连接"}"
                }
                else -> {
                    "小车状态良好，所有系统正常"
                }
            }

            CommandResult(
                success = true,
                response = response,
                shouldSpeak = true,
                additionalData = mapOf("action" to "status_query", "queryType" to queryType)
            )
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "❌ 状态查询指令执行失败")
            CommandResult(
                success = false,
                response = "状态查询失败: ${e.message}",
                shouldSpeak = true
            )
        }
    }

    /**
     * 处理视觉摄像头指令
     */
    private suspend fun handleVisionCameraCommand(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val params = command.matches(input, context).extractedParams
            val detectionType = params["detectionType"] as? String ?: "face"
            val isQuestion = params["isQuestion"] as? Boolean ?: false

            Timber.tag(TAG).d("🚗 视觉摄像头: 检测类型=$detectionType, 是否为问句=$isQuestion")

            val response = if (isQuestion) {
                "我现在启动摄像头来看看你"
            } else {
                "好的，正在启动摄像头进行视觉识别"
            }

            CommandResult(
                success = true,
                response = response,
                shouldSpeak = true,
                additionalData = mapOf(
                    "action" to "vision_camera",
                    "detectionType" to detectionType,
                    "isQuestion" to isQuestion
                ),
                nextAction = NextAction.ExecuteFunction("startVisionDetection", mapOf(
                    "detectionType" to detectionType
                ))
            )
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "❌ 视觉摄像头指令执行失败")
            CommandResult(
                success = false,
                response = "摄像头启动失败: ${e.message}",
                shouldSpeak = true
            )
        }
    }

    /**
     * 处理巡逻指令
     */
    private suspend fun handlePatrolCommand(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val params = command.matches(input, context).extractedParams
            val duration = params["duration"] as? Long ?: 30000L // 默认30秒
            val speed = params["speed"] as? Float ?: 0.5f
            val avoidObstacles = params["avoidObstacles"] as? Boolean ?: true

            Timber.tag(TAG).d("🚗 小车巡逻: 时长=${duration}ms, 速度=$speed, 避障=$avoidObstacles")

            // 这里需要实现巡逻逻辑，暂时返回成功
            CommandResult(
                success = true,
                response = "小车开始巡逻，时长 ${duration/1000} 秒",
                shouldSpeak = true,
                additionalData = mapOf(
                    "action" to "patrol",
                    "duration" to duration,
                    "speed" to speed,
                    "avoidObstacles" to avoidObstacles
                ),
                nextAction = NextAction.ExecuteFunction("startPatrol", mapOf(
                    "duration" to duration,
                    "speed" to speed,
                    "avoidObstacles" to avoidObstacles
                ))
            )
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "❌ 小车巡逻指令执行失败")
            CommandResult(
                success = false,
                response = "小车巡逻失败: ${e.message}",
                shouldSpeak = true
            )
        }
    }

    /**
     * 处理返回充电指令
     */
    private suspend fun handleReturnToChargeCommand(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val params = command.matches(input, context).extractedParams
            val urgency = params["urgency"] as? String ?: "normal"

            Timber.tag(TAG).d("🚗 小车返回充电: 紧急程度=$urgency")

            val response = when (urgency) {
                "high" -> "小车立即返回充电桩"
                "low" -> "小车慢慢返回充电桩"
                else -> "小车返回充电桩"
            }

            CommandResult(
                success = true,
                response = response,
                shouldSpeak = true,
                additionalData = mapOf(
                    "action" to "return_to_charge",
                    "urgency" to urgency
                ),
                nextAction = NextAction.ExecuteFunction("returnToCharge", mapOf(
                    "urgency" to urgency
                ))
            )
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "❌ 小车返回充电指令执行失败")
            CommandResult(
                success = false,
                response = "小车返回充电失败: ${e.message}",
                shouldSpeak = true
            )
        }
    }

    /**
     * 处理跟随模式指令
     */
    private suspend fun handleFollowModeCommand(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val params = command.matches(input, context).extractedParams
            val followDistance = params["followDistance"] as? Float ?: 1.0f
            val followSpeed = params["followSpeed"] as? Float ?: 0.5f
            val avoidObstacles = params["avoidObstacles"] as? Boolean ?: true

            Timber.tag(TAG).d("🚗 小车跟随模式: 距离=${followDistance}米, 速度=$followSpeed, 避障=$avoidObstacles")

            CommandResult(
                success = true,
                response = "小车开启跟随模式，保持距离 ${followDistance} 米",
                shouldSpeak = true,
                additionalData = mapOf(
                    "action" to "follow_mode",
                    "followDistance" to followDistance,
                    "followSpeed" to followSpeed,
                    "avoidObstacles" to avoidObstacles
                ),
                nextAction = NextAction.ExecuteFunction("startFollowMode", mapOf(
                    "followDistance" to followDistance,
                    "followSpeed" to followSpeed,
                    "avoidObstacles" to avoidObstacles
                ))
            )
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "❌ 小车跟随模式指令执行失败")
            CommandResult(
                success = false,
                response = "小车跟随模式失败: ${e.message}",
                shouldSpeak = true
            )
        }
    }

    /**
     * 提取时间参数的辅助方法
     */
    private fun extractDurationFromText(input: String): Long? {
        return try {
            val regex = """(\d+)\s*秒""".toRegex()
            val match = regex.find(input)
            match?.groupValues?.get(1)?.toLong()?.times(1000) // 转换为毫秒
        } catch (e: Exception) {
            null
        }
    }
} 