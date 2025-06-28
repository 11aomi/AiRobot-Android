package app.web.drjackycv.presentation.voice

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import timber.log.Timber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceAssistantScreen(
    viewModel: VoiceAssistantViewModel = hiltViewModel(),
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current as ComponentActivity
    
    var shouldStartRecordingAfterPermission by remember { mutableStateOf(false) }

    // 在组件创建时检查麦克风权限
    LaunchedEffect(Unit) {
        val hasPermission = ContextCompat.checkSelfPermission(
            context, 
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        
        Timber.d("初始权限状态: $hasPermission")
        viewModel.updatePermissionState(hasPermission)
    }
    
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        Timber.d("权限请求结果: $isGranted")
        viewModel.updatePermissionState(isGranted)
        
        if (isGranted && shouldStartRecordingAfterPermission) {
            shouldStartRecordingAfterPermission = false
            viewModel.startListening()
        }
    }

    // 在组件销毁时清理资源
    DisposableEffect(Unit) {
        onDispose {
            Timber.d("VoiceAssistantScreen被销毁，停止语音监听")
            viewModel.stopListening()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("语音助手") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 系统状态卡片
            SystemStatusCard(uiState = uiState)
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // 主要状态显示区域
            MainStatusArea(uiState = uiState)
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // 控制按钮
            VoiceControlButton(
                uiState = uiState,
                onStartListening = {
                    if (uiState.hasRecordPermission) {
                        viewModel.startListening()
                    } else {
                        shouldStartRecordingAfterPermission = true
                        
                        // 检查是否需要显示权限说明
                        if (ActivityCompat.shouldShowRequestPermissionRationale(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            )) {
                            // 弹出权限说明对话框
                            // 这里可以添加一个对话框解释为什么需要麦克风权限
                        }
                        
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                onStopListening = {
                    viewModel.stopListening()
                }
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // 测试按钮（开发阶段使用）
            if (uiState.isInitialized) {
                TestButtons(viewModel = viewModel)
            }
            
            // 错误显示
            if (uiState.errorMessage.isNotEmpty()) {
                ErrorMessage(
                    message = uiState.errorMessage,
                    onDismiss = { viewModel.clearError() }
                )
            }
        }
    }
}

@Composable
private fun SystemStatusCard(uiState: VoiceAssistantUiState) {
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
                text = "系统状态",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            
            StatusRow("系统初始化", uiState.isInitialized)
            StatusRow("录音权限", uiState.hasRecordPermission)
            StatusRow("正在监听", uiState.isListening)
            StatusRow("已唤醒", uiState.isWakeWordDetected)
            StatusRow("处理中", uiState.isProcessing)
            StatusRow("正在播放", uiState.isSpeaking)
        }
    }
}

@Composable
private fun StatusRow(label: String, isActive: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = "$label:")
        StatusIndicator(isActive = isActive)
    }
}

@Composable
private fun StatusIndicator(isActive: Boolean) {
    Box(
        modifier = Modifier
            .size(12.dp)
            .background(
                color = if (isActive) Color.Green else Color.Gray,
                shape = CircleShape
            )
    )
}

@Composable
private fun MainStatusArea(uiState: VoiceAssistantUiState) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                uiState.isSpeaking -> MaterialTheme.colorScheme.primaryContainer
                uiState.isProcessing -> MaterialTheme.colorScheme.secondaryContainer
                uiState.isWakeWordDetected -> MaterialTheme.colorScheme.tertiaryContainer
                uiState.isListening -> MaterialTheme.colorScheme.surfaceVariant
                else -> MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = uiState.statusMessage,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                color = when {
                    uiState.isSpeaking -> MaterialTheme.colorScheme.onPrimaryContainer
                    uiState.isProcessing -> MaterialTheme.colorScheme.onSecondaryContainer
                    uiState.isWakeWordDetected -> MaterialTheme.colorScheme.onTertiaryContainer
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

@Composable
private fun VoiceControlButton(
    uiState: VoiceAssistantUiState,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit
) {
    val isListening = uiState.isListening
    val canStart = uiState.isInitialized && !isListening
    
    FloatingActionButton(
        onClick = {
            if (isListening) {
                onStopListening()
            } else {
                onStartListening()
            }
        },
        modifier = Modifier.size(80.dp),
        containerColor = when {
            !uiState.isInitialized -> MaterialTheme.colorScheme.outline
            isListening -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.primary
        }
    ) {
        Icon(
            imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
            contentDescription = if (isListening) "停止录音" else "开始录音",
            modifier = Modifier.size(32.dp),
            tint = if (!uiState.isInitialized) {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            } else {
                MaterialTheme.colorScheme.onPrimary
            }
        )
    }
}

@Composable
private fun TestButtons(viewModel: VoiceAssistantViewModel) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "测试命令",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { viewModel.testTextCommand("现在几点") }
            ) {
                Text("时间")
            }
            
            OutlinedButton(
                onClick = { viewModel.testTextCommand("今天天气怎么样") }
            ) {
                Text("天气")
            }
            
            OutlinedButton(
                onClick = { viewModel.testTextCommand("你好") }
            ) {
                Text("问候")
            }
        }
    }
}

@Composable
private fun ErrorMessage(
    message: String,
    onDismiss: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            
            TextButton(onClick = onDismiss) {
                Text("确定")
            }
        }
    }
}