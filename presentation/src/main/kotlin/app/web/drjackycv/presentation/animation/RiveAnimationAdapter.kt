package app.web.drjackycv.presentation.animation

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devbrackets.rive.components.ExampleAnimation
import com.devbrackets.rive.components.ExampleAnimationType
import com.devbrackets.rive.components.ExampleAnimationState

/**
 * 基于真正 Rive 动画的组件，能够订阅 RiveAnimationController 的状态变化
 */
@Composable
fun RiveAnimationWithController(
    modifier: Modifier = Modifier,
    animationController: RiveAnimationController = hiltViewModel(),
    onStateChanged: (RiveAnimationState) -> Unit = {}
) {
    // 订阅控制器状态
    val controllerState by animationController.controllerState.collectAsStateWithLifecycle()
    
    // 将我们的动画类型转换为 ExampleAnimationType
    val animationType = remember(controllerState.currentAnimation) {
        mutableStateOf(mapToExampleAnimationType(controllerState.currentAnimation))
    }
    
    // 监听控制器状态变化
    LaunchedEffect(controllerState.currentAnimation, controllerState.isPlaying) {
        val newType = mapToExampleAnimationType(controllerState.currentAnimation)
        animationType.value = newType
        
        android.util.Log.d("RiveAnimationWithController", """
            🎬 状态更新: 
            - 当前动画: ${controllerState.currentAnimation}
            - 映射类型: $newType  
            - 队列长度: ${controllerState.animationQueue.size}
            - 正在播放: ${controllerState.isPlaying}
        """.trimIndent())
    }
    
    // 使用真正的 ExampleAnimation
    ExampleAnimation(
        type = animationType,
        modifier = modifier,
        onStateChanged = { state ->
            val mappedState = mapFromExampleAnimationState(state)
            android.util.Log.d("RiveAnimationWithController", "🎭 Rive 动画状态变化: $state -> $mappedState")
            onStateChanged(mappedState)
        }
    )
}

// 将我们的动画类型映射到真正的 ExampleAnimationType
private fun mapToExampleAnimationType(animationType: RiveAnimationType): ExampleAnimationType {
    return when (animationType) {
        RiveAnimationType.Blink -> ExampleAnimationType.Blink
        RiveAnimationType.LookLeft -> ExampleAnimationType.LookLeft
        RiveAnimationType.LookRight -> ExampleAnimationType.LookRight
        RiveAnimationType.Satisfied -> ExampleAnimationType.Satisfied
        RiveAnimationType.Panic -> ExampleAnimationType.Panic
        RiveAnimationType.Sad -> ExampleAnimationType.SadNew // 使用新的 SadNew
        RiveAnimationType.Repair -> ExampleAnimationType.Repair
        RiveAnimationType.Surprise -> ExampleAnimationType.Panic // 使用Panic作为Surprise的替代
    }
}

// 反向映射：从真正的 ExampleAnimationState 到我们的 RiveAnimationState
private fun mapFromExampleAnimationState(state: ExampleAnimationState): RiveAnimationState {
    return when (state) {
        ExampleAnimationState.Blink -> RiveAnimationState.Blink
        ExampleAnimationState.LookLeft -> RiveAnimationState.LookLeft
        ExampleAnimationState.LookRight -> RiveAnimationState.LookRight
        ExampleAnimationState.Scared -> RiveAnimationState.Scared
        ExampleAnimationState.Sleepy -> RiveAnimationState.Sleepy
        ExampleAnimationState.Shy -> RiveAnimationState.Shy
        ExampleAnimationState.SadNew -> RiveAnimationState.SadNew
        ExampleAnimationState.Repair -> RiveAnimationState.Repair
        ExampleAnimationState.Satisfied -> RiveAnimationState.Satisfied
        ExampleAnimationState.Panic -> RiveAnimationState.Panic
        ExampleAnimationState.UNKNOWN -> RiveAnimationState.Unknown
    }
}

// 保留 AdaptedRiveAnimation 作为别名，向后兼容
@Composable
fun AdaptedRiveAnimation(
    modifier: Modifier = Modifier,
    animationController: RiveAnimationController = hiltViewModel(),
    onStateChanged: (RiveAnimationState) -> Unit = {}
) {
    RiveAnimationWithController(
        modifier = modifier,
        animationController = animationController,
        onStateChanged = onStateChanged
    )
}

