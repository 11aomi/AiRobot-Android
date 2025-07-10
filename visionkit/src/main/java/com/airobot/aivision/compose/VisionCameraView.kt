package com.airobot.aivision.compose

import android.Manifest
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
import com.airobot.aivision.detectors.FaceDetector
import com.airobot.aivision.detectors.GestureDetector
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * AI视觉识别相机Compose组件
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun VisionCameraView(
    detector: VisionDetector,
    modifier: Modifier = Modifier,
    onResults: (VisionResult) -> Unit = {},
    onError: (String, Throwable?) -> Unit = { _, _ -> },
    enableOverlay: Boolean = true,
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
        when (detector) {
            is FaceDetector -> {
                detector.setListener(object : DetectorListener {
                    override fun onResults(result: VisionResult) {
                        latestResult = result
                        onResults(result)
                    }
                    
                    override fun onError(error: String, cause: Throwable?) {
                        onError(error, cause)
                    }
                })
            }
            is GestureDetector -> {
                detector.setListener(object : DetectorListener {
                    override fun onResults(result: VisionResult) {
                        latestResult = result
                        onResults(result)
                    }
                    
                    override fun onError(error: String, cause: Throwable?) {
                        onError(error, cause)
                    }
                })
            }
        }
    }
    
    // 处理权限
    if (!cameraPermissionState.hasPermission) {
        LaunchedEffect(cameraPermissionState) {
            cameraPermissionState.launchPermissionRequest()
        }
        
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (cameraPermissionState.shouldShowRationale) {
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
                setupCamera(view, lifecycleOwner, detector)?.let {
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
 * 设置相机
 */
private suspend fun setupCamera(
    previewView: PreviewView,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    detector: VisionDetector
): ProcessCameraProvider? {
    return try {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(previewView.context)
        val cameraProvider = cameraProviderFuture.get()
        
        // 创建预览用例
        val preview = Preview.Builder()
            .setTargetAspectRatio(AspectRatio.RATIO_4_3)
            .build()
            .also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
        
        // 创建图像分析用例
        val imageAnalyzer = ImageAnalysis.Builder()
            .setTargetAspectRatio(AspectRatio.RATIO_4_3)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .build()
            .also { analyzer ->
                val executor = Executors.newSingleThreadExecutor()
                analyzer.setAnalyzer(executor) { imageProxy ->
                    // 异步检测
                    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                        detector.detectLiveStream(imageProxy)
                    }
                }
            }
        
        // 选择摄像头（前置）
        val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
        
        // 解绑之前的用例
        cameraProvider.unbindAll()
        
        // 绑定用例到生命周期
        cameraProvider.bindToLifecycle(
            lifecycleOwner,
            cameraSelector,
            preview,
            imageAnalyzer
        )
        
        cameraProvider
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

/**
 * 默认覆盖层组件
 */
@Composable
private fun BoxScope.DefaultOverlay(result: VisionResult) {
    // 检测类型标识
    val detectionType = result.detections.firstOrNull()?.let {
        if (it.keyPoints.size == 21) "手势识别" else "人脸检测"
    } ?: "未知"
    
    Card(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = detectionType,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            
            Text(
                text = "检测到 ${result.detections.size} 个对象",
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
                
                // 显示手势识别的具体手势
                if (topDetection.keyPoints.size == 21 && topDetection.categories.isNotEmpty()) {
                    val gesture = topDetection.categories.first()
                    if (gesture.score > 0.5f) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = getGestureIcon(gesture.label),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = gesture.displayName,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 手势图标映射
 */
private fun getGestureIcon(gestureLabel: String): String {
    return when (gestureLabel.lowercase()) {
        "thumb_up", "点赞" -> "👍"
        "thumb_down", "点踩" -> "👎"  
        "victory", "胜利手势" -> "✌️"
        "closed_fist", "握拳" -> "✊"
        "open_palm", "张开手掌" -> "🖐️"
        "iloveyou", "我爱你" -> "🤟"
        "pointing_up", "指向上方" -> "☝️"
        else -> "🤏"
    }
} 