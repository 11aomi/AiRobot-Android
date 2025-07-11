package com.airobot.aivision.detectors

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.YuvImage
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import java.io.ByteArrayOutputStream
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
            delegateType: DelegateType = DelegateType.CPU,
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
                
                // 直接使用MediaPipe的图像转换，避免手动YUV到RGB转换
                val mpImage = BitmapImageBuilder(imageProxyToBitmap(imageProxy)).build()
                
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
    
    /**
     * 将ImageProxy转换为Bitmap
     * 支持YUV_420_888格式的正确转换
     */
    private fun imageProxyToBitmap(imageProxy: ImageProxy): Bitmap {
        return when (imageProxy.format) {
            ImageFormat.YUV_420_888 -> {
                yuv420ToBitmap(imageProxy)
            }
            else -> {
                // 对于其他格式，尝试使用第一个平面
                val buffer = imageProxy.planes[0].buffer
                val bytes = ByteArray(buffer.remaining())
                buffer.get(bytes)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: createDummyBitmap(imageProxy.width, imageProxy.height)
            }
        }
    }
    
    /**
     * 将YUV_420_888格式的ImageProxy转换为Bitmap
     */
    private fun yuv420ToBitmap(imageProxy: ImageProxy): Bitmap {
        val yPlane = imageProxy.planes[0]
        val uPlane = imageProxy.planes[1]
        val vPlane = imageProxy.planes[2]
        
        val ySize = yPlane.buffer.remaining()
        val uSize = uPlane.buffer.remaining()
        val vSize = vPlane.buffer.remaining()
        
        val nv21 = ByteArray(ySize + uSize + vSize)
        
        // 复制Y平面
        yPlane.buffer.get(nv21, 0, ySize)
        
        // 交错复制U和V平面为NV21格式
        val uvPixelStride = uPlane.pixelStride
        if (uvPixelStride == 1) {
            // 像素步幅为1时，直接复制UV数据
            uPlane.buffer.get(nv21, ySize, uSize)
            vPlane.buffer.get(nv21, ySize + uSize, vSize)
        } else {
            // 像素步幅不为1时，需要交错复制
            val uvBuffer = ByteArray(uSize + vSize)
            uPlane.buffer.get(uvBuffer, 0, uSize)
            vPlane.buffer.get(uvBuffer, uSize, vSize)
            
            var uvIndex = 0
            for (i in 0 until uSize step uvPixelStride) {
                nv21[ySize + uvIndex] = uvBuffer[i]
                nv21[ySize + uvIndex + 1] = uvBuffer[uSize + i]
                uvIndex += 2
            }
        }
        
        val yuvImage = YuvImage(nv21, ImageFormat.NV21, imageProxy.width, imageProxy.height, null)
        val out = ByteArrayOutputStream()
        yuvImage.compressToJpeg(android.graphics.Rect(0, 0, imageProxy.width, imageProxy.height), 100, out)
        val imageBytes = out.toByteArray()
        
        val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            ?: createDummyBitmap(imageProxy.width, imageProxy.height)
        
        // 应用旋转和镜像
        return applyImageTransformations(bitmap, imageProxy.imageInfo.rotationDegrees)
    }
    
    /**
     * 应用图像变换（旋转和镜像）
     */
    private fun applyImageTransformations(bitmap: Bitmap, rotationDegrees: Int): Bitmap {
        val matrix = Matrix().apply {
            postRotate(rotationDegrees.toFloat())
            // 对于前置摄像头，水平镜像
            postScale(-1f, 1f, bitmap.width / 2f, bitmap.height / 2f)
        }
        
        return Bitmap.createBitmap(
            bitmap, 0, 0,
            bitmap.width, bitmap.height,
            matrix, true
        )
    }
    
    /**
     * 创建一个占位的Bitmap
     */
    private fun createDummyBitmap(width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.BLACK)
        return bitmap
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