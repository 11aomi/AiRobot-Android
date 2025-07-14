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
    override val triggerPatterns = listOf("音量调大", "声音大一点", "音量+", "音量调大一点", "音量调大一些")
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
    override val triggerPatterns = listOf("音量调小", "声音小一点", "音量-", "音量调小一点", "音量调小一些")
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
 * F0205 - 设置音量指令
 */
class VolumeSetCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0205")
    override val name = "设置音量"
    override val description = "设置设备音量到指定级别"
    override val triggerPatterns = listOf("音量设为", "声音调到", "设置音量", "音量设置为", "设置音量为", "音量调为", "音量调到")
    override val contextKeywords = listOf("音量", "声音", "设置")
    override val requiredPermissions = emptyList<String>()

    override fun extractParameters(input: String): Map<String, Any> {
        val regex = """(\d+)""".toRegex()
        val volumeLevel = regex.find(input)?.value?.toIntOrNull() ?: 50
        return mapOf("volumeLevel" to volumeLevel.coerceIn(0, 100))
    }
}

/**
 * F0301 - 屏幕亮度调高指令
 */
class BrightnessUpCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0301")
    override val name = "屏幕亮度调高"
    override val description = "提高设备屏幕亮度"
    override val triggerPatterns = listOf(
        "亮度调高",
        "屏幕亮一点",
        "亮度+",
        "亮度调高一点",
        "亮度调高一些",
        "屏幕调亮",
        "调亮屏幕",
        "增加亮度",
        "提高亮度",
        "屏幕更亮",
        "亮度增加",
        "调高亮度"
    )
    override val contextKeywords = listOf("亮度", "屏幕", "亮", "调高", "增加")
    override val requiredPermissions = listOf("android.permission.WRITE_SETTINGS")
    
    override fun extractParameters(input: String): Map<String, Any> {
        val increaseAmount = when {
            input.contains("一点") || input.contains("一些") -> 20
            input.contains("很多") || input.contains("大幅") -> 50
            else -> 30 // 默认增加30%
        }
        
        val isImmediate = input.contains("立即") || input.contains("马上") || input.contains("现在")
        
        return mapOf(
            "increaseAmount" to increaseAmount,
            "isImmediate" to isImmediate
        )
    }
}

/**
 * F0302 - 屏幕亮度调低指令
 */
class BrightnessDownCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0302")
    override val name = "屏幕亮度调低"
    override val description = "降低设备屏幕亮度"
    override val triggerPatterns = listOf(
        "亮度调低",
        "屏幕暗一点",
        "亮度-",
        "亮度调低一点",
        "亮度调低一些",
        "屏幕调暗",
        "调暗屏幕",
        "减少亮度",
        "降低亮度",
        "屏幕更暗",
        "亮度减少",
        "调低亮度",
        "暗一点",
        "暗一些"
    )
    override val contextKeywords = listOf("亮度", "屏幕", "暗", "调低", "减少")
    override val requiredPermissions = listOf("android.permission.WRITE_SETTINGS")
    
    override fun extractParameters(input: String): Map<String, Any> {
        val decreaseAmount = when {
            input.contains("一点") || input.contains("一些") -> 20
            input.contains("很多") || input.contains("大幅") -> 50
            else -> 30 // 默认减少30%
        }
        
        val isImmediate = input.contains("立即") || input.contains("马上") || input.contains("现在")
        
        return mapOf(
            "decreaseAmount" to decreaseAmount,
            "isImmediate" to isImmediate
        )
    }
}

/**
 * F0303 - 设置屏幕亮度指令
 */
class BrightnessSetCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0303")
    override val name = "设置屏幕亮度"
    override val description = "设置设备屏幕亮度到指定级别"
    override val triggerPatterns = listOf(
        "亮度设为",
        "屏幕亮度设为",
        "设置亮度",
        "亮度设置为",
        "设置亮度为",
        "亮度调为",
        "亮度调到",
        "屏幕亮度调到",
        "屏幕亮度调为",
        "亮度调到百分之",
        "屏幕亮度调到百分之",
        "亮度设为百分之",
        "屏幕亮度设为百分之",
        "设置亮度为百分之",
        "亮度设置为百分之"
    )
    override val contextKeywords = listOf("亮度", "屏幕", "设置")
    override val requiredPermissions = listOf("android.permission.WRITE_SETTINGS")

    override fun extractParameters(input: String): Map<String, Any> {
        // 优先匹配“百分之”表达式
        val percentArabic = """百分之(\d+)""".toRegex().find(input)?.groupValues?.get(1)?.toIntOrNull()
        if (percentArabic != null) {
            return mapOf("brightnessLevel" to percentArabic.coerceIn(0, 100))
        }
        // 匹配“百分之”+中文数字
        val percentChinese = """百分之([一二三四五六七八九十百零〇两]+)""".toRegex().find(input)?.groupValues?.get(1)
        if (percentChinese != null) {
            val chineseNum = extractChineseNumber(percentChinese)
            if (chineseNum != null) {
                return mapOf("brightnessLevel" to chineseNum.coerceIn(0, 100))
            }
        }
        // 其次匹配阿拉伯数字
        val arabicRegex = """(\d+)""".toRegex()
        val brightnessLevel = arabicRegex.find(input)?.value?.toIntOrNull()
        if (brightnessLevel != null) {
            return mapOf("brightnessLevel" to brightnessLevel.coerceIn(0, 100))
        }
        // 其次匹配中文数字
        val chineseNum = extractChineseNumber(input)
        if (chineseNum != null) {
            return mapOf("brightnessLevel" to chineseNum.coerceIn(0, 100))
        }
        // 默认值
        return mapOf("brightnessLevel" to 50)
    }
    
    /**
     * 提取中文数字
     */
    private fun extractChineseNumber(input: String): Int? {
        // 按长度排序，优先匹配较长的中文数字（避免"八十"被识别为"八"）
        val chineseNumbers = mapOf(
            "一百" to 100,
            // 九十系列
            "九十九" to 99, "九十八" to 98, "九十七" to 97, "九十六" to 96, "九十五" to 95,
            "九十四" to 94, "九十三" to 93, "九十二" to 92, "九十一" to 91, "九十" to 90,
            // 八十系列
            "八十九" to 89, "八十八" to 88, "八十七" to 87, "八十六" to 86, "八十五" to 85,
            "八十四" to 84, "八十三" to 83, "八十二" to 82, "八十一" to 81, "八十" to 80,
            // 七十系列
            "七十九" to 79, "七十八" to 78, "七十七" to 77, "七十六" to 76, "七十五" to 75,
            "七十四" to 74, "七十三" to 73, "七十二" to 72, "七十一" to 71, "七十" to 70,
            // 六十系列
            "六十九" to 69, "六十八" to 68, "六十七" to 67, "六十六" to 66, "六十五" to 65,
            "六十四" to 64, "六十三" to 63, "六十二" to 62, "六十一" to 61, "六十" to 60,
            // 五十系列
            "五十九" to 59, "五十八" to 58, "五十七" to 57, "五十六" to 56, "五十五" to 55,
            "五十四" to 54, "五十三" to 53, "五十二" to 52, "五十一" to 51, "五十" to 50,
            // 四十系列
            "四十九" to 49, "四十八" to 48, "四十七" to 47, "四十六" to 46, "四十五" to 45,
            "四十四" to 44, "四十三" to 43, "四十二" to 42, "四十一" to 41, "四十" to 40,
            // 三十系列
            "三十九" to 39, "三十八" to 38, "三十七" to 37, "三十六" to 36, "三十五" to 35,
            "三十四" to 34, "三十三" to 33, "三十二" to 32, "三十一" to 31, "三十" to 30,
            // 二十系列
            "二十九" to 29, "二十八" to 28, "二十七" to 27, "二十六" to 26, "二十五" to 25,
            "二十四" to 24, "二十三" to 23, "二十二" to 22, "二十一" to 21, "二十" to 20,
            // 十几系列
            "十九" to 19, "十八" to 18, "十七" to 17, "十六" to 16, "十五" to 15,
            "十四" to 14, "十三" to 13, "十二" to 12, "十一" to 11, "十" to 10,
            // 个位数（放在最后，避免误匹配）
            "九" to 9, "八" to 8, "七" to 7, "六" to 6, "五" to 5,
            "四" to 4, "三" to 3, "二" to 2, "两" to 2, "一" to 1, "零" to 0
        )
        
        // 按照Map的顺序查找，优先匹配较长的中文数字
        for ((chinese, number) in chineseNumbers) {
            if (input.contains(chinese)) {
                return number
            }
        }
        
        return null
    }
}

/**
 * F0304 - 自动亮度开关指令
 */
class AutoBrightnessCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0304")
    override val name = "自动亮度开关"
    override val description = "开启或关闭自动亮度调节"
    override val triggerPatterns = listOf(
        "自动亮度",
        "自动调节亮度",
        "自动亮度调节",
        "亮度自动调节",
        "自动亮度开关",
        "亮度自动",
        "自动调光",
        "调光自动"
    )
    override val contextKeywords = listOf("亮度", "自动", "调节", "调光")
    override val requiredPermissions = listOf("android.permission.WRITE_SETTINGS")
    
    override fun extractParameters(input: String): Map<String, Any> {
        val enableAuto = when {
            input.contains("开启") || input.contains("打开") || input.contains("启用") -> true
            input.contains("关闭") || input.contains("停止") || input.contains("禁用") -> false
            else -> null // 表示切换状态
        }

        return mapOf("enableAuto" to (enableAuto as Any))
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