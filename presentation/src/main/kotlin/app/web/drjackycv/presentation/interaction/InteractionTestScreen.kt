package app.web.drjackycv.presentation.interaction

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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

@Composable
fun InteractionTestScreen(
    modifier: Modifier = Modifier,
    mainViewModel: MainPageViewModel = hiltViewModel(),
    animationController: RiveAnimationController = hiltViewModel(),
    chatViewModel: ChatViewModel = hiltViewModel()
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
    // val combinedState by mainViewModel.combinedState.collectAsStateWithLifecycle() // 暂时注释掉，因为需要初始值
    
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
        
        // 机器人状态卡片
        RobotStatusCard(
            robotState = mainPageState.robotState,
            debugInfo = mainPageState.debugInfo
        )
        
        // LLM聊天测试卡片 - 新增
        LLMChatTestCard(
            chatViewModel = chatViewModel
        )
        
        // 动画控制区域
        AnimationControlCard(
            animationController = animationController
        )
        
        // 语音交互测试
        VoiceInteractionCard(
            onVoiceInput = mainViewModel::handleVoiceInteraction
        )
        
        // 触摸交互测试
        TouchInteractionCard(
            onTouchInput = mainViewModel::handleTouchInteraction
        )
        
        // 人脸识别测试
        FaceDetectionCard(
            onFaceDetected = mainViewModel::handleFaceDetection
        )
        
        // 模式切换
        RobotModeCard(
            currentMode = mainPageState.robotState.currentMode,
            onModeChange = mainViewModel::switchRobotMode
        )
        
        // 最近交互记录
        RecentInteractionsCard(
            interactions = mainPageState.recentInteractions
        )
        
        // 动画显示区域
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
        ) {
            AdaptedRiveAnimation(
                modifier = Modifier.fillMaxSize(),
                animationController = animationController,
                onStateChanged = { state ->
                    // 可以在这里处理动画状态变化
                }
            )
        }
    }
}

/**
 * LLM聊天测试卡片
 */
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
    val controllerState by animationController.controllerState.collectAsStateWithLifecycle()
    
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
                "当前动画: ${controllerState.currentAnimation}",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White
            )
            
            Text(
                "队列长度: ${controllerState.animationQueue.size}",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White
            )
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { animationController.triggerReaction(ReactionTrigger.Success) }
                ) {
                    Text("成功")
                }
                Button(
                    onClick = { animationController.triggerReaction(ReactionTrigger.Error) }
                ) {
                    Text("失败")
                }
                Button(
                    onClick = { animationController.clearQueue() }
                ) {
                    Text("清空队列")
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
                "语音交互测试",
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
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { 
                        if (voiceInput.isNotEmpty()) {
                            onVoiceInput(voiceInput)
                            voiceInput = ""
                        }
                    }
                ) {
                    Text("发送语音")
                }
                
                Button(
                    onClick = { onVoiceInput("你好") }
                ) {
                    Text("你好")
                }
                
                Button(
                    onClick = { onVoiceInput("前进") }
                ) {
                    Text("前进")
                }
                
                Button(
                    onClick = { onVoiceInput("停止") }
                ) {
                    Text("停止")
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