package app.web.drjackycv.presentation.sidebar

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.navigation.NavHostController
import app.web.drjackycv.data.command.PermissionManagerImpl
import app.web.drjackycv.data.command.PermissionService
import app.web.drjackycv.presentation.auth.AuthViewModel
import app.web.drjackycv.presentation.auth.UserAuthCard
import app.web.drjackycv.presentation.auth.AuthRoute
import app.web.drjackycv.presentation.mainpage.MainPageRoute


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

private val Icons.Filled.Security: ImageVector
    get() = ImageVector.Builder(
        name = "Security", defaultWidth = 24.dp, defaultHeight = 24.dp,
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
            // 盾牌形状
            moveTo(12f, 1f)
            lineTo(3f, 5f)
            verticalLineToRelative(6f)
            curveTo(3f, 17f, 12f, 23f, 12f, 23f)
            reflectiveCurveTo(21f, 17f, 21f, 11f)
            verticalLineTo(5f)
            lineTo(12f, 1f)
            close()
            // 锁的形状
            moveTo(9f, 9f)
            arcToRelative(3f, 3f, 0f, true, true, 6f, 0f)
            verticalLineToRelative(1f)
            horizontalLineToRelative(1f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
            verticalLineToRelative(6f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
            horizontalLineToRelative(-8f)
            arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
            verticalLineToRelative(-6f)
            arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
            horizontalLineToRelative(1f)
            verticalLineTo(9f)
            close()
        }
    }.build()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    navController: NavHostController? = null,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel()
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
        // WebView框架测试入口（开发测试用）
        navController?.let {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clickable { navController.navigate(MainPageRoute.WebViewTest.route) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.BugReport,
                            contentDescription = "测试",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Column {
                            Text(
                                text = "🧪 WebView框架测试",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "测试通用WebView框架功能",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "进入",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        
        // 用户认证卡片（集成WebView登录功能）
        navController?.let {
            UserAuthCard(
                authViewModel = authViewModel,
                onLoginClick = {
                    navController.navigate(AuthRoute.WEBVIEW_LOGIN)
                },
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        
        // 用户信息卡片（保留原有的用户名编辑功能，作为备用）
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

        // 亮度设置
        SettingsSection(title = "亮度设置") {
            BrightnessSettings(
                maxBrightnessValue = uiState.maxBrightnessValue,
                currentBrightnessPercentage = uiState.currentBrightnessPercentage,
                onMaxBrightnessValueChange = viewModel::updateMaxBrightnessValue,
                onBrightnessPercentageChange = viewModel::setBrightnessPercentage
            )
        }

        // 权限管理
        SettingsSection(title = "权限管理") {
            Column {
                // 权限状态概览
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = "权限状态",
                            tint = when (uiState.permissionCheckState) {
                                is PermissionService.PermissionCheckState.Completed -> {
                                    if (uiState.missingPermissions.isEmpty()) MaterialTheme.colorScheme.primary 
                                    else MaterialTheme.colorScheme.error
                                }
                                is PermissionService.PermissionCheckState.Checking -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when (uiState.permissionCheckState) {
                                is PermissionService.PermissionCheckState.Completed -> {
                                    if (uiState.missingPermissions.isEmpty()) "所有权限已授予" 
                                    else "缺失 ${uiState.missingPermissions.size} 个权限"
                                }
                                is PermissionService.PermissionCheckState.Checking -> "正在检查权限..."
                                else -> "权限状态"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = when (uiState.permissionCheckState) {
                                is PermissionService.PermissionCheckState.Completed -> {
                                    if (uiState.missingPermissions.isEmpty()) MaterialTheme.colorScheme.primary 
                                    else MaterialTheme.colorScheme.error
                                }
                                is PermissionService.PermissionCheckState.Checking -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Button(
                        onClick = { viewModel.refreshPermissions() },
                        enabled = uiState.permissionCheckState !is PermissionService.PermissionCheckState.Checking,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary
                        )
                    ) {
                        Text("刷新")
                    }
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // 权限请求按钮
                if (uiState.missingPermissions.isNotEmpty()) {
                    Button(
                        onClick = { viewModel.requestAllMissingPermissions() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("请求所有缺失权限")
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                }
                
                // 权限请求结果
                uiState.permissionRequestResult?.let { result ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = result,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.clearPermissionRequestResult() }
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "关闭")
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                }
                
                // 详细权限列表
                PermissionList(
                    missingPermissions = uiState.missingPermissions,
                    onRequestPermission = viewModel::requestPermission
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

@Composable
private fun PermissionList(
    missingPermissions: List<String>,
    onRequestPermission: (String) -> Unit
) {
    if (missingPermissions.isEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = "已授予",
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "所有权限已授予",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    } else {
        Column {
            // MIUI系统特殊提示
            if (isMIUISystem()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                    ),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "MIUI系统检测到，部分权限需要特殊授权方式",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            
            Text(
                text = "缺失权限列表",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            
            missingPermissions.forEach { permission ->
                PermissionItem(
                    permission = permission,
                    onRequest = { onRequestPermission(permission) }
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

/**
 * 检查是否为MIUI系统
 */
private fun isMIUISystem(): Boolean {
    return try {
        val prop = System.getProperty("ro.miui.ui.version.name")
        !prop.isNullOrEmpty()
    } catch (e: Exception) {
        false
    }
}

@Composable
private fun PermissionItem(
    permission: String,
    onRequest: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = getPermissionDisplayName(permission),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = getPermissionDescription(permission),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onRequest,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("请求")
            }
        }
    }
}

private fun getPermissionDisplayName(permission: String): String {
    return when (permission) {
        PermissionManagerImpl.WRITE_SETTINGS -> "系统设置权限"
        PermissionManagerImpl.WRITE_SECURE_SETTINGS -> "安全设置权限"
        PermissionManagerImpl.CAMERA -> "相机权限"
        PermissionManagerImpl.FLASHLIGHT -> "闪光灯权限"
        PermissionManagerImpl.CHANGE_WIFI_STATE -> "WiFi控制权限"
        PermissionManagerImpl.BLUETOOTH_ADMIN -> "蓝牙管理权限"
        PermissionManagerImpl.ACCESS_NOTIFICATION_POLICY -> "通知策略权限"
        PermissionManagerImpl.CHANGE_NETWORK_STATE -> "网络状态权限"
        PermissionManagerImpl.SYSTEM_ALERT_WINDOW -> "悬浮窗权限"
        PermissionManagerImpl.MODIFY_PHONE_STATE -> "修改手机状态权限"
        PermissionManagerImpl.REBOOT -> "重启权限"
        else -> "未知权限"
    }
}

private fun getPermissionDescription(permission: String): String {
    val miuiHint = if (isMIUISystem()) "（MIUI系统需要特殊授权）" else ""
    return when (permission) {
        PermissionManagerImpl.WRITE_SETTINGS -> "用于调节屏幕亮度、自动亮度等$miuiHint"
        PermissionManagerImpl.WRITE_SECURE_SETTINGS -> "用于修改系统安全设置$miuiHint"
        PermissionManagerImpl.CAMERA -> "用于拍照和视觉识别"
        PermissionManagerImpl.FLASHLIGHT -> "用于手电筒功能"
        PermissionManagerImpl.CHANGE_WIFI_STATE -> "用于开启/关闭WiFi"
        PermissionManagerImpl.BLUETOOTH_ADMIN -> "用于开启/关闭蓝牙"
        PermissionManagerImpl.ACCESS_NOTIFICATION_POLICY -> "用于静音模式控制"
        PermissionManagerImpl.CHANGE_NETWORK_STATE -> "用于移动数据控制"
        PermissionManagerImpl.SYSTEM_ALERT_WINDOW -> "用于显示系统级悬浮窗"
        PermissionManagerImpl.MODIFY_PHONE_STATE -> "用于修改系统状态$miuiHint"
        PermissionManagerImpl.REBOOT -> "用于系统重启（需要root）"
        else -> "未知权限描述"
    }
}

/**
 * 亮度设置组件
 */
@Composable
private fun BrightnessSettings(
    maxBrightnessValue: Int,
    currentBrightnessPercentage: Int,
    onMaxBrightnessValueChange: (Int) -> Unit,
    onBrightnessPercentageChange: (Int) -> Unit
) {
    Column {
        // 最大亮度值选择
        Text(
            text = "最大亮度值: $maxBrightnessValue",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        
        // 最大亮度值档位选择
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 16.dp)
        ) {
            items(brightnessMaxValues) { value ->
                FilterChip(
                    onClick = { onMaxBrightnessValueChange(value) },
                    label = { Text(value.toString()) },
                    selected = maxBrightnessValue == value,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        // 当前亮度百分比显示
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "当前亮度",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "$currentBrightnessPercentage%",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        
        // 亮度滑动条
        Slider(
            value = currentBrightnessPercentage.toFloat(),
            onValueChange = { onBrightnessPercentageChange(it.toInt()) },
            valueRange = 1f..100f,
            modifier = Modifier.padding(top = 8.dp)
        )
        
        // 提示信息
        if (isMIUISystem()) {
            Text(
                text = "MIUI系统已优化，当前最大亮度值: $maxBrightnessValue",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

/**
 * 亮度最大值档位
 */
private val brightnessMaxValues = listOf(100, 200, 255, 300, 400, 500, 600, 700, 800, 900, 1000, 1200, 1500, 1800, 2000) 