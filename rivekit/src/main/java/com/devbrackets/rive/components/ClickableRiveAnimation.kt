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
import app.rive.runtime.kotlin.core.Alignment
import app.rive.runtime.kotlin.core.Fit
import app.rive.runtime.kotlin.core.Loop

/**
 * 支持点击事件的Rive动画组件
 * 
 * @param animation Rive动画数据
 * @param onTapStateChange 点击时的状态变化回调，返回新的动画状态
 * @param modifier 修饰符
 * @param enabled 是否启用点击
 * @param interactionSource 交互源
 * @param onStateChanged 状态变化监听器
 */
@Composable
fun ClickableRiveAnimation(
    animation: RiveAnimationData,
    onTapStateChange: (currentState: ExampleAnimationType) -> ExampleAnimationType,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    onStateChanged: (ExampleAnimationState) -> Unit = {},
) {
    var currentAnimationType by remember { mutableStateOf<ExampleAnimationType>(ExampleAnimationType.Blink) }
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
                    currentAnimationType = onTapStateChange(currentAnimationType)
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
            indication = null // 移除点击水波纹效果，保持动画纯净
        ) {
            // 点击时触发状态变化
            currentAnimationType = onTapStateChange(currentAnimationType)
        },
        onRelease = { stateController.detachView() }
    ) { animationView ->
        animationView.setAnimation(animation)
        stateController.attachView(animationView)
    }

    // 同步状态变化到Rive动画
    SyncClickableState(
        currentState = currentAnimationType,
        controller = stateController,
        onStateChanged = onStateChanged
    )
}

/**
 * 专门为可点击Rive动画设计的状态同步组件
 */
@Composable
private fun SyncClickableState(
    currentState: ExampleAnimationType,
    controller: RiveStateController,
    onStateChanged: (ExampleAnimationState) -> Unit,
) {
    val stateCallback = rememberUpdatedState(onStateChanged)
    val previousState = remember { mutableStateOf(ExampleAnimationState.UNKNOWN) }

    // 当状态改变时应用到Rive控制器
    LaunchedEffect(currentState, controller) {
        controller.applyClickState(currentState)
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
 * 为可点击动画应用状态的扩展函数
 */
private suspend fun RiveStateController.applyClickState(state: ExampleAnimationType) {
    // 等待状态机加载完成
    isLoadedAndPlaying()

    // 必须先调用play才能设置状态
    play("Face_state_machine")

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