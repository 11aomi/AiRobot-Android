package app.web.drjackycv.domain.command

/**
 * 基础指令抽象类
 */
abstract class BaseCommand : Command {
    override fun matches(input: String, context: CommandContext?): MatchResult {
        val normalizedInput = input.lowercase().trim()
        
        // 检查触发词匹配
        val triggerMatch = triggerPatterns.any { pattern ->
            val matches = normalizedInput.contains(pattern.lowercase())
            // 添加调试日志
            // Timber.d("检查触发词 '$pattern' 是否匹配 '$normalizedInput': $matches")
            matches
        }
        
        if (!triggerMatch) {
            return MatchResult(false, 0.0f)
        }
        
        // 计算置信度
        val confidence = getConfidence(normalizedInput, context)
        val threshold = 0.2f // 降低阈值，提高匹配成功率
        return MatchResult(
            matched = confidence > threshold,
            confidence = confidence,
            extractedParams = extractParameters(normalizedInput)
        )
    }
    
    override fun getConfidence(input: String, context: CommandContext?): Float {
        val normalizedInput = input.lowercase().trim()
        var confidence = 0.0f
        
        // 触发词匹配得分
        val triggerScore = triggerPatterns.maxOfOrNull { pattern ->
            if (normalizedInput.contains(pattern.lowercase())) {
                pattern.length.toFloat() / normalizedInput.length
            } else 0.0f
        } ?: 0.0f
        
        confidence += triggerScore * 0.6f
        
        // 上下文关键词得分
        val contextScore = contextKeywords.count { keyword ->
            normalizedInput.contains(keyword.lowercase())
        }.toFloat() / maxOf(contextKeywords.size, 1)
        
        confidence += contextScore * 0.4f
        
        return confidence.coerceIn(0.0f, 1.0f)
    }
    
    /**
     * 从输入中提取参数
     */
    protected open fun extractParameters(input: String): Map<String, Any> = emptyMap()
}

// ===================== F系列 - 功能性指令 =====================

/**
 * F0109 - 相机控制指令
 */
class CameraCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0109")
    override val name = "相机控制"
    override val description = "控制设备相机进行拍照等操作"
    override val triggerPatterns = listOf("拍照", "照相", "打开相机", "拍摄")
    override val contextKeywords = listOf("相机", "摄像头", "照片")
    override val requiredPermissions = listOf("android.permission.CAMERA")
}

/**
 * F0110 - 视觉识别摄像头指令
 */
class VisionCameraCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0110")
    override val name = "视觉识别摄像头"
    override val description = "启动摄像头进行人脸识别和视觉检测"
    override val triggerPatterns = listOf(
        "打开摄像头",
        "开启摄像头",
        "启动摄像头",
        "你能看到我吗",
        "你能看见我吗",
        "看见我吗",
        "看见我了吗",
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
    override val contextKeywords = listOf("摄像头", "相机", "视觉", "识别", "检测", "人脸", "看到", "看见")
    override val requiredPermissions = listOf("android.permission.CAMERA")
    
    override fun extractParameters(input: String): Map<String, Any> {
        val detectionType = when {
            input.contains("人脸") -> "face"
            input.contains("手势") -> "gesture"
            input.contains("物体") -> "object"
            else -> "face" // 默认为人脸识别
        }
        
        val isQuestion = input.contains("吗") || input.contains("?") || input.contains("？")
        
        return mapOf(
            "detectionType" to detectionType,
            "isQuestion" to isQuestion
        )
    }
}

/**
 * F0111 - 关闭视觉识别指令
 */
class StopVisionCameraCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0111")
    override val name = "关闭视觉识别"
    override val description = "关闭摄像头和视觉检测功能"
    override val triggerPatterns = listOf(
        "关闭摄像头",
        "停止摄像头",
        "关闭视觉",
        "停止视觉",
        "关闭识别",
        "停止识别",
        "关闭检测",
        "停止检测",
        "关闭人脸识别",
        "停止人脸识别",
        "关闭视觉检测",
        "停止视觉检测",
        "关闭相机",
        "停止相机",
        "不要看了",
        "别看我了",
        "不用看了",
        "可以了",
        "够了",
        "停止监控",
        "关闭监控",
        "停止观察",
        "关闭观察"
    )
    override val contextKeywords = listOf("关闭", "停止", "摄像头", "相机", "视觉", "识别", "检测", "监控", "观察")
    override val requiredPermissions = emptyList<String>()
    
    override fun extractParameters(input: String): Map<String, Any> {
        val stopType = when {
            input.contains("人脸") -> "face"
            input.contains("手势") -> "gesture"
            input.contains("物体") -> "object"
            else -> "all" // 默认关闭所有检测
        }
        
        val isImmediate = input.contains("立即") || input.contains("马上") || input.contains("现在")
        
        return mapOf(
            "stopType" to stopType,
            "isImmediate" to isImmediate
        )
    }
}

/**
 * F0201 - 音量调大指令
 */
class VolumeUpCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0201")
    override val name = "音量调大"
    override val description = "提高设备音量"
    override val triggerPatterns = listOf("音量调大", "声音大一点", "音量+")
    override val contextKeywords = listOf("音量", "声音", "大声")
    override val requiredPermissions = emptyList<String>()
}

/**
 * F0202 - 音量调小指令
 */
class VolumeDownCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0202")
    override val name = "音量调小"
    override val description = "降低设备音量"
    override val triggerPatterns = listOf("音量调小", "声音小一点", "音量-")
    override val contextKeywords = listOf("音量", "声音", "小声")
    override val requiredPermissions = emptyList<String>()
}

/**
 * F0203 - 静音指令
 */
class VolumeMuteCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0203")
    override val name = "静音"
    override val description = "静音设备"
    override val triggerPatterns = listOf("静音", "静音模式", "静音开关")
    override val contextKeywords = listOf("静音", "静音模式", "静音开关")
    override val requiredPermissions = emptyList<String>()
}

class VolumeUnMuteCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0204")
    override val name = "取消静音"
    override val description = "取消设备静音"
    override val triggerPatterns = listOf("取消静音", "解除静音", "声音开")
    override val contextKeywords = listOf("取消静音", "解除静音", "声音开")
    override val requiredPermissions = emptyList<String>()}

/**
 * F0204 - 设置音量指令
 */
class VolumeSetCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0205")
    override val name = "设置音量"
    override val description = "设置设备音量到指定级别"
    override val triggerPatterns = listOf("音量设为", "声音调到", "设置音量", "音量设置为", "设置音量为")
    override val contextKeywords = listOf("音量", "声音", "设置")
    override val requiredPermissions = emptyList<String>()

    override fun extractParameters(input: String): Map<String, Any> {
        val regex = """(\d+)""".toRegex()
        val volumeLevel = regex.find(input)?.value?.toIntOrNull() ?: 50
        return mapOf("volumeLevel" to volumeLevel.coerceIn(0, 100))
    }
}

// ===================== G系列 - 交互性指令 =====================

/**
 * G0101 - 问候指令
 */
class GreetingCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.INTERACTION, "0101")
    override val name = "基础问候"
    override val description = "处理用户的问候语"
    override val triggerPatterns = listOf("你好", "您好", "hi", "hello")
    override val contextKeywords = listOf("问候", "打招呼")
    override val requiredPermissions = emptyList<String>()
}

/**
 * G0102 - 结束交互指令
 */
class FarewellCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.INTERACTION, "0102")
    override val name = "结束交互"
    override val description = "处理用户的告别语"
    override val triggerPatterns = listOf("再见", "拜拜", "goodbye", "bye")
    override val contextKeywords = listOf("告别", "结束", "离开")
    override val requiredPermissions = emptyList<String>()
}

/**
 * G0103 - 感谢回应指令
 */
class ThankYouCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.INTERACTION, "0103")
    override val name = "感谢回应"
    override val description = "回应用户的感谢"
    override val triggerPatterns = listOf("谢谢", "感谢", "thank you", "thanks")
    override val contextKeywords = listOf("感谢", "谢意")
    override val requiredPermissions = emptyList<String>()
}

// ===================== H系列 - 查询性指令 =====================

/**
 * H0101 - 时间查询指令
 */
class TimeQueryCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.QUERY, "0101")
    override val name = "时间查询"
    override val description = "查询当前时间"
    override val triggerPatterns = listOf("几点了", "现在时间", "当前时间")
    override val contextKeywords = listOf("时间", "几点", "钟点")
    override val requiredPermissions = emptyList<String>()
}

/**
 * H0102 - 天气查询指令
 */
class WeatherQueryCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.QUERY, "0102")
    override val name = "天气查询"
    override val description = "查询天气信息"
    override val triggerPatterns = listOf("今天天气", "天气怎么样", "下雨吗")
    override val contextKeywords = listOf("天气", "温度", "雨", "晴", "阴")
    override val requiredPermissions = emptyList<String>()
}

/**
 * H0103 - 电量查询指令
 */
class BatteryQueryCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.QUERY, "0103")
    override val name = "电量查询"
    override val description = "查询设备电量"
    override val triggerPatterns = listOf("电量还有多少", "还能用多久", "电池电量")
    override val contextKeywords = listOf("电量", "电池", "耗电")
    override val requiredPermissions = emptyList<String>()
    
    override fun extractParameters(input: String): Map<String, Any> {
        // 可以提取额外参数，比如是否需要详细信息
        val needDetail = input.contains("详细") || input.contains("具体")
        return mapOf("needDetail" to needDetail)
    }
} 