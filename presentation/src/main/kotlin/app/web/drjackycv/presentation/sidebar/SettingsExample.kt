package app.web.drjackycv.presentation.sidebar

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 现代化设置页面示例
 * 展示如何使用新的设置管理系统
 */
@Composable
fun ModernSettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        
        // 页面标题
        Text(
            text = "设置",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        
        // 主题设置
        SettingsCard(title = "外观") {
            SettingsSwitch(
                title = "深色模式",
                subtitle = "切换应用主题",
                checked = uiState.isDarkMode,
                onCheckedChange = viewModel::setDarkMode
            )
        }
        
        // 通知设置
        SettingsCard(title = "通知") {
            SettingsSwitch(
                title = "消息通知",
                subtitle = "接收聊天和系统通知",
                checked = uiState.isNotificationsEnabled,
                onCheckedChange = viewModel::setNotificationsEnabled
            )
        }
        
        // 蓝牙设置
        SettingsCard(title = "设备连接") {
            BluetoothSettings(
                isConnected = uiState.isBluetoothConnected,
                isConnecting = uiState.isBluetoothConnecting,
                onConnectClick = viewModel::connectBluetooth
            )
        }
        
        // 机器人设置
        SettingsCard(title = "机器人设置") {
            VolumeSlider(
                title = "语音音量",
                value = uiState.robotVoiceVolume,
                onValueChange = { viewModel.setRobotVoiceVolume(it.toInt()) }
            )
        }
        
        // 用户信息
        SettingsCard(title = "用户信息") {
            UserNameEditor(
                userName = uiState.userName,
                onUserNameChange = viewModel::setUserName
            )
        }
        
        // 数据管理
        SettingsCard(title = "数据管理") {
            DataManagement(
                onExport = { viewModel.exportSettings() },
                onImport = { jsonData -> viewModel.importSettings(jsonData) }
            )
        }
        
        // 显示导入结果
        uiState.importResult?.let { result ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (result.startsWith("导入成功")) 
                        MaterialTheme.colorScheme.primaryContainer 
                    else 
                        MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Text(
                    text = result,
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            
            LaunchedEffect(result) {
                kotlinx.coroutines.delay(3000)
                viewModel.clearImportResult()
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            content()
        }
    }
}

@Composable
private fun SettingsSwitch(
    title: String,
    subtitle: String = "",
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun BluetoothSettings(
    isConnected: Boolean,
    isConnecting: Boolean,
    onConnectClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "蓝牙连接",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = when {
                    isConnecting -> "正在连接..."
                    isConnected -> "已连接"
                    else -> "未连接"
                },
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    isConnecting -> MaterialTheme.colorScheme.primary
                    isConnected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        
        if (isConnecting) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.dp
            )
        } else {
            Button(
                onClick = onConnectClick,
                colors = if (isConnected) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                } else {
                    ButtonDefaults.buttonColors()
                }
            ) {
                Text(if (isConnected) "断开" else "连接")
            }
        }
    }
}

@Composable
private fun VolumeSlider(
    title: String,
    value: Int,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "$value%",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = onValueChange,
            valueRange = 0f..100f,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun UserNameEditor(
    userName: String,
    onUserNameChange: (String) -> Unit
) {
    var editingName by remember { mutableStateOf(false) }
    var tempName by remember { mutableStateOf(userName) }
    
    if (editingName) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = tempName,
                onValueChange = { tempName = it },
                label = { Text("用户名") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            TextButton(
                onClick = {
                    onUserNameChange(tempName)
                    editingName = false
                }
            ) {
                Text("确认")
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "用户名",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = userName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(
                onClick = { 
                    tempName = userName
                    editingName = true 
                }
            ) {
                Text("编辑")
            }
        }
    }
}

@Composable
private fun DataManagement(
    onExport: () -> String,
    onImport: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(
            onClick = { 
                val exportData = onExport()
                // 在实际应用中，这里会保存到文件或分享
                // 这里只是示例
            },
            modifier = Modifier.weight(1f)
        ) {
            Text("导出设置")
        }
        
        OutlinedButton(
            onClick = {
                // 在实际应用中，这里会打开文件选择器
                // 这里只是示例，使用固定的JSON
                val sampleJson = """{"night_mode":true,"notifications_enabled":false}"""
                onImport(sampleJson)
            },
            modifier = Modifier.weight(1f)
        ) {
            Text("导入设置")
        }
    }
} 