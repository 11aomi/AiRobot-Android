package app.web.drjackycv.presentation.chat

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import app.web.drjackycv.domain.voice.VoiceState
import app.web.drjackycv.presentation.mainpage.MainPageViewModel
import app.web.drjackycv.presentation.mainpage.ViewModelBridge
import kotlinx.coroutines.delay
import android.util.Log
import app.web.drjackycv.presentation.BuildConfig

// 导出聊天初始文本内容
const val INITIAL_CHAT_TEXT = "你好，我是通宝，有什么可以帮你"

// 科幻色彩定义
val SciFiCyan = Color(0xff04a3a3)
val SciFiGreen = Color(0xFF00FF41)
val SciFiBlue = Color(0xFF0080FF)
val SciFiPurple = Color(0xFF8B5CF6)
val SciFiOrange = Color(0xFFFF6B35)

@Composable
fun ChatDialog(
    modifier: Modifier = Modifier,
    mainPageViewModel: MainPageViewModel = hiltViewModel()
) {
    // 使用MainPageViewModel的ViewModelBridge来获取ChatState
    val isInitialized by mainPageViewModel.isViewModelBridgeInitialized.collectAsState()
    
    Log.d("ChatDialog", "=== ChatDialog Recompose ===")
    Log.d("ChatDialog", "ViewModelBridge初始化状态: $isInitialized")
    
    // 只有当ViewModelBridge初始化后才显示聊天内容
    if (isInitialized) {
        // 获取ChatViewModel实例并监听其状态
        val chatViewModel = mainPageViewModel.getChatViewModel()
        val chatState by chatViewModel.chatState.collectAsState()
        
        Log.d("ChatDialog", "监听到ChatState更新 - 消息数量: ${chatState.messages.size}")
        Log.d("ChatDialog", "当前消息: ${chatState.currentMessage}")
//        chatState.messages.forEachIndexed { index, message ->
//            Log.d("ChatDialog", "消息[$index]: ${message.content} (来自用户: ${message.isFromUser}, 类型: ${message.type})")
//        }
        
        // Column(
        //     modifier = modifier
        //         .size(width = 500.dp, height = 120.dp) // 增加高度以容纳语音控件
        //         .background(
        //             color = Color.Black.copy(alpha = 0.7f),
        //             shape = RoundedCornerShape(16.dp)
        //         )
        //         .padding(16.dp),
        //     verticalArrangement = Arrangement.spacedBy(8.dp),
        // ) {
            // 聊天历史区域
            // ChatHistorySection(
            //     messages = chatState.messages,
            //     modifier = Modifier.weight(0.2f)
            // )
            
            // 当前消息/最新消息显示区域（支持流式响应）
//            CurrentMessageSectionWithStreaming(
//                chatState = chatState,
//                modifier = Modifier
//            )

            // 语音控制区域
//            VoiceControlSection(
//                chatViewModel = chatViewModel,
//                chatState = chatState,
//                modifier = Modifier
//            )
        // }
        Box(modifier = modifier.fillMaxSize()) {
            ChatHistorySection(
                messages = chatState.messages,
                chatState = chatState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .size(width = 500.dp, height = 120.dp)
                    .background(
                        color = Color.Black.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(16.dp)
            )
        }
    } else {
        Log.d("ChatDialog", "ViewModelBridge未初始化，显示默认界面")
        // 显示初始化状态
        Box(
            modifier = modifier
                .size(width = 500.dp, height = 50.dp)
                .background(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(16.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            // 暂时注释掉打字机效果，使用静态文本
            /*
            TypewriterText(
                text = INITIAL_CHAT_TEXT,
                animationDuration = 150
            )
            */
            Text(
                text = INITIAL_CHAT_TEXT,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                color = SciFiCyan,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * 聊天历史显示区域
 */
@Composable
private fun ChatHistorySection(
    messages: List<ChatMessage>,
    chatState: ChatState,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    
    Log.d("ChatHistorySection", "渲染聊天历史，消息数量: ${messages.size}")
    
    // 自动滚动到最新消息
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            Log.d("ChatHistorySection", "自动滚动到最新消息 (${messages.size - 1})")
            listState.animateScrollToItem(messages.size - 1)
        }
    }
    
    // 找到最新的用户消息
    val latestUserMessage = messages.findLast { it.isFromUser }
    val showCloudIcon = (chatState.isProcessing || chatState.isStreaming) && latestUserMessage != null
    
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        state = listState,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items(messages) { message ->
            ChatMessageItem(
                message = message,
                showCloudIcon = showCloudIcon && message.id == latestUserMessage?.id
            )
        }
    }
}

/**
 * 单条聊天消息显示
 */
@Composable
private fun ChatMessageItem(
    message: ChatMessage,
    showCloudIcon: Boolean = false,
    modifier: Modifier = Modifier
) {
    Log.d("ChatMessageItem", "渲染消息: ${message.content}, 显示云朵图标: $showCloudIcon")
    
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isFromUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 用户消息前的云朵图标（LLM处理时显示）
        if (message.isFromUser && showCloudIcon) {
            CloudLoadingIcon(
                modifier = Modifier
                    .size(36.dp)
                    .padding(end = 8.dp)
            )
        }
        
        Card(
            modifier = Modifier.widthIn(max = 300.dp),
            shape = RoundedCornerShape(
                topStart = 12.dp,
                topEnd = 12.dp,
                bottomStart = if (message.isFromUser) 12.dp else 4.dp,
                bottomEnd = if (message.isFromUser) 4.dp else 12.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = when {
                    message.isFromUser -> SciFiBlue.copy(alpha = 0.8f)
                    message.type == MessageType.SYSTEM -> SciFiPurple.copy(alpha = 0.8f)
                    else -> SciFiCyan.copy(alpha = 0.8f)
                }
            )
        ) {
            Column(
                modifier = Modifier.padding(8.dp)
            ) {
                Text(
                    text = message.content,
                    fontSize = 14.sp,
                    color = Color.White,
                    fontWeight = if (message.type == MessageType.SYSTEM) FontWeight.Bold else FontWeight.Normal
                )
                
                // 消息类型标识
                if (message.type != MessageType.TEXT) {
                    Text(
                        text = when (message.type) {
                            MessageType.VOICE -> "🎤 语音"
                            MessageType.SYSTEM -> "🤖 系统"
                            MessageType.REACTION -> "💭 反应"
                            else -> ""
                        },
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

/**
 * 当前消息显示区域（打字机效果）
 * 暂时注释掉，因为现在使用流式模式
 */
/*
@Composable
private fun CurrentMessageSection(
    currentMessage: String,
    latestMessage: ChatMessage?,
    isTyping: Boolean,
    isProcessing: Boolean,
    modifier: Modifier = Modifier
) {
    Log.d("CurrentMessageSection", "当前消息: $currentMessage, 最新消息: ${latestMessage?.content}, 是否输入中: $isTyping, 是否处理中: $isProcessing")
    
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(
                color = Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            isProcessing -> {
                Log.d("CurrentMessageSection", "显示处理指示器")
                ProcessingIndicator()
            }
            isTyping && currentMessage.isNotEmpty() -> {
                Log.d("CurrentMessageSection", "显示打字机效果: $currentMessage")
                TypewriterText(
                    text = currentMessage,
                    animationDuration = 50
                )
            }
            latestMessage != null && !latestMessage.isFromUser -> {
                Log.d("CurrentMessageSection", "显示最新AI回复: ${latestMessage.content}")
                // 显示最新的AI回复消息
                TypewriterText(
                    text = latestMessage.content,
                    animationDuration = 50
                )
            }
            else -> {
                Log.d("CurrentMessageSection", "显示默认初始文本")
                // 默认显示初始文本
                TypewriterText(
                    text = INITIAL_CHAT_TEXT,
                    animationDuration = 50
                )
            }
        }
    }
}
*/

/**
 * 当前消息显示区域（支持流式响应）
 */
@Composable
private fun CurrentMessageSectionWithStreaming(
    chatState: ChatState,
    modifier: Modifier = Modifier
) {
    Log.d("CurrentMessageSectionWithStreaming", """
        当前消息: ${chatState.currentMessage}
        流式消息: ${chatState.currentStreamingMessage}
        最新消息: ${chatState.messages.lastOrNull()?.content}
        是否流式中: ${chatState.isStreaming}
        是否输入中: ${chatState.isTyping}
        是否处理中: ${chatState.isProcessing}
    """.trimIndent())
    
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(
                color = Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            chatState.isProcessing -> {
                Log.d("CurrentMessageSectionWithStreaming", "显示处理指示器")
                ProcessingIndicator()
            }
            chatState.isStreaming && chatState.currentStreamingMessage.isNotEmpty() -> {
                Log.d("CurrentMessageSectionWithStreaming", "显示流式响应: ${chatState.currentStreamingMessage}")
                // 显示正在流式接收的消息，使用即时显示而不是打字机效果
                StreamingMessageDisplay(chatState.currentStreamingMessage)
            }
            // 暂时注释掉打字机效果，使用流式模式
            /*
            chatState.isTyping && chatState.currentMessage.isNotEmpty() -> {
                Log.d("CurrentMessageSectionWithStreaming", "显示打字机效果: ${chatState.currentMessage}")
                TypewriterText(
                    text = chatState.currentMessage,
                    animationDuration = 50
                )
            }
            chatState.messages.isNotEmpty() -> {
                val latestMessage = chatState.messages.lastOrNull()
                if (latestMessage != null && !latestMessage.isFromUser) {
                    Log.d("CurrentMessageSectionWithStreaming", "显示最新AI回复: ${latestMessage.content}")
                    // 显示最新的AI回复消息
                    TypewriterText(
                        text = latestMessage.content,
                        animationDuration = 50
                    )
                } else {
                    Log.d("CurrentMessageSectionWithStreaming", "显示默认初始文本")
                    TypewriterText(
                        text = INITIAL_CHAT_TEXT,
                        animationDuration = 50
                    )
                }
            }
            */
            else -> {
                Log.d("CurrentMessageSectionWithStreaming", "显示默认状态")
                // 显示静态默认文本，不使用打字机效果
//                Text(
//                    text = INITIAL_CHAT_TEXT,
//                    fontSize = 16.sp,
//                    textAlign = TextAlign.Center,
//                    color = SciFiCyan,
//                    modifier = Modifier.fillMaxWidth()
//                )
            }
        }
    }
}

/**
 * 流式消息显示组件
 */
@Composable
private fun StreamingMessageDisplay(
    message: String,
    modifier: Modifier = Modifier
) {
    // 添加一个闪烁的光标效果
    val infiniteTransition = rememberInfiniteTransition(label = "cursor")
    val cursorAlpha by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursorAlpha"
    )
    
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                color = SciFiCyan,
                modifier = Modifier.weight(1f, false)
            )
            
            // 流式输入光标
            Text(
                text = "▊",
                fontSize = 16.sp,
                color = SciFiCyan.copy(alpha = cursorAlpha),
                modifier = Modifier.padding(start = 2.dp)
            )
        }
    }
}

/**
 * 处理中指示器
 */
@Composable
private fun ProcessingIndicator() {
    val infiniteTransition = rememberInfiniteTransition(label = "processing")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )
    
    Text(
        text = "正在思考中...",
        fontSize = 16.sp,
        textAlign = TextAlign.Center,
        color = SciFiOrange.copy(alpha = alpha),
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * 优化的打字机效果文本组件
 * 使用动画API减少重组，提升性能
 * 暂时注释掉，因为现在使用流式模式
 */
/*
@Composable
private fun TypewriterText(
    text: String,
    modifier: Modifier = Modifier,
    animationDuration: Int = 100, // 增加间隔减少重组频率
    onAnimationComplete: () -> Unit = {}
) {
    var displayedText by remember(text) { mutableStateOf("") }
    var isAnimating by remember(text) { mutableStateOf(false) }

    LaunchedEffect(text) {
        if (BuildConfig.DEBUG) {
            Log.d("TypewriterText", "开始打字机动画: ${text.take(20)}...")
        }
        
        isAnimating = true
        displayedText = ""
        
        // 使用较大的块来减少重组次数
        val chunkSize = maxOf(1, text.length / 20) // 最多20次更新
        var currentIndex = 0
        
        while (currentIndex < text.length) {
            val nextIndex = minOf(currentIndex + chunkSize, text.length)
            delay(animationDuration.toLong())
            displayedText = text.substring(0, nextIndex)
            currentIndex = nextIndex
        }
        
        isAnimating = false
        if (BuildConfig.DEBUG) {
            Log.d("TypewriterText", "打字机动画完成")
        }
        onAnimationComplete()
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = displayedText,
            modifier = Modifier.fillMaxWidth(),
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
            color = SciFiCyan // 科幻蓝色
        )
    }
}
*/

/**
 * 语音控制区域
 */
@Composable
private fun VoiceControlSection(
    chatViewModel: ChatViewModel,
    chatState: ChatState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current as ComponentActivity
    var shouldStartRecordingAfterPermission by remember { mutableStateOf(false) }
    
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        Log.d("VoiceControlSection", "权限请求结果: $isGranted")
        chatViewModel.setRecordPermission(isGranted)
        
        if (isGranted && shouldStartRecordingAfterPermission) {
            shouldStartRecordingAfterPermission = false
            chatViewModel.startVoiceListening()
        }
    }
    
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 语音状态显示
        VoiceStatusIndicator(
            voiceState = chatState.voiceState,
            hasPermission = chatState.hasRecordPermission
        )
        
        // 语音控制按钮
        VoiceControlButton(
            voiceState = chatState.voiceState,
            hasPermission = chatState.hasRecordPermission,
            onClick = {
                if (chatState.hasRecordPermission) {
                    chatViewModel.toggleVoiceListening()
                } else {
                    shouldStartRecordingAfterPermission = true
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        )
        
        // 测试按钮（开发阶段）
        if (chatState.isVoiceInitialized) {
            TestVoiceButton(
                onClick = {
                    chatViewModel.testVoiceCommand("你好小宝，现在几点了？")
                }
            )
        }
    }
    
    // 显示语音错误信息
    if (chatState.voiceErrorMessage.isNotEmpty()) {
        Text(
            text = chatState.voiceErrorMessage,
            color = SciFiOrange,
            fontSize = 12.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            textAlign = TextAlign.Center
        )
    }
}

/**
 * 语音状态指示器
 */
@Composable
private fun VoiceStatusIndicator(
    voiceState: VoiceState,
    hasPermission: Boolean,
    modifier: Modifier = Modifier
) {
    val (text, color) = when {
        !hasPermission -> "无权限" to Color.Red
        voiceState is VoiceState.Idle -> "空闲" to Color.Gray
        voiceState is VoiceState.Listening -> "监听中" to SciFiCyan
        voiceState is VoiceState.WakeWordDetected -> "已唤醒" to SciFiGreen
        voiceState is VoiceState.Processing -> "处理中" to SciFiBlue
        voiceState is VoiceState.Speaking -> "播放中" to SciFiPurple
        voiceState is VoiceState.Error -> "错误" to SciFiOrange
        else -> "未知" to Color.Gray
    }
    
    Text(
        text = text,
        fontSize = 12.sp,
        color = color,
        modifier = modifier
    )
}

/**
 * 语音控制按钮
 */
@Composable
private fun VoiceControlButton(
    voiceState: VoiceState,
    hasPermission: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isListening = voiceState is VoiceState.Listening || 
                     voiceState is VoiceState.WakeWordDetected || 
                     voiceState is VoiceState.Processing || 
                     voiceState is VoiceState.Speaking
    
    val buttonColor = when {
        !hasPermission -> Color.Red
        isListening -> SciFiGreen
        else -> SciFiCyan
    }
    
    val icon = when {
        !hasPermission -> Icons.Default.MicOff
        isListening -> Icons.Default.Stop
        else -> Icons.Default.Mic
    }
    
    FloatingActionButton(
        onClick = onClick,
        modifier = modifier.size(56.dp),
        containerColor = buttonColor.copy(alpha = 0.8f),
        contentColor = Color.White
    ) {
        Icon(
            imageVector = icon,
            contentDescription = when {
                !hasPermission -> "需要权限"
                isListening -> "停止监听"
                else -> "开始语音"
            }
        )
    }
}

/**
 * 测试语音按钮
 */
@Composable
private fun TestVoiceButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = SciFiCyan
        ),
        border = ButtonDefaults.outlinedButtonBorder.copy(
            brush = Brush.linearGradient(
                colors = listOf(SciFiCyan, SciFiBlue)
            )
        )
    ) {
        Text(
            text = "测试",
            fontSize = 12.sp
        )
    }
}

/**
 * 云朵加载图标
 * 在LLM处理期间显示在用户消息前的动画云朵
 */
@Composable
private fun CloudLoadingIcon(
    modifier: Modifier = Modifier
) {
    // 创建无限动画
    val infiniteTransition = rememberInfiniteTransition(label = "cloud_animation")
    
    // 透明度动画
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )
    
    // 缩放动画
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )
    
    Box(
        modifier = modifier
            .graphicsLayer(
                alpha = alpha,
                scaleX = scale,
                scaleY = scale
            ),
        contentAlignment = Alignment.Center
    ) {
        // 使用Unicode云朵符号
        Text(
            text = "☁️",
            fontSize = 16.sp,
            color = SciFiCyan
        )
    }
} 