package com.airobot.aivision.compose

import android.Manifest
import android.util.Log
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.airobot.aivision.core.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * AI视觉识别相机Compose组件 - 基于app模块成功验证的相机初始化逻辑
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun VisionCameraView(
    detector: VisionDetector,
    modifier: Modifier = Modifier,
    onResults: (VisionResult) -> Unit = {},
    onError: (String, Throwable?) -> Unit = { _, _ -> },
    enableOverlay: Boolean = true,
    preferFrontCamera: Boolean = true, // 默认使用前置摄像头（适合人脸检测）
    overlayContent: @Composable BoxScope.(VisionResult?) -> Unit = { result ->
        result?.let { DefaultOverlay(it) }
    }
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    
    // 权限状态
    val cameraPermissionState = rememberPermissionState(Manifest.permission.CAMERA)
    
    // 相机状态
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var latestResult by remember { mutableStateOf<VisionResult?>(null) }
    
    // 初始化检测器
    LaunchedEffect(detector) {
        detector.initialize()
    }
    
    // 设置检测器监听器
    LaunchedEffect(detector) {
        if (detector is com.airobot.aivision.detectors.FaceDetector) {
            detector.setListener(object : DetectorListener {
                override fun onResults(result: VisionResult) {
                    latestResult = result
                    onResults(result)
                }
                
                override fun onError(error: String, cause: Throwable?) {
                    onError(error, cause)
                }
                
                override fun onStateChanged(state: DetectorState) {
                    Log.d("VisionCameraView", "检测器状态变化: $state")
                }
            })
        }
    }
    
    // 处理权限
    if (!cameraPermissionState.status.isGranted) {
        LaunchedEffect(cameraPermissionState) {
            cameraPermissionState.launchPermissionRequest()
        }
        
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (cameraPermissionState.status.shouldShowRationale) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("需要相机权限以使用AI视觉功能")
                    Button(
                        onClick = { cameraPermissionState.launchPermissionRequest() }
                    ) {
                        Text("授予权限")
                    }
                }
            } else {
                CircularProgressIndicator()
            }
        }
        return
    }
    
    // 主界面
    Box(modifier = modifier.fillMaxSize()) {
        // 相机预览
        AndroidView(
            factory = { context ->
                PreviewView(context).apply {
                    previewView = this
                    scaleType = PreviewView.ScaleType.FILL_START
                }
            },
            modifier = Modifier.fillMaxSize()
        ) { view ->
            // 设置相机
            coroutineScope.launch {
                setupCamera(view, lifecycleOwner, detector, preferFrontCamera)?.let {
                    cameraProvider = it
                }
            }
        }
        
        // 覆盖层
        if (enableOverlay) {
            overlayContent(latestResult)
        }
    }
    
    // 生命周期管理
    DisposableEffect(lifecycleOwner) {
        onDispose {
            cameraProvider?.unbindAll()
            coroutineScope.launch {
                detector.release()
            }
        }
    }
}

/**
 * 设置相机 - 基于app模块的成功实现，包含完整的相机选择和调试逻辑
 */
private suspend fun setupCamera(
    previewView: PreviewView,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    detector: VisionDetector,
    preferFrontCamera: Boolean = true
): ProcessCameraProvider? {
    return try {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(previewView.context)
        val cameraProvider = cameraProviderFuture.get()
        
        Log.d("VisionCameraView", "开始设置相机")
        
        // 检测并记录摄像头信息（基于app模块的实现）
        detectAndLogCameraInfo(cameraProvider)
        
        // 选择最佳的摄像头（基于app模块的成功经验）
        val cameraSelector = if (preferFrontCamera) {
            getBestFrontCameraSelector(cameraProvider) ?: getBestBackCameraSelector(cameraProvider)
        } else {
            getBestBackCameraSelector(cameraProvider) ?: getBestFrontCameraSelector(cameraProvider)
        } ?: throw IllegalStateException("没有找到可用的摄像头")
        
        // 创建预览用例
        val preview = Preview.Builder()
            .setTargetAspectRatio(AspectRatio.RATIO_4_3)
            .setTargetRotation(previewView.display.rotation)
            .build()
            .also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
        
        // 创建图像分析用例
        val imageAnalyzer = ImageAnalysis.Builder()
            .setTargetAspectRatio(AspectRatio.RATIO_4_3)
            .setTargetRotation(previewView.display.rotation)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()
            .also { analyzer ->
                val executor = Executors.newSingleThreadExecutor()
                analyzer.setAnalyzer(executor) { imageProxy ->
                    try {
                        // 检测器监听器已在主组件中设置，这里不需要重复设置
                        
                        // 异步检测
                        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                            val result = detector.detectLiveStream(imageProxy)
                            if (result.isFailure) {
                                result.exceptionOrNull()?.let { exception ->
                                    Log.e("VisionCameraView", "检测失败: ${exception.message}", exception)
                                }
                            }
                            // 对于实时流，实际结果通过监听器返回
                            imageProxy.close()
                        }
                    } catch (e: Exception) {
                        Log.e("VisionCameraView", "图像分析失败", e)
                        imageProxy.close()
                    }
                }
            }
        
        // 解绑之前的用例
        cameraProvider.unbindAll()
        
        // 绑定用例到生命周期
        val camera = cameraProvider.bindToLifecycle(
            lifecycleOwner,
            cameraSelector,
            preview,
            imageAnalyzer
        )
        
        // 记录成功绑定的摄像头信息（基于app模块的实现）
        val isUsingFront = cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) && 
                          cameraSelector == CameraSelector.DEFAULT_FRONT_CAMERA
        val cameraType = if (isUsingFront) "前置摄像头" else "后置摄像头"
        Log.i("VisionCameraView", "成功绑定 $cameraType")
        
        cameraProvider
    } catch (e: Exception) {
        Log.e("VisionCameraView", "相机设置失败", e)
        null
    }
}

/**
 * 检测并记录摄像头信息 - 基于app模块的成功实现
 */
private fun detectAndLogCameraInfo(cameraProvider: ProcessCameraProvider) {
    Log.d("VisionCameraView", "=== 相机检测开始 ===")
    
    // 使用CameraX的默认选择器进行检测
    val hasFrontCamera = cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
    val hasBackCamera = cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
    
    Log.d("VisionCameraView", "默认前置摄像头可用: $hasFrontCamera")
    Log.d("VisionCameraView", "默认后置摄像头可用: $hasBackCamera")
    
    // 显示设备摄像头总数
    val availableCameras = cameraProvider.availableCameraInfos
    Log.d("VisionCameraView", "设备总摄像头数量: ${availableCameras.size}")
    
    Log.d("VisionCameraView", "=== 相机检测结束 ===")
}

/**
 * 获取最佳的前置摄像头选择器 - 基于app模块的成功实现
 */
private fun getBestFrontCameraSelector(cameraProvider: ProcessCameraProvider): CameraSelector? {
    // 直接使用CameraX的默认前置摄像头选择器（Google推荐的最佳实践）
    if (cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
        Log.i("VisionCameraView", "使用默认前置摄像头选择器")
        return CameraSelector.DEFAULT_FRONT_CAMERA
    }
    
    // 备用方案：手动创建前置摄像头选择器
    try {
        val frontSelector = CameraSelector.Builder()
            .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
            .build()
            
        if (cameraProvider.hasCamera(frontSelector)) {
            Log.i("VisionCameraView", "使用手动创建的前置摄像头选择器")
            return frontSelector
        } else {
            Log.w("VisionCameraView", "手动创建的前置摄像头选择器不可用")
        }
    } catch (e: Exception) {
        Log.e("VisionCameraView", "创建前置摄像头选择器失败: ${e.message}")
    }
    
    Log.w("VisionCameraView", "未找到可用的前置摄像头")
    return null
}

/**
 * 获取最佳的后置摄像头选择器 - 基于app模块的成功实现
 */
private fun getBestBackCameraSelector(cameraProvider: ProcessCameraProvider): CameraSelector? {
    if (cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
        Log.i("VisionCameraView", "使用默认后置摄像头选择器")
        return CameraSelector.DEFAULT_BACK_CAMERA
    }
    
    try {
        val backSelector = CameraSelector.Builder()
            .requireLensFacing(CameraSelector.LENS_FACING_BACK)
            .build()
            
        if (cameraProvider.hasCamera(backSelector)) {
            Log.i("VisionCameraView", "使用手动创建的后置摄像头选择器")
            return backSelector
        } else {
            Log.w("VisionCameraView", "手动创建的后置摄像头选择器不可用")
        }
    } catch (e: Exception) {
        Log.e("VisionCameraView", "创建后置摄像头选择器失败: ${e.message}")
    }
    
    return null
}

/**
 * 默认覆盖层组件 - 改进版本，显示更多调试信息
 */
@Composable
private fun BoxScope.DefaultOverlay(result: VisionResult) {
    // 检测结果信息卡片
    Card(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "检测结果",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "人脸数量: ${result.detections.size}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "推理时间: ${result.inferenceTime}ms",
                style = MaterialTheme.typography.bodySmall
            )
            
            if (result.detections.isNotEmpty()) {
                val topDetection = result.detections.first()
                Text(
                    text = "置信度: ${String.format("%.2f", topDetection.confidence)}",
                    style = MaterialTheme.typography.bodySmall
                )
                
                // 显示边界框信息
                Text(
                    text = "位置: ${String.format("%.0f,%.0f", 
                        topDetection.boundingBox.left, 
                        topDetection.boundingBox.top)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            
            // FPS计算
            val fps = if (result.inferenceTime > 0) 1000f / result.inferenceTime else 0f
            Text(
                text = "FPS: ${String.format("%.1f", fps)}",
                style = MaterialTheme.typography.bodySmall,
                color = if (fps > 20) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
        }
    }
    
    // 顶部状态栏
    Card(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (result.detections.isNotEmpty()) 
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
            else 
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
        )
    ) {
        Text(
            text = if (result.detections.isNotEmpty()) "✓ 检测中" else "准备就绪",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (result.detections.isNotEmpty()) 
                MaterialTheme.colorScheme.onPrimaryContainer
            else 
                MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
} 