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
import com.google.mediapipe.tasks.vision.facedetector.FaceDetector as MPFaceDetector
import com.google.mediapipe.tasks.vision.facedetector.FaceDetectorResult
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * 人脸检测器实现
 */
class FaceDetector(
    context: Context,
    config: DetectorConfig
) : BaseVisionDetector(context, config) {
    
    private var mpFaceDetector: MPFaceDetector? = null
    private val _detectorState = MutableStateFlow<DetectorState>(DetectorState.Uninitialized)
    override val detectorState: StateFlow<DetectorState> = _detectorState.asStateFlow()
    
    companion object {
        private const val TAG = "FaceDetector"
        private const val DEFAULT_MODEL_NAME = "face_detection_short_range.tflite"
        
        /**
         * 创建人脸检测器的便捷方法
         */
        fun create(
            context: Context,
            confidence: Float = 0.5f,
            delegateType: DelegateType = DelegateType.GPU,
            runningMode: RunningMode = RunningMode.LIVE_STREAM
        ): FaceDetector {
            val config = DetectorConfig(
                detectionType = DetectionType.FACE_DETECTION,
                runningMode = runningMode,
                delegateType = delegateType,
                confidence = confidence
            )
            return FaceDetector(context, config)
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
                DelegateType.NNAPI -> {
                    // NNAPI may not be available in all MediaPipe versions
                    // Fall back to CPU if not supported
                    try {
                        baseOptionsBuilder.setDelegate(Delegate.CPU) // Use CPU as fallback
                    } catch (e: Exception) {
                        baseOptionsBuilder.setDelegate(Delegate.CPU)
                    }
                }
            }
            
            // 设置模型路径
            val modelName = config.modelPath ?: DEFAULT_MODEL_NAME
            baseOptionsBuilder.setModelAssetPath(modelName)
            
            // 配置人脸检测选项
            val optionsBuilder = MPFaceDetector.FaceDetectorOptions.builder()
                .setBaseOptions(baseOptionsBuilder.build())
                .setMinDetectionConfidence(config.confidence)
                .setRunningMode(config.runningMode.toMPRunningMode())
            
            // 如果是实时流模式，设置结果监听器
            if (config.runningMode == RunningMode.LIVE_STREAM) {
                optionsBuilder
                    .setResultListener(::handleLiveStreamResult)
                    .setErrorListener(::handleLiveStreamError)
            }
            
            mpFaceDetector = MPFaceDetector.createFromOptions(context, optionsBuilder.build())
            
            _detectorState.value = DetectorState.Ready
            Log.i(TAG, "Face detector initialized successfully with ${config.delegateType}")
            
            Result.success(Unit)
        } catch (e: Exception) {
            // GPU初始化失败时自动回退到CPU
            if (config.delegateType == DelegateType.GPU) {
                Log.w(TAG, "GPU delegate failed, trying CPU fallback", e)
                val cpuConfig = config.copy(delegateType = DelegateType.CPU)
                return FaceDetector(context, cpuConfig).initialize()
            }
            
            val errorMessage = "Failed to initialize face detector: ${e.message}"
            _detectorState.value = DetectorState.Error(errorMessage, e)
            Log.e(TAG, errorMessage, e)
            Result.failure(e)
        }
    }
    
    override suspend fun release() {
        mpFaceDetector?.close()
        mpFaceDetector = null
        _detectorState.value = DetectorState.Uninitialized
    }
    
    override suspend fun detectImage(bitmap: Bitmap): Result<VisionResult> {
        if (config.runningMode != RunningMode.IMAGE) {
            return Result.failure(IllegalStateException("Detector not configured for image mode"))
        }
        
        val detector = mpFaceDetector 
            ?: return Result.failure(IllegalStateException("Detector not initialized"))
        
        return try {
            _detectorState.value = DetectorState.Processing
            
            val startTime = SystemClock.uptimeMillis()
            val mpImage = BitmapImageBuilder(bitmap).build()
            
            val result = detector.detect(mpImage)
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
        
        val detector = mpFaceDetector 
            ?: throw IllegalStateException("Detector not initialized")
        
        _detectorState.value = DetectorState.Processing
        
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, videoUri)
            val videoLengthMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong()
                ?: throw IllegalArgumentException("Invalid video file")
            
            val numberOfFrames = videoLengthMs / intervalMs
            val startTime = SystemClock.uptimeMillis()
            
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
                val result = detector.detectForVideo(mpImage, timestampMs)
                
                result?.let {
                    val visionResult = convertToVisionResult(it, 0, argbFrame.width, argbFrame.height)
                    emit(visionResult)
                }
            }
            
            val totalTime = SystemClock.uptimeMillis() - startTime
            Log.i(TAG, "Video detection completed in ${totalTime}ms")
            
        } finally {
            retriever.release()
            _detectorState.value = DetectorState.Ready
        }
    }
    
    override suspend fun detectLiveStream(imageProxy: ImageProxy): Result<VisionResult> {
        if (config.runningMode != RunningMode.LIVE_STREAM) {
            return Result.failure(IllegalStateException("Detector not configured for live stream mode"))
        }
        
        return suspendCancellableCoroutine { continuation ->
            try {
                val frameTime = SystemClock.uptimeMillis()
                
                // 转换ImageProxy为Bitmap
                val bitmapBuffer = Bitmap.createBitmap(
                    imageProxy.width,
                    imageProxy.height,
                    Bitmap.Config.ARGB_8888
                )
                
                imageProxy.use { 
                    bitmapBuffer.copyPixelsFromBuffer(imageProxy.planes[0].buffer) 
                }
                
                // 旋转和镜像处理
                val matrix = Matrix().apply {
                    postRotate(imageProxy.imageInfo.rotationDegrees.toFloat())
                    postScale(-1f, 1f, imageProxy.width.toFloat(), imageProxy.height.toFloat())
                }
                
                val rotatedBitmap = Bitmap.createBitmap(
                    bitmapBuffer, 0, 0,
                    bitmapBuffer.width, bitmapBuffer.height,
                    matrix, true
                )
                
                val mpImage = BitmapImageBuilder(rotatedBitmap).build()
                
                // 异步检测，结果将通过handleLiveStreamResult返回
                mpFaceDetector?.detectAsync(mpImage, frameTime)
                
                // 对于实时流，我们不在这里等待结果，而是通过监听器获取
                continuation.resume(Result.success(VisionResult(
                    detections = emptyList(),
                    inferenceTime = 0,
                    inputImageWidth = imageProxy.width,
                    inputImageHeight = imageProxy.height
                )))
                
            } catch (e: Exception) {
                continuation.resume(Result.failure(e))
            }
        }
    }
    
    override suspend fun updateConfig(newConfig: DetectorConfig): Result<Unit> {
        if (newConfig.detectionType != DetectionType.FACE_DETECTION) {
            return Result.failure(IllegalArgumentException("Config must be for face detection"))
        }
        
        release()
        return FaceDetector(context, newConfig).initialize()
    }
    
    // 处理实时流结果
    private fun handleLiveStreamResult(result: FaceDetectorResult, input: MPImage) {
        try {
            val finishTime = SystemClock.uptimeMillis()
            val inferenceTime = finishTime - result.timestampMs()
            
            val visionResult = convertToVisionResult(
                result, inferenceTime, input.width, input.height
            )
            
            notifyResults(visionResult)
        } catch (e: Exception) {
            handleLiveStreamError(RuntimeException("Failed to process live stream result", e))
        }
    }
    
    // 处理实时流错误
    private fun handleLiveStreamError(error: RuntimeException) {
        val errorMessage = "Live stream detection error: ${error.message}"
        _detectorState.value = DetectorState.Error(errorMessage, error)
        notifyError(errorMessage, error)
    }
    
    // 转换MediaPipe结果为通用VisionResult
    private fun convertToVisionResult(
        result: FaceDetectorResult,
        inferenceTime: Long,
        imageWidth: Int,
        imageHeight: Int
    ): VisionResult {
        val detections = result.detections().map { detection ->
            val boundingBox = detection.boundingBox()
            val categories = detection.categories().map { category ->
                Category(
                    label = category.categoryName(),
                    displayName = category.displayName() ?: category.categoryName(),
                    score = category.score()
                )
            }
            
            Detection(
                boundingBox = RectF(
                    boundingBox.left,
                    boundingBox.top,
                    boundingBox.right,
                    boundingBox.bottom
                ),
                categories = categories,
                confidence = detection.categories().firstOrNull()?.score() ?: 0f
            )
        }
        
        return VisionResult(
            detections = detections,
            inferenceTime = inferenceTime,
            inputImageWidth = imageWidth,
            inputImageHeight = imageHeight
        )
    }
    
    // 转换运行模式
    private fun RunningMode.toMPRunningMode(): MPRunningMode {
        return when (this) {
            RunningMode.IMAGE -> MPRunningMode.IMAGE
            RunningMode.VIDEO -> MPRunningMode.VIDEO
            RunningMode.LIVE_STREAM -> MPRunningMode.LIVE_STREAM
        }
    }
} 