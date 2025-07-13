package app.web.drjackycv.presentation.emotion

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.web.drjackycv.domain.emotion.EmotionType
import app.web.drjackycv.presentation.animation.RiveAnimationWithController
import app.web.drjackycv.presentation.chat.ChatViewModel

/**
 * 表情测试界面
 * 用于测试和演示表情切换功能
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmotionTestScreen(
    modifier: Modifier = Modifier,
    chatViewModel: ChatViewModel = hiltViewModel()
) {
    val chatState by chatViewModel.chatState.collectAsStateWithLifecycle()
    
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 标题
        Text(
            text = "表情测试界面",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        
        // 当前表情显示
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "当前表情",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                
                Text(
                    text = chatState.currentEmotion.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                
                Text(
                    text = chatState.currentEmotion.description,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        
        // 表情动画显示区域
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .padding(bottom = 16.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                RiveAnimationWithController(
                    modifier = Modifier.size(250.dp)
                )
            }
        }
        
        // 表情控制按钮
        Text(
            text = "点击按钮测试表情切换",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(EmotionType.values()) { emotion ->
                EmotionTestButton(
                    emotion = emotion,
                    isCurrentEmotion = emotion == chatState.currentEmotion,
                    onClick = { 
                        chatViewModel.changeEmotion(emotion, "manual_test")
                    }
                )
            }
        }
    }
}

/**
 * 表情测试按钮
 */
@Composable
private fun EmotionTestButton(
    emotion: EmotionType,
    isCurrentEmotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isCurrentEmotion) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.primary
            }
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = emotion.displayName,
                fontWeight = if (isCurrentEmotion) FontWeight.Bold else FontWeight.Normal
            )
            
            if (isCurrentEmotion) {
                Text(
                    text = "当前",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

/**
 * 语音命令测试界面
 */
@Composable
fun VoiceCommandTestSection(
    chatViewModel: ChatViewModel,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "语音命令测试",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            
            // 测试命令列表
            val testCommands = listOf(
                "你好小宝" to "应该显示满意表情",
                "谢谢你" to "应该显示满意表情", 
                "出错了" to "应该显示恐慌表情",
                "很抱歉" to "应该显示悲伤表情",
                "检查系统" to "应该显示修复表情"
            )
            
            testCommands.forEach { (command, description) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "\"$command\"",
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    
                    Button(
                        onClick = { 
                            // 模拟语音命令处理
                            chatViewModel.processVoiceCommand(command)
                        },
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        Text("测试")
                    }
                }
                
                if (command != testCommands.last().first) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    }
} 