package app.web.drjackycv.domain.service

import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * 视觉服务接口
 * 提供人脸检测、手势识别、物体检测功能
 */
interface VisionService {
    /**
     * 视觉检测状态
     */
    val detectionState: StateFlow<VisionDetectionState>
    
    /**
     * 检测结果事件流
     */
    val detectionResults: SharedFlow<VisionDetectionResult>
    
    /**
     * 是否有摄像头权限
     */
    val hasCameraPermission: StateFlow<Boolean>
    
    /**
     * 初始化视觉服务
     */
    suspend fun initialize(): Result<Unit>
    
    /**
     * 启动人脸检测
     */
    suspend fun startFaceDetection(): Result<Unit>
    
    /**
     * 启动手势识别
     */
    suspend fun startGestureRecognition(): Result<Unit>
    
    /**
     * 启动物体检测
     */
    suspend fun startObjectDetection(): Result<Unit>
    
    /**
     * 停止所有检测
     */
    suspend fun stopDetection(): Result<Unit>
    
    /**
     * 释放资源
     */
    suspend fun release()
    
    /**
     * 设置摄像头权限状态
     */
    fun setCameraPermission(hasPermission: Boolean)
}

/**
 * 视觉检测状态
 */
sealed class VisionDetectionState {
    object Uninitialized : VisionDetectionState()
    object Initializing : VisionDetectionState()
    object Ready : VisionDetectionState()
    data class Processing(val type: VisionDetectionType) : VisionDetectionState()
    data class Error(val message: String, val cause: Throwable? = null) : VisionDetectionState()
}

/**
 * 视觉检测类型
 */
enum class VisionDetectionType {
    FACE_DETECTION,
    GESTURE_RECOGNITION,
    OBJECT_DETECTION
}

/**
 * 视觉检测结果
 */
data class VisionDetectionResult(
    val type: VisionDetectionType,
    val timestamp: Long,
    val detections: List<Detection>
)

/**
 * 检测项
 */
data class Detection(
    val id: String,
    val category: String,
    val displayName: String,
    val score: Float,
    val boundingBox: BoundingBox? = null,
    val landmarks: List<Landmark> = emptyList()
)

/**
 * 边界框
 */
data class BoundingBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

/**
 * 关键点
 */
data class Landmark(
    val x: Float,
    val y: Float,
    val z: Float = 0f,
    val type: String? = null
) 