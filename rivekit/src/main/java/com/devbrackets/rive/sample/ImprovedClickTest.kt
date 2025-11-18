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
 * 改进版本的测试示例
 * 修复了协程作用域和触摸事件冲突问题
 */
@Composable
fun ImprovedClickTest() {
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
                text = "🚀 改进版本测试",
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
            
            // 使用改进版本的可点击Rive动画
            ImprovedClickableRiveAnimation(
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
                    
                    Log.d("ImprovedClickTest", "状态切换: $currentState -> $nextState (点击#$clickCount)")
                    nextState
                },
                onStateChanged = { animationState ->
                    Log.d("ImprovedClickTest", "Rive动画状态: ${animationState.stateName}")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(16.dp)
            )
            

        }
    }
}

/**
 * 改进版本的防抖动测试
 */
@Composable
fun ImprovedDebouncedTest() {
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
//            Text(
//                text = "🚀 改进防抖动测试",
//                style = MaterialTheme.typography.headlineMedium,
//                fontWeight = FontWeight.Bold,
//                color = MaterialTheme.colorScheme.primary,
//                modifier = Modifier.padding(bottom = 16.dp)
//            )
//
//            Text(
//                text = "当前状态: $currentStateDisplay",
//                style = MaterialTheme.typography.titleMedium,
//                modifier = Modifier.padding(bottom = 8.dp)
//            )
//
//            Text(
//                text = "有效点击: $validClickCount",
//                style = MaterialTheme.typography.bodyMedium,
//                color = MaterialTheme.colorScheme.secondary,
//                modifier = Modifier.padding(bottom = 24.dp)
//            )
//
            ImprovedDebouncedClickableRiveAnimation(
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
                    
                    Log.d("ImprovedDebouncedTest", "有效点击: $currentState -> $nextState (#$validClickCount)")
                    nextState
                },
                debounceDelayMs = 300L,
                onStateChanged = { animationState ->
                    Log.d("ImprovedDebouncedTest", "动画状态: ${animationState.stateName}")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(16.dp)
            )
            
//            Text(
//                text = "🚀 快速点击试试看 - 现在应该没有协程错误了！",
//                style = MaterialTheme.typography.bodySmall,
//                color = MaterialTheme.colorScheme.onSurfaceVariant,
//                modifier = Modifier.padding(top = 16.dp)
//            )
        }
    }
}

/**
 * 改进版本对比测试
 */
@Composable
fun ImprovedComparisonTest() {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("基础改进", "防抖改进")
    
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
            0 -> ImprovedClickTest()
            1 -> ImprovedDebouncedTest()
        }
    }
} 