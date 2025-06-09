package app.web.drjackycv.presentation.mainpage

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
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
            // 主体内容区域
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    // Rive表情区域
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.8f)
                            .height(320.dp)
                    ) {
                        riveContent()
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    // 聊天对话框
                     chatContent()
                    Spacer(modifier = Modifier.height(5.dp))
                    // 底盘数据
                    chassisContent()
                }
            }
        }
    }
} 