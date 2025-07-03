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

    LaunchedEffect(type.value, controller) {
        controller.applyState(type.value)
    }

    // Informs the onStateChanged of state changes
    DisposableEffect(controller) {
        val stateChangedListener = RiveStateController.StateChangedListener { _, stateName ->
            val state = ExampleAnimationState.entries.firstOrNull { it.stateName == stateName } ?: ExampleAnimationState.UNKNOWN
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
        is ExampleAnimationType.Satisfied -> {
            fireState(STATE_MACHINE, "isSatisfied")
        }
        is ExampleAnimationType.Panic -> {
            fireState(STATE_MACHINE, "isPanic")
        }
        is ExampleAnimationType.Sad -> {
            fireState(STATE_MACHINE, "isSad")
        }
        is ExampleAnimationType.Repair -> {
            fireState(STATE_MACHINE, "isRepair")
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
    Satisfied("Satisfied"),
    Panic("Panic"),
    Sad("Sad"),
    Repair("Repair"),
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
    data object Satisfied: ExampleAnimationType

    @Immutable
    data object Panic: ExampleAnimationType

    @Immutable
    data object Sad: ExampleAnimationType

    @Immutable
    data object Repair: ExampleAnimationType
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