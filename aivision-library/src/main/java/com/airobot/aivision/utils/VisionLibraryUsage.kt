package com.airobot.aivision.utils

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import com.airobot.aivision.compose.VisionCameraView
import com.airobot.aivision.compose.VisionDebugView
import com.airobot.aivision.core.*
import com.airobot.aivision.viewmodel.VisionViewModel

/**
 * AI Vision 库使用示例
 * 
 * 这个文件展示了如何在其他项目中集成和使用 aivision-library
 * 
 * 基本用法：
 * 1. 添加库依赖
 * 2. 创建 VisionViewModel
 * 3. 使用 VisionCameraView 进行实时检测
 * 4. 可选：使用 VisionDebugView 进行调试
 */

/**
 * 最简单的使用示例 - 只需要几行代码就能实现人脸检测
 */
@Composable
fun SimpleVisionExample() {
    val viewModel: VisionViewModel = viewModel()
    val context = LocalContext.current
    
    // 初始化检测器
    LaunchedEffect(Unit) {
        viewModel.initializeFaceDetector(
            context = context,
            confidence = 0.5f,
            delegateType = DelegateType.GPU
        )
    }
    
    // 获取检测器
    val detector = viewModel.getCurrentDetector()
    
    if (detector != null) {
        VisionCameraView(
            detector = detector,
            onResults = { result ->
                // 处理检测结果
                println("检测到 ${result.detections.size} 个人脸")
            },
            onError = { error, _ ->
                // 处理错误
                println("检测错误: $error")
            }
        )
    } else {
        // 显示加载中状态
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
    }
}

/**
 * 完整的示例应用 - 包含相机视图和调试界面
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullVisionExample() {
    val viewModel: VisionViewModel = viewModel()
    val context = LocalContext.current
    var showDebug by remember { mutableStateOf(false) }
    
    // 初始化检测器
    LaunchedEffect(Unit) {
        viewModel.initializeFaceDetector(
            context = context,
            confidence = 0.5f,
            delegateType = DelegateType.GPU
        )
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI Vision Demo") },
                actions = {
                    IconButton(
                        onClick = { showDebug = !showDebug }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = if (showDebug) "显示相机" else "显示调试"
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            val detector = viewModel.getCurrentDetector()
            
            if (detector != null) {
                if (showDebug) {
                    // 调试界面
                    VisionDebugView(
                        viewModel = viewModel,
                        onExportDebugReport = { report ->
                            // 导出调试报告的逻辑
                            println("调试报告:\n$report")
                        }
                    )
                } else {
                    // 相机界面
                    VisionCameraView(
                        detector = detector,
                        onResults = { result ->
                            // 处理检测结果
                            if (result.detections.isNotEmpty()) {
                                val detection = result.detections.first()
                                println("检测到人脸，置信度: ${detection.confidence}")
                            }
                        },
                        onError = { error, cause ->
                            println("检测错误: $error")
                            cause?.printStackTrace()
                        }
                    )
                }
            } else {
                // 加载状态
                LoadingScreen()
            }
        }
    }
}

@Composable
private fun LoadingScreen() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator()
            Text("正在初始化AI视觉检测器...")
        }
    }
}

/**
 * 自定义配置示例
 */
@Composable
fun CustomConfigExample() {
    val viewModel: VisionViewModel = viewModel()
    val context = LocalContext.current
    
    // 使用自定义配置初始化
    LaunchedEffect(Unit) {
        viewModel.initializeFaceDetector(
            context = context,
            confidence = 0.7f,  // 更高的置信度阈值
            delegateType = DelegateType.CPU,  // 强制使用CPU
            runningMode = RunningMode.LIVE_STREAM
        )
    }
    
    val detector = viewModel.getCurrentDetector()
    
    if (detector != null) {
        VisionCameraView(
            detector = detector,
            preferFrontCamera = false,  // 使用后置摄像头
            onResults = { result ->
                // 自定义结果处理
                result.detections.forEach { detection ->
                    println("人脸位置: ${detection.boundingBox}")
                    println("置信度: ${detection.confidence}")
                }
            }
        )
    }
}

/**
 * 在现有项目中集成的示例
 */
object VisionIntegrationHelper {
    
    /**
     * 创建并配置 VisionViewModel
     */
    fun createVisionViewModel(context: Context): VisionViewModel {
        val viewModel = VisionViewModel()
        
        // 可以在这里预配置一些设置
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
            viewModel.initializeFaceDetector(
                context = context,
                confidence = 0.5f,
                delegateType = DelegateType.GPU
            )
        }
        
        return viewModel
    }
    
    /**
     * 检测结果处理器示例
     */
    class VisionResultHandler {
        fun handleFaceDetection(result: VisionResult) {
            println("检测结果时间戳: ${result.timestamp}")
            println("推理时间: ${result.inferenceTime}ms")
            println("图像尺寸: ${result.inputImageWidth}x${result.inputImageHeight}")
            
            result.detections.forEachIndexed { index, detection ->
                println("人脸 #$index:")
                println("  位置: (${detection.boundingBox.left}, ${detection.boundingBox.top}) - " +
                       "(${detection.boundingBox.right}, ${detection.boundingBox.bottom})")
                println("  置信度: ${detection.confidence}")
                
                detection.categories.forEach { category ->
                    println("  分类: ${category.label} (${category.score})")
                }
            }
        }
    }
    
    /**
     * 错误处理器示例
     */
    class VisionErrorHandler {
        fun handleError(error: String, cause: Throwable?) {
            println("AI Vision 错误: $error")
            cause?.let {
                println("原因: ${it.message}")
                it.printStackTrace()
            }
            
            // 可以在这里添加错误报告逻辑
            // 例如：发送到分析服务、显示用户友好的错误消息等
        }
    }
}

/**
 * 最佳实践建议：
 * 
 * 1. 权限管理：
 *    确保在使用前已经获得 CAMERA 权限
 * 
 * 2. 生命周期管理：
 *    VisionViewModel 会自动处理检测器的生命周期，
 *    但建议在不需要时及时释放资源
 * 
 * 3. 性能优化：
 *    - 优先使用 GPU 委托以获得更好的性能
 *    - 根据具体场景调整置信度阈值
 *    - 在后台线程处理检测结果
 * 
 * 4. 错误处理：
 *    - 始终设置错误处理回调
 *    - GPU 不可用时会自动回退到 CPU
 *    - 提供用户友好的错误提示
 * 
 * 5. 调试：
 *    - 使用 VisionDebugView 进行性能监控和问题排查
 *    - 查看调试报告了解详细信息
 * 
 * 6. 集成到现有项目：
 *    - 可以与现有的相机系统共存
 *    - 支持自定义 UI 覆盖层
 *    - 易于与其他 AI 功能组合使用
 */ 