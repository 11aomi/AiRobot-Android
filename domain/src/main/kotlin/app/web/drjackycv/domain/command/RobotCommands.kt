package app.web.drjackycv.domain.command

/**
 * R系列 - 机器人控制指令
 */

/**
 * R0101 - 小车前进指令
 */
class RobotMoveForwardCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0401")
    override val name = "小车前进"
    override val description = "控制小车向前移动"
    override val triggerPatterns = listOf(
        "前进", "向前", "往前走", "前进一点", "向前移动", 
        "小车前进", "机器人前进", "走向前面", "前面走"
    )
    override val contextKeywords = listOf("前进", "向前", "移动", "小车", "机器人")
    override val requiredPermissions = emptyList<String>()
    
    override fun extractParameters(input: String): Map<String, Any> {
        // 提取速度参数
        val speed = when {
            input.contains("快一点") || input.contains("快速") -> 0.8f
            input.contains("慢一点") || input.contains("慢速") -> 0.3f
            input.contains("正常") -> 0.5f
            else -> 0.5f // 默认速度
        }
        
        // 提取持续时间（可选）
        val duration = extractDurationFromText(input)
        
        return mapOf(
            "speed" to speed,
            "duration" to duration
        )
    }
}

/**
 * R0102 - 小车后退指令
 */
class RobotMoveBackwardCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0402")
    override val name = "小车后退"
    override val description = "控制小车向后移动"
    override val triggerPatterns = listOf(
        "后退", "向后", "往后走", "后退一点", "向后移动",
        "小车后退", "机器人后退", "倒车", "退后"
    )
    override val contextKeywords = listOf("后退", "向后", "倒车", "小车", "机器人")
    override val requiredPermissions = emptyList<String>()
    
    override fun extractParameters(input: String): Map<String, Any> {
        val speed = when {
            input.contains("快一点") || input.contains("快速") -> 0.8f
            input.contains("慢一点") || input.contains("慢速") -> 0.3f
            input.contains("正常") -> 0.5f
            else -> 0.5f
        }
        
        val duration = extractDurationFromText(input)
        
        return mapOf(
            "speed" to speed,
            "duration" to duration
        )
    }
}

/**
 * R0103 - 小车左转指令
 */
class RobotTurnLeftCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0403")
    override val name = "小车左转"
    override val description = "控制小车向左转"
    override val triggerPatterns = listOf(
        "左转", "向左转", "往左转", "左拐", "向左",
        "小车左转", "机器人左转", "转到左边"
    )
    override val contextKeywords = listOf("左转", "向左", "转弯", "小车", "机器人")
    override val requiredPermissions = emptyList<String>()
    
    override fun extractParameters(input: String): Map<String, Any> {
        val speed = when {
            input.contains("快转") || input.contains("急转") -> 0.8f
            input.contains("慢转") || input.contains("轻转") -> 0.3f
            else -> 0.5f
        }
        
        val duration = extractDurationFromText(input)
        
        return mapOf(
            "speed" to speed,
            "duration" to duration
        )
    }
}

/**
 * R0104 - 小车右转指令
 */
class RobotTurnRightCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0404")
    override val name = "小车右转"
    override val description = "控制小车向右转"
    override val triggerPatterns = listOf(
        "右转", "向右转", "往右转", "右拐", "向右",
        "小车右转", "机器人右转", "转到右边"
    )
    override val contextKeywords = listOf("右转", "向右", "转弯", "小车", "机器人")
    override val requiredPermissions = emptyList<String>()
    
    override fun extractParameters(input: String): Map<String, Any> {
        val speed = when {
            input.contains("快转") || input.contains("急转") -> 0.8f
            input.contains("慢转") || input.contains("轻转") -> 0.3f
            else -> 0.5f
        }
        
        val duration = extractDurationFromText(input)
        
        return mapOf(
            "speed" to speed,
            "duration" to duration
        )
    }
}

/**
 * R0105 - 小车停止指令
 */
class RobotStopCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0405")
    override val name = "小车停止"
    override val description = "停止小车运动"
    override val triggerPatterns = listOf(
        "停止", "停下", "不要动", "停车", "暂停",
        "小车停止", "机器人停止", "别动了", "停下来"
    )
    override val contextKeywords = listOf("停止", "停下", "暂停", "小车", "机器人")
    override val requiredPermissions = emptyList<String>()
    
    override fun extractParameters(input: String): Map<String, Any> {
        val immediate = input.contains("立即") || input.contains("马上") || input.contains("紧急")
        return mapOf("immediate" to immediate)
    }
}

/**
 * R0106 - 头灯控制指令
 */
class RobotHeadlightCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0406")
    override val name = "头灯控制"
    override val description = "控制小车头灯开关"
    override val triggerPatterns = listOf(
        "开灯", "关灯", "打开头灯", "关闭头灯", "头灯",
        "开启头灯", "小车开灯", "机器人开灯", "照明"
    )
    override val contextKeywords = listOf("头灯", "灯光", "照明", "小车", "机器人")
    override val requiredPermissions = emptyList<String>()
    
    override fun extractParameters(input: String): Map<String, Any> {
        val action = when {
            input.contains("开") || input.contains("打开") || input.contains("启动") -> "on"
            input.contains("关") || input.contains("关闭") || input.contains("关掉") -> "off"
            else -> "toggle"
        }
        return mapOf("action" to action)
    }
}

/**
 * R0107 - 小车状态查询指令
 */
class RobotStatusQueryCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0407")
    override val name = "小车状态查询"
    override val description = "查询小车当前状态"
    override val triggerPatterns = listOf(
        "状态", "小车状态", "机器人状态", "当前状态", "怎么样了",
        "电池状态", "电量多少", "速度多少", "在干什么"
    )
    override val contextKeywords = listOf("状态", "电池", "速度", "小车", "机器人")
    override val requiredPermissions = emptyList<String>()
    
    override fun extractParameters(input: String): Map<String, Any> {
        val queryType = when {
            input.contains("电池") || input.contains("电量") -> "battery"
            input.contains("速度") || input.contains("运动") -> "motion"
            input.contains("距离") || input.contains("声纳") -> "sonar"
            input.contains("连接") || input.contains("通信") -> "connection"
            else -> "all"
        }
        return mapOf("queryType" to queryType)
    }
}

/**
 * R0108 - 小车巡逻指令
 */
class RobotPatrolCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0408")
    override val name = "小车巡逻"
    override val description = "让小车自动巡逻"
    override val triggerPatterns = listOf(
        "巡逻", "自动巡逻", "开始巡逻", "patrol", "自动移动",
        "四处走走", "随便走走", "自己走", "自动行走"
    )
    override val contextKeywords = listOf("巡逻", "自动", "移动", "小车", "机器人")
    override val requiredPermissions = emptyList<String>()
    
    override fun extractParameters(input: String): Map<String, Any> {
        val duration = extractDurationFromText(input)
        val speed = when {
            input.contains("快一点") -> 0.7f
            input.contains("慢一点") -> 0.3f
            else -> 0.5f
        }
        
        return mapOf(
            "duration" to duration,
            "speed" to speed,
            "avoidObstacles" to true // 默认开启避障
        )
    }
}

/**
 * R0109 - 返回充电指令
 */
class RobotReturnToChargeCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0409")
    override val name = "返回充电"
    override val description = "让小车返回充电桩"
    override val triggerPatterns = listOf(
        "回家", "回充电桩", "去充电", "返回充电", "回基站",
        "电量不足", "需要充电", "回去充电"
    )
    override val contextKeywords = listOf("充电", "回家", "基站", "小车", "机器人")
    override val requiredPermissions = emptyList<String>()
    
    override fun extractParameters(input: String): Map<String, Any> {
        val urgency = when {
            input.contains("紧急") || input.contains("马上") -> "high"
            input.contains("慢慢") || input.contains("不急") -> "low"
            else -> "normal"
        }
        return mapOf("urgency" to urgency)
    }
}

/**
 * R0110 - 跟随模式指令
 */
class RobotFollowModeCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0410")
    override val name = "跟随模式"
    override val description = "开启小车跟随模式"
    override val triggerPatterns = listOf(
        "跟着我", "跟随我", "follow me", "跟随模式", "一起走",
        "跟我走", "别走丢了", "跟上我"
    )
    override val contextKeywords = listOf("跟随", "跟着", "一起", "小车", "机器人")
    override val requiredPermissions = emptyList<String>()
    
    override fun extractParameters(input: String): Map<String, Any> {
        val distance = when {
            input.contains("近一点") || input.contains("紧一点") -> 0.5f // 0.5米
            input.contains("远一点") || input.contains("松一点") -> 2.0f // 2米
            else -> 1.0f // 默认1米
        }
        
        val speed = when {
            input.contains("快一点") -> 0.7f
            input.contains("慢一点") -> 0.3f
            else -> 0.5f
        }
        
        return mapOf(
            "followDistance" to distance,
            "followSpeed" to speed,
            "avoidObstacles" to true
        )
    }
}

/**
 * 辅助函数：从文本中提取持续时间
 * 支持格式："3秒"、"5分钟"、"两秒"、"一会儿"等
 */
private fun extractDurationFromText(input: String): Long {
    return when {
        input.contains("一会儿") || input.contains("一下") -> 1000L // 1秒
        input.contains("很久") || input.contains("长时间") -> 5000L // 5秒
        else -> {
            // 中文数字映射
            val chineseNumbers = mapOf(
                "一" to 1L, "二" to 2L, "三" to 3L, "四" to 4L, "五" to 5L,
                "六" to 6L, "七" to 7L, "八" to 8L, "九" to 9L, "十" to 10L,
                "两" to 2L, "半" to 1L // 半秒按1秒算
            )
            
            // 先尝试中文数字+单位
            for ((chinese, number) in chineseNumbers) {
                when {
                    input.contains("${chinese}秒") -> return number * 1000L
                    input.contains("${chinese}分钟") -> return number * 60000L
                }
            }
            
            // 再尝试阿拉伯数字+单位
            val secondsRegex = """(\d+)秒""".toRegex()
            val minutesRegex = """(\d+)分钟""".toRegex()
            
            secondsRegex.find(input)?.groupValues?.get(1)?.toLongOrNull()?.times(1000L)
                ?: minutesRegex.find(input)?.groupValues?.get(1)?.toLongOrNull()?.times(60000L)
                ?: 0L // 默认无限制时间
        }
    }
} 