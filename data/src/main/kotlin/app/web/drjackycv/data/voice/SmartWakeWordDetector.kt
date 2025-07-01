package app.web.drjackycv.data.voice

import app.web.drjackycv.domain.voice.WakeWordDetector
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SmartWakeWordDetector @Inject constructor() : WakeWordDetector {

    private var currentWakeWord = DEFAULT_WAKE_WORD
    private var confidenceThreshold = DEFAULT_CONFIDENCE_THRESHOLD
    
    companion object {
        private const val TAG = "WakeWordDetector"
        private const val DEFAULT_WAKE_WORD = "小宝"
        private const val DEFAULT_CONFIDENCE_THRESHOLD = 0.7f
        
        // 主要唤醒词变体（更精确的匹配）
        private val PRIMARY_WAKE_WORDS = setOf(
            "小宝", "你好小宝", "嘿小宝", "小宝小宝"
        )
        
        // 次要唤醒词（相似发音，但需要更高置信度）
        private val SECONDARY_WAKE_WORDS = setOf(
            "小豆", "小包", "小跑", "晓宝"
        )
        
        // 错误匹配词汇（需要排除）
        private val EXCLUDED_WORDS = setOf(
            "小偷", "小的", "想到", "小洞", "小岛", "小到"
        )
    }

    override fun detectWakeWord(text: String, confidence: Float): Boolean {
        if (text.isEmpty()) return false
        
        val normalizedText = text.lowercase().trim()
        
        // 首先检查是否包含需要排除的词汇
        if (EXCLUDED_WORDS.any { normalizedText.contains(it) }) {
            Timber.d("包含排除词汇，不触发唤醒: $text")
            return false
        }
        
        // 检查主要唤醒词（较低的置信度要求）
        val primaryMatch = PRIMARY_WAKE_WORDS.any { wakeWord ->
            normalizedText.contains(wakeWord)
        }
        
        if (primaryMatch && confidence >= confidenceThreshold) {
            Timber.d("检测到主要唤醒词: $text, 置信度: $confidence")
            return true
        }
        
        // 检查次要唤醒词（需要更高的置信度）
        val secondaryMatch = SECONDARY_WAKE_WORDS.any { wakeWord ->
            normalizedText.contains(wakeWord)
        }
        
        if (secondaryMatch && confidence >= (confidenceThreshold + 0.1f)) {
            Timber.d("检测到次要唤醒词: $text, 置信度: $confidence")
            return true
        }
        
        // 精确匹配当前设置的唤醒词
        if (normalizedText.contains(currentWakeWord.lowercase()) && confidence >= confidenceThreshold) {
            Timber.d("检测到自定义唤醒词: $text, 置信度: $confidence")
            return true
        }
        
        return false
    }

    override fun getWakeWord(): String = currentWakeWord

    override fun setWakeWord(wakeWord: String) {
        if (wakeWord.isNotEmpty()) {
            currentWakeWord = wakeWord
            Timber.d("设置唤醒词: $wakeWord")
        }
    }

    override fun setConfidenceThreshold(threshold: Float) {
        confidenceThreshold = threshold.coerceIn(0.1f, 1.0f)
        Timber.d("设置置信度阈值: $confidenceThreshold")
    }

    override fun reset() {
        currentWakeWord = DEFAULT_WAKE_WORD
        confidenceThreshold = DEFAULT_CONFIDENCE_THRESHOLD
        Timber.d("重置唤醒词检测器")
    }
    
    /**
     * 检测是否为问候语（可以作为替代唤醒方式）
     */
    fun detectGreeting(text: String): Boolean {
        val greetings = setOf("你好", "您好", "嗨", "喂", "在吗")
        val normalizedText = text.lowercase().trim()
        return greetings.any { normalizedText.contains(it) }
    }
    
    /**
     * 获取匹配的唤醒词类型
     */
    fun getMatchType(text: String): WakeWordMatchType {
        val normalizedText = text.lowercase().trim()
        
        return when {
            PRIMARY_WAKE_WORDS.any { normalizedText.contains(it) } -> WakeWordMatchType.PRIMARY
            SECONDARY_WAKE_WORDS.any { normalizedText.contains(it) } -> WakeWordMatchType.SECONDARY
            detectGreeting(text) -> WakeWordMatchType.GREETING
            else -> WakeWordMatchType.NONE
        }
    }
    
    enum class WakeWordMatchType {
        PRIMARY,    // 主要唤醒词
        SECONDARY,  // 次要唤醒词
        GREETING,   // 问候语
        NONE        // 无匹配
    }
} 