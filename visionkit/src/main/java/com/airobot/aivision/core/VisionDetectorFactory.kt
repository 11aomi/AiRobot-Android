package com.airobot.aivision.core

import android.content.Context
import com.airobot.aivision.detectors.FaceDetector
import com.airobot.aivision.detectors.GestureDetector
import com.airobot.aivision.detectors.ObjectDetector

/**
 * AI视觉检测器工厂类
 */
object VisionDetectorFactory {
    
    /**
     * 创建人脸检测器
     */
    fun createFaceDetector(
        context: Context,
        confidence: Float = 0.5f,
        delegateType: DelegateType = DelegateType.GPU,
        runningMode: RunningMode = RunningMode.LIVE_STREAM
    ): FaceDetector {
        return FaceDetector.create(
            context = context,
            confidence = confidence,
            delegateType = delegateType,
            runningMode = runningMode
        )
    }
    
    /**
     * 创建手势识别器
     */
    fun createGestureDetector(
        context: Context,
        handDetectionConfidence: Float = 0.5f,
        handTrackingConfidence: Float = 0.5f,
        handPresenceConfidence: Float = 0.5f,
        delegateType: DelegateType = DelegateType.CPU,
        runningMode: RunningMode = RunningMode.LIVE_STREAM
    ): GestureDetector {
        return GestureDetector.create(
            context = context,
            handDetectionConfidence = handDetectionConfidence,
            handTrackingConfidence = handTrackingConfidence,
            handPresenceConfidence = handPresenceConfidence,
            delegateType = delegateType,
            runningMode = runningMode
        )
    }
    
    /**
     * 创建物体检测器
     */
    fun createObjectDetector(
        context: Context,
        threshold: Float = 0.5f,
        maxResults: Int = 3,
        modelType: ObjectDetector.ModelType = ObjectDetector.ModelType.EFFICIENTDET_LITE0,
        delegateType: DelegateType = DelegateType.GPU,
        runningMode: RunningMode = RunningMode.LIVE_STREAM
    ): ObjectDetector {
        return ObjectDetector.create(
            context = context,
            threshold = threshold,
            maxResults = maxResults,
            modelType = modelType,
            delegateType = delegateType,
            runningMode = runningMode
        )
    }
    
    /**
     * 根据检测类型创建检测器
     */
    fun createDetector(
        context: Context,
        detectionType: DetectionType,
        delegateType: DelegateType = DelegateType.GPU,
        runningMode: RunningMode = RunningMode.LIVE_STREAM,
        confidence: Float = 0.5f
    ): VisionDetector {
        return when (detectionType) {
            DetectionType.FACE_DETECTION -> createFaceDetector(
                context = context,
                confidence = confidence,
                delegateType = delegateType,
                runningMode = runningMode
            )
            DetectionType.GESTURE_RECOGNITION -> createGestureDetector(
                context = context,
                handDetectionConfidence = confidence,
                delegateType = delegateType,
                runningMode = runningMode
            )
            DetectionType.OBJECT_DETECTION -> createObjectDetector(
                context = context,
                threshold = confidence,
                delegateType = delegateType,
                runningMode = runningMode
            )
            else -> throw IllegalArgumentException("不支持的检测类型: $detectionType")
        }
    }
    
    /**
     * 获取支持的检测类型列表
     */
    fun getSupportedDetectionTypes(): List<DetectionType> {
        return listOf(
            DetectionType.FACE_DETECTION,
            DetectionType.GESTURE_RECOGNITION,
            DetectionType.OBJECT_DETECTION
        )
    }
    
    /**
     * 检查检测类型是否支持
     */
    fun isDetectionTypeSupported(detectionType: DetectionType): Boolean {
        return getSupportedDetectionTypes().contains(detectionType)
    }
    
    /**
     * 获取推荐的硬件类型
     */
    fun getRecommendedDelegate(detectionType: DetectionType): DelegateType {
        return when (detectionType) {
            DetectionType.FACE_DETECTION -> DelegateType.GPU
            DetectionType.GESTURE_RECOGNITION -> DelegateType.CPU
            DetectionType.OBJECT_DETECTION -> DelegateType.GPU
            else -> DelegateType.CPU
        }
    }
    
    /**
     * 获取默认配置
     */
    fun getDefaultConfig(detectionType: DetectionType): DetectorConfig {
        return when (detectionType) {
            DetectionType.FACE_DETECTION -> DetectorConfig(
                detectionType = DetectionType.FACE_DETECTION,
                runningMode = RunningMode.LIVE_STREAM,
                delegateType = DelegateType.GPU,
                confidence = 0.5f,
                maxResults = 5,
                enableKeypoints = false
            )
            DetectionType.GESTURE_RECOGNITION -> DetectorConfig(
                detectionType = DetectionType.GESTURE_RECOGNITION,
                runningMode = RunningMode.LIVE_STREAM,
                delegateType = DelegateType.CPU,
                confidence = 0.5f,
                maxResults = 5,
                enableKeypoints = true,
                extraConfigs = mutableMapOf(
                    "handTrackingConfidence" to 0.5f,
                    "handPresenceConfidence" to 0.5f
                )
            )
            DetectionType.OBJECT_DETECTION -> DetectorConfig(
                detectionType = DetectionType.OBJECT_DETECTION,
                runningMode = RunningMode.LIVE_STREAM,
                delegateType = DelegateType.GPU,
                confidence = 0.5f,
                maxResults = 3,
                modelPath = "efficientdet-lite0.tflite",
                enableKeypoints = false,
                extraConfigs = mutableMapOf(
                    "modelType" to "EFFICIENTDET_LITE0"
                )
            )
            else -> throw IllegalArgumentException("不支持的检测类型: $detectionType")
        }
    }
} 