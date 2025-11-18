package com.devbrackets.rive.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.rive.runtime.kotlin.RiveAnimationView
import kotlinx.coroutines.delay

/**
 * 支持防抖动点击的Rive动画组件
 * 在指定时间窗口内的多次点击只算作一次有效点击
 * 
 * @param animation Rive动画数据
 * @param onValidClick 有效点击时的状态变化回调
 * @param modifier 修饰符
 * @param enabled 是否启用点击
 * @param debounceDelayMs 防抖动延迟时间(毫秒)，在此时间内的多次点击算作一次
 * @param interactionSource 交互源
 * @param onStateChanged 状态变化监听器
 */
@Composable
fun DebouncedClickableRiveAnimation(
    animation: RiveAnimationData,
    onValidClick: (currentState: ExampleAnimationType) -> ExampleAnimationType,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    debounceDelayMs: Long = 300L, // 默认300ms防抖动
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    onStateChanged: (ExampleAnimationState) -> Unit = {},
) {
    var currentAnimationType by remember { mutableStateOf<ExampleAnimationType>(ExampleAnimationType.Blink) }
    var lastClickTime by remember { mutableLongStateOf(0L) }
    var isProcessingClick by remember { mutableStateOf(false) }
    val stateController = remember { RiveStateController() }

    // Rive does not work in Previews so we will draw a grey box instead for reference
    if (LocalInspectionMode.current) {
        Box(
            modifier = modifier
                .background(Color(0xFF555555), shape = RoundedCornerShape(8.dp))
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    // 预览模式下的简单处理
                    currentAnimationType = onValidClick(currentAnimationType)
                }
        )
        return
    }

    AndroidView(
        factory = { context ->
            RiveAnimationView(context)
        },
        modifier = modifier.clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null
        ) {
            val currentTime = System.currentTimeMillis()
            
            // 如果正在处理点击，忽略新的点击
            if (isProcessingClick) {
                return@clickable
            }
            
            // 如果距离上次点击时间太短，忽略这次点击
            if (currentTime - lastClickTime < debounceDelayMs) {
                return@clickable
            }
            
            // 标记正在处理点击
            isProcessingClick = true
            lastClickTime = currentTime
            
            // 处理有效点击
            currentAnimationType = onValidClick(currentAnimationType)
        },
        onRelease = { stateController.detachView() }
    ) { animationView ->
        animationView.setAnimation(animation)
        stateController.attachView(animationView)
    }

    // 重置点击处理状态
    LaunchedEffect(isProcessingClick) {
        if (isProcessingClick) {
            delay(debounceDelayMs)
            isProcessingClick = false
        }
    }

    // 同步状态变化到Rive动画
    SyncDebouncedState(
        currentState = currentAnimationType,
        controller = stateController,
        onStateChanged = onStateChanged
    )
}

/**
 * 支持多击检测的Rive动画组件
 * 需要在指定时间内连续点击指定次数才算作一次有效点击
 * 
 * @param animation Rive动画数据
 * @param onValidMultiClick 有效多击时的状态变化回调
 * @param modifier 修饰符
 * @param enabled 是否启用点击
 * @param requiredClickCount 需要的连续点击次数
 * @param multiClickWindowMs 多击检测时间窗口(毫秒)
 * @param interactionSource 交互源
 * @param onStateChanged 状态变化监听器
 * @param onClickProgress 点击进度回调 (当前点击次数, 需要的总次数)
 */
@Composable
fun MultiClickRiveAnimation(
    animation: RiveAnimationData,
    onValidMultiClick: (currentState: ExampleAnimationType) -> ExampleAnimationType,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    requiredClickCount: Int = 3, // 默认需要3次点击
    multiClickWindowMs: Long = 900L, // 默认800ms时间窗口
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    onStateChanged: (ExampleAnimationState) -> Unit = {},
    onClickProgress: (current: Int, required: Int) -> Unit = { _, _ -> }
) {
    var currentAnimationType by remember { mutableStateOf<ExampleAnimationType>(ExampleAnimationType.Blink) }
    var clickTimestamps by remember { mutableStateOf(listOf<Long>()) }
    val stateController = remember { RiveStateController() }

    // Rive does not work in Previews so we will draw a grey box instead for reference
    if (LocalInspectionMode.current) {
        Box(
            modifier = modifier
                .background(Color(0xFF555555), shape = RoundedCornerShape(8.dp))
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    currentAnimationType = onValidMultiClick(currentAnimationType)
                }
        )
        return
    }

    AndroidView(
        factory = { context ->
            RiveAnimationView(context)
        },
        modifier = modifier.clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null
        ) {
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
                // 清空点击记录，处理有效多击
                clickTimestamps = emptyList()
                currentAnimationType = onValidMultiClick(currentAnimationType)
                onClickProgress(0, requiredClickCount) // 重置进度
            }
        },
        onRelease = { stateController.detachView() }
    ) { animationView ->
        animationView.setAnimation(animation)
        stateController.attachView(animationView)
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
    SyncDebouncedState(
        currentState = currentAnimationType,
        controller = stateController,
        onStateChanged = onStateChanged
    )
}

/**
 * 专门为防抖动/多击Rive动画设计的状态同步组件
 */
@Composable
private fun SyncDebouncedState(
    currentState: ExampleAnimationType,
    controller: RiveStateController,
    onStateChanged: (ExampleAnimationState) -> Unit,
) {
    val stateCallback = rememberUpdatedState(onStateChanged)
    val previousState = remember { mutableStateOf(ExampleAnimationState.UNKNOWN) }

    // 当状态改变时应用到Rive控制器
    LaunchedEffect(currentState, controller) {
        controller.applyDebouncedState(currentState)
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
 * 为防抖动/多击动画应用状态的扩展函数
 */
private suspend fun RiveStateController.applyDebouncedState(state: ExampleAnimationType) {
    isLoadedAndPlaying()
    play("Face_state_machine")
    when (state) {
        ExampleAnimationType.Blink -> {}
        ExampleAnimationType.LookLeft -> { fireState("Face_state_machine", "isLook-left") }
        ExampleAnimationType.LookRight -> { fireState("Face_state_machine", "isLook-right") }
        ExampleAnimationType.Scared -> { fireState("Face_state_machine", "isScared") }
        ExampleAnimationType.Sleepy -> { setState("Face_state_machine", "isSleepy", true) }
        ExampleAnimationType.Shy -> { fireState("Face_state_machine", "isShy") }
        ExampleAnimationType.SadNew -> { fireState("Face_state_machine", "isSadNew") }
        ExampleAnimationType.Repair -> { fireState("Face_state_machine", "isRepair") }
        ExampleAnimationType.Satisfied -> { fireState("Face_state_machine", "isSatisfied") }
        ExampleAnimationType.Panic -> { fireState("Face_state_machine", "isPanic") }
    }
}

/**
 * 使用[RiveAnimationData] [animation]在[RiveAnimationView]中设置相应属性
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