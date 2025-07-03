package app.web.drjackycv.presentation.mainpage

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material3.*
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
import app.web.drjackycv.presentation.animation.AdaptedRiveAnimation
import app.web.drjackycv.presentation.animation.RiveAnimationController
import app.web.drjackycv.presentation.chat.ChatDialog
import app.web.drjackycv.presentation.chassis.ChassisDataView
import kotlinx.coroutines.delay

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
    animationController: RiveAnimationController? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as? androidx.activity.ComponentActivity
    
    // 初始化ViewModelBridge
    LaunchedEffect(mainViewModel) {
        activity?.let { act ->
            mainViewModel.initializeViewModelBridge(act)
        }
    }
    
    val mainPageState by mainViewModel.mainPageState.collectAsStateWithLifecycle()
    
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
                        .height(300.dp)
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
                if (mainPageState.robotState.isActive) {
                    QuickInteractionButtons(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 16.dp),
                        onVoiceInput = mainViewModel::handleVoiceInteraction,
                        onFaceDetection = mainViewModel::handleFaceDetection
                    )
                }
                
                // 动画测试按钮（调试用）
                FloatingActionButton(
                    onClick = { 
                        // 使用传入的 animationController 或者通过 mainViewModel 触发
                        if (animationController != null) {
                            android.util.Log.d("MainPageEnhanced", "🎬 使用传入的 animationController 触发动画测试")
                            // 直接测试动画控制器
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
                            android.util.Log.d("MainPageEnhanced", "🎬 使用 mainViewModel 触发动画测试")
                            mainViewModel.testAnimationSequence()
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp),
                    containerColor = Color(0xFF04a3a3)
                ) {
                    Text(
                        text = "🎬",
                        fontSize = 20.sp,
                        color = Color.White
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
    var showVoiceButton by remember { mutableStateOf(true) }
    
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