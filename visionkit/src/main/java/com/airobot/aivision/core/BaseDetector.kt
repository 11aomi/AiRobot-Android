package com.airobot.aivision.core

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * 通用视觉检测器接口
 */
interface VisionDetector {
    
    /**
     * 检测器配置
     */
    val config: DetectorConfig
    
    /**
     * 检测器状态流
     */
    val detectorState: StateFlow<DetectorState>
    
    /**
     * 初始化检测器
     */
    suspend fun initialize(): Result<Unit>
    
    /**
     * 释放资源
     */
    suspend fun release()
    
    /**
     * 检测单张图片
     */
    suspend fun detectImage(bitmap: Bitmap): Result<VisionResult>
    
    /**
     * 检测视频文件
     */
    suspend fun detectVideo(
        videoUri: Uri,
        intervalMs: Long = 300L
    ): Flow<VisionResult>
    
    /**
     * 实时流检测
     */
    suspend fun detectLiveStream(imageProxy: ImageProxy): Result<VisionResult>
    
    /**
     * 更新配置
     */
    suspend fun updateConfig(newConfig: DetectorConfig): Result<Unit>
}

/**
 * 检测器配置
 */
data class DetectorConfig(
    val detectionType: DetectionType,
    val runningMode: RunningMode = RunningMode.LIVE_STREAM,
    val delegateType: DelegateType = DelegateType.GPU,
    val confidence: Float = 0.5f,
    val maxResults: Int = 5,
    val modelPath: String? = null, // 自定义模型路径
    val enableKeypoints: Boolean = false, // 是否启用关键点检测
    val extraConfigs: MutableMap<String, Any> = mutableMapOf() // 额外配置参数
)

/**
 * 检测器状态
 */
sealed class DetectorState {
    object Uninitialized : DetectorState()
    object Initializing : DetectorState()
    object Ready : DetectorState()
    object Processing : DetectorState()
    data class Error(val message: String, val cause: Throwable? = null) : DetectorState()
}

/**
 * 检测器监听器
 */
interface DetectorListener {
    fun onResults(result: VisionResult) {}
    fun onError(error: String, cause: Throwable? = null) {}
    fun onStateChanged(state: DetectorState) {}
}

/**
 * 抽象基础检测器
 */
abstract class BaseVisionDetector(
    protected val context: Context,
    override val config: DetectorConfig
) : VisionDetector {
    
    private var detectorListener: DetectorListener? = null
    
    /**
     * 设置监听器
     */
    fun setListener(listener: DetectorListener?) {
        this.detectorListener = listener
    }
    
    /**
     * 通知状态变化
     */
    protected fun notifyStateChanged(state: DetectorState) {
        detectorListener?.onStateChanged(state)
    }
    
    /**
     * 通知错误
     */
    protected fun notifyError(message: String, cause: Throwable? = null) {
        detectorListener?.onError(message, cause)
    }
    
    /**
     * 通知结果
     */
    protected fun notifyResults(result: VisionResult) {
        detectorListener?.onResults(result)
    }
} 