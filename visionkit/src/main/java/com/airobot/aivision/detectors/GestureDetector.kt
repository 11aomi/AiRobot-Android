package com.airobot.aivision.detectors

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageProxy
import com.airobot.aivision.core.*
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode as MPRunningMode
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizer as MPGestureRecognizer
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizerResult
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * 手势识别器实现
 */
class GestureDetector(
    context: Context,
    config: DetectorConfig
) : BaseVisionDetector(context, config) {
    
    private var mpGestureRecognizer: MPGestureRecognizer? = null
    private val _detectorState = MutableStateFlow<DetectorState>(DetectorState.Uninitialized)
    override val detectorState: StateFlow<DetectorState> = _detectorState.asStateFlow()
    
    companion object {
        private const val TAG = "GestureDetector"
        private const val DEFAULT_MODEL_NAME = "gesture_recognizer.task"
        
        /**
         * 创建手势识别器的便捷方法
         */
        fun create(
            context: Context,
            handDetectionConfidence: Float = 0.5f,
            handTrackingConfidence: Float = 0.5f,
            handPresenceConfidence: Float = 0.5f,
            delegateType: DelegateType = DelegateType.CPU,
            runningMode: RunningMode = RunningMode.LIVE_STREAM
        ): GestureDetector {
            val extraConfigs = mutableMapOf<String, Any>(
                "handTrackingConfidence" to handTrackingConfidence,
                "handPresenceConfidence" to handPresenceConfidence
            )
            
            val config = DetectorConfig(
                detectionType = DetectionType.GESTURE_RECOGNITION,
                runningMode = runningMode,
                delegateType = delegateType,
                confidence = handDetectionConfidence,
                maxResults = 5,
                enableKeypoints = true,
                extraConfigs = extraConfigs
            )
            return GestureDetector(context, config)
        }
    }
    
    override suspend fun initialize(): Result<Unit> {
        return try {
            _detectorState.value = DetectorState.Initializing
            
            val baseOptionsBuilder = BaseOptions.builder()
            
            // 设置推理硬件
            when (config.delegateType) {
                DelegateType.CPU -> baseOptionsBuilder.setDelegate(Delegate.CPU)
                DelegateType.GPU -> baseOptionsBuilder.setDelegate(Delegate.GPU)
                DelegateType.NNAPI -> baseOptionsBuilder.setDelegate(Delegate.CPU) // 回退到CPU
            }
            
            // 设置模型路径
            val modelName = config.modelPath ?: DEFAULT_MODEL_NAME
            baseOptionsBuilder.setModelAssetPath(modelName)
            
            // 配置手势识别选项
            val optionsBuilder = MPGestureRecognizer.GestureRecognizerOptions.builder()
                .setBaseOptions(baseOptionsBuilder.build())
                .setMinHandDetectionConfidence(config.confidence)
                .setMinTrackingConfidence(config.extraConfigs["handTrackingConfidence"] as? Float ?: 0.5f)
                .setMinHandPresenceConfidence(config.extraConfigs["handPresenceConfidence"] as? Float ?: 0.5f)
                .setRunningMode(config.runningMode.toMPRunningMode())
            
            // 如果是实时流模式，设置结果监听器
            if (config.runningMode == RunningMode.LIVE_STREAM) {
                optionsBuilder
                    .setResultListener(::handleLiveStreamResult)
                    .setErrorListener(::handleLiveStreamError)
            }
            
            mpGestureRecognizer = MPGestureRecognizer.createFromOptions(context, optionsBuilder.build())
            
            _detectorState.value = DetectorState.Ready
            Log.i(TAG, "Gesture detector initialized successfully with ${config.delegateType}")
            
            Result.success(Unit)
        } catch (e: Exception) {
            // GPU初始化失败时自动回退到CPU
            if (config.delegateType == DelegateType.GPU) {
                Log.w(TAG, "GPU delegate failed, trying CPU fallback", e)
                val cpuConfig = config.copy(delegateType = DelegateType.CPU)
                return GestureDetector(context, cpuConfig).initialize()
            }
            
            val errorMessage = "Failed to initialize gesture detector: ${e.message}"
            _detectorState.value = DetectorState.Error(errorMessage, e)
            Log.e(TAG, errorMessage, e)
            Result.failure(e)
        }
    }
    
    override suspend fun release() {
        mpGestureRecognizer?.close()
        mpGestureRecognizer = null
        _detectorState.value = DetectorState.Uninitialized
    }
    
    override suspend fun detectImage(bitmap: Bitmap): Result<VisionResult> {
        if (config.runningMode != RunningMode.IMAGE) {
            return Result.failure(IllegalStateException("Detector not configured for image mode"))
        }
        
        val detector = mpGestureRecognizer 
            ?: return Result.failure(IllegalStateException("Detector not initialized"))
        
        return try {
            _detectorState.value = DetectorState.Processing
            
            val startTime = SystemClock.uptimeMillis()
            val mpImage = BitmapImageBuilder(bitmap).build()
            
            val result = detector.recognize(mpImage)
            val inferenceTime = SystemClock.uptimeMillis() - startTime
            
            val visionResult = result?.let { 
                convertToVisionResult(it, inferenceTime, bitmap.width, bitmap.height)
            } ?: VisionResult(
                detections = emptyList(),
                inferenceTime = inferenceTime,
                inputImageWidth = bitmap.width,
                inputImageHeight = bitmap.height
            )
            
            _detectorState.value = DetectorState.Ready
            Result.success(visionResult)
            
        } catch (e: Exception) {
            val errorMessage = "Image detection failed: ${e.message}"
            _detectorState.value = DetectorState.Error(errorMessage, e)
            Result.failure(e)
        }
    }
    
    override suspend fun detectVideo(videoUri: Uri, intervalMs: Long): Flow<VisionResult> = flow {
        if (config.runningMode != RunningMode.VIDEO) {
            throw IllegalStateException("Detector not configured for video mode")
        }
        
        val detector = mpGestureRecognizer 
            ?: throw IllegalStateException("Detector not initialized")
        
        _detectorState.value = DetectorState.Processing
        
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, videoUri)
            val videoLengthMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong()
                ?: throw IllegalArgumentException("Invalid video file")
            
            val numberOfFrames = videoLengthMs / intervalMs
            
            for (i in 0..numberOfFrames) {
                val timestampMs = i * intervalMs
                
                val frame = retriever.getFrameAtTime(
                    timestampMs * 1000,
                    MediaMetadataRetriever.OPTION_CLOSEST
                ) ?: continue
                
                val argbFrame = if (frame.config == Bitmap.Config.ARGB_8888) {
                    frame
                } else {
                    frame.copy(Bitmap.Config.ARGB_8888, false)
                }
                
                val mpImage = BitmapImageBuilder(argbFrame).build()
                val result = detector.recognizeForVideo(mpImage, timestampMs)
                
                result?.let {
                    val visionResult = convertToVisionResult(it, 0, argbFrame.width, argbFrame.height)
                    emit(visionResult)
                }
            }
            
        } finally {
            retriever.release()
            _detectorState.value = DetectorState.Ready
        }
    }
    
    override suspend fun detectLiveStream(imageProxy: ImageProxy): Result<VisionResult> {
        if (config.runningMode != RunningMode.LIVE_STREAM) {
            return Result.failure(IllegalStateException("Detector not configured for live stream mode"))
        }
        
        val detector = mpGestureRecognizer 
            ?: return Result.failure(IllegalStateException("Detector not initialized"))
        
        return try {
            val frameTime = SystemClock.uptimeMillis()
            
            // 从ImageProxy创建bitmap
            val bitmap = Bitmap.createBitmap(
                imageProxy.width, 
                imageProxy.height, 
                Bitmap.Config.ARGB_8888
            )
            imageProxy.use { bitmap.copyPixelsFromBuffer(imageProxy.planes[0].buffer) }
            
            // 旋转和翻转图像以匹配摄像头方向
            val matrix = Matrix().apply {
                postRotate(imageProxy.imageInfo.rotationDegrees.toFloat())
                // 前置摄像头需要水平翻转
                postScale(-1f, 1f, imageProxy.width.toFloat(), imageProxy.height.toFloat())
            }
            
            val rotatedBitmap = Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
            )
            
            val mpImage = BitmapImageBuilder(rotatedBitmap).build()
            
            // 异步识别，结果会通过handleLiveStreamResult回调
            detector.recognizeAsync(mpImage, frameTime)
            
            Result.success(VisionResult(
                detections = emptyList(),
                inferenceTime = 0,
                inputImageWidth = rotatedBitmap.width,
                inputImageHeight = rotatedBitmap.height
            ))
            
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun updateConfig(newConfig: DetectorConfig): Result<Unit> {
        return try {
            release()
            val updatedDetector = GestureDetector(context, newConfig)
            updatedDetector.initialize()
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * 处理实时流识别结果
     */
    private fun handleLiveStreamResult(result: GestureRecognizerResult, input: MPImage) {
        val finishTimeMs = SystemClock.uptimeMillis()
        val inferenceTime = finishTimeMs - result.timestampMs()
        
        val visionResult = convertToVisionResult(result, inferenceTime, input.width, input.height)
        notifyResults(visionResult)
    }
    
    /**
     * 处理实时流错误
     */
    private fun handleLiveStreamError(error: RuntimeException) {
        val message = error.message ?: "Unknown gesture recognition error"
        _detectorState.value = DetectorState.Error(message, error)
        notifyError(message, error)
    }
    
    /**
     * 将MediaPipe手势识别结果转换为统一的VisionResult
     */
    private fun convertToVisionResult(
        result: GestureRecognizerResult,
        inferenceTime: Long,
        imageWidth: Int,
        imageHeight: Int
    ): VisionResult {
        val detections = mutableListOf<Detection>()
        
        // 处理每只检测到的手
        result.handednesses().forEachIndexed { handIndex, handedness ->
            if (handIndex < result.gestures().size && handIndex < result.landmarks().size) {
                val gestures = result.gestures()[handIndex]
                val landmarks = result.landmarks()[handIndex]
                
                // 计算手部边界框（基于关键点）
                val boundingBox = calculateHandBoundingBox(landmarks, imageWidth, imageHeight)
                
                // 转换手势分类
                val categories = gestures.map { gesture ->
                    Category(
                        label = gesture.categoryName(),
                        displayName = getGestureDisplayName(gesture.categoryName()),
                        score = gesture.score()
                    )
                }
                
                // 转换手部关键点
                val keyPoints = landmarks.map { landmark ->
                    KeyPoint(
                        x = landmark.x() * imageWidth,
                        y = landmark.y() * imageHeight,
                        visibility = 1.0f, // MediaPipe手势识别的关键点默认可见
                        label = getHandLandmarkLabel(landmarks.indexOf(landmark))
                    )
                }
                
                // 获取最高置信度手势作为主要置信度
                val confidence = categories.maxOfOrNull { it.score } ?: 0f
                
                detections.add(
                    Detection(
                        boundingBox = boundingBox,
                        categories = categories,
                        confidence = confidence,
                        keyPoints = keyPoints
                    )
                )
            }
        }
        
        return VisionResult(
            detections = detections,
            inferenceTime = inferenceTime,
            inputImageWidth = imageWidth,
            inputImageHeight = imageHeight,
            timestamp = result.timestampMs()
        )
    }
    
    /**
     * 计算手部边界框
     */
    private fun calculateHandBoundingBox(landmarks: List<com.google.mediapipe.tasks.components.containers.NormalizedLandmark>, imageWidth: Int, imageHeight: Int): RectF {
        if (landmarks.isEmpty()) {
            return RectF(0f, 0f, 0f, 0f)
        }
        
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE
        
        landmarks.forEach { landmark ->
            val x = landmark.x() * imageWidth
            val y = landmark.y() * imageHeight
            
            minX = minOf(minX, x)
            minY = minOf(minY, y)
            maxX = maxOf(maxX, x)
            maxY = maxOf(maxY, y)
        }
        
        // 添加一些边距
        val margin = 20f
        return RectF(
            maxOf(0f, minX - margin),
            maxOf(0f, minY - margin),
            minOf(imageWidth.toFloat(), maxX + margin),
            minOf(imageHeight.toFloat(), maxY + margin)
        )
    }
    
    /**
     * 获取手势的显示名称
     */
    private fun getGestureDisplayName(categoryName: String): String {
        return when (categoryName) {
            "Closed_Fist" -> "握拳"
            "Thumb_Up" -> "点赞"
            "Thumb_Down" -> "点踩"
            "Victory" -> "胜利手势"
            "ILoveYou" -> "我爱你"
            "Open_Palm" -> "张开手掌"
            "Pointing_Up" -> "指向上方"
            else -> categoryName
        }
    }
    
    /**
     * 获取手部关键点标签
     */
    private fun getHandLandmarkLabel(index: Int): String {
        return when (index) {
            0 -> "手腕"
            1, 2, 3, 4 -> "拇指"
            5, 6, 7, 8 -> "食指"
            9, 10, 11, 12 -> "中指"
            13, 14, 15, 16 -> "无名指"
            17, 18, 19, 20 -> "小指"
            else -> "关键点$index"
        }
    }
}

/**
 * 扩展函数：将RunningMode转换为MediaPipe的RunningMode
 */
private fun RunningMode.toMPRunningMode(): MPRunningMode {
    return when (this) {
        RunningMode.IMAGE -> MPRunningMode.IMAGE
        RunningMode.VIDEO -> MPRunningMode.VIDEO
        RunningMode.LIVE_STREAM -> MPRunningMode.LIVE_STREAM
    }
} 