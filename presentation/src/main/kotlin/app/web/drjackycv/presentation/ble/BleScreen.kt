package app.web.drjackycv.presentation.ble

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import app.web.drjackycv.domain.products.entity.BleDevice
import app.web.drjackycv.domain.base.ConnectionState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BleScreen(
    viewModel: BleViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // 标题
        Text(
            text = "蓝牙设备管理",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(16.dp))

        // 扫描控制区域
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { 
                    if (uiState.isScanning) {
                        viewModel.stopScan()
                    } else {
                        viewModel.startScan()
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (uiState.isScanning) "停止扫描" else "扫描设备")
            }
            
            if (uiState.isConnected) {
                Button(
                    onClick = { viewModel.disconnect() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("断开连接")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 连接状态显示
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = "连接状态",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .padding(end = 8.dp)
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = when (uiState.connectionState) {
                                    ConnectionState.Connected -> Color.Green
                                    ConnectionState.Connecting -> Color(0xFFFFA500) // Orange
                                    ConnectionState.Disconnected -> Color.Gray
                                    is ConnectionState.Error -> Color.Red
                                }
                            ),
                            modifier = Modifier.fillMaxSize()
                        ) {}
                    }
                    
                    Text(
                        text = uiState.getConnectionStateText(),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                
                // 显示连接的设备信息
                uiState.selectedDevice?.let { device ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "已连接设备: ${device.getDisplayName()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "地址: ${device.address}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 数据通信区域 - 只在连接成功时显示
        if (uiState.isConnected) {
            DataCommunicationSection(
                viewModel = viewModel,
                receivedData = viewModel.getReceivedDataAsText(),
                lastUpdateTime = uiState.lastUpdateTime,
                isSending = uiState.isSending
            )
            
            Spacer(modifier = Modifier.height(16.dp))
        }

        // 错误信息显示
        uiState.error?.let { error ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = error,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            
                            // 如果是连接超时错误，显示解决建议
                            if (error.contains("超时", ignoreCase = true) || error.contains("timeout", ignoreCase = true)) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "解决建议：",
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                val suggestions = listOf(
                                    "• 确认设备已开机且蓝牙已启用",
                                    "• 检查设备距离是否过远（建议<5米）",
                                    "• 重启手机蓝牙或应用程序",
                                    "• 远离WiFi路由器等干扰源"
                                )
                                suggestions.forEach { suggestion ->
                                    Text(
                                        text = suggestion,
                                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                        TextButton(
                            onClick = { viewModel.clearError() }
                        ) {
                            Text("关闭")
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // 设备列表标题
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "发现的设备 (${uiState.devices.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            
            if (uiState.isScanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 设备列表
        if (uiState.devices.isEmpty() && !uiState.isScanning) {
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "未发现设备\n点击\"扫描设备\"开始搜索",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(uiState.devices) { device ->
                    DeviceCard(
                        device = device,
                        isConnected = uiState.selectedDevice?.address == device.address && uiState.isConnected,
                        isConnecting = uiState.selectedDevice?.address == device.address && uiState.isConnecting,
                        onConnect = { viewModel.connect(device) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceCard(
    device: BleDevice,
    isConnected: Boolean,
    isConnecting: Boolean,
    onConnect: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // 设备名称和连接按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = device.getDisplayName(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = device.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                
                Button(
                    onClick = onConnect,
                    enabled = !isConnected && !isConnecting,
                    colors = if (isConnected) {
                        ButtonDefaults.buttonColors(containerColor = Color.Green)
                    } else {
                        ButtonDefaults.buttonColors()
                    }
                ) {
                    Text(
                        when {
                            isConnected -> "已连接"
                            isConnecting -> "连接中..."
                            else -> "连接"
                        }
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // 设备详细信息
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // RSSI信号强度
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "信号: ${device.rssi} dBm",
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            device.rssi >= -50 -> Color.Green
                            device.rssi >= -70 -> Color(0xFFFFA500) // Orange
                            device.rssi >= -90 -> Color.Red
                            else -> Color.Red.copy(alpha = 0.7f)
                        }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "(${device.getSignalStrengthDescription()})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                
                // 设备类型
                device.deviceType?.let { type ->
                    Text(
                        text = type,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            // 配对状态
            device.bondState?.let { bondState ->
                if (bondState != "未配对") {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "配对状态: $bondState",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun DataCommunicationSection(
    viewModel: BleViewModel,
    receivedData: String?,
    lastUpdateTime: Long,
    isSending: Boolean
) {
    var customCommand by remember { mutableStateOf("") }
    var isDataListening by remember { mutableStateOf(true) }
    
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "小车控制",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // 数据监听开关
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "数据监听",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Switch(
                    checked = isDataListening,
                    onCheckedChange = { 
                        isDataListening = it
                        if (!it) {
                            viewModel.clearReceivedData()
                        }
                    }
                )
            }
            
            if (isDataListening) {
                Text(
                    text = "已启用数据监听，将显示来自小车的实时数据",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            } else {
                Text(
                    text = "数据监听已关闭，仅支持发送控制命令",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // 方向控制按钮
            Text(
                text = "方向控制",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // 控制按钮网格
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                // 前进
                Button(
                    onClick = { viewModel.sendText("FORWARD") },
                    enabled = !isSending,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("前进")
                }
                
                Spacer(modifier = Modifier.width(8.dp))
                
                // 后退
                Button(
                    onClick = { viewModel.sendText("BACKWARD") },
                    enabled = !isSending,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("后退")
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                // 左转
                Button(
                    onClick = { viewModel.sendText("LEFT") },
                    enabled = !isSending,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("左转")
                }
                
                Spacer(modifier = Modifier.width(8.dp))
                
                // 停止
                Button(
                    onClick = { viewModel.sendText("STOP") },
                    enabled = !isSending,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("停止")
                }
                
                Spacer(modifier = Modifier.width(8.dp))
                
                // 右转
                Button(
                    onClick = { viewModel.sendText("RIGHT") },
                    enabled = !isSending,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("右转")
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // 自定义命令输入
            Text(
                text = "自定义命令",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = customCommand,
                    onValueChange = { customCommand = it },
                    label = { Text("输入命令") },
                    placeholder = { Text("例如: SPEED:100") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                
                Button(
                    onClick = { 
                        if (customCommand.isNotBlank()) {
                            viewModel.sendText(customCommand)
                            customCommand = ""
                        }
                    },
                    enabled = !isSending && customCommand.isNotBlank()
                ) {
                    if (isSending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("发送")
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // 接收数据显示 - 只有启用数据监听时才显示
            if (isDataListening) {
                Text(
                    text = "接收数据",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // 添加数据触发按钮
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { 
                            viewModel.sendText("STATUS")
                        },
                        enabled = !isSending,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("查询状态")
                    }
                    
                    Button(
                        onClick = { 
                            viewModel.sendText("PING")
                        },
                        enabled = !isSending,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("发送心跳")
                    }
                    
                    Button(
                        onClick = { 
                            viewModel.sendText("{\"cmd\":\"get_data\"}")
                        },
                        enabled = !isSending,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("获取数据")
                    }
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "最新数据:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            
                            if (lastUpdateTime > 0) {
                                Text(
                                    text = "更新时间: ${java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(lastUpdateTime))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            text = receivedData ?: "暂无数据 - 尝试点击上方按钮触发数据传输",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (receivedData != null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        )
                        
                        if (receivedData != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(
                                onClick = { viewModel.clearReceivedData() }
                            ) {
                                Text("清除数据")
                            }
                        }
                    }
                }
            }
        }
    }
}