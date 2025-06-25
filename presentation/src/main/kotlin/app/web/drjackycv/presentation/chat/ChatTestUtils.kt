package app.web.drjackycv.presentation.chat

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import app.web.drjackycv.domain.chat.entity.ApiType

/**
 * 聊天测试工具
 * 提供简单的界面来测试LLM流式对话功能
 */
@Composable
fun ChatTestInterface(
    chatViewModel: ChatViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    var testMessage by remember { mutableStateOf("") }
    var selectedProvider by remember { mutableStateOf(ApiType.OPENAI) }
    
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("LLM 流式对话测试")
        
        // 输入框
        OutlinedTextField(
            value = testMessage,
            onValueChange = { testMessage = it },
            label = { Text("输入测试消息") },
            modifier = Modifier.fillMaxWidth()
        )
        
        // 提供商选择按钮
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            listOf(ApiType.OPENAI, ApiType.ANTHROPIC, ApiType.GOOGLE).forEach { provider ->
                Button(
                    onClick = { selectedProvider = provider },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = provider.name,
                        maxLines = 1
                    )
                }
            }
        }
        
        // 发送按钮
        Button(
            onClick = {
                if (testMessage.isNotBlank()) {
                    chatViewModel.sendUserMessageWithProvider(testMessage, selectedProvider)
                    testMessage = ""
                }
            },
            enabled = testMessage.isNotBlank()
        ) {
            Text("发送到 ${selectedProvider.name}")
        }
        
        // 快捷测试按钮
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = {
                    chatViewModel.sendUserMessage("你好，请介绍一下自己")
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("测试问候")
            }
            
            Button(
                onClick = {
                    chatViewModel.sendUserMessage("请给我讲一个短故事")
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("测试故事")
            }
        }
        
        // 清空按钮
        Button(
            onClick = { chatViewModel.clearMessages() }
        ) {
            Text("清空对话")
        }
    }
}

/**
 * 聊天状态监控工具
 * 用于调试和监控聊天状态
 */
@Composable
fun ChatStateMonitor(
    chatViewModel: ChatViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    val chatState by chatViewModel.chatState.collectAsState()
    
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text("=== 聊天状态监控 ===")
        Text("消息总数: ${chatState.messages.size}")
        Text("是否处理中: ${chatState.isProcessing}")
        Text("是否流式中: ${chatState.isStreaming}")
        Text("是否输入中: ${chatState.isTyping}")
        Text("当前消息: ${chatState.currentMessage}")
        Text("流式消息: ${chatState.currentStreamingMessage}")
        Text("最新消息: ${chatState.messages.lastOrNull()?.content ?: "无"}")
    }
} 