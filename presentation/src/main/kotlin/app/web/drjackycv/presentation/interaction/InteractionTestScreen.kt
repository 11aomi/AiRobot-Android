package app.web.drjackycv.presentation.interaction

/**
 * InteractionTestScreen - AI 机器人交互测试页面
 * 
 * 📋 修复历史：
 * 1. 2025-11-15 11:00 - 发现退出卡死问题
 * 2. 2025-11-15 12:20 - 定位根因：导航逻辑问题（MainPageNav.kt）
 * 3. 2025-11-15 13:30 - 修复导航逻辑，问题解决
 * 4. 2025-11-15 13:55 - 恢复完整功能
 * 
 * ✅ 已修复的问题：
 * - 导航逻辑从 navigate(...) + popUpTo(...) 改为简单的 popBackStack()
 * - 移除了复杂的 DisposableEffect 清理逻辑（不再需要）
 * - 全局 Rive 实例现在能正确恢复
 * 
 * ⚠️ 当前状态：
 * - VisionDetectionTestCard 暂时注释（相机资源清理需要进一步优化）
 * - 其他所有功能已恢复并正常工作
 * 
 * 📁 相关文档：
 * - craft/20251118_1620_navigation_fix.md - 导航问题修复文档
 * - craft/20251118_debug_guide.md - 完整排查指南
 */

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import app.web.drjackycv.presentation.mainpage.MainPageViewModel
import app.web.drjackycv.presentation.mainpage.InteractionType
import app.web.drjackycv.presentation.mainpage.RobotMode
import app.web.drjackycv.presentation.animation.RiveAnimationController
import app.web.drjackycv.presentation.animation.ReactionTrigger
import app.web.drjackycv.presentation.animation.AdaptedRiveAnimation
import app.web.drjackycv.presentation.chat.ChatViewModel
import app.web.drjackycv.presentation.chat.ChatDialog
import app.web.drjackycv.presentation.chat.ChatTestInterface
import app.web.drjackycv.presentation.chat.ChatStateMonitor
import app.web.drjackycv.domain.chat.entity.ApiType
// 新的aivision-library导入
import com.airobot.aivision.compose.VisionCameraView
import com.airobot.aivision.viewmodel.VisionViewModel
import com.airobot.aivision.core.*
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.text.style.TextAlign
import timber.log.Timber
import app.web.drjackycv.presentation.mainpage.MainPageState

@SuppressLint("TimberTagLength")
@Composable
fun InteractionTestScreen(
    modifier: Modifier = Modifier,
    mainViewModel: MainPageViewModel = hiltViewModel(),
    animationController: RiveAnimationController = hiltViewModel()
    // ❌ 永久移除 chatViewModel：它的 onCleared() 中 runBlocking 会卡死！
    // 原因：voiceManager.release() 使用 runBlocking 阻塞主线程
    // 参见：craft/20251118_1720_chatviewmodel_freeze_fix.md
    // chatViewModel: ChatViewModel = hiltViewModel(),
) {
    // 🧪 Phase 3: 恢复 mainViewModel，测试是否卡死
    
    // 生命周期日志
    DisposableEffect(Unit) {
        Timber.tag("InteractionTest").d("===== 页面启动（Phase 3: mainViewModel 已恢复）=====")
        onDispose {
            Timber.tag("InteractionTest").d("===== 页面退出开始 =====")
            try {
                Timber.tag("InteractionTest").d("===== 页面退出完成 =====")
            } catch (e: Exception) {
                Timber.tag("InteractionTest").e(e, "===== 页面退出异常 =====")
            }
        }
    }
    
    // 初始化 ViewModelBridge
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as? androidx.activity.ComponentActivity
    LaunchedEffect(mainViewModel) {
        activity?.let { act ->
            Timber.tag("InteractionTest").d("初始化 ViewModelBridge")
            mainViewModel.initializeViewModelBridge(act)
        }
    }
    
    // 订阅 mainPageState（使用手动管理避免卡死）
    val mainPageState = remember { mutableStateOf(MainPageState()) }
    DisposableEffect(mainViewModel) {
        val job = CoroutineScope(Dispatchers.Main).launch {
            mainViewModel.mainPageState.collect {
                mainPageState.value = it
            }
        }
        onDispose {
            Timber.tag("InteractionTest").d("取消 mainPageState 订阅")
            job.cancel()
        }
    }
    
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 标题
        Text(
            text = "AI机器人交互测试",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        
        Text(
            text = "✅ 功能已恢复（chatViewModel 除外）",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.Green,
            fontWeight = FontWeight.Bold
        )
        
        Text(
            text = "⚠️ chatViewModel 已永久移除（会导致卡死）",
            style = MaterialTheme.typography.bodySmall,
            color = Color.Red
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        // 机器人状态卡片
        RobotStatusCard(
            robotState = mainPageState.value.robotState,
            debugInfo = mainPageState.value.debugInfo
        )
        
        // ❌ LLM聊天测试卡片 - 依赖 chatViewModel，已禁用
        // LLMChatTestCard(
        //     chatViewModel = chatViewModel
        // )
        
        // 动画控制区域
        AnimationControlCard(
            animationController = animationController
        )
        
        // 语音交互测试
        VoiceInteractionCard(
            onVoiceInput = mainViewModel::handleVoiceInteraction
        )
        
        // 新的语音指令系统测试
        VoiceCommandTestCard(
            onVoiceInput = mainViewModel::handleVoiceInteraction
        )
        
        // 系统恢复和TTS测试
        SystemRecoveryTestCard(
            onTriggerRecovery = mainViewModel::triggerSystemRecovery,
            onTestTts = mainViewModel::testTtsFunction
        )
        
        // 触摸交互测试
        TouchInteractionCard(
            onTouchInput = mainViewModel::handleTouchInteraction
        )
        
        // 人脸识别测试
        FaceDetectionCard(
            onFaceDetected = mainViewModel::handleFaceDetectionLegacy
        )
        
        // ⚠️ VisionDetectionTestCard 暂时保持注释
        // 原因：相机资源清理需要进一步优化，可能导致问题
        // 如果需要测试视觉检测功能，请单独在其他页面实现
        
        // 模式切换
        RobotModeCard(
            currentMode = mainPageState.value.robotState.currentMode,
            onModeChange = mainViewModel::switchRobotMode
        )
        
        // 人脸追踪状态卡片
        FaceTrackingStatusCard(
            trackingState = mainPageState.value,
            mainViewModel = mainViewModel
        )
        
        // 最近交互记录
        RecentInteractionsCard(
            interactions = mainPageState.value.recentInteractions
        )
    }
}

/**
 * 人脸追踪状态卡片
 */
@Composable
fun FaceTrackingStatusCard(
    trackingState: app.web.drjackycv.presentation.mainpage.MainPageState,
    mainViewModel: MainPageViewModel,
    modifier: Modifier = Modifier
) {
    val faceTrackingState by mainViewModel.faceTrackingState.collectAsStateWithLifecycle()
    
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (faceTrackingState.isTracking) 
                Color(0xFF1B4332) else Color(0xFF2D2D2D)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 标题行
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🎯 人脸追踪状态",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                )
                
                // 状态指示器
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(
                            color = if (faceTrackingState.isTracking) Color.Green else Color.Gray,
                            shape = CircleShape
                        )
                )
            }
            
            // 追踪信息
            if (faceTrackingState.isTracking) {
                val facePos = faceTrackingState.facePosition
                
                Text(
                    text = "👥 检测人数: ${faceTrackingState.faceCount}",
                    style = MaterialTheme.typography.bodyMedium.copy(color = Color.White)
                )
                
                Text(
                    text = "⏱️ 追踪时长: ${faceTrackingState.trackingDuration / 1000}秒",
                    style = MaterialTheme.typography.bodyMedium.copy(color = Color.White)
                )
                
                Text(
                    text = "👋 已问候: ${if (faceTrackingState.hasGreeted) "是" else "否"}",
                    style = MaterialTheme.typography.bodyMedium.copy(color = Color.White)
                )
                
                Text(
                    text = "🚶 已前进: ${if (faceTrackingState.hasMovedForward) "是" else "否"}",
                    style = MaterialTheme.typography.bodyMedium.copy(color = Color.White)
                )
                
                facePos?.let { pos ->
                    Text(
                        text = "📍 位置偏移: (${String.format("%.2f", pos.horizontalOffset)}, ${String.format("%.2f", pos.verticalOffset)})",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color.LightGray)
                    )
                    
                    Text(
                        text = "🎯 置信度: ${String.format("%.2f", pos.confidence)}",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color.LightGray)
                    )
                    
                    Text(
                        text = "📏 尺寸比例: ${String.format("%.3f", pos.sizeRatio)}",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color.LightGray)
                    )
                }
            } else {
                Text(
                    text = "📵 当前未检测到人脸",
                    style = MaterialTheme.typography.bodyMedium.copy(color = Color.Gray)
                )
            }
            
            // 控制按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                // 重置追踪按钮
                OutlinedButton(
                    onClick = { mainViewModel.resetFaceTracking() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "🔄 重置",
                        color = Color.White,
                        fontSize = 12.sp
                    )
                }
                
                Spacer(modifier = Modifier.width(8.dp))
                
                // 测试居中功能按钮
                OutlinedButton(
                    onClick = { mainViewModel.testFaceCenteringFunction() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "🧪 测试居中",
                        color = Color.White,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

/**
 * ❌ 已禁用：LLM聊天测试卡片
 * 
 * 原因：chatViewModel.onCleared() 中 voiceManager.release() 使用 runBlocking 阻塞主线程
 * 导致退出 InteractionTestScreen 时应用卡死
 * 
 * 解决方案：
 * 1. 不要在 InteractionTestScreen 中使用 chatViewModel
 * 2. 如果需要聊天功能，请在单独的页面中实现
 * 3. 或者修复 VoiceManagerImpl.release() 中的 runBlocking 问题
 * 
 * @see craft/20251118_1720_chatviewmodel_freeze_fix.md
 */
@Deprecated(
    message = "此组件依赖 chatViewModel，会导致应用卡死。请不要使用！",
    level = DeprecationLevel.ERROR
)
@Composable
fun LLMChatTestCard(
    chatViewModel: ChatViewModel,
    modifier: Modifier = Modifier
) {
    val chatState by chatViewModel.chatState.collectAsStateWithLifecycle()
    var isExpanded by remember { mutableStateOf(false) }
    
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 标题和展开按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "LLM聊天测试",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                
                Button(
                    onClick = { isExpanded = !isExpanded }
                ) {
                    Text(if (isExpanded) "收起" else "展开")
                }
            }
            
            // 状态信息
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusItem("消息数", "${chatState.messages.size}")
                StatusItem("状态", when {
                    chatState.isProcessing -> "处理中"
                    chatState.isStreaming -> "流式接收"
                    chatState.isTyping -> "输入中"
                    else -> "空闲"
                })
            }
            
            // 快捷测试按钮
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { chatViewModel.sendUserMessage("你好，请介绍一下自己") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("问候测试", fontSize = 12.sp)
                }
                
                Button(
                    onClick = { chatViewModel.sendUserMessage("请给我讲个短故事") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("故事测试", fontSize = 12.sp)
                }
                
                Button(
                    onClick = { chatViewModel.clearMessages() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("清空对话", fontSize = 12.sp)
                }
            }
            
            // AI提供商测试按钮
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf(ApiType.DEEPSEEK, ApiType.OPENAI, ApiType.GOOGLE, ApiType.ANTHROPIC).forEach { provider ->
                    val isDefault = provider == ApiType.DEEPSEEK
                    Button(
                        onClick = { 
                            chatViewModel.sendUserMessageWithProvider("测试${provider.name}的响应", provider)
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when(provider) {
                                ApiType.DEEPSEEK -> Color(0xFF1E3A8A)  // 深蓝色，放在第一位
                                ApiType.OPENAI -> Color(0xFF10A37F)
                                ApiType.GOOGLE -> Color(0xFF4285F4)
                                ApiType.ANTHROPIC -> Color(0xFFE94B3C)
                                else -> MaterialTheme.colorScheme.primary
                            }
                        ),
                        border = if (isDefault) BorderStroke(2.dp, Color.Yellow) else null // 默认提供商添加黄色边框
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = provider.name,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                            if (isDefault) {
                                Text(
                                    text = "默认",
                                    fontSize = 8.sp,
                                    color = Color.Yellow
                                )
                            }
                        }
                    }
                }
            }
            
            // 展开的聊天界面
            if (isExpanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 聊天对话框（紧凑版）
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))
                    ) {
                        ChatDialog(
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    
                    // 输入测试区域
                    ChatTestInterface(
                        chatViewModel = chatViewModel,
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    // 状态监控（可折叠）
                    var showMonitor by remember { mutableStateOf(false) }
                    
                    Button(
                        onClick = { showMonitor = !showMonitor },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("${if (showMonitor) "隐藏" else "显示"}状态监控")
                    }
                    
                    if (showMonitor) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))
                        ) {
                            ChatStateMonitor(
                                chatViewModel = chatViewModel,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RobotStatusCard(
    robotState: app.web.drjackycv.presentation.mainpage.RobotGlobalState,
    debugInfo: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "机器人状态",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusItem("模式", robotState.currentMode.name)
                StatusItem("状态", if (robotState.isActive) "活跃" else "空闲")
            }
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusItem("连接", robotState.connectionStatus.name)
                StatusItem("电量", "${robotState.batteryLevel}%")
            }
            
            if (debugInfo.isNotEmpty()) {
                Text(
                    "调试信息: $debugInfo",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
fun StatusItem(label: String, value: String) {
    Column {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = Color.Gray
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun AnimationControlCard(
    animationController: RiveAnimationController
) {
    // 🔧 修复卡死问题：移除 Flow 订阅！
    // 原因：collectAsStateWithLifecycle() 在导航退出时没有正确取消订阅，导致卡死
    // val controllerState by animationController.controllerState.collectAsStateWithLifecycle()
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "动画控制",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            
            Text(
                "⚠️ 临时版本：移除实时状态显示，避免卡死",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Yellow
            )
            
            Text(
                "点击按钮触发动画（状态请查看日志）",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Gray
            )
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { 
                        android.util.Log.d("🎭 AnimCtrl", "触发成功动画")
                        animationController.triggerReaction(ReactionTrigger.Success)
                    }
                ) {
                    Text("✅ 成功")
                }
                Button(
                    onClick = { 
                        android.util.Log.d("🎭 AnimCtrl", "触发失败动画")
                        animationController.triggerReaction(ReactionTrigger.Error)
                    }
                ) {
                    Text("❌ 失败")
                }
                Button(
                    onClick = { 
                        android.util.Log.d("🎭 AnimCtrl", "清空动画队列")
                        animationController.clearQueue()
                    }
                ) {
                    Text("🗑️ 清空")
                }
            }
        }
    }
}

@Composable
fun VoiceInteractionCard(
    onVoiceInput: (String) -> Unit
) {
    var voiceInput by remember { mutableStateOf("") }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "传统语音交互测试",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            
            OutlinedTextField(
                value = voiceInput,
                onValueChange = { voiceInput = it },
                label = { Text("输入语音内容") },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )
            
            // 基础测试按钮
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { 
                        if (voiceInput.isNotEmpty()) {
                            onVoiceInput(voiceInput)
                            voiceInput = ""
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("发送语音", fontSize = 10.sp)
                }
                
                Button(
                    onClick = { onVoiceInput("你好") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("你好", fontSize = 10.sp)
                }
                
                Button(
                    onClick = { onVoiceInput("现在几点") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("时间", fontSize = 10.sp)
                }
                
                Button(
                    onClick = { onVoiceInput("今天天气怎么样") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("天气", fontSize = 10.sp)
                }
            }
            
            // 更多测试按钮
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onVoiceInput("谢谢") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("谢谢", fontSize = 10.sp)
                }
                
                Button(
                    onClick = { onVoiceInput("再见") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("再见", fontSize = 10.sp)
                }
                
                Button(
                    onClick = { onVoiceInput("你是谁") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("介绍", fontSize = 10.sp)
                }
                
                Button(
                    onClick = { onVoiceInput("帮助") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("帮助", fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
fun VoiceCommandTestCard(
    onVoiceInput: (String) -> Unit
) {
    var voiceInput by remember { mutableStateOf("") }
    var expandedCategory by remember { mutableStateOf<String?>(null) }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "智能语音指令系统测试 (F/G/H系列)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            
            OutlinedTextField(
                value = voiceInput,
                onValueChange = { voiceInput = it },
                label = { Text("输入智能语音指令") },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )
            
            // 快捷测试按钮
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { 
                        if (voiceInput.isNotEmpty()) {
                            onVoiceInput(voiceInput)
                            voiceInput = ""
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("发送智能语音指令")
                }
                
                // 新增：指令系统测试按钮
                Button(
                    onClick = { onVoiceInput("测试F/G/H指令系统") },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF6B35) // 橙色突出显示
                    )
                ) {
                    Text("系统测试", fontSize = 10.sp, color = Color.White)
                }
            }
            
            // 专门测试G系列指令的按钮组
            Text(
                "G系列指令测试 (应该被指令系统处理，不转发LLM):",
                color = Color.Yellow,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { onVoiceInput("谢谢") },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF4CAF50) // 绿色表示应该被指令系统处理
                    )
                ) {
                    Text("谢谢", fontSize = 9.sp)
                }
                
                Button(
                    onClick = { onVoiceInput("你好") },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF4CAF50)
                    )
                ) {
                    Text("你好", fontSize = 9.sp)
                }
                
                Button(
                    onClick = { onVoiceInput("再见") },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF4CAF50)
                    )
                ) {
                    Text("再见", fontSize = 9.sp)
                }
            }
            
            // F系列 - 功能性指令测试
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E3A8A).copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "F系列 - 功能指令",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Button(
                            onClick = { expandedCategory = if (expandedCategory == "F") null else "F" },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1E3A8A)
                            )
                        ) {
                            Text(if (expandedCategory == "F") "收起" else "展开", fontSize = 10.sp)
                        }
                    }
                    
                    if (expandedCategory == "F") {
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // F01xx - 基础功能
                        Text("F01xx - 基础功能", color = Color.Cyan, fontSize = 12.sp)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { onVoiceInput("拍照") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("拍照", fontSize = 9.sp)
                            }
                            Button(
                                onClick = { onVoiceInput("打开相机") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("相机", fontSize = 9.sp)
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(4.dp))
                        
                        // F02xx - 音量控制
                        Text("F02xx - 音量控制", color = Color.Cyan, fontSize = 12.sp)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { onVoiceInput("音量调大") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("音量+", fontSize = 9.sp)
                            }
                            Button(
                                onClick = { onVoiceInput("声音小一点") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("音量-", fontSize = 9.sp)
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(4.dp))
                        
                        // F03xx - 系统控制
                        Text("F03xx - 系统控制", color = Color.Cyan, fontSize = 12.sp)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { onVoiceInput("开启WiFi") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("WiFi", fontSize = 9.sp)
                            }
                            Button(
                                onClick = { onVoiceInput("开启蓝牙") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("蓝牙", fontSize = 9.sp)
                            }
                            Button(
                                onClick = { onVoiceInput("静音模式") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("静音", fontSize = 9.sp)
                            }
                        }
                    }
                }
            }
            
            // G系列 - 交互性指令测试  
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF4CAF50).copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "G系列 - 交互指令",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Button(
                            onClick = { expandedCategory = if (expandedCategory == "G") null else "G" },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF4CAF50)
                            )
                        ) {
                            Text(if (expandedCategory == "G") "收起" else "展开", fontSize = 10.sp)
                        }
                    }
                    
                    if (expandedCategory == "G") {
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { onVoiceInput("你好") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("问候", fontSize = 9.sp)
                            }
                            Button(
                                onClick = { onVoiceInput("谢谢") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("感谢", fontSize = 9.sp)
                            }
                            Button(
                                onClick = { onVoiceInput("再见") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("告别", fontSize = 9.sp)
                            }
                        }
                    }
                }
            }
            
            // H系列 - 查询性指令测试
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFF9800).copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "H系列 - 查询指令",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Button(
                            onClick = { expandedCategory = if (expandedCategory == "H") null else "H" },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF9800)
                            )
                        ) {
                            Text(if (expandedCategory == "H") "收起" else "展开", fontSize = 10.sp)
                        }
                    }
                    
                    if (expandedCategory == "H") {
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { onVoiceInput("现在几点") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("时间", fontSize = 9.sp)
                            }
                            Button(
                                onClick = { onVoiceInput("天气怎么样") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("天气", fontSize = 9.sp)
                            }
                            Button(
                                onClick = { onVoiceInput("电量多少") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("电量", fontSize = 9.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SystemRecoveryTestCard(
    onTriggerRecovery: () -> Unit,
    onTestTts: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "系统恢复和TTS测试",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onTriggerRecovery() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("触发系统恢复")
                }
                
                Button(
                    onClick = { onTestTts() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("测试TTS功能")
                }
            }
        }
    }
}

@Composable
fun TouchInteractionCard(
    onTouchInput: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "触摸交互测试",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onTouchInput("head") }
                ) {
                    Text("触摸头部")
                }
                
                Button(
                    onClick = { onTouchInput("chest") }
                ) {
                    Text("触摸胸部")
                }
                
                Button(
                    onClick = { onTouchInput("arm") }
                ) {
                    Text("触摸手臂")
                }
            }
        }
    }
}

@Composable
fun FaceDetectionCard(
    onFaceDetected: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "人脸识别测试",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onFaceDetected("未知用户") }
                ) {
                    Text("检测到陌生人")
                }
                
                Button(
                    onClick = { onFaceDetected("主人") }
                ) {
                    Text("检测到主人")
                }
            }
        }
    }
}

@Composable
fun RobotModeCard(
    currentMode: RobotMode,
    onModeChange: (RobotMode) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "机器人模式切换",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            
            Text(
                "当前模式: ${currentMode.name}",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White
            )
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RobotMode.values().forEach { mode ->
                    Button(
                        onClick = { onModeChange(mode) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (currentMode == mode) 
                                MaterialTheme.colorScheme.primary 
                            else 
                                MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Text(mode.name)
                    }
                }
            }
        }
    }
}

/**
 * AI视觉检测测试卡片 - 基于新的aivision-library实现
 */
@Composable
fun VisionDetectionTestCard(
    onVisionResult: (VisionResult) -> Unit,
    mainViewModel: MainPageViewModel,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val visionViewModel: VisionViewModel = viewModel()
    var isExpanded by remember { mutableStateOf(false) }
    
    // 添加 DisposableEffect 确保退出时清理资源
    val coroutineScope = rememberCoroutineScope()
    DisposableEffect(visionViewModel) {
        Timber.tag("🟢 VisionTest").d("===== VisionDetectionTestCard 启动 =====")
        onDispose {
            Timber.tag("🟢 VisionTest").d("===== VisionDetectionTestCard 退出，开始清理 =====")
            // 使用协程异步清理，避免阻塞主线程
            coroutineScope.launch {
                try {
                    val detector = visionViewModel.getCurrentDetector()
                    if (detector != null) {
                        Timber.tag("🟢 VisionTest").d("释放 detector: $detector")
                        detector.release()
                        Timber.tag("🟢 VisionTest").d("detector 释放完成")
                    }
                    Timber.tag("🟢 VisionTest").d("===== VisionDetectionTestCard 清理完成 =====")
                } catch (e: Exception) {
                    Timber.tag("🟢 VisionTest").e(e, "===== VisionDetectionTestCard 清理异常 =====")
                }
            }
        }
    }
    
    // 监听ViewModel状态
    val detectorState by visionViewModel.detectorState.collectAsStateWithLifecycle()
    val detectionResults by visionViewModel.detectionResults.collectAsStateWithLifecycle()
    val errorState by visionViewModel.errorState.collectAsStateWithLifecycle()
    val currentConfig by visionViewModel.currentConfig.collectAsStateWithLifecycle()
    val performanceStats by visionViewModel.performanceStats.collectAsStateWithLifecycle()
    
    // 当有检测结果时通知父组件
    LaunchedEffect(detectionResults) {
        detectionResults?.let { result ->
            Timber.tag("VisionDetectionTestCard").d("检测结果传递给父组件: ${result.detections.size}个检测目标")
            onVisionResult(result)
        }
    }
    
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 标题和展开按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "AI前置相机人脸识别 📹",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                
                Button(
                    onClick = { isExpanded = !isExpanded }
                ) {
                    Text(if (isExpanded) "收起" else "展开")
                }
            }
            
            // 初始化按钮
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        Timber.tag("VisionDetectionTestCard").d("开始初始化人脸检测器")
                        visionViewModel.initializeFaceDetector(
                            context = context,
                            confidence = 0.5f,
                            delegateType = DelegateType.GPU,
                            runningMode = RunningMode.LIVE_STREAM
                        )
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = when (detectorState) {
                            is DetectorState.Ready -> Color(0xFF4CAF50)
                            is DetectorState.Initializing -> Color(0xFFFF9800)
                            is DetectorState.Error -> Color(0xFFFF5722)
                            else -> Color(0xFF2196F3)
                        }
                    )
                ) {
                    Text(
                        when (detectorState) {
                            is DetectorState.Ready -> "✅ 已就绪"
                            is DetectorState.Initializing -> "⚡ 初始化中"
                            is DetectorState.Error -> "❌ 错误"
                            else -> "🚀 初始化检测器"
                        },
                        fontSize = 12.sp
                    )
                }
                
                // 配置按钮
                Button(
                    onClick = {
                        visionViewModel.switchDelegate(
                            if (currentConfig?.delegateType == DelegateType.GPU) 
                                DelegateType.CPU 
                            else 
                                DelegateType.GPU
                        )
                    },
                    modifier = Modifier.weight(1f),
                    enabled = detectorState is DetectorState.Ready
                ) {
                    Text(
                        "🔄 ${currentConfig?.delegateType?.name ?: "GPU"}",
                        fontSize = 12.sp
                    )
                }
            }
            
            // 状态信息
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusItem("检测器状态", when (detectorState) {
                    is DetectorState.Uninitialized -> "未初始化"
                    is DetectorState.Initializing -> "初始化中"
                    is DetectorState.Ready -> "就绪"
                    is DetectorState.Processing -> "处理中"
                    is DetectorState.Error -> "错误"
                    else -> "未知"
                })
                StatusItem("推理硬件", currentConfig?.delegateType?.name ?: "未配置")
            }
            
            // 性能统计
            if (performanceStats.totalInferences > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatusItem("推理次数", "${performanceStats.totalInferences}")
                    StatusItem("平均推理时间", "${performanceStats.averageInferenceTime}ms")
                }
            }
            
            // 最新检测结果 - 修复显示问题
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E3A8A).copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        "🎯 最新检测结果",
                        color = Color.Cyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    
                    // 显示检测结果
                    detectionResults?.let { result ->
                        Timber.tag("VisionDetectionTestCard").d("UI显示检测结果: ${result.detections.size}个人脸")
                        
                        if (result.detections.isNotEmpty()) {
                            val detection = result.detections.first()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "人脸: ${result.detections.size}个",
                                    color = Color.White,
                                    fontSize = 11.sp
                                )
                                Text(
                                    "置信度: ${String.format("%.2f", detection.confidence)}",
                                    color = Color.White,
                                    fontSize = 11.sp
                                )
                            }
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "推理时间: ${result.inferenceTime}ms",
                                    color = Color.Gray,
                                    fontSize = 10.sp
                                )
                                Text(
                                    "图像: ${result.inputImageWidth}x${result.inputImageHeight}",
                                    color = Color.Gray,
                                    fontSize = 10.sp
                                )
                            }
                        } else {
                            Text(
                                "❌ 未检测到人脸",
                                color = Color.Yellow,
                                fontSize = 11.sp
                            )
                        }
                    } ?: run {
                        Text(
                            "⏳ 等待检测结果...",
                            color = Color.Gray,
                            fontSize = 11.sp
                        )
                    }
                }
            }
            
            // 错误信息
            errorState?.let { error ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF8B0000).copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "⚠️ 错误: $error",
                        color = Color(0xFFFFAAAA),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
            
            // 展开的相机预览区域
            if (isExpanded) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(400.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Black)
                ) {
                    val currentDetector = visionViewModel.getCurrentDetector()
                    
                    if (currentDetector != null && detectorState is DetectorState.Ready) {
                        // 使用新的VisionCameraView组件
                        VisionCameraView(
                            detector = currentDetector,
                            modifier = Modifier.fillMaxSize(),
                            onResults = { result ->
                                Timber.tag("VisionDetectionTestCard").d("相机检测结果: ${result.detections.size}个人脸")
                                // 结果已经通过ViewModel流式传递，这里不需要额外处理
                            },
                            onError = { error, cause ->
                                Timber.tag("VisionDetectionTestCard").e("相机检测错误: $error")
                                // 错误已经通过ViewModel流式传递
                            },
                            enableOverlay = true
                        ) { result ->
                            // 自定义覆盖层
                            result?.let { visionResult ->
                                if (visionResult.detections.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.TopStart
                                    ) {
                                        Card(
                                            colors = CardDefaults.cardColors(
                                                containerColor = Color.Black.copy(alpha = 0.7f)
                                            )
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(8.dp)
                                            ) {
                                                Text(
                                                    "👤 检测到 ${visionResult.detections.size} 个人脸",
                                                    color = Color.Green,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    "⚡ ${visionResult.inferenceTime}ms",
                                                    color = Color.White,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // 显示初始化状态
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                when (detectorState) {
                                    is DetectorState.Uninitialized -> {
                                        Text(
                                            "📷",
                                            fontSize = 48.sp
                                        )
                                        Text(
                                            "点击初始化按钮开始",
                                            color = Color.White,
                                            fontSize = 16.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    is DetectorState.Initializing -> {
                                        CircularProgressIndicator(
                                            color = Color.Cyan,
                                            modifier = Modifier.size(40.dp)
                                        )
                                        Text(
                                            "🔧 正在初始化人脸检测器...",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    is DetectorState.Error -> {
                                        Text(
                                            "❌",
                                            fontSize = 48.sp
                                        )
                                        Text(
                                            "检测器初始化失败",
                                            color = Color.Red,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        errorState?.let { error ->
                                            Text(
                                                error,
                                                color = Color.Gray,
                                                fontSize = 12.sp,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            )
                                        }
                                    }
                                    else -> {
                                        Text(
                                            "⚠️",
                                            fontSize = 48.sp
                                        )
                                        Text(
                                            "检测器状态异常",
                                            color = Color(0xFFFF9800),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                
                // 控制按钮
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { visionViewModel.resetPerformanceStats() },
                        modifier = Modifier.weight(1f),
                        enabled = performanceStats.totalInferences > 0
                    ) {
                        Text("🔄 重置统计", fontSize = 12.sp)
                    }
                    
                    Button(
                        onClick = { 
                            visionViewModel.adjustConfidence(
                                if (currentConfig?.confidence ?: 0.5f >= 0.7f) 0.3f else 0.7f
                            )
                        },
                        modifier = Modifier.weight(1f),
                        enabled = detectorState is DetectorState.Ready
                    ) {
                        Text(
                            "🎯 置信度: ${String.format("%.1f", currentConfig?.confidence ?: 0.5f)}",
                            fontSize = 12.sp
                        )
                    }
                }
                
                // 语音唤醒摄像头测试按钮
                Text(
                    "🎤 语音唤醒摄像头测试",
                    color = Color.Cyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { mainViewModel.handleVoiceInteraction("你能看到我吗") },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF4CAF50)
                        )
                    ) {
                        Text("你能看到我吗", fontSize = 9.sp)
                    }
                    
                    Button(
                        onClick = { mainViewModel.handleVoiceInteraction("打开摄像头") },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF2196F3)
                        )
                    ) {
                        Text("打开摄像头", fontSize = 9.sp)
                    }
                    
                    Button(
                        onClick = { mainViewModel.handleVoiceInteraction("看看我") },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF9C27B0)
                        )
                    ) {
                        Text("看看我", fontSize = 9.sp)
                    }
                }
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { mainViewModel.handleVoiceInteraction("人脸识别") },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFF9800)
                        )
                    ) {
                        Text("人脸识别", fontSize = 9.sp)
                    }
                    
                    Button(
                        onClick = { mainViewModel.handleVoiceInteraction("启动视觉") },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF607D8B)
                        )
                    ) {
                        Text("启动视觉", fontSize = 9.sp)
                    }
                    
                    Button(
                        onClick = { mainViewModel.handleVoiceInteraction("看一下") },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF795548)
                        )
                    ) {
                        Text("看一下", fontSize = 9.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun RecentInteractionsCard(
    interactions: List<app.web.drjackycv.presentation.mainpage.InteractionEvent>
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "最近交互记录",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            
            if (interactions.isEmpty()) {
                Text(
                    "暂无交互记录",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray
                )
            } else {
                interactions.takeLast(5).forEach { interaction ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            interaction.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
                                .format(java.util.Date(interaction.timestamp)),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }
                }
            }
        }
    }
} 