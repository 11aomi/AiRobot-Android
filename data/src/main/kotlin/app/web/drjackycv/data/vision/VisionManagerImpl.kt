package app.web.drjackycv.data.vision

import android.content.Context
import app.web.drjackycv.domain.service.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import android.graphics.RectF
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CaptureRequest
import android.view.Surface
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.content.PermissionChecker
import androidx.lifecycle.*
import android.Manifest
import app.web.drjackycv.domain.service.Detection
import com.airobot.aivision.core.*
import com.airobot.aivision.detectors.FaceDetector
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Vision服务实现类 - 支持真实摄像头检测
 * 位于data层，实现domain层的VisionService接口
 */
@Singleton
class VisionManagerImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : VisionService {
    
    private val TAG = "VisionManagerImpl"
    
    // 服务作用域
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    
    // 实现domain接口的状态管理
    private val _detectionState = MutableStateFlow<VisionDetectionState>(VisionDetectionState.Uninitialized)
    override val detectionState: StateFlow<VisionDetectionState> = _detectionState.asStateFlow()
    
    private val _detectionResults = MutableSharedFlow<VisionDetectionResult>(
        replay = 0,
        extraBufferCapacity = 10
    )
    override val detectionResults: SharedFlow<VisionDetectionResult> = _detectionResults.asSharedFlow()
    
    private val _hasCameraPermission = MutableStateFlow(false)
    override val hasCameraPermission: StateFlow<Boolean> = _hasCameraPermission.asStateFlow()
    
    // 相机相关
    private val cameraManager: CameraManager by lazy { 
        context.getSystemService(Context.CAMERA_SERVICE) as CameraManager 
    }
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var preview: Preview? = null
    private var imageAnalysis: ImageAnalysis? = null
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    
    // 视觉检测器
    private var currentVisionDetector: BaseVisionDetector? = null
    private var currentDetectionType: VisionDetectionType? = null
    
    // 检测器状态
    private var isInitialized = false
    
    // 帧计数器，用于调试
    private var frameCount = 0L
    
    // 当前相机生命周期拥有者 - 每次检测都创建新的
    private var currentCameraLifecycleOwner: CameraLifecycleOwner? = null
    
    /**
     * 创建新的相机生命周期拥有者
     */
    private fun createCameraLifecycleOwner(): CameraLifecycleOwner {
        return object : CameraLifecycleOwner {
            private val lifecycleRegistry = LifecycleRegistry(this)
            
            init {
                lifecycleRegistry.currentState = Lifecycle.State.RESUMED
            }
            
            override val lifecycle: Lifecycle = lifecycleRegistry
            
            override fun destroy() {
                lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
            }
        }
    }
    
    /**
     * 定义带有销毁方法的生命周期拥有者接口
     */
    private interface CameraLifecycleOwner : LifecycleOwner {
        fun destroy()
    }

    override suspend fun initialize(): Result<Unit> {
        return try {
            _detectionState.value = VisionDetectionState.Initializing
            Timber.d("$TAG: 🚀 正在初始化视觉服务...")
            
            // 检查摄像头权限
            if (!_hasCameraPermission.value) {
                _detectionState.value = VisionDetectionState.Error("需要摄像头权限")
                return Result.failure(SecurityException("需要摄像头权限"))
            }
            
            // 检查摄像头硬件
            val cameraIds = cameraManager.cameraIdList
            if (cameraIds.isEmpty()) {
                _detectionState.value = VisionDetectionState.Error("未找到可用摄像头")
                return Result.failure(IllegalStateException("未找到可用摄像头"))
            }
            
            // 初始化CameraX
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            cameraProvider = cameraProviderFuture.get()
            
            // 初始化完成，等待具体检测类型启动
            isInitialized = true
            _detectionState.value = VisionDetectionState.Ready
            Timber.i("$TAG: ✅ 视觉服务初始化成功，找到 ${cameraIds.size} 个摄像头")
            
            Result.success(Unit)
        } catch (e: Exception) {
            _detectionState.value = VisionDetectionState.Error("初始化失败", e)
            Timber.e(e, "$TAG: ❌ 视觉服务初始化失败")
            Result.failure(e)
        }
    }
    
    override suspend fun startFaceDetection(): Result<Unit> {
        return startDetection(VisionDetectionType.FACE_DETECTION)
    }
    
    override suspend fun startGestureRecognition(): Result<Unit> {
        return startDetection(VisionDetectionType.GESTURE_RECOGNITION)
    }
    
    override suspend fun startObjectDetection(): Result<Unit> {
        return startDetection(VisionDetectionType.OBJECT_DETECTION)
    }
    
    private suspend fun startDetection(type: VisionDetectionType): Result<Unit> {
        return try {
            if (!isInitialized) {
                return Result.failure(IllegalStateException("视觉服务未初始化"))
            }
            
            // 检查摄像头权限
            if (!_hasCameraPermission.value) {
                _detectionState.value = VisionDetectionState.Error("没有摄像头权限")
                return Result.failure(SecurityException("没有摄像头权限"))
            }
            
            // 停止当前检测
            stopCurrentDetection()
            
            _detectionState.value = VisionDetectionState.Processing(type)
            currentDetectionType = type
            
            Timber.d("$TAG: 👤 开始 ${type.name} 检测...")
            
            // 创建对应的VisionKit检测器
            currentVisionDetector = createVisionDetector(type)
            
            // 初始化检测器
            currentVisionDetector?.initialize()?.fold(
                onSuccess = {
                    // 启动相机流检测
                    startCameraDetection()
                    Timber.i("$TAG: ✅ ${type.name} 检测启动成功")
                },
                onFailure = { error ->
                    _detectionState.value = VisionDetectionState.Error("检测器初始化失败", error)
                    return Result.failure(error)
                }
            )
            
            Result.success(Unit)
        } catch (e: Exception) {
            _detectionState.value = VisionDetectionState.Error("启动检测失败", e)
            Timber.e(e, "$TAG: ❌ 启动 ${type.name} 检测失败")
            Result.failure(e)
        }
    }
    
    /**
     * 根据检测类型创建检测器
     */
    private suspend fun createVisionDetector(type: VisionDetectionType): BaseVisionDetector {
        val detector = when (type) {
            VisionDetectionType.FACE_DETECTION -> {
                FaceDetector.create(
                    context = context,
                    runningMode = RunningMode.LIVE_STREAM
                )
            }
            VisionDetectionType.GESTURE_RECOGNITION -> {
                // 暂时不支持手势识别，抛出异常
                throw UnsupportedOperationException("手势识别功能暂时不可用")
            }
            VisionDetectionType.OBJECT_DETECTION -> {
                // 暂时不支持物体检测，抛出异常
                throw UnsupportedOperationException("物体检测功能暂时不可用")
            }
        }
        
        // 设置检测器监听器来接收实时流检测结果
        detector.setListener(object : DetectorListener {
            override fun onResults(result: com.airobot.aivision.core.VisionResult) {
                Timber.d("$TAG: 🎯 收到检测器结果: ${result.detections.size}个检测结果")
                
                // 在协程中处理结果
                serviceScope.launch {
                    try {
                        // 转换VisionKit结果为domain模型
                        val domainResult = convertVisionResultToDomain(result, type)
                        
                        // 发送检测结果
                        val emitResult = _detectionResults.tryEmit(domainResult)
                        if (!emitResult) {
                            Timber.w("$TAG: ⚠️ 检测结果发送失败，缓冲区可能已满")
                        } else {
                            Timber.d("$TAG: ✅ 检测结果已发送到flow")
                        }
                        
                        // 详细的检测日志
                        if (domainResult.detections.isNotEmpty()) {
                            val summary = domainResult.detections.joinToString(", ") { detection ->
                                "${detection.displayName}(${String.format("%.2f", detection.score)})"
                            }
                            Timber.i("$TAG: 🔍 [${type.name}] 检测结果: $summary")
                            
                            // 详细的检测信息
                            domainResult.detections.forEachIndexed { index, detection ->
                                val bbox = detection.boundingBox
                                val landmarks = if (detection.landmarks.isNotEmpty()) 
                                    " | 关键点数量: ${detection.landmarks.size}" else ""
                                Timber.d("$TAG:   [$index] ${detection.displayName} 置信度=${String.format("%.3f", detection.score)} " +
                                        "边界框=[${String.format("%.1f", bbox?.left ?: 0f)},${String.format("%.1f", bbox?.top ?: 0f)}," +
                                        "${String.format("%.1f", bbox?.right ?: 0f)},${String.format("%.1f", bbox?.bottom ?: 0f)}]$landmarks")
                            }
                        } else {
                            // 定期输出无检测结果的日志(每60帧输出一次，约2秒一次)
                            if (frameCount % 60 == 0L) {
                                Timber.i("$TAG: 🔍 [${type.name}] 检测结果: ")
                            }
                        }
                        
                    } catch (e: Exception) {
                        Timber.e(e, "$TAG: ❌ 处理检测结果时出错")
                    }
                }
            }
            
            override fun onError(error: String, cause: Throwable?) {
                Timber.e(cause, "$TAG: ❌ 检测器错误: $error")
                serviceScope.launch {
                    _detectionState.value = VisionDetectionState.Error(error, cause)
                }
            }
            
            override fun onStateChanged(state: DetectorState) {
                Timber.d("$TAG: 🔄 检测器状态变化: $state")
                serviceScope.launch {
                    when (state) {
                        is DetectorState.Ready -> _detectionState.value = VisionDetectionState.Ready
                        is DetectorState.Processing -> _detectionState.value = VisionDetectionState.Processing(type)
                        is DetectorState.Error -> _detectionState.value = VisionDetectionState.Error(state.message, state.cause)
                        else -> { /* 其他状态不需要特殊处理 */ }
                    }
                }
            }
        })
        
        return detector
    }
    
    /**
     * 启动相机流检测
     */
    private fun startCameraDetection() {
        try {
            // 检查相机权限
            val cameraPermission = PermissionChecker.checkSelfPermission(
                context, 
                Manifest.permission.CAMERA
            )
            
            if (cameraPermission != PermissionChecker.PERMISSION_GRANTED) {
                Timber.e("$TAG: ❌ 相机权限未授予")
                _detectionState.value = VisionDetectionState.Error("相机权限未授予")
                return
            }
            
            Timber.i("$TAG: ✅ 相机权限已授予")
            
            val provider = cameraProvider ?: run {
                Timber.e("$TAG: ❌ CameraProvider 为 null")
                return
            }
            
            Timber.i("$TAG: 📷 开始配置摄像头...")
            
            // 重置帧计数器
            frameCount = 0L
            
            // 解绑之前的用例
            provider.unbindAll()
            Timber.i("$TAG: 📷 已解绑所有之前的相机用例")
            
            // 详细检查可用摄像头
            val hasFrontCamera = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
            val hasBackCamera = provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
            
            Timber.i("$TAG: 📷 摄像头可用性检查:")
            Timber.i("$TAG: 📷 - 前置摄像头: $hasFrontCamera")
            Timber.i("$TAG: 📷 - 后置摄像头: $hasBackCamera")
            
            // 检查是否有前置摄像头
            val cameraSelector = if (hasFrontCamera) {
                Timber.i("$TAG: 📷 ✅ 选择前置摄像头")
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else if (hasBackCamera) {
                Timber.w("$TAG: ⚠️ 前置摄像头不可用，使用后置摄像头")
                CameraSelector.DEFAULT_BACK_CAMERA
            } else {
                Timber.e("$TAG: ❌ 没有可用的摄像头")
                _detectionState.value = VisionDetectionState.Error("没有可用的摄像头")
                return
            }
            
            // 配置图像分析 - 简化配置以提高兼容性
            imageAnalysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setTargetResolution(android.util.Size(640, 480)) // 固定分辨率以提高兼容性
                .build()
            
            // 设置分析器并添加详细的日志记录
            imageAnalysis?.setAnalyzer(cameraExecutor) { imageProxy ->
                try {
                    Timber.i("$TAG: 📸 [FRAME_RECEIVED] 收到新帧: ${imageProxy.width}x${imageProxy.height}, format=${imageProxy.format}")
                    processImageProxy(imageProxy)
                } catch (e: Exception) {
                    Timber.e(e, "$TAG: ❌ 分析器处理帧时出错")
                    imageProxy.close()
                }
            }
            
            Timber.i("$TAG: 📷 图像分析器配置完成")
            Timber.i("$TAG: 📷 - 分辨率: 640x480")
            Timber.i("$TAG: 📷 - 背压策略: KEEP_ONLY_LATEST")
            Timber.i("$TAG: 📷 - 执行器: ${cameraExecutor}")
            
            // 确保生命周期拥有者处于活跃状态
            currentCameraLifecycleOwner = createCameraLifecycleOwner()
            
            // 使用协程延迟而不是阻塞主线程
            serviceScope.launch {
                delay(200) // 延迟以确保资源完全释放
                
                try {
                    // 绑定用例到相机 - 使用自定义生命周期拥有者
                    camera = provider.bindToLifecycle(
                        currentCameraLifecycleOwner!!,
                        cameraSelector,
                        imageAnalysis
                    )
                    
                    Timber.i("$TAG: 📷 ✅ 相机绑定成功!")
                    Timber.i("$TAG: 📷 相机信息: ${camera?.cameraInfo?.cameraSelector}")
                    Timber.i("$TAG: 📷 相机状态: ${camera?.cameraInfo?.cameraState?.value}")
                    Timber.i("$TAG: 📷 检测器类型: ${currentDetectionType?.name}")
                    Timber.i("$TAG: 📷 视觉检测器: ${currentVisionDetector?.javaClass?.simpleName}")
                    
                    // 验证图像分析器
                    imageAnalysis?.let { analysis ->
                        try {
                            Timber.i("$TAG: 📷 图像分析器验证: ${analysis.resolutionInfo}")
                            Timber.i("$TAG: 📷 分析器配置完成")
                        } catch (e: Exception) {
                            Timber.w("$TAG: ⚠️ 获取分析器信息时出错: ${e.message}")
                        }
                    }
                    
                    // 启动一个协程检查帧是否开始接收
                    launch {
                        delay(3000) // 等待3秒
                        if (frameCount == 0L) {
                            Timber.w("$TAG: ⚠️ 3秒后仍未收到任何帧！可能存在问题")
                            Timber.w("$TAG: ⚠️ 当前状态检查:")
                            Timber.w("$TAG: ⚠️ - Camera: ${camera != null}")
                            Timber.w("$TAG: ⚠️ - ImageAnalysis: ${imageAnalysis != null}")
                            Timber.w("$TAG: ⚠️ - 生命周期状态: ${currentCameraLifecycleOwner?.lifecycle?.currentState}")
                        } else {
                            Timber.i("$TAG: 📸 ✅ 相机帧接收正常，已收到 $frameCount 帧")
                        }
                    }
                    
                } catch (e: Exception) {
                    Timber.e(e, "$TAG: ❌ 相机绑定失败: ${e.message}")
                    _detectionState.value = VisionDetectionState.Error("相机绑定失败", e)
                }
            }
            
        } catch (e: Exception) {
            Timber.e(e, "$TAG: ❌ 启动相机流失败: ${e.message}")
            _detectionState.value = VisionDetectionState.Error("相机配置失败", e)
        }
    }
    
    /**
     * 处理相机图像帧
     */
    private fun processImageProxy(imageProxy: ImageProxy) {
        try {
            val detector = currentVisionDetector
            val detectionType = currentDetectionType
            
            // 添加帧接收计数器和详细日志
            frameCount++
            
            // 每10帧输出一次详细日志，前5帧始终输出
            if (frameCount <= 5 || frameCount % 10 == 0L) {
                Timber.i("$TAG: 📸 ===== 收到摄像头帧 #$frameCount =====")
                Timber.i("$TAG: 📸 帧尺寸: ${imageProxy.width}x${imageProxy.height}")
                Timber.i("$TAG: 📸 帧格式: ${imageProxy.format}")
                Timber.i("$TAG: 📸 时间戳: ${imageProxy.imageInfo.timestamp}")
            } else if (frameCount % 30 == 0L) {
                Timber.i("$TAG: 📸 收到摄像头帧 #$frameCount")
            }
            
            if (detector == null || detectionType == null) {
                Timber.w("$TAG: ⚠️ 检测器或检测类型为空，跳过帧处理")
                Timber.w("$TAG: ⚠️ 检测器状态: detector=${detector != null}, type=$detectionType")
                imageProxy.close()
                return
            }
            
            if (frameCount <= 5) {
                Timber.i("$TAG: 📸 准备开始检测处理...")
            }
        
        serviceScope.launch {
            val processingStartTime = System.currentTimeMillis()
            
            try {
                // 使用检测器处理图像帧
                // 检测器监听器会处理结果，这里直接调用detectLiveStream让检测器处理图像
                detector.detectLiveStream(imageProxy).fold(
                    onSuccess = { _ ->
                        // 结果会通过监听器传递，这里不需要处理
                        Timber.d("$TAG: 🎯 图像帧已提交给检测器处理")
                    },
                    onFailure = { error ->
                        Timber.e(error, "$TAG: ❌ 检测处理失败: ${error.message}")
                    }
                )
                
                // 检测性能统计 - 修复时间计算
                val processingTime = System.currentTimeMillis() - processingStartTime
                if (processingTime > 100) { // 如果处理时间超过100ms则记录
                    Timber.w("$TAG: ⚠️ 检测处理耗时较长: ${processingTime}ms")
                }
                
                // 每200帧输出一次性能统计
                if (frameCount % 200 == 0L) {
                    val frameTimestamp = imageProxy.imageInfo.timestamp / 1_000_000 // 转换为毫秒
                    val frameAge = System.currentTimeMillis() - frameTimestamp
                    Timber.d("$TAG: 📊 [Frame #${frameCount}] 处理耗时: ${processingTime}ms, 帧延迟: ${frameAge}ms")
                }
                
            } catch (e: Exception) {
                Timber.e(e, "$TAG: ❌ 图像处理异常: ${e.message}")
            } finally {
                imageProxy.close()
            }
        }
        } catch (e: Exception) {
            Timber.e(e, "$TAG: ❌ processImageProxy 异常")
            try {
                imageProxy.close()
            } catch (closeEx: Exception) {
                Timber.e(closeEx, "$TAG: ❌ 关闭imageProxy时也出错")
            }
        }
    }
    
    /**
     * 转换视觉检测结果为domain模型
     */
    private fun convertVisionResultToDomain(
        visionResult: com.airobot.aivision.core.VisionResult,
        detectionType: VisionDetectionType
    ): VisionDetectionResult {
        Timber.d("$TAG: 🔄 开始转换VisionResult到Domain模型")
        Timber.d("$TAG: 🔄 VisionResult详情: detections=${visionResult.detections.size}, inferenceTime=${visionResult.inferenceTime}ms")
        
        // 详细记录每个检测结果
        visionResult.detections.forEachIndexed { index, detection ->
            Timber.d("$TAG: 🔄 检测[$index]: confidence=${detection.confidence}, categories=${detection.categories.size}, boundingBox=${detection.boundingBox}")
            detection.categories.forEachIndexed { catIndex, category ->
                Timber.d("$TAG: 🔄   Category[$catIndex]: label=${category.label}, displayName=${category.displayName}, score=${category.score}")
            }
        }
        
        val detections = visionResult.detections.map { visionDetection ->
            val category = visionDetection.categories.firstOrNull()
            
            // 如果没有categories，使用检测的confidence作为score
            val score = category?.score ?: visionDetection.confidence
            val displayName = category?.displayName ?: category?.label ?: "人脸" // 默认为"人脸"
            
            Timber.d("$TAG: 🔄 转换检测项: displayName=$displayName, score=$score")
            
            Detection(
                id = "detection_${System.currentTimeMillis()}_${visionDetection.hashCode()}",
                category = getCategoryName(detectionType),
                displayName = displayName,
                score = score,
                boundingBox = visionDetection.boundingBox?.let { bbox ->
                    Timber.d("$TAG: 🔄 边界框: left=${bbox.left}, top=${bbox.top}, right=${bbox.right}, bottom=${bbox.bottom}")
                    BoundingBox(
                        left = bbox.left,
                        top = bbox.top,
                        right = bbox.right,
                        bottom = bbox.bottom
                    )
                },
                landmarks = visionDetection.keyPoints.map { keyPoint ->
                    Landmark(
                        x = keyPoint.x,
                        y = keyPoint.y,
                        z = 0f, // 设为0
                        type = keyPoint.label ?: "unknown"
                    )
                }
            )
        }
        
        val domainResult = VisionDetectionResult(
            type = detectionType,
            detections = detections,
            timestamp = System.currentTimeMillis()
        )
        
        Timber.d("$TAG: 🔄 转换完成: Domain检测结果数量=${domainResult.detections.size}")
        domainResult.detections.forEachIndexed { index, detection ->
            Timber.d("$TAG: 🔄 Domain检测[$index]: ${detection.displayName}, score=${detection.score}")
        }
        
        return domainResult
    }
    
    /**
     * 获取检测类型对应的分类名称
     */
    private fun getCategoryName(type: VisionDetectionType): String {
        return when (type) {
            VisionDetectionType.FACE_DETECTION -> "人脸检测"
            VisionDetectionType.GESTURE_RECOGNITION -> "手势识别"
            VisionDetectionType.OBJECT_DETECTION -> "物体检测"
        }
    }

    override suspend fun stopDetection(): Result<Unit> {
        return try {
            stopCurrentDetection()
            _detectionState.value = VisionDetectionState.Ready
            Timber.i("$TAG: 🛑 检测已停止")
            Result.success(Unit)
        } catch (e: Exception) {
            Timber.e(e, "$TAG: ❌ 停止检测时出错")
            Result.failure(e)
        }
    }
    
    private suspend fun stopCurrentDetection() {
        try {
            // 停止相机
            cameraProvider?.unbindAll()
            camera = null
            preview = null
            imageAnalysis = null
            
            // 销毁生命周期拥有者
            currentCameraLifecycleOwner?.destroy()
            currentCameraLifecycleOwner = null
            
            // 释放检测器
            currentVisionDetector?.release()
            currentVisionDetector = null
            currentDetectionType = null
            
            // 重置计数器
            frameCount = 0L
            
            Timber.i("$TAG: 🛑 当前检测已停止，资源已清理")
            
        } catch (e: Exception) {
            Timber.e(e, "$TAG: 停止检测时出错")
        }
    }
    
    override suspend fun release() {
        try {
            stopCurrentDetection()
            cameraExecutor.shutdown()
            serviceScope.cancel()
            _detectionState.value = VisionDetectionState.Uninitialized
            isInitialized = false
            Timber.i("$TAG: 🧹 视觉服务资源已释放")
        } catch (e: Exception) {
            Timber.e(e, "$TAG: ❌ 释放资源时出错")
        }
    }
    
    override fun setCameraPermission(hasPermission: Boolean) {
        _hasCameraPermission.value = hasPermission
        Timber.d("$TAG: 📷 设置摄像头权限: $hasPermission")
        
        if (!hasPermission && currentDetectionType != null) {
            // 权限被撤销，停止检测
            serviceScope.launch {
                stopDetection()
                _detectionState.value = VisionDetectionState.Error("摄像头权限被撤销")
            }
        }
    }
    
    /**
     * 获取前置摄像头ID
     */
    private fun getFrontCameraId(): String? {
        return try {
            cameraManager.cameraIdList.find { cameraId ->
                val characteristics = cameraManager.getCameraCharacteristics(cameraId)
                characteristics.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
            }
        } catch (e: Exception) {
            Timber.e(e, "$TAG: 获取前置摄像头ID失败")
            null
        }
    }
    
    /**
     * 获取后置摄像头ID
     */
    private fun getBackCameraId(): String? {
        return try {
            cameraManager.cameraIdList.find { cameraId ->
                val characteristics = cameraManager.getCameraCharacteristics(cameraId)
                characteristics.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }
        } catch (e: Exception) {
            Timber.e(e, "$TAG: 获取后置摄像头ID失败")
            null
        }
    }
} 