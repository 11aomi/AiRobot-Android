package com.devbrackets.rive.components

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.devbrackets.rive.R

/**
 * Serves as an example on how to integrate the [RiveStateController] with the
 * [RiveAnimation].
 *
 * [ExampleAnimationType] represents the visual presentation you want, in this example
 * this is a 1:1 mapping of the animation `stateName` however in more complex animations
 * this may represent a combination of inputs.
 *
 * [ExampleAnimationState] represents the resulting state of the animation, in this example
 * this is also a 1:1 mapping with the [ExampleAnimationType] however there may be cases
 * where you want to emit intermediate states beyond just the starting/ending [ExampleAnimationType]
 */
@Composable
public fun ExampleAnimation(
    type: State<ExampleAnimationType>,
    modifier: Modifier = Modifier,
    onStateChanged: (ExampleAnimationState) -> Unit = {},
) {
    val stateController = remember { RiveStateController() }
    
    // 🔧 关键修复：当组件离开组合树时，立即 detach
    DisposableEffect(stateController) {
        android.util.Log.d("🟢 ExampleAnimation", "===== ExampleAnimation 组合 =====")
        
        onDispose {
            android.util.Log.w("🔴 ExampleAnimation", "===== ExampleAnimation 移除，立即 detach =====")
            try {
                // 立即 detach，释放 Rive 资源
                stateController.detachView()
                android.util.Log.w("🔴 ExampleAnimation", "===== detach 完成 =====")
            } catch (e: Exception) {
                android.util.Log.e("🔴 ExampleAnimation", "===== detach 异常 =====", e)
            }
        }
    }

    RiveAnimation(
        animation = remember {
            RiveAnimationData.Resource(
                // Using the new face animation with multiple expressions
                resId = R.raw.face,
                artboardName = ART_BOARD,
                stateMachineName = STATE_MACHINE,
                autoplay = false // applyState handles playing
            )
        },
        modifier = modifier,
        stateController = stateController
    )

   SyncState(
       type = type,
       controller = stateController,
       onStateChanged = onStateChanged
   )
}

/**
 * Ensures that incoming [type] changes are applied to the [RiveAnimation] via the
 * [controller] and any state changes in the [RiveAnimation] itself notifies [onStateChanged]
 */
@Composable
private fun SyncState(
    type: State<ExampleAnimationType>,
    controller: RiveStateController,
    onStateChanged: (ExampleAnimationState) -> Unit,
) {
    // Needed otherwise the DisposableEffect would only ever reference the first onStateChanged
    val stateCallback = rememberUpdatedState(onStateChanged)
    val previousState = remember { mutableStateOf(ExampleAnimationState.UNKNOWN) }
    
    // 添加一个标志来跟踪组件是否已经被销毁
    val isActive = remember { mutableStateOf(true) }

    // 修改 LaunchedEffect，添加活跃检查和超时保护
    LaunchedEffect(type.value, controller) {
        // 只在组件活跃时才应用状态
        if (isActive.value) {
            android.util.Log.d("🟡 SyncState", "开始 applyState: ${type.value}")
            try {
                // 🔧 添加超时保护：最多等待 300ms
                // 避免在 isLoadedAndPlaying() 中无限等待
                kotlinx.coroutines.withTimeout(300) {
                    controller.applyState(type.value)
                }
                android.util.Log.d("🟡 SyncState", "完成 applyState: ${type.value}")
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                android.util.Log.w("🟡 SyncState", "⏰ applyState 超时 (300ms): ${type.value}")
                // 超时不算错误，只是动画还没准备好
            } catch (e: kotlinx.coroutines.CancellationException) {
                android.util.Log.w("🟡 SyncState", "⏸️ applyState 被取消: ${type.value}")
                throw e // 重新抛出以便协程框架处理
            } catch (e: Exception) {
                android.util.Log.e("🟡 SyncState", "❌ applyState 出错: ${type.value}", e)
            }
        } else {
            android.util.Log.w("🟡 SyncState", "🚫 组件已销毁，跳过 applyState: ${type.value}")
        }
    }

    // Informs the onStateChanged of state changes
    DisposableEffect(controller) {
        val stateChangedListener = RiveStateController.StateChangedListener { _, stateName ->
            // 只在组件活跃时才处理状态变化
            if (isActive.value) {
                val state = ExampleAnimationState.entries.firstOrNull { it.stateName == stateName } ?: ExampleAnimationState.UNKNOWN
                if (state != ExampleAnimationState.UNKNOWN && state != previousState.value) {
                    stateCallback.value(state)
                    previousState.value = state
                }
            }
        }

        controller.registerStateChangedListener(stateChangedListener)

        onDispose {
            android.util.Log.w("🔴 SyncState", "===== DisposableEffect onDispose 开始 =====")
            // 立即设置为非活跃状态，阻止新的操作
            isActive.value = false
            
            try {
                controller.unRegisterStateChangedListener(stateChangedListener)
                android.util.Log.w("🔴 SyncState", "===== DisposableEffect onDispose 完成 =====")
            } catch (e: Exception) {
                android.util.Log.e("🔴 SyncState", "===== DisposableEffect onDispose 异常 =====", e)
            }
        }
    }
}

/**
 * Applies the [state] to the [RiveStateController]
 */
private suspend fun RiveStateController.applyState(state: ExampleAnimationType) {
    // Wait until the state machines are loaded
    isLoadedAndPlaying()

    // We need to call play before we can set the state otherwise Rive just plays the default state
    play(STATE_MACHINE)

    when (state) {
        is ExampleAnimationType.Blink -> {
            // Blink is the default state, no special trigger needed
        }
        is ExampleAnimationType.LookLeft -> {
            fireState(STATE_MACHINE, "isLook-left")
        }
        is ExampleAnimationType.LookRight -> {
            fireState(STATE_MACHINE, "isLook-right")
        }
        is ExampleAnimationType.Scared -> {
            fireState(STATE_MACHINE, "isScared")
        }
        is ExampleAnimationType.Sleepy -> {
            // isSleepy is a boolean input
            setState(STATE_MACHINE, "isSleepy", true)
        }
        is ExampleAnimationType.Shy -> {
            fireState(STATE_MACHINE, "isShy")
        }
        is ExampleAnimationType.SadNew -> {
            fireState(STATE_MACHINE, "isSadNew")
        }
        is ExampleAnimationType.Repair -> {
            fireState(STATE_MACHINE, "isRepair")
        }
        is ExampleAnimationType.Satisfied -> {
            fireState(STATE_MACHINE, "isSatisfied")
        }
        is ExampleAnimationType.Panic -> {
            fireState(STATE_MACHINE, "isPanic")
        }
    }
}

private const val ART_BOARD = "Faces"
private const val STATE_MACHINE = "Face_state_machine"

@Immutable
public enum class ExampleAnimationState(val stateName: String) {
    Blink("Blink"),
    LookLeft("Look_left"),
    LookRight("Look_right"),
    Scared("Scared"),
    Sleepy("Sleepy"),
    Shy("Shy"),
    SadNew("Sad_new"),
    Repair("Repair"),
    Satisfied("Satisfied"),
    Panic("Panic"),
    UNKNOWN("")
}

@Immutable
public sealed interface ExampleAnimationType {
    @Immutable
    data object Blink: ExampleAnimationType

    @Immutable
    data object LookLeft: ExampleAnimationType

    @Immutable
    data object LookRight: ExampleAnimationType

    @Immutable
    data object Scared: ExampleAnimationType

    @Immutable
    data object Sleepy: ExampleAnimationType

    @Immutable
    data object Shy: ExampleAnimationType

    @Immutable
    data object SadNew: ExampleAnimationType

    @Immutable
    data object Repair: ExampleAnimationType

    @Immutable
    data object Satisfied: ExampleAnimationType

    @Immutable
    data object Panic: ExampleAnimationType
}

@JvmInline
@Immutable
private value class AnimationInput private constructor(val name: String) {
    companion object {
        val Level = AnimationInput("Level")
    }
}

data class AnimationTrigger(
    val type: ExampleAnimationType,
    val trigger: Long = System.currentTimeMillis()
)