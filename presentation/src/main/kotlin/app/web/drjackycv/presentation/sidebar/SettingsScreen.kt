package app.web.drjackycv.presentation.sidebar

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.web.drjackycv.presentation.R
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat


private val Icons.Filled.Description: ImageVector
    get() = ImageVector.Builder(
        name = "Description", defaultWidth = 24.dp, defaultHeight = 24.dp,
        viewportWidth = 24f, viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            stroke = null,
            strokeLineWidth = 0.0f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            strokeLineMiter = 4.0f,
            pathFillType = PathFillType.NonZero
        ) {
            // Document shape with a folded corner
            moveTo(6f, 2f)
            lineTo(14f, 2f)
            lineTo(20f, 8f)
            lineTo(20f, 22f)
            lineTo(6f, 22f)
            close()
            moveTo(14f, 2f)
            lineTo(14f, 8f)
            lineTo(20f, 8f)
            // Folded corner
            moveTo(8f, 12f)
            horizontalLineToRelative(8f)
            moveTo(8f, 16f)
            horizontalLineToRelative(8f)
        }
    }.build()

private val Icons.Filled.PrivacyTip: ImageVector
    get() = ImageVector.Builder(
        name = "PrivacyTip", defaultWidth = 24.dp, defaultHeight = 24.dp,
        viewportWidth = 24f, viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            stroke = null,
            strokeLineWidth = 0.0f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            strokeLineMiter = 4.0f,
            pathFillType = PathFillType.NonZero
        ) {
            // Shield shape
            moveTo(12f, 2f)
            lineTo(4f, 5f)
            verticalLineToRelative(6f)
            curveTo(4f, 17f, 12f, 22f, 12f, 22f)
            reflectiveCurveTo(20f, 17f, 20f, 11f)
            verticalLineTo(5f)
            lineTo(12f, 2f)
            close()
            // Exclamation mark
            moveTo(12f, 8f)
            arcToRelative(1f, 1f, 0f, true, true, 0f, 2f)
            arcToRelative(1f, 1f, 0f, false, true, 0f, -2f)
            moveTo(11f, 11f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(5f)
            horizontalLineToRelative(-2f)
            verticalLineToRelative(-5f)
            close()
        }
    }.build()

private val Icons.Filled.BluetoothDisabled: ImageVector
    get() = ImageVector.Builder(
        name = "BluetoothDisabled", defaultWidth = 24.dp, defaultHeight = 24.dp,
        viewportWidth = 24f, viewportHeight = 24f
    ).apply {
        path (
            fill = SolidColor(Color.Black),
            stroke = null,
            strokeLineWidth = 0.0f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            strokeLineMiter = 4.0f,
            pathFillType = PathFillType.NonZero
        ) {
            // 蓝牙主体
            moveTo(7.0f, 7.0f)
            lineTo(17.0f, 17.0f)
            lineTo(12.0f, 22.0f)
            lineTo(12.0f, 2.0f)
            lineTo(17.0f, 7.0f)
            lineTo(7.0f, 17.0f)
            // 左右连接点
            moveTo(6.0f, 12.0f)
            arcToRelative(1.0f, 1.0f, 0f, true, true, -2.0f, 0f)
            arcToRelative(1.0f, 1.0f, 0f, false, true, 2.0f, 0f)
            moveTo(20.0f, 12.0f)
            arcToRelative(1.0f, 1.0f, 0f, true, true, -2.0f, 0f)
            arcToRelative(1.0f, 1.0f, 0f, false, true, 2.0f, 0f)
        }
    }.build()

private val Icons.Filled.BluetoothConnected: ImageVector
    get() = ImageVector.Builder(
        name = "BluetoothConnected", defaultWidth = 24.dp, defaultHeight = 24.dp,
        viewportWidth = 24f, viewportHeight = 24f
    ).apply {
        path (
            fill = SolidColor(Color.Black),
            stroke = null,
            strokeLineWidth = 0.0f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Miter,
            strokeLineMiter = 4.0f,
            pathFillType = PathFillType.NonZero
        ) {
            // 蓝牙主体
            moveTo(7.0f, 7.0f)
            lineTo(17.0f, 17.0f)
            lineTo(12.0f, 22.0f)
            lineTo(12.0f, 2.0f)
            lineTo(17.0f, 7.0f)
            lineTo(7.0f, 17.0f)
            // 左右连接点
            moveTo(6.0f, 12.0f)
            arcToRelative(1.0f, 1.0f, 0f, true, true, -2.0f, 0f)
            arcToRelative(1.0f, 1.0f, 0f, false, true, 2.0f, 0f)
            moveTo(20.0f, 12.0f)
            arcToRelative(1.0f, 1.0f, 0f, true, true, -2.0f, 0f)
            arcToRelative(1.0f, 1.0f, 0f, false, true, 2.0f, 0f)
        }
    }.build()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // ======== 蓝牙权限处理 ========
    val context = LocalContext.current
    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }
    }

    fun hasBlePermissions(): Boolean = requiredPermissions.all { perm ->
        ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    var pendingConnectAction by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { resultMap ->
        val allGranted = resultMap.values.all { it }
        if (allGranted && pendingConnectAction) {
            pendingConnectAction = false
            viewModel.connectBluetooth()
        }
    }

    // ============================

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 用户信息卡片
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "头像",
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.height(16.dp))
                
                // 用户名编辑区域
                UserNameSection(
                    userName = uiState.userName,
                    onUserNameChange = viewModel::setUserName
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "AI机器人助手，随时为你服务。",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
        }

        // 机器人连接设置
        SettingsSection(title = "机器人连接") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (uiState.isBluetoothConnecting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (uiState.isBluetoothConnected) Icons.Default.BluetoothConnected else Icons.Default.BluetoothDisabled,
                            contentDescription = "蓝牙状态",
                            tint = if (uiState.isBluetoothConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        when {
                            uiState.isBluetoothConnecting -> "正在连接..."
                            uiState.isBluetoothConnected -> "已连接"
                            else -> "未连接"
                        },
                        color = when {
                            uiState.isBluetoothConnecting -> MaterialTheme.colorScheme.primary
                            uiState.isBluetoothConnected -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.error
                        }
                    )
                }
                Button(
                    onClick = {
                        if (uiState.isBluetoothConnected) {
                            // 直接断开连接
                            viewModel.connectBluetooth()
                        } else {
                            // 连接前检查权限
                            if (hasBlePermissions()) {
                                viewModel.connectBluetooth()
                            } else {
                                pendingConnectAction = true
                                permissionLauncher.launch(requiredPermissions)
                            }
                        }
                    },
                    enabled = !uiState.isBluetoothConnecting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.isBluetoothConnected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text(if (uiState.isBluetoothConnected) "断开连接" else "连接")
                }
            }

            // 显示连接错误信息（如果有）
            uiState.errorMessage?.let { msg ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = msg,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // 通知设置
        SettingsSection(title = "通知设置") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("接收通知")
                Switch(
                    checked = uiState.isNotificationsEnabled,
                    onCheckedChange = viewModel::setNotificationsEnabled
                )
            }
        }

        // 主题设置
        SettingsSection(title = "主题设置") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("深色模式")
                Switch(
                    checked = uiState.isDarkMode,
                    onCheckedChange = viewModel::setDarkMode
                )
            }
        }

        // 机器人设置
        SettingsSection(title = "机器人设置") {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "语音音量",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${uiState.robotVoiceVolume}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = uiState.robotVoiceVolume.toFloat(),
                    onValueChange = { viewModel.setRobotVoiceVolume(it.toInt()) },
                    valueRange = 0f..100f,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        // 关于
        SettingsSection(title = "关于") {
            ListItem(
                headlineContent = { Text("版本信息") },
                leadingContent = { Icon(Icons.Default.Info, contentDescription = null) },
                trailingContent = { Text("1.0.0") }
            )
            ListItem(
                headlineContent = { Text("隐私政策") },
                leadingContent = { Icon(Icons.Default.PrivacyTip, contentDescription = null) },
                modifier = Modifier.clickable { /* TODO: 打开隐私政策 */ }
            )
            ListItem(
                headlineContent = { Text("用户协议") },
                leadingContent = { Icon(Icons.Default.Description, contentDescription = null) },
                modifier = Modifier.clickable { /* TODO: 打开用户协议 */ }
            )
        }
    }
}

@Composable
private fun UserNameSection(
    userName: String,
    onUserNameChange: (String) -> Unit
) {
    var isEditing by remember { mutableStateOf(false) }
    var tempName by remember { mutableStateOf(userName) }

    // 当userName改变时更新tempName
    LaunchedEffect(userName) {
        tempName = userName
    }

    if (isEditing) {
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
                    isEditing = false
                }
            ) {
                Text("确认")
            }
            TextButton(
                onClick = {
                    tempName = userName
                    isEditing = false
                }
            ) {
                Text("取消")
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "用户名：$userName",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
            TextButton(
                onClick = { isEditing = true }
            ) {
                Text("编辑")
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            content()
        }
    }
} 