package app.web.drjackycv.domain.voice

import kotlinx.coroutines.flow.StateFlow

/**
 * 语音识别结果回调
 */
typealias VoiceRecognitionCallback = (recognizedText: String) -> Unit

/**
 * 语音管理器 - 核心协调接口
 */
interface VoiceManager {
    
    /**
     * 当前语音状态
     */
    val state: StateFlow<VoiceState>
    
    /**
     * 是否有录音权限
     */
    val hasRecordPermission: StateFlow<Boolean>
    
    /**
     * 初始化所有语音组件
     */
    suspend fun initialize(): Result<Unit>
    
    /**
     * 开始监听（包括唤醒词检测）
     */
    suspend fun startListening(): Result<Unit>
    
    /**
     * 停止监听
     */
    suspend fun stopListening(): Result<Unit>
    
    /**
     * 直接处理文本命令（用于测试）
     */
    suspend fun processTextCommand(text: String): Result<VoiceResponse>
    
    /**
     * 直接TTS播报文本（不经过CommandProcessor）
     */
    suspend fun speakText(text: String): Result<Unit>
    
    /**
     * 设置录音权限状态
     */
    fun setRecordPermission(hasPermission: Boolean)
    
    /**
     * 设置语音识别结果回调
     */
    fun setVoiceRecognitionCallback(callback: VoiceRecognitionCallback?)
    
    /**
     * 释放所有资源
     */
    fun release()
} 