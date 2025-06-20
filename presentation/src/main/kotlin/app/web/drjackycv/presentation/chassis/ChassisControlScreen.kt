package app.web.drjackycv.presentation.chassis

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.web.drjackycv.presentation.R
import kotlin.math.*

@Composable
fun ChassisControlRoute(
    onBackClick: () -> Unit,
    viewModel: ChassisViewModel = hiltViewModel()
) {
    val controlState by viewModel.controlState.collectAsStateWithLifecycle()
    
    ChassisControlScreen(
        controlState = controlState,
        onJoystickMove = { x, y -> viewModel.updateJoystickPosition(x, y) },
        onAngleChange = { angle -> viewModel.updateAngle(angle) },
        onHeadlightToggle = { viewModel.toggleHeadlight() },
        onBackClick = onBackClick
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChassisControlScreen(
    controlState: ChassisControlState,
    onJoystickMove: (Float, Float) -> Unit,
    onAngleChange: (Int) -> Unit,
    onHeadlightToggle: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("小车控制", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            painter = painterResource(id = android.R.drawable.ic_menu_revert),
                            contentDescription = "返回",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black
                )
            )
        },
        containerColor = Color.Black
    ) { paddingValues ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Color.Black)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 顶部状态栏
                TopStatusBar(
                    speed = controlState.speed,
                    distance = controlState.distance,
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(20.dp))
                
                // 主控制区域
                MainControlArea(
                    controlState = controlState,
                    onJoystickMove = onJoystickMove,
                    onAngleChange = onAngleChange,
                    onHeadlightToggle = onHeadlightToggle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}

@Composable
fun TopStatusBar(
    speed: Float,
    distance: Float,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(50.dp)
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 速度显示
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(id = android.R.drawable.ic_media_play),
                    contentDescription = "速度",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${speed.toInt()}",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "cm/s",
                    color = Color.White,
                    fontSize = 14.sp
                )
            }
            
            // 距离显示
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(id = android.R.drawable.ic_menu_compass),
                    contentDescription = "距离",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${distance.toInt()}",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "cm",
                    color = Color.White,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
fun MainControlArea(
    controlState: ChassisControlState,
    onJoystickMove: (Float, Float) -> Unit,
    onAngleChange: (Int) -> Unit,
    onHeadlightToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 左侧摇杆
        AdvancedJoystickView(
            onMove = onJoystickMove,
            modifier = Modifier.size(171.dp)
        )
        
        Spacer(modifier = Modifier.width(20.dp))
        
        // 中央机器人模型和传感器
        RobotModelWithSensors(
            controlState = controlState,
            modifier = Modifier.width(154.dp)
        )
        
        Spacer(modifier = Modifier.width(20.dp))
        
        // 右侧角度控制和头灯
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AngleControl(
                angle = controlState.angle,
                onAngleChange = onAngleChange,
                modifier = Modifier.width(82.dp)
            )
            
            HeadlightControl(
                isOn = controlState.isHeadlightOn,
                onToggle = onHeadlightToggle
            )
        }
    }
}

@Composable
fun JoystickComponent(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var centerX by remember { mutableStateOf(0f) }
    var centerY by remember { mutableStateOf(0f) }
    var knobX by remember { mutableStateOf(0f) }
    var knobY by remember { mutableStateOf(0f) }
    
    Box(
        modifier = modifier
            .size(171.dp)
            .background(
                Color(0xFF333333),
                CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        // 外圈背景
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF444444), CircleShape)
        )
        
        // 摇杆旋钮
        Box(
            modifier = Modifier
                .size(35.dp)
                .offset(
                    x = (knobX * 68).dp, // 68dp是最大偏移量 (171-35)/2
                    y = (knobY * 68).dp
                )
                .background(Color(0xFF61E6F9), CircleShape)
                .clickable {
                    // 简化版本，实际应该实现拖拽
                    onMove(knobX, knobY)
                }
        )
    }
}

@Composable
fun RobotModelWithSensors(
    controlState: ChassisControlState,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.height(175.dp),
        contentAlignment = Alignment.Center
    ) {
        // 机器人主体
        Card(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                // 这里可以放置机器人图标或模型
                Icon(
                    painter = painterResource(id = android.R.drawable.ic_dialog_info),
                    contentDescription = "机器人",
                    tint = Color.White,
                    modifier = Modifier.size(60.dp)
                )
            }
        }
        
        // 传感器状态指示
        Column(
            modifier = Modifier.align(Alignment.TopStart),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SensorIndicator("左前", controlState.leftFrontCliff)
            SensorIndicator("左装甲", controlState.leftArmour)
            SensorIndicator("左后", controlState.leftRearCliff)
        }
        
        Column(
            modifier = Modifier.align(Alignment.TopEnd),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SensorIndicator("右前", controlState.rightFrontCliff)
            SensorIndicator("右装甲", controlState.rightArmour)
            SensorIndicator("右后", controlState.rightRearCliff)
        }
    }
}

@Composable
fun SensorIndicator(
    label: String,
    isActive: Boolean
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) Color(0xFF61E6F9) else Color(0xFF666666)
        ),
        shape = RoundedCornerShape(4.dp)
    ) {
        Text(
            text = label,
            color = if (isActive) Color.Black else Color.White,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun AngleControl(
    angle: Int,
    onAngleChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.height(200.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D)),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
        ) {
            Text(
                text = "角度",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = "$angle°",
                color = Color(0xFF61E6F9),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // 简化的角度控制滑块
            Slider(
                value = angle.toFloat(),
                onValueChange = { onAngleChange(it.toInt()) },
                valueRange = 0f..60f,
                modifier = Modifier
                    .height(100.dp)
                    .graphicsLayer { rotationZ = 90f },
                colors = SliderDefaults.colors(
                    thumbColor = Color(0xFF61E6F9),
                    activeTrackColor = Color(0xFF61E6F9),
                    inactiveTrackColor = Color(0xFF666666)
                )
            )
        }
    }
}

@Composable
fun HeadlightControl(
    isOn: Boolean,
    onToggle: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(
            onClick = onToggle,
            modifier = Modifier
                .size(28.dp)
                .background(
                    if (isOn) Color(0xFF61E6F9) else Color(0xFF666666),
                    CircleShape
                )
        ) {
            Icon(
                painter = painterResource(id = android.R.drawable.ic_menu_view),
                contentDescription = "头灯",
                tint = if (isOn) Color.Black else Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
        
        Text(
            text = "头灯",
            color = Color.White,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold
        )
    }
} 