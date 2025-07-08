package app.web.drjackycv.domain.emotion

import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 情感分析器
 * 负责从文本中分析情感并返回合适的表情类型
 */
@Singleton
class EmotionAnalyzer @Inject constructor() {

    companion object {
        private const val TAG = "EmotionAnalyzer"
        
        // 问候关键词 - 触发满意表情
        private val GREETING_KEYWORDS = listOf(
            "你好", "您好", "嗨", "hi", "hello", "早上好", "下午好", "晚上好",
            "你好小宝", "小宝你好", "小宝", "宝宝"
        )
        
        // 系统命令关键词 - 这些命令应该直接处理，不转发到LLM
        private val SYSTEM_COMMAND_KEYWORDS = listOf(
            "时间", "现在几点", "几点了", "时间是",
            "天气", "今天天气", "天气怎么样", "温度",
            "前进", "后退", "左转", "右转", "停止", "开灯", "关灯",
            "音量", "声音", "调大", "调小", "静音"
        )
        
        // 感谢词汇 - 触发满意表情
        private val THANK_KEYWORDS = listOf(
            "谢谢", "感谢", "太好了", "真棒", "不错", "很好", "优秀", "完美"
        )
        
        // 道歉词汇 - 触发悲伤表情
        private val APOLOGY_KEYWORDS = listOf(
            "抱歉", "对不起", "不好意思", "很遗憾", "可惜", "失望"
        )
    }

    /**
     * 分析语音识别结果，判断是否需要转发到LLM
     * @param text 语音识别的文本
     * @return Pair<Boolean, EmotionType> - 第一个值表示是否为系统命令，第二个值表示对应的表情
     */
    fun analyzeVoiceInput(text: String): VoiceAnalysisResult {
        val cleanText = text.trim().lowercase()
        
        Timber.d("$TAG: 分析语音输入: $cleanText")
        
        // 检查是否为问候
        if (isGreeting(cleanText)) {
            Timber.d("$TAG: 识别为问候语")
            return VoiceAnalysisResult(
                isSystemCommand = true,
                shouldForwardToLLM = false,
                emotion = EmotionType.SATISFIED,
                confidence = 0.9f,
                category = "greeting"
            )
        }
        
        // 检查是否为系统命令
        if (isSystemCommand(cleanText)) {
            Timber.d("$TAG: 识别为系统命令")
            return VoiceAnalysisResult(
                isSystemCommand = true,
                shouldForwardToLLM = false,
                emotion = EmotionType.LOOK_LEFT, // 处理系统命令时显示思考状态
                confidence = 0.8f,
                category = "system_command"
            )
        }
        
        // 检查是否为感谢
        if (isThankYou(cleanText)) {
            Timber.d("$TAG: 识别为感谢语")
            return VoiceAnalysisResult(
                isSystemCommand = true,
                shouldForwardToLLM = false,
                emotion = EmotionType.SATISFIED,
                confidence = 0.8f,
                category = "thank_you"
            )
        }
        
        // 其他情况转发到LLM，使用思考表情
        Timber.d("$TAG: 需要转发到LLM处理")
        return VoiceAnalysisResult(
            isSystemCommand = false,
            shouldForwardToLLM = true,
            emotion = EmotionType.getThinkingEmotion(),
            confidence = 0.6f,
            category = "llm_query"
        )
    }

    /**
     * 分析LLM响应文本，提取情感信息
     * @param text LLM的响应文本
     * @return EmotionAnalysisResult LLM响应的情感分析结果
     */
    fun analyzeLLMResponse(text: String): EmotionAnalysisResult {
        val cleanText = text.trim()
        
        Timber.d("$TAG: 分析LLM响应: $cleanText")
        
        // 使用EmotionType的内置分析功能
        val primaryEmotion = EmotionType.analyzeEmotion(cleanText)
        
        // 计算置信度
        val confidence = calculateEmotionConfidence(cleanText, primaryEmotion)
        
        // 检测是否包含多种情感
        val detectedEmotions = EmotionType.values().filter { it.matchesText(cleanText) }
        
        Timber.d("$TAG: 检测到的主要情感: ${primaryEmotion.displayName}, 置信度: $confidence")
        
        return EmotionAnalysisResult(
            primaryEmotion = primaryEmotion,
            confidence = confidence,
            detectedEmotions = detectedEmotions,
            textLength = cleanText.length,
            hasMultipleEmotions = detectedEmotions.size > 1
        )
    }

    /**
     * 检查是否为问候语
     */
    private fun isGreeting(text: String): Boolean {
        return GREETING_KEYWORDS.any { keyword -> text.contains(keyword) }
    }

    /**
     * 检查是否为系统命令
     */
    private fun isSystemCommand(text: String): Boolean {
        return SYSTEM_COMMAND_KEYWORDS.any { keyword -> text.contains(keyword) }
    }

    /**
     * 检查是否为感谢语
     */
    private fun isThankYou(text: String): Boolean {
        return THANK_KEYWORDS.any { keyword -> text.contains(keyword) }
    }

    /**
     * 计算情感置信度
     */
    private fun calculateEmotionConfidence(text: String, emotion: EmotionType): Float {
        val matchingTriggers = emotion.triggers.count { trigger ->
            text.lowercase().contains(trigger.lowercase())
        }
        
        // 基础置信度
        val baseConfidence = if (matchingTriggers > 0) 0.7f else 0.3f
        
        // 根据匹配的触发词数量调整置信度
        val triggerBonus = matchingTriggers * 0.1f
        
        // 根据文本长度调整（shorter text = higher confidence for single emotions）
        val lengthFactor = when {
            text.length < 10 -> 0.1f
            text.length < 50 -> 0.05f
            else -> 0.0f
        }
        
        return (baseConfidence + triggerBonus + lengthFactor).coerceIn(0.0f, 1.0f)
    }
}

/**
 * 语音分析结果
 */
data class VoiceAnalysisResult(
    val isSystemCommand: Boolean,      // 是否为系统命令
    val shouldForwardToLLM: Boolean,   // 是否需要转发到LLM
    val emotion: EmotionType,          // 对应的表情
    val confidence: Float,             // 置信度
    val category: String               // 分类
)

/**
 * 情感分析结果
 */
data class EmotionAnalysisResult(
    val primaryEmotion: EmotionType,        // 主要情感
    val confidence: Float,                  // 置信度
    val detectedEmotions: List<EmotionType>, // 检测到的所有情感
    val textLength: Int,                    // 文本长度
    val hasMultipleEmotions: Boolean        // 是否包含多种情感
) 