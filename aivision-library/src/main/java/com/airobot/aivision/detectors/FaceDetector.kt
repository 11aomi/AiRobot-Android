package com.airobot.aivision.detectors

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.YuvImage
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
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.coroutines.resume

/**
 * 人脸检测器实现 - 基于app模块成功验证的架构
 */
class FaceDetector(
    context: Context,
    config: DetectorConfig
) : BaseVisionDetector(context, config) {
    
    private var mpFaceDetector: MPFaceDetector? = null
    private val _detectorState = MutableStateFlow<DetectorState>(DetectorState.Uninitialized)
    override val detectorState: StateFlow<DetectorState> = _detectorState.asStateFlow()
    
    companion object {
        private const val TAG = "AIVisionFaceDetector"
        private const val DEFAULT_MODEL_NAME = "face_detection_short_range.tflite"
        
        // 委托类型常量（参考app模块的成功实现）
        const val DELEGATE_CPU = 0
        const val DELEGATE_GPU = 1
        const val GPU_ERROR = 0
        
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
            notifyStateChanged(DetectorState.Initializing)
            
            Log.d(TAG, "开始初始化人脸检测器...")
            Log.d(TAG, "配置: 委托=${config.delegateType}, 置信度=${config.confidence}, 模式=${config.runningMode}")
            
            val result = setupFaceDetector()
            
            if (result.isSuccess) {
                _detectorState.value = DetectorState.Ready
                notifyStateChanged(DetectorState.Ready)
                Log.i(TAG, "人脸检测器初始化成功，使用${config.delegateType}委托")
            }
            
            result
        } catch (e: Exception) {
            val errorMessage = "初始化人脸检测器失败: ${e.message}"
            _detectorState.value = DetectorState.Error(errorMessage, e)
            notifyStateChanged(DetectorState.Error(errorMessage, e))
            Log.e(TAG, errorMessage, e)
            Result.failure(e)
        }
    }
    
    /**
     * 设置人脸检测器 - 基于app模块的成功实现
     * 包含GPU回退到CPU的容错机制
     */
    private suspend fun setupFaceDetector(): Result<Unit> {
        return try {
            // 设置基础选项
            val baseOptionsBuilder = BaseOptions.builder()
            
            // 根据委托类型设置推理硬件
            when (config.delegateType) {
                DelegateType.CPU -> {
                    baseOptionsBuilder.setDelegate(Delegate.CPU)
                    Log.d(TAG, "使用CPU委托")
                }
                DelegateType.GPU -> {
                    baseOptionsBuilder.setDelegate(Delegate.GPU)
                    Log.d(TAG, "尝试使用GPU委托")
                }
                DelegateType.NNAPI -> {
                    // NNAPI在某些设备上可能不可用，回退到CPU
                    try {
                        baseOptionsBuilder.setDelegate(Delegate.CPU) // 使用CPU作为备用
                        Log.d(TAG, "NNAPI不可用，使用CPU委托")
                    } catch (e: Exception) {
                        baseOptionsBuilder.setDelegate(Delegate.CPU)
                        Log.w(TAG, "NNAPI设置失败，回退到CPU", e)
                    }
                }
            }
            
            // 设置模型路径
            val modelName = config.modelPath ?: DEFAULT_MODEL_NAME
            baseOptionsBuilder.setModelAssetPath(modelName)
            Log.d(TAG, "使用模型: $modelName")
            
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
                Log.d(TAG, "配置实时流监听器")
            }
            
            try {
                // 尝试创建检测器
                mpFaceDetector = MPFaceDetector.createFromOptions(context, optionsBuilder.build())
                
                // GPU初始化成功日志
                if (config.delegateType == DelegateType.GPU) {
                    Log.i(TAG, "GPU委托初始化成功")
                }
                
                Result.success(Unit)
                
            } catch (e: Exception) {
                // GPU初始化失败时的自动回退机制（基于app模块的成功经验）
                if (config.delegateType == DelegateType.GPU) {
                    Log.w(TAG, "GPU委托初始化失败，自动回退到CPU", e)
                    
                    // 重新设置为CPU委托
                    val cpuBaseOptions = BaseOptions.builder()
                        .setDelegate(Delegate.CPU)
                        .setModelAssetPath(modelName)
                        .build()
                    
                    val cpuOptionsBuilder = MPFaceDetector.FaceDetectorOptions.builder()
                        .setBaseOptions(cpuBaseOptions)
                        .setMinDetectionConfidence(config.confidence)
                        .setRunningMode(config.runningMode.toMPRunningMode())
                    
                    if (config.runningMode == RunningMode.LIVE_STREAM) {
                        cpuOptionsBuilder
                            .setResultListener(::handleLiveStreamResult)
                            .setErrorListener(::handleLiveStreamError)
                    }
                    
                    mpFaceDetector = MPFaceDetector.createFromOptions(context, cpuOptionsBuilder.build())
                    
                    // 通知用户GPU不可用，已回退到CPU
                    notifyError("GPU不可用，已自动切换到CPU模式", e)
                    
                    Log.i(TAG, "CPU委托初始化成功（GPU回退）")
                    Result.success(Unit)
                } else {
                    throw e
                }
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "检测器设置失败: ${e.message}", e)
            Result.failure(e)
        }
    }
    
    override suspend fun release() {
        try {
            mpFaceDetector?.close()
            mpFaceDetector = null
            _detectorState.value = DetectorState.Uninitialized
            Log.d(TAG, "人脸检测器资源已释放")
        } catch (e: Exception) {
            Log.e(TAG, "释放检测器资源时出错", e)
        }
    }
    
    override suspend fun detectImage(bitmap: Bitmap): Result<VisionResult> {
        if (config.runningMode != RunningMode.IMAGE) {
            return Result.failure(IllegalStateException("检测器未配置为图像模式"))
        }
        
        val detector = mpFaceDetector 
            ?: return Result.failure(IllegalStateException("检测器未初始化"))
        
        return try {
            _detectorState.value = DetectorState.Processing
            notifyStateChanged(DetectorState.Processing)
            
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
            notifyStateChanged(DetectorState.Ready)
            
            Log.d(TAG, "图像检测完成: ${visionResult.detections.size} 个人脸, 耗时 ${inferenceTime}ms")
            Result.success(visionResult)
            
        } catch (e: Exception) {
            val errorMessage = "图像检测失败: ${e.message}"
            _detectorState.value = DetectorState.Error(errorMessage, e)
            notifyStateChanged(DetectorState.Error(errorMessage, e))
            Log.e(TAG, errorMessage, e)
            Result.failure(e)
        }
    }
    
    override suspend fun detectVideo(videoUri: Uri, intervalMs: Long): Flow<VisionResult> = flow {
        if (config.runningMode != RunningMode.VIDEO) {
            throw IllegalStateException("检测器未配置为视频模式")
        }
        
        val detector = mpFaceDetector 
            ?: throw IllegalStateException("检测器未初始化")
        
        _detectorState.value = DetectorState.Processing
        notifyStateChanged(DetectorState.Processing)
        
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, videoUri)
            val videoLengthMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong()
                ?: throw IllegalArgumentException("无效的视频文件")
            
            val numberOfFrames = videoLengthMs / intervalMs
            val startTime = SystemClock.uptimeMillis()
            
            Log.d(TAG, "开始视频检测: ${numberOfFrames}帧, 间隔${intervalMs}ms")
            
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
            Log.i(TAG, "视频检测完成，总耗时 ${totalTime}ms")
            
        } finally {
            retriever.release()
            _detectorState.value = DetectorState.Ready
            notifyStateChanged(DetectorState.Ready)
        }
    }
    
    /**
     * 实时流检测 - 基于app模块的成功实现，优化了图像转换逻辑
     */
    override suspend fun detectLiveStream(imageProxy: ImageProxy): Result<VisionResult> {
        if (config.runningMode != RunningMode.LIVE_STREAM) {
            return Result.failure(IllegalStateException("检测器未配置为实时流模式"))
        }
        
        val detector = mpFaceDetector 
            ?: return Result.failure(IllegalStateException("检测器未初始化"))
        
        return try {
            val frameTime = SystemClock.uptimeMillis()
            
            // 使用app模块验证过的图像转换逻辑
            val bitmap = imageProxyToBitmap(imageProxy)
            val mpImage = BitmapImageBuilder(bitmap).build()
            
            // 异步检测，结果将通过handleLiveStreamResult返回
            detector.detectAsync(mpImage, frameTime)
            
            // 对于实时流模式，我们需要使用suspendCancellableCoroutine等待结果
            // 但由于MediaPipe的异步特性，我们返回一个空结果，真正的结果通过监听器传递
            Result.success(VisionResult(
                detections = emptyList(),
                inferenceTime = 0,
                inputImageWidth = imageProxy.width,
                inputImageHeight = imageProxy.height
            ))
            
        } catch (e: Exception) {
            Log.e(TAG, "实时流检测失败: ${e.message}", e)
            Result.failure(e)
        }
    }
    
    /**
     * 将ImageProxy转换为Bitmap - 修复版本，正确处理RGBA_8888格式
     */
    private fun imageProxyToBitmap(imageProxy: ImageProxy): Bitmap {
        return try {
            when (imageProxy.format) {
                ImageFormat.YUV_420_888 -> {
                    // YUV格式转换（原来的逻辑）
                    yuv420ToBitmap(imageProxy)
                }
                PixelFormat.RGBA_8888 -> {
                    // RGBA格式直接转换
                    rgba8888ToBitmap(imageProxy)
                }
                else -> {
                    Log.w(TAG, "不支持的图像格式: ${imageProxy.format}, 尝试使用默认转换")
                    rgba8888ToBitmap(imageProxy)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "图像转换失败", e)
            // 创建空白bitmap作为备用
            Bitmap.createBitmap(imageProxy.width, imageProxy.height, Bitmap.Config.ARGB_8888)
        }
    }
    
    /**
     * RGBA_8888格式转Bitmap
     */
    private fun rgba8888ToBitmap(imageProxy: ImageProxy): Bitmap {
        val buffer: ByteBuffer = imageProxy.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        
        val bitmap = Bitmap.createBitmap(
            imageProxy.width,
            imageProxy.height,
            Bitmap.Config.ARGB_8888
        )
        
        // 直接复制像素数据
        val intBuffer = IntArray(imageProxy.width * imageProxy.height)
        for (i in bytes.indices step 4) {
            if (i + 3 < bytes.size) {
                val r = bytes[i].toInt() and 0xFF
                val g = bytes[i + 1].toInt() and 0xFF
                val b = bytes[i + 2].toInt() and 0xFF
                val a = bytes[i + 3].toInt() and 0xFF
                intBuffer[i / 4] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        
        bitmap.setPixels(intBuffer, 0, imageProxy.width, 0, 0, imageProxy.width, imageProxy.height)
        
        // 处理旋转和镜像（前置摄像头）
        val matrix = Matrix().apply {
            // 根据图像旋转度数进行旋转
            postRotate(imageProxy.imageInfo.rotationDegrees.toFloat())
            // 前置摄像头需要水平镜像
            postScale(-1f, 1f, imageProxy.width / 2f, imageProxy.height / 2f)
        }
        
        return Bitmap.createBitmap(
            bitmap, 0, 0,
            bitmap.width, bitmap.height,
            matrix, true
        )
    }
    
    /**
     * YUV_420_888格式转Bitmap - 基于app模块的成功实现
     */
    private fun yuv420ToBitmap(imageProxy: ImageProxy): Bitmap {
        val yuvImage = imageProxyToYuvImage(imageProxy)
        val out = ByteArrayOutputStream()
        yuvImage.compressToJpeg(
            Rect(0, 0, imageProxy.width, imageProxy.height),
            100, out
        )
        val imageBytes = out.toByteArray()
        return BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
    }
    
    /**
     * 将ImageProxy转换为YuvImage
     */
    private fun imageProxyToYuvImage(imageProxy: ImageProxy): YuvImage {
        val planes = imageProxy.planes
        val yPlane = planes[0]
        val uPlane = planes[1]
        val vPlane = planes[2]
        
        val ySize = yPlane.buffer.remaining()
        val uSize = uPlane.buffer.remaining()
        val vSize = vPlane.buffer.remaining()
        
        val nv21 = ByteArray(ySize + uSize + vSize)
        
        // Copy Y
        yPlane.buffer.get(nv21, 0, ySize)
        
        val uvPixelStride = uPlane.pixelStride
        if (uvPixelStride == 1) {
            uPlane.buffer.get(nv21, ySize, uSize)
            vPlane.buffer.get(nv21, ySize + uSize, vSize)
        } else {
            // UV交错排列
            val uvBuffer = ByteArray(uSize + vSize)
            uPlane.buffer.get(uvBuffer, 0, uSize)
            vPlane.buffer.get(uvBuffer, uSize, vSize)
            
            for (i in 0 until uSize step uvPixelStride) {
                nv21[ySize + i / uvPixelStride * 2] = uvBuffer[uSize + i]
                nv21[ySize + i / uvPixelStride * 2 + 1] = uvBuffer[i]
            }
        }
        
        return YuvImage(nv21, ImageFormat.NV21, imageProxy.width, imageProxy.height, null)
    }
    
    override suspend fun updateConfig(newConfig: DetectorConfig): Result<Unit> {
        if (newConfig.detectionType != DetectionType.FACE_DETECTION) {
            return Result.failure(IllegalArgumentException("配置必须是人脸检测类型"))
        }
        
        Log.d(TAG, "更新检测器配置")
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
            
            // 详细调试日志
            Log.d(TAG, "🎯 实时流检测结果: ${visionResult.detections.size} 个人脸, 推理时间: ${inferenceTime}ms")
            
            if (visionResult.detections.isNotEmpty()) {
                val detection = visionResult.detections.first()
                visionResult.detections.forEachIndexed { index, detection ->
                    Log.d(TAG, "📍 人脸${index + 1}位置: (${detection.boundingBox.left}, ${detection.boundingBox.top}) - 置信度: ${detection.confidence}")
                }
//                Log.d(TAG, "📍 人脸位置: (${detection.boundingBox.left}, ${detection.boundingBox.top}) - 置信度: ${detection.confidence}")
            }
            
            notifyResults(visionResult)
            
        } catch (e: Exception) {
            Log.e(TAG, "处理实时流结果失败", e)
            handleLiveStreamError(RuntimeException("处理实时流结果失败", e))
        }
    }
    
    // 处理实时流错误
    private fun handleLiveStreamError(error: RuntimeException) {
        val errorMessage = "实时流检测错误: ${error.message}"
        _detectorState.value = DetectorState.Error(errorMessage, error)
        notifyError(errorMessage, error)
        Log.e(TAG, errorMessage, error)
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
    
    /**
     * 检查检测器是否已关闭
     */
    fun isClosed(): Boolean {
        return mpFaceDetector == null
    }
    
    /**
     * 获取当前使用的委托类型（用于调试）
     */
    fun getCurrentDelegate(): Int {
        return when (config.delegateType) {
            DelegateType.CPU -> DELEGATE_CPU
            DelegateType.GPU -> DELEGATE_GPU
            DelegateType.NNAPI -> DELEGATE_CPU // NNAPI回退到CPU
        }
    }
    
    /**
     * 获取当前置信度阈值
     */
    var threshold: Float
        get() = config.confidence
        set(value) {
            // 这里可以动态更新配置，但需要重新初始化检测器
            Log.d(TAG, "更新置信度阈值: $value")
        }
} 