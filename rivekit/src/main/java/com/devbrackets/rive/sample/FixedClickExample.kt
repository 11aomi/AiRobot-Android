package com.devbrackets.rive.sample

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devbrackets.rive.R
import com.devbrackets.rive.components.*

/**
 * 修正版本的可点击示例
 * 解决了触摸事件冲突和渲染器初始化问题
 */
@Composable
fun FixedClickExample() {
    var currentStateDisplay by remember { mutableStateOf("空闲状态") }
    var clickCount by remember { mutableIntStateOf(0) }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "修正版本 - 单指点击测试",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            
            Text(
                text = "当前状态: $currentStateDisplay",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            
            Text(
                text = "点击次数: $clickCount",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(bottom = 24.dp)
            )
            
            // 修正版本的可点击Rive动画
            FixedClickableRiveAnimation(
                animation = remember {
                    RiveAnimationData.Resource(
                        resId = R.raw.face,
                        artboardName = "Faces",
                        stateMachineName = "Face_state_machine",
                        autoplay = false
                    )
                },
                onTapStateChange = { currentState ->
                    clickCount++
                    
                    val nextState = when (currentState) {
                        ExampleAnimationType.Blink -> ExampleAnimationType.LookLeft
                        ExampleAnimationType.LookLeft -> ExampleAnimationType.LookRight
                        ExampleAnimationType.LookRight -> ExampleAnimationType.Scared
                        ExampleAnimationType.Scared -> ExampleAnimationType.Sleepy
                        ExampleAnimationType.Sleepy -> ExampleAnimationType.Shy
                        ExampleAnimationType.Shy -> ExampleAnimationType.SadNew
                        ExampleAnimationType.SadNew -> ExampleAnimationType.Repair
                        ExampleAnimationType.Repair -> ExampleAnimationType.Satisfied
                        ExampleAnimationType.Satisfied -> ExampleAnimationType.Panic
                        ExampleAnimationType.Panic -> ExampleAnimationType.Blink
                    }
                    
                    currentStateDisplay = when (nextState) {
                        ExampleAnimationType.Blink -> "眨眼状态"
                        ExampleAnimationType.LookLeft -> "向左看"
                        ExampleAnimationType.LookRight -> "向右看"
                        ExampleAnimationType.Scared -> "害怕状态"
                        ExampleAnimationType.Sleepy -> "困倦状态"
                        ExampleAnimationType.Shy -> "害羞状态"
                        ExampleAnimationType.SadNew -> "悲伤状态"
                        ExampleAnimationType.Repair -> "修复状态"
                        ExampleAnimationType.Satisfied -> "满意状态"
                        ExampleAnimationType.Panic -> "恐慌状态"
                    }
                    
                    Log.d("FixedClick", "状态切换: $currentState -> $nextState (点击#$clickCount)")
                    nextState
                },
                onStateChanged = { animationState ->
                    Log.d("FixedClick", "Rive动画状态: ${animationState.stateName}")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(16.dp)
            )
            
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Text(
                    text = """
                        ✅ 修复内容：
                        • 解决双指点击问题，现在单指即可识别
                        • 修复"Renderer not instantiated"警告
                        • 支持动画区域内任意位置点击
                        • 增强了Rive状态机加载等待逻辑
                        • 改用OnTouchListener替代Compose clickable
                    """.trimIndent(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

/**
 * 修正版本的防抖动点击示例
 */
@Composable
fun FixedDebouncedExample() {
    var currentStateDisplay by remember { mutableStateOf("空闲状态") }
    var validClickCount by remember { mutableIntStateOf(0) }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "修正版本 - 防抖动测试",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            
            Text(
                text = "当前状态: $currentStateDisplay",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            
            Text(
                text = "有效点击: $validClickCount",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(bottom = 24.dp)
            )
            
            FixedDebouncedClickableRiveAnimation(
                animation = remember {
                    RiveAnimationData.Resource(
                        resId = R.raw.face,
                        artboardName = "Faces",
                        stateMachineName = "Face_state_machine",
                        autoplay = false
                    )
                },
                onValidClick = { currentState ->
                    validClickCount++
                    
                    val nextState = when (currentState) {
                        ExampleAnimationType.Blink -> ExampleAnimationType.LookLeft
                        ExampleAnimationType.LookLeft -> ExampleAnimationType.LookRight
                        ExampleAnimationType.LookRight -> ExampleAnimationType.Scared
                        ExampleAnimationType.Scared -> ExampleAnimationType.Sleepy
                        ExampleAnimationType.Sleepy -> ExampleAnimationType.Shy
                        ExampleAnimationType.Shy -> ExampleAnimationType.SadNew
                        ExampleAnimationType.SadNew -> ExampleAnimationType.Repair
                        ExampleAnimationType.Repair -> ExampleAnimationType.Satisfied
                        ExampleAnimationType.Satisfied -> ExampleAnimationType.Panic
                        ExampleAnimationType.Panic -> ExampleAnimationType.Blink
                    }
                    
                    currentStateDisplay = when (nextState) {
                        ExampleAnimationType.Blink -> "眨眼状态"
                        ExampleAnimationType.LookLeft -> "向左看"
                        ExampleAnimationType.LookRight -> "向右看"
                        ExampleAnimationType.Scared -> "害怕状态"
                        ExampleAnimationType.Sleepy -> "困倦状态"
                        ExampleAnimationType.Shy -> "害羞状态"
                        ExampleAnimationType.SadNew -> "悲伤状态"
                        ExampleAnimationType.Repair -> "修复状态"
                        ExampleAnimationType.Satisfied -> "满意状态"
                        ExampleAnimationType.Panic -> "恐慌状态"
                    }
                    
                    Log.d("FixedDebounced", "有效点击: $currentState -> $nextState (#$validClickCount)")
                    nextState
                },
                debounceDelayMs = 300L,
                onStateChanged = { animationState ->
                    Log.d("FixedDebounced", "动画状态: ${animationState.stateName}")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(16.dp)
            )
            
            Text(
                text = "快速点击试试看 - 300ms内的多次点击只算一次",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
    }
}

/**
 * 修正版本的多击检测示例
 */
@Composable
fun FixedMultiClickExample() {
    var currentStateDisplay by remember { mutableStateOf("空闲状态") }
    var validMultiClickCount by remember { mutableIntStateOf(0) }
    var clickProgress by remember { mutableStateOf(0 to 3) }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "修正版本 - 多击检测测试",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            
            Text(
                text = "当前状态: $currentStateDisplay",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            
            Text(
                text = "有效多击: $validMultiClickCount",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            
            // 点击进度显示
            Row(
                modifier = Modifier.padding(bottom = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "进度: ",
                    style = MaterialTheme.typography.bodyMedium
                )
                LinearProgressIndicator(
                    progress = { clickProgress.first.toFloat() / clickProgress.second.toFloat() },
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                )
                Text(
                    text = "${clickProgress.first}/${clickProgress.second}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            
            FixedMultiClickRiveAnimation(
                animation = remember {
                    RiveAnimationData.Resource(
                        resId = R.raw.face,
                        artboardName = "Faces",
                        stateMachineName = "Face_state_machine",
                        autoplay = false
                    )
                },
                onValidMultiClick = { currentState ->
                    validMultiClickCount++
                    
                    val nextState = when (currentState) {
                        ExampleAnimationType.Blink -> ExampleAnimationType.Satisfied
                        ExampleAnimationType.LookLeft -> ExampleAnimationType.Panic
                        ExampleAnimationType.LookRight -> ExampleAnimationType.LookLeft
                        ExampleAnimationType.Scared -> ExampleAnimationType.Sleepy
                        ExampleAnimationType.Sleepy -> ExampleAnimationType.Shy
                        ExampleAnimationType.Shy -> ExampleAnimationType.SadNew
                        ExampleAnimationType.SadNew -> ExampleAnimationType.Repair
                        ExampleAnimationType.Repair -> ExampleAnimationType.Blink
                        ExampleAnimationType.Satisfied -> ExampleAnimationType.LookRight
                        ExampleAnimationType.Panic -> ExampleAnimationType.Blink
                    }
                    
                    currentStateDisplay = when (nextState) {
                        ExampleAnimationType.Blink -> "眨眼状态"
                        ExampleAnimationType.LookLeft -> "向左看"
                        ExampleAnimationType.LookRight -> "向右看"
                        ExampleAnimationType.Scared -> "害怕状态"
                        ExampleAnimationType.Sleepy -> "困倦状态"
                        ExampleAnimationType.Shy -> "害羞状态"
                        ExampleAnimationType.SadNew -> "悲伤状态"
                        ExampleAnimationType.Repair -> "修复状态"
                        ExampleAnimationType.Satisfied -> "满意状态"
                        ExampleAnimationType.Panic -> "恐慌状态"
                    }
                    
                    Log.d("FixedMultiClick", "有效多击: $currentState -> $nextState (#$validMultiClickCount)")
                    nextState
                },
                requiredClickCount = 3,
                multiClickWindowMs = 800L,
                onClickProgress = { current, required ->
                    clickProgress = current to required
                    Log.d("FixedMultiClick", "多击进度: $current/$required")
                },
                onStateChanged = { animationState ->
                    Log.d("FixedMultiClick", "动画状态: ${animationState.stateName}")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(16.dp)
            )
            
            Text(
                text = "需要800ms内连续点击3次才会触发状态变化",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
    }
}

/**
 * 修正版本的对比测试
 */
@Composable
fun FixedComparisonExample() {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("单指点击", "防抖动", "多击检测")
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
    ) {
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title) }
                )
            }
        }
        
        when (selectedTab) {
            0 -> FixedClickExample()
            1 -> FixedDebouncedExample()
            2 -> FixedMultiClickExample()
        }
    }
} 