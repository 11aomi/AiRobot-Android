package app.web.drjackycv.presentation.cast

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import app.web.drjackycv.domain.cast.entity.CastContent
import app.web.drjackycv.domain.cast.entity.CastState

/**
 * 可复用的投屏按钮组件
 * 
 * @param content 要投屏的内容
 * @param modifier Modifier
 * @param isFloatingActionButton 是否作为 FAB 显示
 * @param viewModel 投屏 ViewModel
 */
@Composable
fun CastButton(
    content: CastContent,
    modifier: Modifier = Modifier,
    isFloatingActionButton: Boolean = false,
    viewModel: CastViewModel = hiltViewModel()
) {
    var showDeviceListDialog by remember { mutableStateOf(false) }
    var showCastingInfoDialog by remember { mutableStateOf(false) }
    val castState by viewModel.castState.collectAsState()
    val lastDevice by viewModel.lastDevice.collectAsState()
    
    // 根据投屏状态选择图标
    val icon = when (castState) {
        is CastState.Casting -> Icons.Default.CastConnected
        is CastState.Connected -> Icons.Default.CastConnected
        else -> Icons.Default.Cast
    }
    
    // 点击事件 - 智能投屏逻辑
    val onClickAction = {
        when (val state = castState) {
            CastState.Idle, CastState.Disconnected -> {
                // 如果有上次设备，直接投屏到上次设备
                if (lastDevice != null) {
                    viewModel.connectToLastDevice(content)
                } else {
                    // 没有上次设备，显示设备列表
                    showDeviceListDialog = true
                    viewModel.resetState()
                }
            }
            is CastState.Casting, is CastState.Connected -> {
                showCastingInfoDialog = true
            }
            else -> {
                // 其他状态不处理
            }
        }
    }
    
    // 显示单个投屏按钮（根据是否有历史设备自动决定行为）
    if (isFloatingActionButton) {
        FloatingActionButton(
            onClick = onClickAction,
            modifier = modifier
        ) {
            Icon(icon, contentDescription = "Cast")
        }
    } else {
        IconButton(
            onClick = onClickAction,
            modifier = modifier
        ) {
            Icon(icon, contentDescription = "Cast")
        }
    }
    
    // 显示设备列表对话框
    if (showDeviceListDialog) {
        CastDeviceListScreen(
            content = content,
            onDismiss = { showDeviceListDialog = false },
            viewModel = viewModel
        )
    }
    
    // 显示投屏信息对话框
    if (showCastingInfoDialog) {
        CastingInfoDialog(
            onDismiss = { showCastingInfoDialog = false },
            onDisconnect = {
                viewModel.disconnect()
                showCastingInfoDialog = false
            },
            viewModel = viewModel
        )
    }
    
    // 显示错误对话框
    if (castState is CastState.Error && !showDeviceListDialog && !showCastingInfoDialog) {
        val errorMessage = (castState as CastState.Error).message
        AlertDialog(
            onDismissRequest = { viewModel.resetState() },
            title = { Text("投屏错误") },
            text = { Text(errorMessage) },
            confirmButton = {
                TextButton(onClick = { viewModel.resetState() }) {
                    Text("确定")
                }
            }
        )
    }
}

/**
 * 投屏信息对话框
 */
@Composable
private fun CastingInfoDialog(
    onDismiss: () -> Unit,
    onDisconnect: () -> Unit,
    viewModel: CastViewModel = hiltViewModel()
) {
    val castState by viewModel.castState.collectAsState()
    
    val (device, content) = when (val state = castState) {
        is CastState.Casting -> state.device to state.content
        is CastState.Connected -> state.device to null
        else -> null to null
    }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("投屏信息") },
        text = {
            Column {
                device?.let {
                    Text("设备: ${it.name}")
                    Spacer(modifier = Modifier.height(8.dp))
                }
                content?.let {
                    val contentTitle = when (it) {
                        is CastContent.Image -> "图片: ${it.title}"
                        is CastContent.Video -> "视频: ${it.title}"
                        is CastContent.CustomUI -> "内容: ${it.title}"
                    }
                    Text(contentTitle)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Text(
                    "投屏状态: " + when (castState) {
                        is CastState.Casting -> "正在投屏"
                        is CastState.Connected -> "已连接"
                        else -> "未知"
                    }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDisconnect) {
                Text("断开连接")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        }
    )
}

/**
 * 投屏状态卡片
 * 用于在界面上持续显示投屏状态
 */
@Composable
fun CastStatusCard(
    modifier: Modifier = Modifier,
    viewModel: CastViewModel = hiltViewModel()
) {
    val castState by viewModel.castState.collectAsState()
    
    when (val state = castState) {
        CastState.Idle, CastState.Disconnected -> {
            // 不显示
        }
        CastState.Scanning -> {
            Card(modifier = modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp
                    )
                    Text("正在扫描投屏设备...")
                }
            }
        }
        is CastState.Connecting -> {
            Card(modifier = modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp
                    )
                    Text("正在连接到 ${state.device.name}...")
                }
            }
        }
        is CastState.Connected -> {
            Card(modifier = modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.CastConnected, contentDescription = "Connected")
                    Text("已连接到 ${state.device.name}")
                }
            }
        }
        is CastState.Casting -> {
            Card(modifier = modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.CastConnected, contentDescription = "Casting")
                        Text("正在投屏到 ${state.device.name}")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    val content = state.content
                    val contentTitle = when (content) {
                        is CastContent.Image -> "图片: ${content.title}"
                        is CastContent.Video -> "视频: ${content.title}"
                        is CastContent.CustomUI -> "内容: ${content.title}"
                    }
                    Text(
                        contentTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        is CastState.Error -> {
            Card(
                modifier = modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Text(
                    "投屏错误: ${state.message}",
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

