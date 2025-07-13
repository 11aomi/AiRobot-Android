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
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetector as MPObjectDetector
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetectionResult
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * 物体检测器实现
 */
class ObjectDetector(
    context: Context,
    config: DetectorConfig
) : BaseVisionDetector(context, config) {
    
    private var mpObjectDetector: MPObjectDetector? = null
    private val _detectorState = MutableStateFlow<DetectorState>(DetectorState.Uninitialized)
    override val detectorState: StateFlow<DetectorState> = _detectorState.asStateFlow()
    
    companion object {
        private const val TAG = "ObjectDetector"
        private const val DEFAULT_MODEL_EFFICIENTDET_LITE0 = "efficientdet-lite0.tflite"
        private const val DEFAULT_MODEL_EFFICIENTDET_LITE2 = "efficientdet-lite2.tflite"
        
        /**
         * 创建物体检测器的便捷方法
         */
        fun create(
            context: Context,
            threshold: Float = 0.5f,
            maxResults: Int = 3,
            modelType: ModelType = ModelType.EFFICIENTDET_LITE0,
            delegateType: DelegateType = DelegateType.GPU,
            runningMode: RunningMode = RunningMode.LIVE_STREAM
        ): ObjectDetector {
            val modelPath = when (modelType) {
                ModelType.EFFICIENTDET_LITE0 -> DEFAULT_MODEL_EFFICIENTDET_LITE0
                ModelType.EFFICIENTDET_LITE2 -> DEFAULT_MODEL_EFFICIENTDET_LITE2
            }
            
            val extraConfigs = mutableMapOf<String, Any>(
                "modelType" to modelType.name
            )
            
            val config = DetectorConfig(
                detectionType = DetectionType.OBJECT_DETECTION,
                runningMode = runningMode,
                delegateType = delegateType,
                confidence = threshold,
                maxResults = maxResults,
                modelPath = modelPath,
                enableKeypoints = false,
                extraConfigs = extraConfigs
            )
            return ObjectDetector(context, config)
        }
    }
    
    enum class ModelType {
        EFFICIENTDET_LITE0,
        EFFICIENTDET_LITE2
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
            val modelPath = config.modelPath ?: DEFAULT_MODEL_EFFICIENTDET_LITE0
            baseOptionsBuilder.setModelAssetPath(modelPath)
            
            // 配置物体检测选项
            val optionsBuilder = MPObjectDetector.ObjectDetectorOptions.builder()
                .setBaseOptions(baseOptionsBuilder.build())
                .setScoreThreshold(config.confidence)
                .setMaxResults(config.maxResults)
                .setRunningMode(config.runningMode.toMPRunningMode())
            
            // 如果是实时流模式，设置结果监听器
            if (config.runningMode == RunningMode.LIVE_STREAM) {
                optionsBuilder
                    .setResultListener(::handleLiveStreamResult)
                    .setErrorListener(::handleLiveStreamError)
            }
            
            mpObjectDetector = MPObjectDetector.createFromOptions(context, optionsBuilder.build())
            
            _detectorState.value = DetectorState.Ready
            Log.i(TAG, "Object detector initialized successfully with ${config.delegateType}")
            
            Result.success(Unit)
        } catch (e: Exception) {
            // GPU初始化失败时自动回退到CPU
            if (config.delegateType == DelegateType.GPU) {
                Log.w(TAG, "GPU delegate failed, trying CPU fallback", e)
                val cpuConfig = config.copy(delegateType = DelegateType.CPU)
                return ObjectDetector(context, cpuConfig).initialize()
            }
            
            val errorMessage = "Failed to initialize object detector: ${e.message}"
            _detectorState.value = DetectorState.Error(errorMessage, e)
            Log.e(TAG, errorMessage, e)
            Result.failure(e)
        }
    }
    
    override suspend fun release() {
        mpObjectDetector?.close()
        mpObjectDetector = null
        _detectorState.value = DetectorState.Uninitialized
    }
    
    override suspend fun detectImage(bitmap: Bitmap): Result<VisionResult> {
        if (config.runningMode != RunningMode.IMAGE) {
            return Result.failure(IllegalStateException("Detector not configured for image mode"))
        }
        
        val detector = mpObjectDetector 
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
        
        val detector = mpObjectDetector 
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
                val result = detector.detectForVideo(mpImage, timestampMs)
                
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
        
        val detector = mpObjectDetector 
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
            
            // 旋转图像以匹配摄像头方向
            val matrix = Matrix().apply {
                postRotate(imageProxy.imageInfo.rotationDegrees.toFloat())
            }
            
            val rotatedBitmap = Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
            )
            
            val mpImage = BitmapImageBuilder(rotatedBitmap).build()
            
            // 异步检测，结果会通过handleLiveStreamResult回调
            detector.detectAsync(mpImage, frameTime)
            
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
            val updatedDetector = ObjectDetector(context, newConfig)
            updatedDetector.initialize()
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * 处理实时流检测结果
     */
    private fun handleLiveStreamResult(result: ObjectDetectionResult, input: MPImage) {
        val finishTimeMs = SystemClock.uptimeMillis()
        val inferenceTime = finishTimeMs - result.timestampMs()
        
        val visionResult = convertToVisionResult(result, inferenceTime, input.width, input.height)
        notifyResults(visionResult)
    }
    
    /**
     * 处理实时流错误
     */
    private fun handleLiveStreamError(error: RuntimeException) {
        val message = error.message ?: "Unknown object detection error"
        _detectorState.value = DetectorState.Error(message, error)
        notifyError(message, error)
    }
    
    /**
     * 将MediaPipe物体检测结果转换为统一的VisionResult
     */
    private fun convertToVisionResult(
        result: ObjectDetectionResult,
        inferenceTime: Long,
        imageWidth: Int,
        imageHeight: Int
    ): VisionResult {
        val detections = result.detections().map { detection ->
            val boundingBox = detection.boundingBox()
            
            // 将归一化坐标转换为实际像素坐标
            val rectF = RectF(
                boundingBox.left * imageWidth,
                boundingBox.top * imageHeight,
                boundingBox.right * imageWidth,
                boundingBox.bottom * imageHeight
            )
            
            // 转换分类信息
            val categories = detection.categories().map { category ->
                Category(
                    label = category.categoryName(),
                    displayName = getObjectDisplayName(category.categoryName()),
                    score = category.score()
                )
            }
            
            // 获取最高置信度作为主要置信度
            val confidence = categories.maxOfOrNull { it.score } ?: 0f
            
            Detection(
                boundingBox = rectF,
                categories = categories,
                confidence = confidence,
                keyPoints = emptyList() // 物体检测不包含关键点
            )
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
     * 获取物体的中文显示名称
     */
    private fun getObjectDisplayName(categoryName: String): String {
        return when (categoryName.lowercase()) {
            "person" -> "人"
            "bicycle" -> "自行车"
            "car" -> "汽车"
            "motorcycle" -> "摩托车"
            "airplane" -> "飞机"
            "bus" -> "公交车"
            "train" -> "火车"
            "truck" -> "卡车"
            "boat" -> "船"
            "traffic light" -> "红绿灯"
            "fire hydrant" -> "消火栓"
            "stop sign" -> "停车标志"
            "parking meter" -> "停车计费器"
            "bench" -> "长凳"
            "bird" -> "鸟"
            "cat" -> "猫"
            "dog" -> "狗"
            "horse" -> "马"
            "sheep" -> "羊"
            "cow" -> "牛"
            "elephant" -> "大象"
            "bear" -> "熊"
            "zebra" -> "斑马"
            "giraffe" -> "长颈鹿"
            "backpack" -> "背包"
            "umbrella" -> "雨伞"
            "handbag" -> "手提包"
            "tie" -> "领带"
            "suitcase" -> "行李箱"
            "frisbee" -> "飞盘"
            "skis" -> "滑雪板"
            "snowboard" -> "滑雪板"
            "sports ball" -> "运动球"
            "kite" -> "风筝"
            "baseball bat" -> "棒球棒"
            "baseball glove" -> "棒球手套"
            "skateboard" -> "滑板"
            "surfboard" -> "冲浪板"
            "tennis racket" -> "网球拍"
            "bottle" -> "瓶子"
            "wine glass" -> "酒杯"
            "cup" -> "杯子"
            "fork" -> "叉子"
            "knife" -> "刀"
            "spoon" -> "勺子"
            "bowl" -> "碗"
            "banana" -> "香蕉"
            "apple" -> "苹果"
            "sandwich" -> "三明治"
            "orange" -> "橙子"
            "broccoli" -> "西兰花"
            "carrot" -> "胡萝卜"
            "hot dog" -> "热狗"
            "pizza" -> "比萨"
            "donut" -> "甜甜圈"
            "cake" -> "蛋糕"
            "chair" -> "椅子"
            "couch" -> "沙发"
            "potted plant" -> "盆栽"
            "bed" -> "床"
            "dining table" -> "餐桌"
            "toilet" -> "马桶"
            "tv" -> "电视"
            "laptop" -> "笔记本电脑"
            "mouse" -> "鼠标"
            "remote" -> "遥控器"
            "keyboard" -> "键盘"
            "cell phone" -> "手机"
            "microwave" -> "微波炉"
            "oven" -> "烤箱"
            "toaster" -> "烤面包机"
            "sink" -> "水槽"
            "refrigerator" -> "冰箱"
            "book" -> "书"
            "clock" -> "时钟"
            "vase" -> "花瓶"
            "scissors" -> "剪刀"
            "teddy bear" -> "泰迪熊"
            "hair drier" -> "吹风机"
            "toothbrush" -> "牙刷"
            else -> categoryName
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