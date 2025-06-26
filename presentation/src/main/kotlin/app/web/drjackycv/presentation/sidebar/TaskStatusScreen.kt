package app.web.drjackycv.presentation.sidebar

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign

@Composable
fun TaskStatusScreen(modifier: Modifier = Modifier) {
    var selectedMode by remember { mutableStateOf(Mode.Normal) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("机器人模式切换", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Mode.values().forEach { mode ->
                Button(
                    onClick = { selectedMode = mode },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedMode == mode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                    )
                ) {
                    Text(mode.label)
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            when (selectedMode) {
                Mode.Sleep -> "睡眠模式：机器人将进入低功耗待机状态，暂停大部分活动。"
                Mode.Normal -> "正常模式：机器人以标准参数运行，适合日常任务。"
                Mode.Roam -> "漫游模式：机器人将自主探索环境，适合巡逻或探索。"
            },
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
    }
}

enum class Mode(val label: String) {
    Sleep("睡眠"), Normal("正常"), Roam("漫游")
} 