package app.web.drjackycv.data.voice

import app.web.drjackycv.domain.controller.RobotController
import app.web.drjackycv.domain.voice.CommandProcessor
import app.web.drjackycv.domain.voice.VoiceCommand
import app.web.drjackycv.domain.voice.VoiceResponse
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class SimpleCommandProcessor @Inject constructor(
    private val robotController: RobotController
) : CommandProcessor {

    companion object {
        private const val TAG = "CommandProcessor"
    }

    override fun parseCommand(text: String): VoiceCommand {
        val normalizedText = text.lowercase().trim()
        
        return when {
            isVehicleControlCommand(normalizedText) -> VoiceCommand.VehicleControl(text)
            isTimeQuery(normalizedText) -> VoiceCommand.TimeQuery(text)
            isWeatherQuery(normalizedText) -> VoiceCommand.WeatherQuery(text)
            isSimpleQuery(normalizedText) -> VoiceCommand.SimpleQuery(text)
            else -> VoiceCommand.Unknown(text)
        }
    }

    override suspend fun processCommand(command: VoiceCommand): VoiceResponse {
        Timber.d("处理命令: ${command::class.simpleName}")
        
        return when (command) {
            is VoiceCommand.VehicleControl -> processVehicleControlCommand(command)
            is VoiceCommand.TimeQuery -> processTimeQuery(command)
            is VoiceCommand.WeatherQuery -> processWeatherQuery(command)
            is VoiceCommand.SimpleQuery -> processSimpleQuery(command)
            is VoiceCommand.Unknown -> processUnknownCommand(command)
        }
    }
    
    /**
     * 检测是否为车辆控制命令
     */
    private fun isVehicleControlCommand(text: String): Boolean {
        val controlKeywords = setOf(
            // 运动控制
            "前进", "后退", "左转", "右转", "停止", "停车", "刹车",
            "向前", "向后", "向左", "向右", "倒车", "直行",
            "开", "走", "跑", "动", "移动", "行驶",
            // 设备控制
            "头灯", "大灯", "灯光", "照明", "转向灯", "指示灯",
            "开灯", "关灯", "打开", "关闭",
            // 状态查询
            "状态", "电量", "电池", "距离", "声纳", "速度", "轮速",
            "情况", "怎么样", "如何"
        )
        return controlKeywords.any { text.contains(it) }
    }

    private fun isTimeQuery(text: String): Boolean {
        val timeKeywords = setOf("时间", "几点", "现在", "时刻", "钟", "点钟")
        return timeKeywords.any { text.contains(it) }
    }

    private fun isWeatherQuery(text: String): Boolean {
        val weatherKeywords = setOf("天气", "温度", "气温", "下雨", "晴天", "阴天", "多云")
        return weatherKeywords.any { text.contains(it) }
    }

    private fun isSimpleQuery(text: String): Boolean {
        val simpleKeywords = setOf(
            "你好", "您好", "谢谢", "再见", "拜拜", 
            "你是谁", "介绍", "帮助", "功能", "能做什么"
        )
        return simpleKeywords.any { text.contains(it) }
    }
    
    /**
     * 处理车辆控制命令
     */
    private suspend fun processVehicleControlCommand(command: VoiceCommand.VehicleControl): VoiceResponse {
        val text = command.text.lowercase().trim()
        
        return try {
            // 检查连接状态
            if (!robotController.isConnected()) {
                return VoiceResponse("小车还没有连接，请先连接小车", true)
            }
            
            val response = when {
                // 前进命令
                text.contains("前进") || text.contains("向前") || text.contains("直行") -> {
                    val speed = extractSpeed(text) ?: 0.5f
                    val result = robotController.moveForward(speed)
                    if (result.isSuccess) "好的，小车开始前进" else "前进命令执行失败"
                }
                
                // 后退命令
                text.contains("后退") || text.contains("向后") || text.contains("倒车") -> {
                    val speed = extractSpeed(text) ?: 0.5f
                    val result = robotController.moveBackward(speed)
                    if (result.isSuccess) "好的，小车开始后退" else "后退命令执行失败"
                }
                
                // 左转命令
                text.contains("左转") || text.contains("向左") -> {
                    val speed = extractSpeed(text) ?: 0.5f
                    val result = robotController.turnLeft(speed)
                    if (result.isSuccess) "好的，小车开始左转" else "左转命令执行失败"
                }
                
                // 右转命令
                text.contains("右转") || text.contains("向右") -> {
                    val speed = extractSpeed(text) ?: 0.5f
                    val result = robotController.turnRight(speed)
                    if (result.isSuccess) "好的，小车开始右转" else "右转命令执行失败"
                }
                
                // 停止命令
                text.contains("停止") || text.contains("停车") || text.contains("刹车") -> {
                    val result = robotController.stop()
                    if (result.isSuccess) "好的，小车已停止" else "停止命令执行失败"
                }
                
                // 头灯控制
                text.contains("开灯") || text.contains("打开") && text.contains("头灯") -> {
                    val result = robotController.setHeadlight(true)
                    if (result.isSuccess) "好的，头灯已打开" else "头灯开启失败"
                }
                
                text.contains("关灯") || text.contains("关闭") && text.contains("头灯") -> {
                    val result = robotController.setHeadlight(false)
                    if (result.isSuccess) "好的，头灯已关闭" else "头灯关闭失败"
                }
                
                // 转向灯控制
                text.contains("左转向灯") || text.contains("左指示灯") -> {
                    val result = robotController.setIndicator("left")
                    if (result.isSuccess) "好的，左转向灯已开启" else "左转向灯控制失败"
                }
                
                text.contains("右转向灯") || text.contains("右指示灯") -> {
                    val result = robotController.setIndicator("right")
                    if (result.isSuccess) "好的，右转向灯已开启" else "右转向灯控制失败"
                }
                
                text.contains("关闭转向灯") || text.contains("关闭指示灯") -> {
                    val result = robotController.setIndicator("off")
                    if (result.isSuccess) "好的，转向灯已关闭" else "转向灯关闭失败"
                }
                
                // 状态查询
                text.contains("状态") || text.contains("情况") || text.contains("怎么样") -> {
                    val statusResult = robotController.getCurrentStatus()
                    if (statusResult.isSuccess) {
                        val status = statusResult.getOrNull()!!
                        buildString {
                            append("小车状态：")
                            status.battery?.let { battery ->
                                append("电量${battery.getPercentage()}%")
                            }
                            status.sonar?.let { sonar ->
                                append("，前方距离${sonar.distance}厘米")
                            }
                            status.wheelSpeed?.let { wheelSpeed ->
                                append("，左轮速度${wheelSpeed.leftSpeed}，右轮速度${wheelSpeed.rightSpeed}")
                            }
                            if (isEmpty()) append("状态正常")
                        }
                    } else {
                        "状态查询失败"
                    }
                }
                
                text.contains("电量") || text.contains("电池") -> {
                    robotController.requestBatteryStatus()
                    val statusResult = robotController.getCurrentStatus()
                    if (statusResult.isSuccess) {
                        statusResult.getOrNull()?.battery?.let { battery ->
                            "当前电量${battery.getPercentage()}%，电压${battery.voltage}伏"
                        } ?: "电量信息暂不可用"
                    } else {
                        "电量查询失败"
                    }
                }
                
                text.contains("距离") || text.contains("声纳") -> {
                    robotController.requestSonarData()
                    val statusResult = robotController.getCurrentStatus()
                    if (statusResult.isSuccess) {
                        statusResult.getOrNull()?.sonar?.let { sonar ->
                            "前方距离${sonar.distance}厘米"
                        } ?: "距离信息暂不可用"
                    } else {
                        "距离查询失败"
                    }
                }
                
                text.contains("速度") || text.contains("轮速") -> {
                    robotController.requestWheelSpeed()
                    val statusResult = robotController.getCurrentStatus()
                    if (statusResult.isSuccess) {
                        statusResult.getOrNull()?.wheelSpeed?.let { wheelSpeed ->
                            "当前左轮速度${wheelSpeed.leftSpeed}，右轮速度${wheelSpeed.rightSpeed}"
                        } ?: "轮速信息暂不可用"
                    } else {
                        "轮速查询失败"
                    }
                }
                
                else -> {
                    "抱歉，我不能理解这个车辆控制命令"
                }
            }
            
            Timber.d("车辆控制命令执行结果: $response")
            VoiceResponse(text = response, shouldSpeak = true)
            
        } catch (e: Exception) {
            Timber.e(e, "车辆控制命令执行异常: ${e.message}")
            VoiceResponse(text = "车辆控制命令执行失败: ${e.message}", shouldSpeak = true)
        }
    }
    
    /**
     * 从文本中提取速度值
     */
    private fun extractSpeed(text: String): Float? {
        try {
            // 查找数字模式
            val numberRegex = Regex("\\d+(\\.\\d+)?")
            val matches = numberRegex.findAll(text)
            
            for (match in matches) {
                val number = match.value.toFloatOrNull()
                if (number != null) {
                    // 根据数字大小判断是百分比还是速度值
                    return when {
                        number <= 1.0f -> number // 已经是0-1范围
                        number <= 10.0f -> number / 10.0f // 1-10转换为0.1-1.0
                        number <= 100.0f -> number / 100.0f // 百分比转换
                        else -> 1.0f // 超过100的当作最大速度
                    }
                }
            }
            
            // 查找速度关键词
            return when {
                text.contains("慢") || text.contains("缓慢") -> 0.3f
                text.contains("中") || text.contains("正常") -> 0.5f
                text.contains("快") || text.contains("迅速") -> 0.8f
                text.contains("最快") || text.contains("全速") -> 1.0f
                else -> null
            }
        } catch (e: Exception) {
            Timber.e(e, "提取速度值失败: ${e.message}")
            return null
        }
    }

    private suspend fun processTimeQuery(command: VoiceCommand.TimeQuery): VoiceResponse {
        return try {
            val currentTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            val response = "现在时间是 $currentTime"
            Timber.d("时间查询结果: $response")
            VoiceResponse(text = response, shouldSpeak = true)
        } catch (e: Exception) {
            Timber.e(e, "处理时间查询失败")
            VoiceResponse(text = "抱歉，获取时间失败", shouldSpeak = true)
        }
    }

    private suspend fun processWeatherQuery(command: VoiceCommand.WeatherQuery): VoiceResponse {
        // 这里可以集成真实的天气API
        val responses = listOf(
            "今天天气晴朗，温度25度",
            "今天多云，温度22度，适合出行",
            "今天有小雨，记得带伞",
            "今天天气不错，温度适宜"
        )
        val response = responses.random()
        Timber.d("天气查询结果: $response")
        return VoiceResponse(text = response, shouldSpeak = true)
    }

    private suspend fun processSimpleQuery(command: VoiceCommand.SimpleQuery): VoiceResponse {
        val text = command.text.lowercase()
        
        val response = when {
            text.contains("你好") || text.contains("您好") -> {
                "你好！我是小宝，您的语音助手和小车控制员，有什么可以帮助您的吗？"
            }
            text.contains("谢谢") -> {
                "不客气，很高兴能帮助您！"
            }
            text.contains("再见") || text.contains("拜拜") -> {
                "再见！有需要随时叫我哦！"
            }
            text.contains("你是谁") -> {
                "我是小宝，您的专属语音助手，可以帮您控制小车"
            }
            text.contains("介绍") || text.contains("功能") || text.contains("能做什么") -> {
                "我可以为您查询时间、天气，还可以控制小车前进、后退、转向、开关灯等"
            }
            text.contains("帮助") -> {
                "您可以问我时间、天气，或者对我说前进、后退、左转、右转、停止等控制小车"
            }
            else -> {
                getRandomResponse()
            }
        }
        
        Timber.d("简单查询结果: $response")
        return VoiceResponse(text = response, shouldSpeak = true)
    }

    private suspend fun processUnknownCommand(command: VoiceCommand.Unknown): VoiceResponse {
        // 对于未知命令，返回特殊标记，表示需要转发到LLM
        Timber.d("未知命令，转发到LLM: ${command.text}")
        return VoiceResponse(text = VoiceResponse.FORWARD_TO_LLM, shouldSpeak = false)
    }

    private fun getRandomResponse(): String {
        val responses = listOf(
            "我明白了",
            "好的",
            "了解",
            "是的",
            "我在听",
            "请继续"
        )
        return responses.random()
    }
} 