package app.web.drjackycv.presentation.chat

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// 导出聊天初始文本内容
const val INITIAL_CHAT_TEXT = "Hi，我是通宝，你可以问我任何问题哦！"

// 科幻色彩定义
val SciFiCyan = Color(0xff04a3a3)
val SciFiGreen = Color(0xFF00FF41)
val SciFiBlue = Color(0xFF0080FF)

@Composable
fun ChatDialog(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(width = 500.dp, height = 50.dp)
            .background(
                color = Color.Transparent, // 背景透明
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
            ),
        contentAlignment = Alignment.CenterStart

    ) {
        TypewriterChatContent()
    }
}

/**
 * 合并的打字机效果聊天内容组件
 */
@Composable
private fun TypewriterChatContent(
    modifier: Modifier = Modifier
) {
    var currentText by remember { mutableStateOf(INITIAL_CHAT_TEXT) }
    
    TypewriterText(
        text = currentText,
        modifier = modifier,
        animationDuration = 50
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
        displayedText = ""
        currentIndex = 0
        
        while (currentIndex < text.length) {
            delay(animationDuration.toLong())
            displayedText = text.substring(0, currentIndex + 1)
            currentIndex++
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