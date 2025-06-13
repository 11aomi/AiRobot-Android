package app.web.drjackycv.presentation.mainpage

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import app.web.drjackycv.presentation.chat.ChatDialog

@Composable
fun MainPageScreen(
    sidebarContent: @Composable () -> Unit,
    chassisContent: @Composable () -> Unit,
    chatContent: @Composable () -> Unit,
    riveContent: @Composable () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxSize()) {
            // 侧边栏
            sidebarContent()
            
            // 主体内容区域 - 使用固定位置布局
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                
                // Rive表情区域 - 占据上半部分，但为底部组件预留空间
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.7f) // 占据60%的高度，为底部组件预留空间
                        .align(Alignment.Center)
                        .offset(y = (-20).dp)
                ) {
                    riveContent()
                }
                
                // 聊天对话框 - 固定在底部上方的位置，使用ChatDialog组件
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
//                        .fillMaxHeight(0.3f)
                        .height(50.dp) // 固定高度避免挤压其他组件
                        .align(Alignment.BottomCenter)
                        .offset(y = (-50).dp) // 在chassisContent上方16dp处
//                        .padding(horizontal = 5.dp)
                ) {
                    ChatDialog()
                }
                
                // 底盘数据 - 固定在底部，预留空隙
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.1f)
//                        .height(30.dp) // 固定高度避免挤压其他组件
                        .align(Alignment.BottomEnd)
                        .padding(0.dp) // 预留空隙
                ) {
                    chassisContent()
                }
            }
        }
    }
}

 