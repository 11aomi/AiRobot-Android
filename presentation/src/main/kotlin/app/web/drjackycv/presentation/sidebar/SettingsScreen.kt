package app.web.drjackycv.presentation.sidebar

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
import app.web.drjackycv.presentation.R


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
fun SettingsScreen(modifier: Modifier = Modifier) {
    var isDarkMode by remember { mutableStateOf(false) }
    var isNotificationsEnabled by remember { mutableStateOf(true) }
    var isBluetoothConnected by remember { mutableStateOf(true) }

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
                Text(
                    "用户名：小明",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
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
                    Icon(
                        imageVector = if (isBluetoothConnected) Icons.Default.BluetoothConnected else Icons.Default.BluetoothDisabled,
                        contentDescription = "蓝牙状态",
                        tint = if (isBluetoothConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (isBluetoothConnected) "已连接" else "未连接",
                        color = if (isBluetoothConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
                Button(
                    onClick = { isBluetoothConnected = !isBluetoothConnected },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isBluetoothConnected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text(if (isBluetoothConnected) "断开连接" else "连接")
                }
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
                    checked = isNotificationsEnabled,
                    onCheckedChange = { isNotificationsEnabled = it }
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
                    checked = isDarkMode,
                    onCheckedChange = { isDarkMode = it }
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