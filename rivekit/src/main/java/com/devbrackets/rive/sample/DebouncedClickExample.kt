package com.devbrackets.rive.sample

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devbrackets.rive.R
import com.devbrackets.rive.components.*

/**
 * 防抖动点击示例
 * 在300ms内的多次点击只算作一次有效点击
 */
@Composable
fun DebouncedClickExample() {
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
                text = "防抖动点击示例",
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
                text = "有效点击次数: $clickCount",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(bottom = 24.dp)
            )
            
            DebouncedClickableRiveAnimation(
                animation = remember {
                    RiveAnimationData.Resource(
                        resId = R.raw.face,
                        artboardName = "Faces",
                        stateMachineName = "Face_state_machine",
                        autoplay = false
                    )
                },
                onValidClick = { currentState ->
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
                    
                    Log.d("DebouncedClick", "有效点击: $currentState -> $nextState")
                    nextState
                },
                debounceDelayMs = 300L, // 300ms防抖动
                onStateChanged = { animationState ->
                    Log.d("DebouncedClick", "动画状态: ${animationState.stateName}")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(16.dp)
            )
            
//            Card(
//                modifier = Modifier.fillMaxWidth(),
//                colors = CardDefaults.cardColors(
//                    containerColor = MaterialTheme.colorScheme.surfaceVariant
//                )
//            ) {
//                Text(
//                    text = """
//                        💡 防抖动机制说明：
//                        • 300ms内的连续点击只算作1次有效点击
//                        • 避免误触或快速点击造成的状态混乱
//                        • 适用于需要确认用户意图的场景
//                    """.trimIndent(),
//                    style = MaterialTheme.typography.bodySmall,
//                    color = MaterialTheme.colorScheme.onSurfaceVariant,
//                    modifier = Modifier.padding(16.dp)
//                )
//            }
        }
    }
}

/**
 * 多击检测示例
 * 需要在800ms内连续点击3次才算作一次有效点击
 */
@Composable
fun MultiClickExample() {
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
                text = "多击检测示例",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            
            Text(
                text = "当前状态: $currentStateDisplay, 有效多击次数: $validMultiClickCount",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            // 点击进度显示
            Row(
                modifier = Modifier.padding(bottom = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "点击进度: ",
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
            
            MultiClickRiveAnimation(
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
                    
                    Log.d("MultiClick", "有效多击: $currentState -> $nextState")
                    nextState
                },
                requiredClickCount = 3,
                multiClickWindowMs = 800L,
                onClickProgress = { current, required ->
                    clickProgress = current to required
                },
                onStateChanged = { animationState ->
                    Log.d("MultiClick", "动画状态: ${animationState.stateName}")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(16.dp)
            )
            
//            Card(
//                modifier = Modifier.fillMaxWidth(),
//                colors = CardDefaults.cardColors(
//                    containerColor = MaterialTheme.colorScheme.surfaceVariant
//                )
//            ) {
//                Text(
//                    text = """
//                        💡 多击检测机制说明：
//                        • 900ms内连续点击3次才生效
//                        • 可以防止意外触发重要操作
//                        • 进度条显示当前点击进度
//                        • 适用于确认删除等敏感操作
//                    """.trimIndent(),
//                    style = MaterialTheme.typography.bodySmall,
//                    color = MaterialTheme.colorScheme.onSurfaceVariant,
//                    modifier = Modifier.padding(16.dp)
//                )
//            }
        }
    }
}

/**
 * 对比展示不同点击模式的示例
 */
@Composable
fun ClickModeComparisonExample() {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("普通点击", "防抖动", "多击检测")
    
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
            0 -> ClickableExample() // 原始的普通点击示例
            1 -> DebouncedClickExample() // 防抖动示例
            2 -> MultiClickExample() // 多击检测示例
        }
    }
} 