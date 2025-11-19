package app.web.drjackycv.presentation.cast

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import app.web.drjackycv.domain.cast.entity.CastContent
import app.web.drjackycv.domain.cast.entity.CastState
import app.web.drjackycv.domain.cast.entity.DisplayDevice

/**
 * 显示设备列表对话框
 * 
 * @param content 要投屏的内容
 * @param onDeviceSelected 设备选择回调
 * @param onDismiss 关闭对话框回调
 * @param viewModel 投屏 ViewModel
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastDeviceListScreen(
    content: CastContent,
    onDeviceSelected: (DisplayDevice) -> Unit = {},
    onDismiss: () -> Unit,
    viewModel: CastViewModel = hiltViewModel()
) {
    val devices by viewModel.devices.collectAsState()
    val castState by viewModel.castState.collectAsState()
    
    // 当设备列表对话框打开时才启动扫描
    LaunchedEffect(Unit) {
        viewModel.startScan()
    }
    
    LaunchedEffect(castState) {
        // 当投屏成功时关闭对话框
        if (castState is CastState.Casting) {
            onDismiss()
        }
    }
    
    DisposableEffect(Unit) {
        onDispose {
            // 关闭对话框时停止扫描
            viewModel.stopScan()
        }
    }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择投屏设备") },
        text = {
            Column {
                // 显示投屏内容标题
                when (content) {
                    is CastContent.Image -> Text("图片: ${content.title}")
                    is CastContent.Video -> Text("视频: ${content.title}")
                    is CastContent.CustomUI -> Text("内容: ${content.title}")
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // 显示状态
                when (castState) {
                    CastState.Scanning -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("正在扫描设备...")
                        }
                    }
                    is CastState.Connecting -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("正在连接...")
                        }
                    }
                    is CastState.Error -> {
                        Text(
                            "错误: ${(castState as CastState.Error).message}",
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                    else -> {}
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // 显示设备列表
                if (devices.isEmpty() && castState !is CastState.Scanning) {
                    Text(
                        "未找到可用的显示设备\n\n" +
                        "请确保:\n" +
                        "1. 已连接到支持 Miracast 的设备\n" +
                        "2. 设备已开启并处于同一网络",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp)
                    ) {
                        items(devices) { device ->
                            DeviceListItem(
                                device = device,
                                onClick = {
                                    onDeviceSelected(device)
                                    viewModel.castContent(device, content)
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { viewModel.startScan() }
            ) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = "Refresh",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("刷新")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

/**
 * 设备列表项
 */
@Composable
private fun DeviceListItem(
    device: DisplayDevice,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(device.name) },
        supportingContent = {
            Text(
                if (device.isAvailable) "可用"
                else "不可用"
            )
        },
        leadingContent = {
            Icon(
                Icons.Default.Cast,
                contentDescription = "Display Device",
                tint = if (device.isAvailable)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = device.isAvailable) { onClick() }
    )
    HorizontalDivider()
}

