package com.devbrackets.rive.components

import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.rive.runtime.kotlin.RiveAnimationView
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.isActive

/**
 * 改进版本的可点击Rive动画组件
 * 修复了协程作用域和状态机加载问题
 * 
 * @param animation Rive动画数据
 * @param onTapStateChange 点击时的状态变化回调
 * @param modifier 修饰符
 * @param enabled 是否启用点击
 * @param onStateChanged 状态变化监听器
 */
@Composable
fun ImprovedClickableRiveAnimation(
    animation: RiveAnimationData,
    onTapStateChange: (currentState: ExampleAnimationType) -> ExampleAnimationType,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onStateChanged: (ExampleAnimationState) -> Unit = {},
) {
    var currentAnimationType by remember { mutableStateOf<ExampleAnimationType>(ExampleAnimationType.Blink) }
    var isRiveReady by remember { mutableStateOf(false) }
    val stateController = remember { RiveStateController() }

    // Rive does not work in Previews so we will draw a grey box instead for reference
    if (LocalInspectionMode.current) {
        Box(
            modifier = modifier
                .background(Color(0xFF555555), shape = RoundedCornerShape(8.dp))
        )
        return
    }

    AndroidView(
        factory = { context ->
            RiveAnimationView(context).apply {
                // 启用点击功能以支持无障碍
                isClickable = true
                
                // 设置空的点击监听器，只用于无障碍功能
                // 实际的点击逻辑由 onTouchListener 处理
                setOnClickListener {
                    // 空实现，只是为了支持无障碍功能
                    // 实际的点击处理在 onTouchListener 中进行
                }
                
                // 自定义触摸事件处理 - 这里是唯一的点击处理逻辑
                setOnTouchListener { view, event ->
                    if (enabled && isRiveReady && event.action == MotionEvent.ACTION_DOWN) {
                        try {
                            // 处理点击事件
                            currentAnimationType = onTapStateChange(currentAnimationType)
                            // 调用performClick确保无障碍功能正常工作
                            view.performClick()
                            true // 消费事件
                        } catch (e: Exception) {
                            println("Error handling touch event: ${e.message}")
                            false
                        }
                    } else {
                        false // 不消费事件，让 Rive 处理
                    }
                }
            }
        },
        modifier = modifier,
        onRelease = { 
            isRiveReady = false
            stateController.detachView() 
        }
    ) { animationView ->
        animationView.setAnimation(animation)
        stateController.attachView(animationView)
    }

    // 延迟标记Rive已准备好，确保渲染器已初始化
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(500) // 等待500ms确保初始化完成
        if (isActive) {
            isRiveReady = true
        }
    }

    // 同步状态变化到Rive动画
    ImprovedSyncState(
        currentState = currentAnimationType,
        controller = stateController,
        isReady = isRiveReady,
        onStateChanged = onStateChanged
    )
}

/**
 * 改进版本的防抖动点击Rive动画组件
 */
@Composable
fun ImprovedDebouncedClickableRiveAnimation(
    animation: RiveAnimationData,
    onValidClick: (currentState: ExampleAnimationType) -> ExampleAnimationType,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    debounceDelayMs: Long = 300L,
    onStateChanged: (ExampleAnimationState) -> Unit = {},
) {
    var currentAnimationType by remember { mutableStateOf<ExampleAnimationType>(ExampleAnimationType.Blink) }
    var lastClickTime by remember { mutableLongStateOf(0L) }
    var isProcessingClick by remember { mutableStateOf(false) }
    var isRiveReady by remember { mutableStateOf(false) }
    val stateController = remember { RiveStateController() }

    // Rive does not work in Previews so we will draw a grey box instead for reference
    if (LocalInspectionMode.current) {
        Box(
            modifier = modifier
                .background(Color(0xFF555555), shape = RoundedCornerShape(8.dp))
        )
        return
    }

    AndroidView(
        factory = { context ->
            RiveAnimationView(context).apply {
                // 启用点击功能以支持无障碍
                isClickable = true
                
                // 设置空的点击监听器，只用于无障碍功能
                setOnClickListener {
                    // 空实现，只是为了支持无障碍功能
                    // 实际的点击处理在 onTouchListener 中进行
                }
                
                setOnTouchListener { view, event ->
                    if (enabled && isRiveReady && event.action == MotionEvent.ACTION_DOWN) {
                        try {
                            val currentTime = System.currentTimeMillis()
                            
                            // 防抖动检查
                            if (isProcessingClick || currentTime - lastClickTime < debounceDelayMs) {
                                return@setOnTouchListener true // 忽略点击但消费事件
                            }
                            
                            // 处理有效点击
                            isProcessingClick = true
                            lastClickTime = currentTime
                            currentAnimationType = onValidClick(currentAnimationType)
                            
                            // 调用performClick确保无障碍功能正常工作
                            view.performClick()
                            true // 消费事件
                        } catch (e: Exception) {
                            println("Error handling debounced click: ${e.message}")
                            false
                        }
                    } else {
                        false // 不消费事件
                    }
                }
            }
        },
        modifier = modifier,
        onRelease = { 
            isRiveReady = false
            stateController.detachView() 
        }
    ) { animationView ->
        animationView.setAnimation(animation)
        stateController.attachView(animationView)
    }

    // 延迟标记Rive已准备好
    LaunchedEffect(Unit) {
//        kotlinx.coroutines.delay(10)
        if (isActive) {
            isRiveReady = true
        }
    }

    // 重置点击处理状态
    LaunchedEffect(isProcessingClick) {
        if (isProcessingClick && isActive) {
            kotlinx.coroutines.delay(debounceDelayMs)
            if (isActive) {
                isProcessingClick = false
            }
        }
    }

    // 同步状态变化到Rive动画
    ImprovedSyncState(
        currentState = currentAnimationType,
        controller = stateController,
        isReady = isRiveReady,
        onStateChanged = onStateChanged
    )
}

/**
 * 改进版本的状态同步组件
 * 修复了协程作用域问题
 */
@Composable
private fun ImprovedSyncState(
    currentState: ExampleAnimationType,
    controller: RiveStateController,
    isReady: Boolean,
    onStateChanged: (ExampleAnimationState) -> Unit,
) {
    val stateCallback = rememberUpdatedState(onStateChanged)
    val previousState = remember { mutableStateOf(ExampleAnimationState.UNKNOWN) }

    // 当状态改变时应用到Rive控制器
    LaunchedEffect(currentState, controller, isReady) {
        if (isReady && isActive) {
            try {
                controller.applyImprovedState(currentState)
            } catch (e: Exception) {
                println("Error applying state in LaunchedEffect: ${e.message}")
            }
        }
    }

    // 监听Rive内部状态变化
    DisposableEffect(controller) {
        val stateChangedListener = RiveStateController.StateChangedListener { _, stateName ->
            try {
                val state = ExampleAnimationState.entries.firstOrNull { it.stateName == stateName } 
                    ?: ExampleAnimationState.UNKNOWN
                if (state != ExampleAnimationState.UNKNOWN && state != previousState.value) {
                    stateCallback.value(state)
                    previousState.value = state
                }
            } catch (e: Exception) {
                println("Error in state change listener: ${e.message}")
            }
        }

        controller.registerStateChangedListener(stateChangedListener)

        onDispose {
            try {
                controller.unRegisterStateChangedListener(stateChangedListener)
            } catch (e: Exception) {
                println("Error unregistering state listener: ${e.message}")
            }
        }
    }
}

/**
 * 改进版本的状态应用扩展函数
 * 修复了超时和协程作用域问题
 */
private suspend fun RiveStateController.applyImprovedState(state: ExampleAnimationType) {
    try {
        // 检查协程是否仍然活跃
        if (!coroutineContext.isActive) {
            return
        }

        // 简化的状态机检查 - 减少等待时间
        var attempts = 0
        while (!isLoadedAndPlaying() && attempts < 10 && coroutineContext.isActive) { // 最多等待50ms
            kotlinx.coroutines.delay(5)
            attempts++
        }
        
        if (!isLoadedAndPlaying()) {
            println("Rive state machine not ready after 1 second, applying state anyway")
        }

        if (!coroutineContext.isActive) {
            return
        }

        // 必须先调用play才能设置状态
        play("Face_state_machine")
        
        // 短暂等待确保播放开始
        if (coroutineContext.isActive) {
//            kotlinx.coroutines.delay(10)
        }

        if (!coroutineContext.isActive) {
            return
        }

        when (state) {
            ExampleAnimationType.Blink -> {
                // Blink是循环动画，可能不需要特殊触发
            }
            ExampleAnimationType.LookLeft -> {
                fireState("Face_state_machine", "isLook-left")
            }
            ExampleAnimationType.LookRight -> {
                fireState("Face_state_machine", "isLook-right")
            }
            ExampleAnimationType.Scared -> {
                fireState("Face_state_machine", "isScared")
            }
            ExampleAnimationType.Sleepy -> {
                setState("Face_state_machine", "isSleepy", true)
            }
            ExampleAnimationType.Shy -> {
                fireState("Face_state_machine", "isShy")
            }
            ExampleAnimationType.SadNew -> {
                fireState("Face_state_machine", "isSadNew")
            }
            ExampleAnimationType.Repair -> {
                fireState("Face_state_machine", "isRepair")
            }
            ExampleAnimationType.Satisfied -> {
                fireState("Face_state_machine", "isSatisfied")
            }
            ExampleAnimationType.Panic -> {
                fireState("Face_state_machine", "isPanic")
            }
        }
    } catch (e: Exception) {
        println("Error applying improved Rive state: ${e.message}")
    }
}

/**
 * 设置Rive动画的扩展函数
 */
private fun RiveAnimationView.setAnimation(animation: RiveAnimationData) {
    when (animation) {
        is RiveAnimationData.Resource -> {
            setRiveResource(
                resId = animation.resId,
                artboardName = animation.artboardName,
                animationName = animation.animationName,
                stateMachineName = animation.stateMachineName,
                autoplay = animation.autoplay,
                fit = animation.fit,
                alignment = animation.alignment,
                loop = animation.loop,
            )
        }
    }
} 