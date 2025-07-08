package app.web.drjackycv.domain.voice

import kotlinx.coroutines.flow.Flow

/**
 * 语音识别接口
 */
interface SpeechRecognizer {
    
    /**
     * 初始化语音识别引擎
     */
    suspend fun initialize(): Result<Unit>
    
    /**
     * 开始语音识别
     */
    suspend fun startListening(): Result<Unit>
    
    /**
     * 停止语音识别
     */
    suspend fun stopListening(): Result<Unit>
    
    /**
     * 获取识别结果流
     */
    fun getRecognitionResults(): Flow<RecognitionResult>

    /**
     * 获取实时普通识别结果
     */
    fun processAudioSamples(samples: FloatArray): String?

    /**
     * 是否正在监听
     */
    fun isListening(): Boolean
    
    /**
     * 是否已初始化
     */
    fun isInitialized(): Boolean
    
    /**
     * 释放资源
     */
    fun release()
} 