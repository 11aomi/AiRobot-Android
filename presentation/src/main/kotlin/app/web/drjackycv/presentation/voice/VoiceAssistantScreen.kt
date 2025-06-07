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
    val viewModelState = viewModel.uiState.collectAsState()
    val context = LocalContext.current as ComponentActivity
    
    var shouldStartRecordingAfterPermission by remember { mutableStateOf(false) }
    
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        Timber.d("权限请求结果: $isGranted")
        val shouldShowRationale = !isGranted && 
            ActivityCompat.shouldShowRequestPermissionRationale(
                context,
                Manifest.permission.RECORD_AUDIO
            )
        viewModel.updatePermissionState(isGranted, shouldShowRationale)
        
        if (isGranted && shouldStartRecordingAfterPermission) {
            shouldStartRecordingAfterPermission = false
            viewModel.startListening()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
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
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = "系统状态",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("语音识别:")
                        StatusIndicator(isActive = viewModelState.value.isRecognizerInitialized)
                    }
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("语音合成:")
                        StatusIndicator(isActive = viewModelState.value.isSynthesizerInitialized)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("唤醒状态:")
                        StatusIndicator(isActive = viewModelState.value.isWakeWordDetected)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("录音权限:")
                        StatusIndicator(isActive = viewModelState.value.hasRecordPermission)
                    }
                }
            }

            // 语音识别结果显示
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = 16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxSize()
                ) {
                    Text(
                        text = when {
                            viewModelState.value.isListening && !viewModelState.value.isWakeWordDetected -> "等待唤醒词小宝"
                            viewModelState.value.isListening && viewModelState.value.isWakeWordDetected -> "已唤醒，请说..."
                            else -> "点击下方按钮开始录音"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    
                    if (viewModelState.value.recognizedText.isNotEmpty()) {
                        Text(
                            text = "识别结果:",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                        )
                        Text(
                            text = viewModelState.value.recognizedText,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    
                    if (viewModelState.value.response.isNotEmpty()) {
                        Text(
                            text = "助手回应:",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                        )
                        Text(
                            text = viewModelState.value.response,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }

                    if (viewModelState.value.error.isNotEmpty()) {
                        Text(
                            text = viewModelState.value.error,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 16.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            // 录音按钮
            Button(
                onClick = {
                    if (viewModelState.value.isListening) {
                        viewModel.stopListening()
                    } else {
                        // 检查权限
                        when {
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED -> {
                                // 已有权限，直接开始录音
                                viewModel.startListening()
                            }
                            ActivityCompat.shouldShowRequestPermissionRationale(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) -> {
                                // 用户之前拒绝过，显示解释
                                viewModel.updatePermissionState(false, true)
                            }
                            else -> {
                                // 请求权限
                                shouldStartRecordingAfterPermission = true
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (viewModelState.value.isListening)
                        MaterialTheme.colorScheme.error
                    else
                        MaterialTheme.colorScheme.primary
                )
            ) {
                Text(
                    text = if (viewModelState.value.isListening) "结束录音" else "开始录音",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (viewModelState.value.error.isNotEmpty()) {
                Text(
                    text = viewModelState.value.error,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun StatusIndicator(isActive: Boolean) {
    Box(
        modifier = Modifier
            .size(12.dp)
            .background(
                color = if (isActive) Color.Green else Color.Red,
                shape = CircleShape
            )
    )
}