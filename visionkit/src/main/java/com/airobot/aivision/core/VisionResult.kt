package com.airobot.aivision.core

import android.graphics.RectF
import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * 通用视觉识别结果
 */
@Parcelize
data class VisionResult(
    val detections: List<Detection>,
    val inferenceTime: Long,
    val inputImageWidth: Int,
    val inputImageHeight: Int,
    val timestamp: Long = System.currentTimeMillis()
) : Parcelable

/**
 * 单个检测结果
 */
@Parcelize
data class Detection(
    val boundingBox: RectF,
    val categories: List<Category>,
    val confidence: Float,
    val keyPoints: List<KeyPoint> = emptyList() // 用于人脸关键点、手势关键点等
) : Parcelable

/**
 * 分类信息
 */
@Parcelize
data class Category(
    val label: String,
    val displayName: String,
    val score: Float
) : Parcelable

/**
 * 关键点信息（人脸特征点、手势关键点等）
 */
@Parcelize
data class KeyPoint(
    val x: Float,
    val y: Float,
    val visibility: Float = 1.0f, // 可见度，0-1之间
    val label: String? = null // 关键点标签（如"鼻尖"、"左眼"等）
) : Parcelable

/**
 * 检测类型枚举
 */
enum class DetectionType {
    FACE_DETECTION,
    GESTURE_RECOGNITION,
    OBJECT_DETECTION,
    POSE_DETECTION
}

/**
 * 推理硬件类型
 */
enum class DelegateType {
    CPU,
    GPU,
    NNAPI
}

/**
 * 运行模式
 */
enum class RunningMode {
    IMAGE,
    VIDEO,
    LIVE_STREAM
} 