package app.web.drjackycv.domain.voice

/**
 * 唤醒词检测器接口
 */
interface WakeWordDetector {
    
    /**
     * 检测文本中是否包含唤醒词
     */
    fun detectWakeWord(text: String, confidence: Float = 1.0f): Boolean
    
    /**
     * 获取当前唤醒词
     */
    fun getWakeWord(): String
    
    /**
     * 设置唤醒词
     */
    fun setWakeWord(wakeWord: String)
    
    /**
     * 设置置信度阈值
     */
    fun setConfidenceThreshold(threshold: Float)
    
    /**
     * 重置唤醒状态
     */
    fun reset()
} 