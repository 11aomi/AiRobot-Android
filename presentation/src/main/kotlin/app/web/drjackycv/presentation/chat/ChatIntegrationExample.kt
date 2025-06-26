package app.web.drjackycv.presentation.chat

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

/**
 * 聊天功能集成示例
 * 展示如何在主界面中集成LLM流式对话功能
 */
@Composable
fun ChatIntegrationExample(
    chatViewModel: ChatViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 聊天对话框显示
        ChatDialog(
            modifier = Modifier.weight(1f)
        )
        
        // 分隔线
        HorizontalDivider()
        
        // 测试控制界面
        ChatTestInterface(
            chatViewModel = chatViewModel,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * 完整的聊天界面示例
 * 包含聊天显示和调试信息
 */
@Composable
fun FullChatExample(
    chatViewModel: ChatViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxSize()
    ) {
        // 左侧：聊天界面
        Column(
            modifier = Modifier
                .weight(2f)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "LLM 流式对话演示",
                style = MaterialTheme.typography.headlineSmall
            )
            
            // 聊天对话框
            ChatDialog(
                modifier = Modifier.weight(1f)
            )
            
            // 测试控制界面
            ChatTestInterface(
                chatViewModel = chatViewModel
            )
        }
        
        // 右侧：调试信息
        Card(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(16.dp)
        ) {
            ChatStateMonitor(
                chatViewModel = chatViewModel,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

/**
 * 简化的聊天界面
 * 只包含基本的聊天功能
 */
@Composable
fun SimpleChatInterface(
    chatViewModel: ChatViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    var userInput by remember { mutableStateOf("") }
    
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 聊天显示区域
        ChatDialog(
            modifier = Modifier.weight(1f)
        )
        
        // 输入区域
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = userInput,
                onValueChange = { userInput = it },
                placeholder = { Text("输入消息...") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            
            Button(
                onClick = {
                    if (userInput.isNotBlank()) {
                        chatViewModel.sendUserMessage(userInput)
                        userInput = ""
                    }
                },
                enabled = userInput.isNotBlank()
            ) {
                Text("发送")
            }
        }
    }
} 