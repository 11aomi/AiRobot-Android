package com.devbrackets.rive.sample

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devbrackets.rive.R
import com.devbrackets.rive.components.*

/**
 * 可点击Rive动画示例
 * 演示如何通过屏幕点击事件实现状态更新
 */
@Composable
fun ClickableExample() {
    var currentStateDisplay by remember { mutableStateOf("初始状态") }
    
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
            // 状态显示区域
            Text(
                text = "当前状态: $currentStateDisplay",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            
            // 可点击的Rive动画
            ClickableRiveAnimation(
                animation = remember {
                    RiveAnimationData.Resource(
                        resId = R.raw.face,
                        artboardName = "Faces",
                        stateMachineName = "Face_state_machine",
                        autoplay = false
                    )
                },
                onTapStateChange = { currentState ->
                    // 定义点击时的状态循环逻辑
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
                    
                    // 更新显示状态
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
                    
                    Log.d("ClickableExample", "状态切换: $currentState -> $nextState")
                    nextState
                },
                onStateChanged = { animationState ->
                    // 监听Rive动画内部状态变化
                    Log.d("ClickableExample", "Rive动画状态变化: ${animationState.stateName}")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(16.dp)
            )
            
            // 使用说明
            Text(
                text = "💡 提示：这是一个响应式Rive动画，每次点击动画区域都会循环切换到下一个状态",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
    }
}

/**
 * 高级可点击Rive动画示例
 * 演示更复杂的交互逻辑
 */
@Composable
fun AdvancedClickableExample() {
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapTime by remember { mutableLongStateOf(0L) }
    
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
                text = "点击次数: $tapCount",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            
            ClickableRiveAnimation(
                animation = remember {
                    RiveAnimationData.Resource(
                        resId = R.raw.face,
                        artboardName = "Faces",
                        stateMachineName = "Face_state_machine",
                        autoplay = false
                    )
                },
                onTapStateChange = { currentState ->
                    val currentTime = System.currentTimeMillis()
                    val timeDelta = currentTime - lastTapTime
                    lastTapTime = currentTime
                    tapCount++
                    
                    // 根据点击间隔和次数决定状态
                    when {
                        timeDelta < 500 -> { // 快速点击
                            ExampleAnimationType.Satisfied
                        }
                        tapCount % 5 == 0 -> { // 每5次点击触发恐慌
                            ExampleAnimationType.Panic
                        }
                        tapCount % 2 == 0 -> { // 偶数次点击
                            ExampleAnimationType.LookLeft
                        }
                        else -> { // 奇数次点击
                            ExampleAnimationType.LookRight
                        }
                    }
                },
                onStateChanged = { animationState ->
                    Log.d("AdvancedExample", "动画状态: ${animationState.stateName}")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(16.dp)
            )

        }
    }
} 