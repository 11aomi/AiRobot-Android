package app.web.drjackycv.domain.voice

/**
 * 语音合成管理接口
 */
interface TextToSpeechManager {
    
    /**
     * 初始化TTS引擎
     */
    suspend fun initialize(): Result<Unit>
    
    /**
     * 朗读文本
     */
    suspend fun speak(text: String): Result<Unit>
    
    /**
     * 停止朗读
     */
    fun stop()
    
    /**
     * 是否正在朗读
     */
    fun isSpeaking(): Boolean
    
    /**
     * 是否已初始化
     */
    fun isInitialized(): Boolean
    
    /**
     * 设置语速
     */
    fun setSpeechRate(rate: Float)
    
    /**
     * 设置音量
     */
    fun setVolume(volume: Float)
    
    /**
     * 释放资源
     */
    fun release()
} 