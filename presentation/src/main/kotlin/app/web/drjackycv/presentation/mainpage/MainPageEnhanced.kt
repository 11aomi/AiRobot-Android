package app.web.drjackycv.presentation.mainpage

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.pointer.pointerInput
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import app.web.drjackycv.presentation.animation.AdaptedRiveAnimation
import app.web.drjackycv.presentation.animation.RiveAnimationController
import app.web.drjackycv.presentation.chat.ChatDialog
import app.web.drjackycv.presentation.chassis.ChassisDataView
import app.web.drjackycv.presentation.voice.VoiceAssistantViewModel
import kotlinx.coroutines.delay
import timber.log.Timber
import com.airobot.aivision.compose.VisionCameraView
import com.airobot.aivision.core.DelegateType
import com.airobot.aivision.core.RunningMode
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border

/**
 * 增强版的主页面，整合了所有新功能
 * 保持与原有MainPageScreen相同的参数结构
 */
@Composable
fun EnhancedMainPageScreen(
    sidebarContent: @Composable () -> Unit,
    chassisContent: @Composable () -> Unit,
    chatContent: @Composable () -> Unit,
    riveContent: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
    mainViewModel: MainPageViewModel = hiltViewModel(),
    voiceViewModel: VoiceAssistantViewModel = hiltViewModel(),
    animationController: RiveAnimationController? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as? androidx.activity.ComponentActivity
    
    // 权限请求器
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        Timber.d("录音权限请求结果: $isGranted")
        voiceViewModel.updatePermissionState(isGranted)
    }
    
    // 摄像头权限请求器
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        Timber.d("摄像头权限请求结果: $isGranted")
        mainViewModel.setCameraPermission(isGranted)
        if (isGranted) {
            mainViewModel.initializeVision()
        }
    }
    
    // 检查并请求录音/摄像头权限
    LaunchedEffect(Unit) {
        val hasRecordPermission = ContextCompat.checkSelfPermission(
            context, 
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        
        Timber.d("当前录音权限状态: $hasRecordPermission")
        voiceViewModel.updatePermissionState(hasRecordPermission)
        
        // 检查摄像头权限
        val hasCameraPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        
        Timber.d("当前摄像头权限状态: $hasCameraPermission")
        mainViewModel.setCameraPermission(hasCameraPermission)
        
        // 如果有摄像头权限，自动初始化Vision服务
        if (hasCameraPermission) {
            mainViewModel.initializeVision()
        } else {
            Timber.w("⚠️ 摄像头权限未授予，需要用户手动授权")
        }
        
        // 如果没有权限，等待用户主动点击按钮时再请求
        // 这样可以避免页面加载时立即弹出权限请求
    }
    
    // 初始化ViewModelBridge
    LaunchedEffect(mainViewModel) {
        activity?.let { act ->
            mainViewModel.initializeViewModelBridge(act)
        }
    }
    
    val mainPageState by mainViewModel.mainPageState.collectAsStateWithLifecycle()
    val voiceUiState by voiceViewModel.uiState.collectAsStateWithLifecycle()
    
    Box(modifier = modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxSize()) {
            // 侧边栏
            sidebarContent()

            // 主体内容区域
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {

                // Rive动画区域 - 保持原有结构，但添加交互功能
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.7f)
                        .align(Alignment.Center)
                        .offset(y = (-20).dp)
                        // 添加点击交互
                        .clickable {
                            mainViewModel.handleTouchInteraction("screen")
                        }
                ) {
                    // 使用传入的riveContent
                    riveContent()
                    
                    // 在动画上层显示机器人状态
                    if (mainPageState.currentTask != null || mainPageState.isProcessingCommand) {
                        Card(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Color.Black.copy(alpha = 0.7f)
                            )
                        ) {
                            Text(
                                text = mainPageState.currentTask ?: "处理中...",
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }

                // 增强的聊天对话框区域
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .align(Alignment.BottomCenter)
                        .offset(y = (-50).dp)
                ) {
                    EnhancedChatWrapper(
                        chatContent = chatContent,
                        onVoiceInput = mainViewModel::handleVoiceInteraction
                    )
                }

                // 增强的底盘数据显示区域
                Box(
                    contentAlignment = Alignment.BottomEnd,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.1f)
                        .align(Alignment.BottomCenter)
                        .padding(end = 24.dp, bottom = 8.dp)
                ) {
                    EnhancedChassisWrapper(
                        chassisContent = chassisContent,
                        robotStatusSummary = mainViewModel.getRobotStatusSummary()
                    )
                }
                
                // 机器人模式指示器
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp)
                ) {
                    RobotModeIndicator(
                        currentMode = mainPageState.robotState.currentMode,
                        connectionStatus = mainPageState.robotState.connectionStatus,
                        onConnectionClick = { mainViewModel.toggleBluetoothConnection() }
                    )
                }
                
                // 快捷交互按钮（可选显示）
//                if (mainPageState.robotState.isActive) {
//                    QuickInteractionButtons(
//                        modifier = Modifier
//                            .align(Alignment.CenterEnd)
//                            .padding(end = 16.dp),
//                        onVoiceInput = mainViewModel::handleVoiceInteraction,
//                        onFaceDetection = mainViewModel::handleFaceDetection
//                    )
//                }
                
                // 语音控制面板（右上角）
                VoiceControlPanel(
                    voiceUiState = voiceUiState,
                    voiceViewModel = voiceViewModel,
                    permissionLauncher = permissionLauncher,
                    context = context,
                    animationController = animationController,
                    mainViewModel = mainViewModel,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                )
                
                // 人脸追踪状态显示（左下角）
//                FaceTrackingStatusCard(
//                    mainViewModel = mainViewModel,
//                    modifier = Modifier
//                        .align(Alignment.BottomStart)
//                        .padding(start = 16.dp, bottom = 16.dp)
//                )
                
                // 视觉控制面板（右上角，在语音面板下方）
//                Column(
//                    modifier = Modifier
//                        .align(Alignment.TopEnd)
//                        .padding(top = 120.dp, end = 16.dp),
//                    horizontalAlignment = Alignment.End
//                ) {
//                    VisionControlPanel(
//                        mainViewModel = mainViewModel,
//                        cameraPermissionLauncher = cameraPermissionLauncher,
//                        context = context
//                    )
//
//                    // 权限状态提示
//                    val hasCameraPermission by mainViewModel.hasCameraPermission().collectAsState()
//                    if (!hasCameraPermission) {
//                        Spacer(modifier = Modifier.height(4.dp))
//                        Card(
//                            colors = CardDefaults.cardColors(
//                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f)
//                            )
//                        ) {
//                            Text(
//                                text = "📷 摄像头",
//                                color = MaterialTheme.colorScheme.onErrorContainer,
//                                style = MaterialTheme.typography.bodySmall,
//                                fontSize = 10.sp,
//                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
//                            )
//                        }
//                    }
//                }
            }
        }
    }
}

/**
 * 视觉控制面板组件 - 集成实时人脸检测
 */
@Composable
fun VisionControlPanel(
    mainViewModel: MainPageViewModel,
    cameraPermissionLauncher: androidx.activity.compose.ManagedActivityResultLauncher<String, Boolean>,
    context: android.content.Context,
    modifier: Modifier = Modifier
) {
    val hasCameraPermission by mainViewModel.hasCameraPermission().collectAsState()
    var showCameraPreview by remember { mutableStateOf(false) }
    
    // 监听人脸追踪状态
    val faceTrackingState by mainViewModel.faceTrackingState.collectAsStateWithLifecycle()
    
    // 记录是否已经显示过惊喜表情和问候
    var hasShownGreeting by remember { mutableStateOf(false) }
    
    // 检测到人脸时显示惊喜表情和问候
    LaunchedEffect(faceTrackingState.isTracking) {
        if (showCameraPreview && faceTrackingState.isTracking && !hasShownGreeting) {
            Timber.d("👋 检测到人脸，显示惊喜表情和问候")
            mainViewModel.startIntelligentInteractionMode()
            hasShownGreeting = true
        }
    }
    
    // 重置问候状态
    LaunchedEffect(showCameraPreview) {
        if (!showCameraPreview) {
            hasShownGreeting = false
        }
    }
    
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 智能人脸检测控制按钮
        FloatingActionButton(
            onClick = {
                if (!hasCameraPermission) {
                    Timber.d("📷 请求摄像头权限")
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                } else {
                    showCameraPreview = !showCameraPreview
                    if (showCameraPreview) {
                        Timber.i("🤖 启动智能人脸检测与交互系统")
                        mainViewModel.sendChatMessage("🤖 启动AI智能交互模式：人脸检测、自动姿势调整、语音问候", false)
                        
                        // 启动完整的智能人脸检测系统
                        mainViewModel.startFaceDetection()
                        
                        // 重置问候状态，等待检测到人脸后再显示惊喜表情和问候
                        hasShownGreeting = false
                        
                    } else {
                        Timber.i("🛑 停止智能人脸检测与交互系统")
                        mainViewModel.sendChatMessage("🛑 AI智能交互模式已停止", false)
                        
                        // 停止所有检测和控制
                        mainViewModel.stopAllVisionDetection()
                        mainViewModel.resetFaceTracking()
                        
                        // 停止动画和语音提示
                        mainViewModel.stopIntelligentInteractionMode()
                    }
                }
            },
            modifier = Modifier.size(48.dp),
            containerColor = when {
                !hasCameraPermission -> MaterialTheme.colorScheme.errorContainer
                showCameraPreview -> Color(0xFF4CAF50)
                else -> MaterialTheme.colorScheme.primary
            },
            contentColor = when {
                !hasCameraPermission -> MaterialTheme.colorScheme.onErrorContainer
                else -> Color.White
            }
        ) {
            Icon(
                imageVector = when {
                    !hasCameraPermission -> Icons.Filled.MicOff
                    showCameraPreview -> Icons.Filled.Videocam
                    else -> Icons.Filled.CameraAlt
                },
                contentDescription = when {
                    !hasCameraPermission -> "需要摄像头权限"
                    showCameraPreview -> "停止人脸检测"
                    else -> "开始人脸检测"
                },
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * 人脸追踪状态卡片 - 显示实时人脸检测状态
 */
@Composable
fun FaceTrackingStatusCard(
    mainViewModel: MainPageViewModel,
    modifier: Modifier = Modifier
) {
    val faceTrackingState by mainViewModel.faceTrackingState.collectAsStateWithLifecycle()
    
    Card(
        modifier = modifier.width(200.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (faceTrackingState.isTracking) 
                Color(0xFF1B4332).copy(alpha = 0.9f) 
            else 
                Color(0xFF2D2D2D).copy(alpha = 0.9f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // 标题行
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "👤 人脸追踪",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                
                // 状态指示器
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(
                            color = if (faceTrackingState.isTracking) Color.Green else Color.Gray,
                            shape = androidx.compose.foundation.shape.CircleShape
                        )
                )
            }
            
            // 详细状态信息
            if (faceTrackingState.isTracking) {
                Text(
                    text = "检测到 ${faceTrackingState.faceCount} 个人脸",
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 10.sp
                )
                
                faceTrackingState.facePosition?.let { position ->
                    Text(
                        text = "置信度: ${String.format("%.2f", position.confidence)}",
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 10.sp
                    )
                    
                    val offsetText = "(${String.format("%.2f", position.horizontalOffset)}, ${String.format("%.2f", position.verticalOffset)})"
                    Text(
                        text = "偏移: $offsetText",
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 10.sp
                    )
                    
                    // 居中状态指示
                    val isCentered = kotlin.math.abs(position.horizontalOffset) < 0.15f
                    Text(
                        text = if (isCentered) "✅ 已居中" else "🎯 调整中",
                        color = if (isCentered) Color.Green else Color.Yellow,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                
                Text(
                    text = "追踪: ${faceTrackingState.trackingDuration / 1000}s",
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 10.sp
                )
                
                if (faceTrackingState.hasGreeted) {
                    Text(
                        text = "✅ 已问候",
                        color = Color.Green,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 10.sp
                    )
                }
            } else {
                Text(
                    text = "未检测到人脸",
                    color = Color.Gray,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 10.sp
                )
            }
            
            // 控制按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(
                    onClick = { mainViewModel.resetFaceTracking() },
                    modifier = Modifier.weight(1f).height(24.dp),
                    contentPadding = PaddingValues(2.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF666666)
                    )
                ) {
                    Text(
                        text = "重置",
                        color = Color.White,
                        fontSize = 8.sp
                    )
                }
                
                Button(
                    onClick = { 
                        // 模拟不同位置的人脸检测来测试智能交互系统
                        val scenarios = listOf(
                            Triple(0.3f, 0.5f, "左侧"), // 人脸在左侧，应该右转
                            Triple(0.7f, 0.5f, "右侧"), // 人脸在右侧，应该左转
                            Triple(0.5f, 0.5f, "居中")  // 人脸居中，应该问候
                        )
                        
                        // 启动测试序列
                        mainViewModel.startFaceDetectionTest(scenarios)
                    },
                    modifier = Modifier.weight(1f).height(24.dp),
                    contentPadding = PaddingValues(2.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF04a3a3)
                    )
                ) {
                    Text(
                        text = "测试",
                        color = Color.White,
                        fontSize = 8.sp
                    )
                }
            }
        }
    }
}

/**
 * 聊天内容包装器，将原有chatContent与增强功能结合
 */
@Composable
fun EnhancedChatWrapper(
    chatContent: @Composable () -> Unit,
    onVoiceInput: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showVoiceButton by remember { mutableStateOf(false) }
    
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                color = Color.Transparent,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 原有的聊天内容
            Box(modifier = Modifier.weight(1f)) {
                chatContent()
            }
            
            // 语音交互按钮
            if (showVoiceButton) {
                IconButton(
                    onClick = { 
                        // 触发语音识别（这里模拟）
                        onVoiceInput("你好，我想和你聊天")
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            Color(0xFF04a3a3),
                            androidx.compose.foundation.shape.CircleShape
                        )
                ) {
                    androidx.compose.material3.Icon(
                        painter = androidx.compose.ui.res.painterResource(android.R.drawable.ic_btn_speak_now),
                        contentDescription = "语音输入",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * 底盘内容包装器，将原有chassisContent与状态摘要结合
 */
@Composable
fun EnhancedChassisWrapper(
    chassisContent: @Composable () -> Unit,
    robotStatusSummary: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End
    ) {
        // 原有的底盘数据
        chassisContent()
        
        // 机器人整体状态摘要
        Text(
            text = robotStatusSummary,
            style = MaterialTheme.typography.bodySmall.copy(
                color = Color(0x8F888888),
                fontSize = 10.sp
            ),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun RobotModeIndicator(
    currentMode: RobotMode,
    connectionStatus: ConnectionStatus,
    onConnectionClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clickable { onConnectionClick() },
        colors = CardDefaults.cardColors(
            containerColor = when (connectionStatus) {
                ConnectionStatus.CONNECTED -> Color(0xFF4CAF50).copy(alpha = 0.8f)
                ConnectionStatus.CONNECTING -> Color(0xff1ab6e2).copy(alpha = 0.8f)
                ConnectionStatus.DISCONNECTED -> Color(0xFFFF9800).copy(alpha = 0.8f)
                ConnectionStatus.ERROR -> Color(0xFF9C27B0).copy(alpha = 0.8f)
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = currentMode.name,
                color = Color.White,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            )
            Text(
                text = when (connectionStatus) {
                    ConnectionStatus.CONNECTED -> "已连接"
                    ConnectionStatus.CONNECTING -> "连接中"
                    ConnectionStatus.DISCONNECTED -> "未连接"
                    ConnectionStatus.ERROR -> "连接错误"
                },
                color = Color.White,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 8.sp)
            )
        }
    }
}

@Composable
fun QuickInteractionButtons(
    onVoiceInput: (String) -> Unit,
    onFaceDetection: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 问候按钮
        QuickActionButton(
            text = "👋",
            onClick = { onVoiceInput("你好") }
        )
        
        // 移动前进按钮
        QuickActionButton(
            text = "⬆️",
            onClick = { onVoiceInput("前进") }
        )
        
        // 停止按钮
        QuickActionButton(
            text = "⏹️",
            onClick = { onVoiceInput("停止") }
        )
        
        // 人脸识别按钮
        QuickActionButton(
            text = "👤",
            onClick = { onFaceDetection("用户") }
        )
    }
}

@Composable
fun QuickActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.size(40.dp),
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF2D2D2D).copy(alpha = 0.8f)
        )
    ) {
        Text(
            text = text,
            fontSize = 16.sp
        )
    }
}

/**
 * 语音控制面板组件
 */
@Composable
fun VoiceControlPanel(
    voiceUiState: app.web.drjackycv.presentation.voice.VoiceAssistantUiState,
    voiceViewModel: VoiceAssistantViewModel,
    permissionLauncher: androidx.activity.compose.ManagedActivityResultLauncher<String, Boolean>,
    context: android.content.Context,
    animationController: RiveAnimationController?,
    mainViewModel: MainPageViewModel,
    modifier: Modifier = Modifier
) {
    var showTestButtons by remember { mutableStateOf(false) }
    
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 主语音控制按钮
        FloatingActionButton(
            onClick = {
                if (voiceUiState.isListening) {
                    voiceViewModel.stopListening()
                } else {
                    // 检查权限
                    if (!voiceUiState.hasRecordPermission) {
                        Timber.d("没有录音权限，请求权限")
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        voiceViewModel.startListening()
                    }
                }
            },
            modifier = Modifier.size(35.dp),
            shape = CircleShape,
            containerColor = when {
                !voiceUiState.hasRecordPermission -> Color(0xFFFF9800)
                !voiceUiState.isInitialized -> Color.Gray
                voiceUiState.isListening -> Color.Red
                voiceUiState.isWakeWordDetected -> Color(0xFF4CAF50)
                voiceUiState.isProcessing -> Color(0xFF2196F3)
                voiceUiState.isSpeaking -> Color(0xFF9C27B0)
                else -> Color(0xFF04a3a3)
            }
        ) {
            Icon(
                imageVector = if (voiceUiState.isListening) Icons.Default.MicOff else Icons.Default.Mic,
                contentDescription = when {
                    !voiceUiState.hasRecordPermission -> "请求录音权限"
                    voiceUiState.isListening -> "停止语音识别"
                    else -> "开始语音识别"
                },
                modifier = Modifier.size(16.dp),
                tint = Color.White
            )
        }
        
        // 状态指示文本
//        if (voiceUiState.isInitialized || !voiceUiState.hasRecordPermission) {
//            Card(
//                colors = CardDefaults.cardColors(
//                    containerColor = Color.Black.copy(alpha = 0.7f)
//                )
//            ) {
//                Text(
//                    text = when {
//                        !voiceUiState.hasRecordPermission -> "需要权限"
//                        voiceUiState.isListening && voiceUiState.isWakeWordDetected -> "已唤醒"
//                        voiceUiState.isListening -> "监听中"
//                        voiceUiState.isProcessing -> "处理中"
//                        voiceUiState.isSpeaking -> "播报中"
//                        else -> "准备就绪"
//                    },
//                    color = Color.White,
//                    style = MaterialTheme.typography.bodySmall,
//                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
//                )
//            }
//        }
        
        // 测试按钮切换
//        FloatingActionButton(
//            onClick = {
//                showTestButtons = !showTestButtons
//            },
//            modifier = Modifier.size(48.dp),
//            containerColor = if (showTestButtons) Color(0xFF4CAF50) else Color(0xFF04a3a3)
//        ) {
//            Text(
//                text = if (showTestButtons) "🔧" else "🎬",
//                fontSize = 16.sp,
//                color = Color.White
//            )
//        }
        
        // 可展开的测试按钮区域
        if (showTestButtons) {
            VoiceTestButtons(
                voiceViewModel = voiceViewModel,
                animationController = animationController,
                mainViewModel = mainViewModel
            )
        }
    }
}

@Composable
fun VoiceTestButtons(
    voiceViewModel: VoiceAssistantViewModel,
    animationController: RiveAnimationController?,
    mainViewModel: MainPageViewModel
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = Color.Black.copy(alpha = 0.8f)
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "语音测试",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            
            // 语音命令测试按钮
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TestButton("问候") {
                    // 立即切换表情，然后执行语音命令
                    mainViewModel.getChatViewModel().changeEmotion(
                        app.web.drjackycv.domain.emotion.EmotionType.SATISFIED, 
                        "test_button_greeting"
                    )
                    voiceViewModel.testTextCommand("你好")
                }
                TestButton("时间") {
                    // 立即切换表情，然后执行语音命令
                    mainViewModel.getChatViewModel().changeEmotion(
                        app.web.drjackycv.domain.emotion.EmotionType.LOOK_LEFT, 
                        "test_button_time"
                    )
                    voiceViewModel.testTextCommand("现在几点")
                }
                TestButton("前进") {
                    // 检查连接状态，决定显示什么表情
                    val isConnected = mainViewModel.isRobotConnected()
                    if (isConnected) {
                        // 已连接，显示正常控制表情
                        mainViewModel.getChatViewModel().changeEmotion(
                            app.web.drjackycv.domain.emotion.EmotionType.LOOK_RIGHT, 
                            "test_button_forward"
                        )
                    } else {
                        // 未连接，显示维修表情
                        mainViewModel.getChatViewModel().changeEmotion(
                            app.web.drjackycv.domain.emotion.EmotionType.REPAIR, 
                            "test_button_forward_disconnected"
                        )
                    }
                    voiceViewModel.testTextCommand("前进")
                }
            }
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TestButton("停止") {
                    // 检查连接状态，决定显示什么表情
                    val isConnected = mainViewModel.isRobotConnected()
                    if (isConnected) {
                        // 已连接，显示正常控制表情
                        mainViewModel.getChatViewModel().changeEmotion(
                            app.web.drjackycv.domain.emotion.EmotionType.SATISFIED, 
                            "test_button_stop"
                        )
                    } else {
                        // 未连接，显示维修表情
                        mainViewModel.getChatViewModel().changeEmotion(
                            app.web.drjackycv.domain.emotion.EmotionType.REPAIR, 
                            "test_button_stop_disconnected"
                        )
                    }
                    voiceViewModel.testTextCommand("停止")
                }
                TestButton("左转") {
                    // 检查连接状态，决定显示什么表情
                    val isConnected = mainViewModel.isRobotConnected()
                    if (isConnected) {
                        // 已连接，显示正常控制表情
                        mainViewModel.getChatViewModel().changeEmotion(
                            app.web.drjackycv.domain.emotion.EmotionType.LOOK_LEFT, 
                            "test_button_turn_left"
                        )
                    } else {
                        // 未连接，显示维修表情
                        mainViewModel.getChatViewModel().changeEmotion(
                            app.web.drjackycv.domain.emotion.EmotionType.REPAIR, 
                            "test_button_turn_left_disconnected"
                        )
                    }
                    voiceViewModel.testTextCommand("左转")
                }
                TestButton("开灯") {
                    // 检查连接状态，决定显示什么表情
                    val isConnected = mainViewModel.isRobotConnected()
                    if (isConnected) {
                        // 已连接，显示正常控制表情
                        mainViewModel.getChatViewModel().changeEmotion(
                            app.web.drjackycv.domain.emotion.EmotionType.SATISFIED, 
                            "test_button_light_on"
                        )
                    } else {
                        // 未连接，显示维修表情
                        mainViewModel.getChatViewModel().changeEmotion(
                            app.web.drjackycv.domain.emotion.EmotionType.REPAIR, 
                            "test_button_light_on_disconnected"
                        )
                    }
                    voiceViewModel.testTextCommand("开灯")
                }
            }
            
            Spacer(modifier = Modifier.height(4.dp))
            
            Text(
                text = "动画测试",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            
            // 动画测试按钮
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TestButton("😊") {
                    triggerAnimation(animationController, mainViewModel, app.web.drjackycv.presentation.animation.RiveAnimationType.Satisfied)
                }
                TestButton("😢") {
                    triggerAnimation(animationController, mainViewModel, app.web.drjackycv.presentation.animation.RiveAnimationType.Sad)
                }
                TestButton("😱") {
                    triggerAnimation(animationController, mainViewModel, app.web.drjackycv.presentation.animation.RiveAnimationType.Panic)
                }
            }
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TestButton("👀") {
                    triggerAnimation(animationController, mainViewModel, app.web.drjackycv.presentation.animation.RiveAnimationType.Blink)
                }
                TestButton("⬅️") {
                    triggerAnimation(animationController, mainViewModel, app.web.drjackycv.presentation.animation.RiveAnimationType.LookLeft)
                }
                TestButton("➡️") {
                    triggerAnimation(animationController, mainViewModel, app.web.drjackycv.presentation.animation.RiveAnimationType.LookRight)
                }
            }
            
            // 动画序列测试
            Button(
                onClick = {
                    if (animationController != null) {
                        android.util.Log.d("MainPageEnhanced", "🎬 使用传入的 animationController 触发动画序列测试")
                        // 触发完整动画序列
                        animationController.queueAnimation(
                            app.web.drjackycv.presentation.animation.AnimationQueueItem(
                                animationType = app.web.drjackycv.presentation.animation.RiveAnimationType.LookLeft,
                                priority = app.web.drjackycv.presentation.animation.AnimationPriority.NORMAL
                            )
                        )
                        animationController.queueAnimation(
                            app.web.drjackycv.presentation.animation.AnimationQueueItem(
                                animationType = app.web.drjackycv.presentation.animation.RiveAnimationType.LookRight,
                                priority = app.web.drjackycv.presentation.animation.AnimationPriority.NORMAL
                            )
                        )
                        animationController.queueAnimation(
                            app.web.drjackycv.presentation.animation.AnimationQueueItem(
                                animationType = app.web.drjackycv.presentation.animation.RiveAnimationType.Satisfied,
                                priority = app.web.drjackycv.presentation.animation.AnimationPriority.NORMAL
                            )
                        )
                        animationController.queueAnimation(
                            app.web.drjackycv.presentation.animation.AnimationQueueItem(
                                animationType = app.web.drjackycv.presentation.animation.RiveAnimationType.Panic,
                                priority = app.web.drjackycv.presentation.animation.AnimationPriority.NORMAL
                            )
                        )
                        animationController.queueAnimation(
                            app.web.drjackycv.presentation.animation.AnimationQueueItem(
                                animationType = app.web.drjackycv.presentation.animation.RiveAnimationType.Blink,
                                priority = app.web.drjackycv.presentation.animation.AnimationPriority.NORMAL
                            )
                        )
                        animationController.queueAnimation(
                            app.web.drjackycv.presentation.animation.AnimationQueueItem(
                                animationType = app.web.drjackycv.presentation.animation.RiveAnimationType.Sad,
                                priority = app.web.drjackycv.presentation.animation.AnimationPriority.NORMAL
                            )
                        )
                        animationController.queueAnimation(
                            app.web.drjackycv.presentation.animation.AnimationQueueItem(
                                animationType = app.web.drjackycv.presentation.animation.RiveAnimationType.Repair,
                                priority = app.web.drjackycv.presentation.animation.AnimationPriority.NORMAL
                            )
                        )
                    } else {
                        android.util.Log.d("MainPageEnhanced", "🎬 使用 mainViewModel 触发动画序列测试")
                        mainViewModel.testAnimationSequence()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF04a3a3)
                )
            ) {
                Text(
                    text = "🎬 动画序列",
                    color = Color.White,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun TestButton(
    text: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier.size(width = 48.dp, height = 32.dp),
        contentPadding = PaddingValues(2.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF2D2D2D).copy(alpha = 0.8f)
        )
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 10.sp
        )
    }
}

// 辅助函数：触发动画
private fun triggerAnimation(
    animationController: RiveAnimationController?,
    mainViewModel: MainPageViewModel,
    animationType: app.web.drjackycv.presentation.animation.RiveAnimationType
) {
    if (animationController != null) {
        android.util.Log.d("MainPageEnhanced", "🎬 使用传入的 animationController 触发动画: $animationType")
        animationController.queueAnimation(
            app.web.drjackycv.presentation.animation.AnimationQueueItem(
                animationType = animationType,
                priority = app.web.drjackycv.presentation.animation.AnimationPriority.NORMAL
            )
        )
    } else {
        android.util.Log.d("MainPageEnhanced", "🎬 使用 mainViewModel 触发动画: $animationType")
        // 这里可以通过mainViewModel触发动画，如果需要的话
        mainViewModel.testAnimationSequence()
    }
} 