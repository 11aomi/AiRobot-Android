package app.web.drjackycv.presentation.voice

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.launch
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.ui.tooling.preview.Preview
import app.web.drjackycv.domain.voice.VoiceState
import app.web.drjackycv.domain.voice.VoiceError

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceAssistantScreen(
    viewModel: VoiceAssistantViewModel = hiltViewModel(),
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current as ComponentActivity
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    
    // 权限请求器
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        Timber.d("权限请求结果: $isGranted")
        viewModel.updatePermissionState(isGranted)
        
        if (isGranted) {
            viewModel.startListening()
        }
    }

    // 在组件创建时检查麦克风权限并自动请求
    LaunchedEffect(Unit) {
        val hasPermission = ContextCompat.checkSelfPermission(
            context, 
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        
        Timber.d("初始权限状态: $hasPermission")
        viewModel.updatePermissionState(hasPermission)
        
        // 如果没有权限，自动请求
        if (!hasPermission) {
            // 检查是否需要显示权限说明
            if (ActivityCompat.shouldShowRequestPermissionRationale(
                    context,
                    Manifest.permission.RECORD_AUDIO
                )) {
                // 这里可以添加一个对话框解释为什么需要麦克风权限
                // 但为了简化，我们直接请求权限
            }
            
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            // 有权限，直接开始监听
            viewModel.startListening()
        }
    }
    
    // 自动滚动到最新的对话
    LaunchedEffect(uiState.dialogHistory.size) {
        if (uiState.dialogHistory.isNotEmpty()) {
            listState.animateScrollToItem(uiState.dialogHistory.size - 1)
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
                },
                actions = {
                    // 添加清空对话历史按钮
                    if (uiState.dialogHistory.isNotEmpty()) {
                        IconButton(onClick = { 
                            viewModel.clearDialogHistory() 
                        }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "清空对话历史"
                            )
                        }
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
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // 对话历史区域
            DialogHistoryArea(
                dialogHistory = uiState.dialogHistory,
                listState = listState,
                modifier = Modifier.weight(1f)
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // 控制按钮
            VoiceControlButton(
                uiState = uiState,
                onStartListening = {
                    viewModel.startListening()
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
            .height(80.dp),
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
                onClick = { 
                    // 立即切换表情，然后执行语音命令
                    viewModel.testTextCommand("现在几点") 
                }
            ) {
                Text("时间")
            }
            
            OutlinedButton(
                onClick = { 
                    // 立即切换表情，然后执行语音命令
                    viewModel.testTextCommand("今天天气怎么样") 
                }
            ) {
                Text("天气")
            }
            
            OutlinedButton(
                onClick = { 
                    // 立即切换表情，然后执行语音命令
                    viewModel.testTextCommand("你好") 
                }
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

@Composable
private fun DialogHistoryArea(
    dialogHistory: List<DialogItem>,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    val dateFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    
    if (dialogHistory.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp)
                )
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "对话历史记录将显示在这里",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    } else {
        LazyColumn(
            modifier = modifier
                .fillMaxWidth()
                .background(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp)
                )
                .padding(horizontal = 8.dp, vertical = 4.dp),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(dialogHistory) { item ->
                DialogItemView(
                    dialogItem = item,
                    dateFormatter = dateFormatter
                )
            }
        }
    }
}

@Composable
private fun DialogItemView(
    dialogItem: DialogItem,
    dateFormatter: SimpleDateFormat
) {
    val backgroundColor = if (dialogItem.isUser) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    
    val textColor = if (dialogItem.isUser) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    
    val alignment = if (dialogItem.isUser) {
        Alignment.End
    } else {
        Alignment.Start
    }
    
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Box(
            modifier = Modifier
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (dialogItem.isUser) 16.dp else 4.dp,
                        bottomEnd = if (dialogItem.isUser) 4.dp else 16.dp
                    )
                )
                .background(backgroundColor)
                .padding(12.dp)
        ) {
            Text(
                text = dialogItem.text,
                color = textColor,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        
        Text(
            text = dateFormatter.format(Date(dialogItem.timestamp)),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.padding(4.dp)
        )
    }
}

// ===== Preview =====

@Preview(showBackground = true)
@Composable
private fun VoiceAssistantScreenPreview() {
    MaterialTheme {
        VoiceAssistantScreenContent(
            uiState = VoiceAssistantUiState(
                isInitialized = true,
                hasRecordPermission = true,
                isListening = true,
                isWakeWordDetected = false,
                isProcessing = false,
                isSpeaking = false,
                statusMessage = "正在监听...",
                dialogHistory = listOf(
                    DialogItem(
                        text = "你好，小宝",
                        isUser = true,
                        timestamp = System.currentTimeMillis() - 60000
                    ),
                    DialogItem(
                        text = "你好！我是通宝，有什么可以帮助您的吗？",
                        isUser = false,
                        timestamp = System.currentTimeMillis() - 50000
                    ),
                    DialogItem(
                        text = "现在几点了？",
                        isUser = true,
                        timestamp = System.currentTimeMillis() - 30000
                    ),
                    DialogItem(
                        text = "现在是下午3点15分",
                        isUser = false,
                        timestamp = System.currentTimeMillis() - 20000
                    )
                ),
                errorMessage = ""
            ),
            onBackClick = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun VoiceAssistantScreenWakeWordDetectedPreview() {
    MaterialTheme {
        VoiceAssistantScreenContent(
            uiState = VoiceAssistantUiState(
                isInitialized = true,
                hasRecordPermission = true,
                isListening = true,
                isWakeWordDetected = true,
                isProcessing = false,
                isSpeaking = false,
                statusMessage = "已唤醒，请说出您的指令",
                dialogHistory = listOf(
                    DialogItem(
                        text = "小宝",
                        isUser = true,
                        timestamp = System.currentTimeMillis() - 5000
                    ),
                    DialogItem(
                        text = "我在，请说",
                        isUser = false,
                        timestamp = System.currentTimeMillis() - 3000
                    )
                ),
                errorMessage = ""
            ),
            onBackClick = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun VoiceAssistantScreenProcessingPreview() {
    MaterialTheme {
        VoiceAssistantScreenContent(
            uiState = VoiceAssistantUiState(
                isInitialized = true,
                hasRecordPermission = true,
                isListening = false,
                isWakeWordDetected = true,
                isProcessing = true,
                isSpeaking = false,
                statusMessage = "正在处理您的指令...",
                dialogHistory = listOf(
                    DialogItem(
                        text = "帮我开灯",
                        isUser = true,
                        timestamp = System.currentTimeMillis() - 2000
                    )
                ),
                errorMessage = ""
            ),
            onBackClick = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun VoiceAssistantScreenErrorPreview() {
    MaterialTheme {
        VoiceAssistantScreenContent(
            uiState = VoiceAssistantUiState(
                isInitialized = false,
                hasRecordPermission = false,
                isListening = false,
                isWakeWordDetected = false,
                isProcessing = false,
                isSpeaking = false,
                statusMessage = "需要麦克风权限",
                dialogHistory = emptyList(),
                errorMessage = "缺少录音权限，请在设置中开启麦克风权限"
            ),
            onBackClick = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun VoiceAssistantScreenEmptyPreview() {
    MaterialTheme {
        VoiceAssistantScreenContent(
            uiState = VoiceAssistantUiState(
                isInitialized = true,
                hasRecordPermission = true,
                isListening = false,
                isWakeWordDetected = false,
                isProcessing = false,
                isSpeaking = false,
                statusMessage = "点击按钮开始语音对话",
                dialogHistory = emptyList(),
                errorMessage = ""
            ),
            onBackClick = {}
        )
    }
}

// 提取内容组件以便预览
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoiceAssistantScreenContent(
    uiState: VoiceAssistantUiState,
    onBackClick: () -> Unit
) {
    val listState = rememberLazyListState()
    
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
                },
                actions = {
                    if (uiState.dialogHistory.isNotEmpty()) {
                        IconButton(onClick = { }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "清空对话历史"
                            )
                        }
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
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // 对话历史区域
            DialogHistoryArea(
                dialogHistory = uiState.dialogHistory,
                listState = listState,
                modifier = Modifier.weight(1f)
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // 控制按钮
            VoiceControlButton(
                uiState = uiState,
                onStartListening = { },
                onStopListening = { }
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // 测试按钮（开发阶段使用）
            if (uiState.isInitialized) {
                TestButtonsPreview()
            }
            
            // 错误显示
            if (uiState.errorMessage.isNotEmpty()) {
                ErrorMessage(
                    message = uiState.errorMessage,
                    onDismiss = { }
                )
            }
        }
    }
}

@Composable
private fun TestButtonsPreview() {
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
            OutlinedButton(onClick = { }) {
                Text("时间")
            }
            
            OutlinedButton(onClick = { }) {
                Text("天气")
            }
            
            OutlinedButton(onClick = { }) {
                Text("问候")
            }
        }
    }
}
