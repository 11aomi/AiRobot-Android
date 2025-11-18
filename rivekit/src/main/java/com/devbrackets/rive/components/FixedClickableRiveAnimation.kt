package com.devbrackets.rive.components

import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.rive.runtime.kotlin.RiveAnimationView
import kotlinx.coroutines.delay

/**
 * 修正版本的可点击Rive动画组件
 * 解决了触摸事件冲突和渲染器初始化问题
 * 
 * @param animation Rive动画数据
 * @param onTapStateChange 点击时的状态变化回调
 * @param modifier 修饰符
 * @param enabled 是否启用点击
 * @param onStateChanged 状态变化监听器
 */
@Composable
fun FixedClickableRiveAnimation(
    animation: RiveAnimationData,
    onTapStateChange: (currentState: ExampleAnimationType) -> ExampleAnimationType,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onStateChanged: (ExampleAnimationState) -> Unit = {},
) {
    var currentAnimationType by remember { mutableStateOf<ExampleAnimationType>(ExampleAnimationType.Blink) }
    var isRiveLoaded by remember { mutableStateOf(false) }
    val stateController = remember { RiveStateController() }

    // Rive does not work in Previews so we will draw a grey box instead for reference
    if (LocalInspectionMode.current) {
        Box(
            modifier = modifier
                .background(Color(0xFF555555), shape = RoundedCornerShape(8.dp))
                .pointerInput(enabled) {
                    if (enabled) {
                        detectTapGestures { 
                            currentAnimationType = onTapStateChange(currentAnimationType)
                        }
                    }
                }
        )
        return
    }

    AndroidView(
        factory = { context ->
            RiveAnimationView(context).apply {
                // 自定义触摸事件处理
                setOnTouchListener { _, event ->
                    if (enabled && isRiveLoaded && event.action == MotionEvent.ACTION_DOWN) {
                        // 处理点击事件
                        currentAnimationType = onTapStateChange(currentAnimationType)
                        true // 消费事件
                    } else {
                        false // 不消费事件，让 Rive 处理
                    }
                }
            }
        },
        modifier = modifier,
        onRelease = { stateController.detachView() }
    ) { animationView ->
        animationView.setAnimation(animation)
        stateController.attachView(animationView)
        
        // 标记 Rive 已加载
        isRiveLoaded = true
    }

    // 同步状态变化到Rive动画
    SyncFixedState(
        currentState = currentAnimationType,
        controller = stateController,
        onStateChanged = onStateChanged
    )
}

/**
 * 修正版本的防抖动点击Rive动画组件
 */
@Composable
fun FixedDebouncedClickableRiveAnimation(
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
    var isRiveLoaded by remember { mutableStateOf(false) }
    val stateController = remember { RiveStateController() }

    // Rive does not work in Previews so we will draw a grey box instead for reference
    if (LocalInspectionMode.current) {
        Box(
            modifier = modifier
                .background(Color(0xFF555555), shape = RoundedCornerShape(8.dp))
                .pointerInput(enabled) {
                    if (enabled) {
                        detectTapGestures { 
                            currentAnimationType = onValidClick(currentAnimationType)
                        }
                    }
                }
        )
        return
    }

    AndroidView(
        factory = { context ->
            RiveAnimationView(context).apply {
                setOnTouchListener { _, event ->
                    if (enabled && isRiveLoaded && event.action == MotionEvent.ACTION_DOWN) {
                        val currentTime = System.currentTimeMillis()
                        
                        // 防抖动检查
                        if (isProcessingClick || currentTime - lastClickTime < debounceDelayMs) {
                            return@setOnTouchListener true // 忽略点击但消费事件
                        }
                        
                        // 处理有效点击
                        isProcessingClick = true
                        lastClickTime = currentTime
                        currentAnimationType = onValidClick(currentAnimationType)
                        
                        true // 消费事件
                    } else {
                        false // 不消费事件
                    }
                }
            }
        },
        modifier = modifier,
        onRelease = { stateController.detachView() }
    ) { animationView ->
        animationView.setAnimation(animation)
        stateController.attachView(animationView)
        isRiveLoaded = true
    }

    // 重置点击处理状态
    LaunchedEffect(isProcessingClick) {
        if (isProcessingClick) {
            delay(debounceDelayMs)
            isProcessingClick = false
        }
    }

    // 同步状态变化到Rive动画
    SyncFixedState(
        currentState = currentAnimationType,
        controller = stateController,
        onStateChanged = onStateChanged
    )
}

/**
 * 修正版本的多击检测Rive动画组件
 */
@Composable
fun FixedMultiClickRiveAnimation(
    animation: RiveAnimationData,
    onValidMultiClick: (currentState: ExampleAnimationType) -> ExampleAnimationType,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    requiredClickCount: Int = 3,
    multiClickWindowMs: Long = 800L,
    onStateChanged: (ExampleAnimationState) -> Unit = {},
    onClickProgress: (current: Int, required: Int) -> Unit = { _, _ -> }
) {
    var currentAnimationType by remember { mutableStateOf<ExampleAnimationType>(ExampleAnimationType.Blink) }
    var clickTimestamps by remember { mutableStateOf(listOf<Long>()) }
    var isRiveLoaded by remember { mutableStateOf(false) }
    val stateController = remember { RiveStateController() }

    // Rive does not work in Previews so we will draw a grey box instead for reference
    if (LocalInspectionMode.current) {
        Box(
            modifier = modifier
                .background(Color(0xFF555555), shape = RoundedCornerShape(8.dp))
                .pointerInput(enabled) {
                    if (enabled) {
                        detectTapGestures { 
                            currentAnimationType = onValidMultiClick(currentAnimationType)
                        }
                    }
                }
        )
        return
    }

    AndroidView(
        factory = { context ->
            RiveAnimationView(context).apply {
                setOnTouchListener { _, event ->
                    if (enabled && isRiveLoaded && event.action == MotionEvent.ACTION_DOWN) {
                        val currentTime = System.currentTimeMillis()
                        
                        // 清理过期的点击记录
                        val validClicks = clickTimestamps.filter { 
                            currentTime - it <= multiClickWindowMs 
                        }
                        
                        // 添加当前点击
                        val newClicks = validClicks + currentTime
                        clickTimestamps = newClicks
                        
                        // 报告进度
                        onClickProgress(newClicks.size, requiredClickCount)
                        
                        // 检查是否达到要求的点击次数
                        if (newClicks.size >= requiredClickCount) {
                            clickTimestamps = emptyList()
                            currentAnimationType = onValidMultiClick(currentAnimationType)
                            onClickProgress(0, requiredClickCount)
                        }
                        
                        true // 消费事件
                    } else {
                        false // 不消费事件
                    }
                }
            }
        },
        modifier = modifier,
        onRelease = { stateController.detachView() }
    ) { animationView ->
        animationView.setAnimation(animation)
        stateController.attachView(animationView)
        isRiveLoaded = true
    }

    // 自动清理过期点击
    LaunchedEffect(clickTimestamps) {
        if (clickTimestamps.isNotEmpty()) {
            delay(multiClickWindowMs)
            val currentTime = System.currentTimeMillis()
            val validClicks = clickTimestamps.filter { 
                currentTime - it <= multiClickWindowMs 
            }
            if (validClicks != clickTimestamps) {
                clickTimestamps = validClicks
                onClickProgress(validClicks.size, requiredClickCount)
            }
        }
    }

    // 同步状态变化到Rive动画
    SyncFixedState(
        currentState = currentAnimationType,
        controller = stateController,
        onStateChanged = onStateChanged
    )
}

/**
 * 修正版本的状态同步组件
 */
@Composable
private fun SyncFixedState(
    currentState: ExampleAnimationType,
    controller: RiveStateController,
    onStateChanged: (ExampleAnimationState) -> Unit,
) {
    val stateCallback = rememberUpdatedState(onStateChanged)
    val previousState = remember { mutableStateOf(ExampleAnimationState.UNKNOWN) }

    // 当状态改变时应用到Rive控制器
    LaunchedEffect(currentState, controller) {
        // 等待一小段时间确保Rive完全加载
        delay(100)
        controller.applyFixedState(currentState)
    }

    // 监听Rive内部状态变化
    DisposableEffect(controller) {
        val stateChangedListener = RiveStateController.StateChangedListener { _, stateName ->
            val state = ExampleAnimationState.entries.firstOrNull { it.stateName == stateName } 
                ?: ExampleAnimationState.UNKNOWN
            if (state != ExampleAnimationState.UNKNOWN && state != previousState.value) {
                stateCallback.value(state)
                previousState.value = state
            }
        }

        controller.registerStateChangedListener(stateChangedListener)

        onDispose {
            controller.unRegisterStateChangedListener(stateChangedListener)
        }
    }
}

/**
 * 修正版本的状态应用扩展函数
 */
private suspend fun RiveStateController.applyFixedState(state: ExampleAnimationType) {
    try {
        // 等待状态机加载完成，增加超时时间
        var attempts = 0
        while (!isLoadedAndPlaying() && attempts < 50) { // 最多等待5秒
            delay(100)
            attempts++
        }
        
        if (!isLoadedAndPlaying()) {
            println("Warning: Rive state machine not loaded after 5 seconds")
            return
        }

        // 必须先调用play才能设置状态
        play("Face_state_machine")
        
        // 再次等待确保播放开始
        delay(50)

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
        println("Error applying Rive state: ${e.message}")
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