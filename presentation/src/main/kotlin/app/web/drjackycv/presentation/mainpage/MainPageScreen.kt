package app.web.drjackycv.presentation.mainpage

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp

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
                        .fillMaxHeight(0.7f) // 占据70%的高度
                        .align(Alignment.Center)
                        .offset(y = (-20).dp)
                ) {
                    riveContent()
                }

                // 聊天对话框 - 固定在底部上方的位置
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp) // 固定高度避免挤压其他组件
                        .align(Alignment.BottomCenter)
                        .offset(y = (-50).dp) // 在chassisContent上方
                ) {
                    chatContent()
                }

                // 底盘数据 - 固定在底部
                Box(
                    // 使用 contentAlignment 来指定其内部内容的对齐方式
                    contentAlignment = Alignment.BottomEnd,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.1f)
                        // 这个 align 控制 Box 本身在父布局中的位置
                        .align(Alignment.BottomCenter)
                        // 为内容添加一些内边距，使其不完全贴边
                        .padding(end = 24.dp, bottom = 8.dp)
                ) {
                    // chassisContent() 现在不需要传递任何参数
                    chassisContent()
                }
            }
        }
    }
}
