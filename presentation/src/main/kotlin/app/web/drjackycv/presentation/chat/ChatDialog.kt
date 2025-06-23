package app.web.drjackycv.presentation.chat

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import app.web.drjackycv.presentation.mainpage.MainPageViewModel
import app.web.drjackycv.presentation.mainpage.ViewModelBridge
import kotlinx.coroutines.delay
import android.util.Log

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
        chatState.messages.forEachIndexed { index, message ->
            Log.d("ChatDialog", "消息[$index]: ${message.content} (来自用户: ${message.isFromUser}, 类型: ${message.type})")
        }
        
        Column(
            modifier = modifier
                .size(width = 500.dp, height = 300.dp)
                .background(
                    color = Color.Black.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 聊天历史区域
            ChatHistorySection(
                messages = chatState.messages,
                modifier = Modifier.weight(1f)
            )
            
            // 当前消息/最新消息显示区域
            CurrentMessageSection(
                currentMessage = chatState.currentMessage,
                latestMessage = chatState.messages.lastOrNull(),
                isTyping = chatState.isTyping,
                isProcessing = chatState.isProcessing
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
            TypewriterText(
                text = INITIAL_CHAT_TEXT,
                animationDuration = 50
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
    
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        state = listState,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items(messages) { message ->
            ChatMessageItem(message = message)
        }
    }
}

/**
 * 单条聊天消息显示
 */
@Composable
private fun ChatMessageItem(
    message: ChatMessage,
    modifier: Modifier = Modifier
) {
    Log.d("ChatMessageItem", "渲染消息: ${message.content}")
    
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isFromUser) Arrangement.End else Arrangement.Start
    ) {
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
 */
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

// todo: 优化动画效果
/**
 * 打字机效果文本组件
 */
@Composable
private fun TypewriterText(
    text: String,
    modifier: Modifier = Modifier,
    animationDuration: Int = 50, // 每个字符的显示间隔(毫秒)
    onAnimationComplete: () -> Unit = {}
) {
    var displayedText by remember(text) { mutableStateOf("") }
    var currentIndex by remember(text) { mutableIntStateOf(0) }

    LaunchedEffect(text) {
        Log.d("TypewriterText", "开始打字机动画: $text")
        displayedText = ""
        currentIndex = 0
        
        while (currentIndex < text.length) {
            delay(animationDuration.toLong())
            displayedText = text.substring(0, currentIndex + 1)
            currentIndex++
        }
        Log.d("TypewriterText", "打字机动画完成")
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