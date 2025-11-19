package app.web.drjackycv.presentation.cast

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import app.web.drjackycv.domain.cast.entity.CastContent
import app.web.drjackycv.domain.cast.entity.CastState
import timber.log.Timber

/**
 * Miracast 投屏功能测试界面
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastTestScreen(
    onBackClick: () -> Unit = {},
    viewModel: CastViewModel = hiltViewModel()
) {
    val devices by viewModel.devices.collectAsState()
    val castState by viewModel.castState.collectAsState()
    
    // 相册图片选择器
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            Timber.d("Selected image from gallery: $uri")
            selectedImageUri = uri
        } else {
            Timber.w("No image selected")
        }
    }
    
    // 相册视频选择器
    var selectedVideoUri by remember { mutableStateOf<Uri?>(null) }
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            Timber.d("Selected video from gallery: $uri")
            selectedVideoUri = uri
        } else {
            Timber.w("No video selected")
        }
    }
    
    // 移除自动扫描 - 只在用户点击按钮时扫描
    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopScan()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("投屏功能测试") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    // 添加投屏按钮（示例用）
                    CastButton(
                        content = CastContent.Video(
                            videoUrl = "https://vd3.bdstatic.com/mda-mhkku4ndka5dmi4u/sc/cae_h264/1631549899782307072/mda-mhkku4ndka5dmi4u.mp4",
                            title = "测试视频"
                        )
                    )
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 标题和说明
            Text(
                "Miracast 投屏功能测试",
                style = MaterialTheme.typography.headlineMedium
            )
            
            Text(
                "请确保您的设备已连接到支持 Miracast 的外部显示器（智能电视、投影仪等）",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            
            Divider()
            
            // 投屏状态卡片
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "当前状态",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        when (castState) {
                            CastState.Idle -> "空闲"
                            CastState.Scanning -> "正在扫描设备..."
                            is CastState.Connecting -> "正在连接到 ${(castState as CastState.Connecting).device.name}"
                            is CastState.Connected -> "已连接到 ${(castState as CastState.Connected).device.name}"
                            is CastState.Casting -> {
                                val state = castState as CastState.Casting
                                "正在投屏到 ${state.device.name}"
                            }
                            is CastState.Error -> "错误: ${(castState as CastState.Error).message}"
                            CastState.Disconnected -> "已断开连接"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            
            // 发现的设备列表
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "发现的设备 (${devices.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(onClick = { viewModel.startScan() }) {
                            Text("扫描设备")
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    if (devices.isEmpty()) {
                        Text(
                            "未发现设备，请点击\"扫描设备\"按钮",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        devices.forEach { device ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        device.name,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        "ID: ${device.id} | 状态: ${if (device.isAvailable) "可用" else "不可用"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
            
            // 测试按钮区域
            Text(
                "测试投屏内容",
                style = MaterialTheme.typography.titleMedium
            )
            
            // 测试图片投屏（网络图片）
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Image,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "测试图片投屏（网络）",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Text(
                            "投屏示例图片",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    CastButton(
                        content = CastContent.Image(
                            imageUrl = "https://i-blog.csdnimg.cn/direct/f0e5ea091f02420ab8ec863794e59b10.jpeg",
                            title = "测试图片"
                        )
                    )
                }
            }
            
            // 从相册选择图片投屏
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Photo,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "从相册选择图片",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            selectedImageUri?.let { uri ->
                                Text(
                                    "已选择: ${uri.lastPathSegment}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            } ?: Text(
                                "选择相册中的图片进行投屏",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    imagePickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            ) {
                                Text("选择")
                            }
                            selectedImageUri?.let { uri ->
                                CastButton(
                                    content = CastContent.Image(
                                        imageUrl = uri.toString(),
                                        title = uri.lastPathSegment ?: "相册图片"
                                    )
                                )
                            }
                        }
                    }
                }
            }
            
            // 测试视频投屏（网络视频）
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.VideoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "测试视频投屏（网络）",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Text(
                            "投屏 Big Buck Bunny 演示视频",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    CastButton(
                        content = CastContent.Video(
                            videoUrl = "https://www.w3schools.com/html/movie.mp4",
                            title = "测试视频"
                        )
                    )
                }
            }
            
            // 从相册选择视频投屏
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Videocam,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "从相册选择视频",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            selectedVideoUri?.let { uri ->
                                Text(
                                    "已选择: ${uri.lastPathSegment}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            } ?: Text(
                                "选择相册中的视频进行投屏",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                }
                            ) {
                                Text("选择")
                            }
                            selectedVideoUri?.let { uri ->
                                CastButton(
                                    content = CastContent.Video(
                                        videoUrl = uri.toString(),
                                        title = uri.lastPathSegment ?: "相册视频"
                        )
                    )
                            }
                        }
                    }
                }
            }
            
            // 说明文字
            Divider()
            
            Text(
                "使用说明",
                style = MaterialTheme.typography.titleMedium
            )
            
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "1. 确保您的外部显示设备（电视/投影仪）已开启",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "2. 点击\"扫描设备\"按钮查找可用设备",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "3. 点击右侧的投屏按钮选择设备并开始投屏",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "4. 投屏成功后，内容将显示在外部屏幕上",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "注意: Miracast 需要设备硬件支持，部分设备可能无法使用此功能。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            
            // 投屏状态显示
            CastStatusCard()
            
            // 操作按钮
            if (castState is CastState.Casting || castState is CastState.Connected) {
                Button(
                    onClick = { viewModel.disconnect() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("断开投屏连接")
                }
            }
        }
    }
}

