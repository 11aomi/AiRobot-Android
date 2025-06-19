package app.web.drjackycv.presentation.animation

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

// 将我们的RiveAnimationType转换为ExampleAnimationType
@Composable
fun AdaptedRiveAnimation(
    modifier: Modifier = Modifier,
    animationController: RiveAnimationController = hiltViewModel(),
    onStateChanged: (RiveAnimationState) -> Unit = {}
) {
    val controllerState by animationController.controllerState.collectAsStateWithLifecycle()
    val currentAnimationType by animationController.currentAnimationType
    
    // 将我们的动画类型转换为ExampleAnimation需要的类型
    val adaptedAnimationType = remember(currentAnimationType) {
        mutableStateOf(mapToExampleAnimationType(currentAnimationType))
    }
    
    LaunchedEffect(currentAnimationType) {
        adaptedAnimationType.value = mapToExampleAnimationType(currentAnimationType)
    }
    
    // 这里需要使用现有的ExampleAnimation
    // 由于ExampleAnimation在rivekit模块中有冲突，我们创建一个简化版本
    SimpleRiveAnimation(
        type = adaptedAnimationType,
        modifier = modifier,
        onStateChanged = { state ->
            onStateChanged(mapFromExampleAnimationState(state))
        }
    )
}

// 将我们的动画类型映射到ExampleAnimation类型
private fun mapToExampleAnimationType(animationType: RiveAnimationType): SimpleExampleAnimationType {
    return when (animationType) {
        RiveAnimationType.Idle -> SimpleExampleAnimationType.Idle
        RiveAnimationType.HandsUp -> SimpleExampleAnimationType.HandsUp
        RiveAnimationType.HandsDown -> SimpleExampleAnimationType.HandsDown
        RiveAnimationType.Success -> SimpleExampleAnimationType.Success
        RiveAnimationType.Fail -> SimpleExampleAnimationType.Fail
    }
}

// 反向映射
private fun mapFromExampleAnimationState(state: SimpleExampleAnimationState): RiveAnimationState {
    return when (state) {
        SimpleExampleAnimationState.Idle -> RiveAnimationState.Idle
        SimpleExampleAnimationState.HandsUp -> RiveAnimationState.HandsUp
        SimpleExampleAnimationState.HandsDown -> RiveAnimationState.HandsDown
        SimpleExampleAnimationState.Success -> RiveAnimationState.Success
        SimpleExampleAnimationState.Fail -> RiveAnimationState.Fail
        SimpleExampleAnimationState.UNKNOWN -> RiveAnimationState.Unknown
    }
}

// 简化的动画类型定义（避免与ExampleAnimation冲突）
sealed interface SimpleExampleAnimationType {
    object Idle: SimpleExampleAnimationType
    object HandsUp: SimpleExampleAnimationType
    object HandsDown: SimpleExampleAnimationType
    object Success: SimpleExampleAnimationType
    object Fail: SimpleExampleAnimationType
}

enum class SimpleExampleAnimationState {
    Idle,
    HandsUp,
    HandsDown,
    Success,
    Fail,
    UNKNOWN
}

// 简化的Rive动画组件
@Composable
fun SimpleRiveAnimation(
    type: State<SimpleExampleAnimationType>,
    modifier: Modifier = Modifier,
    onStateChanged: (SimpleExampleAnimationState) -> Unit = {},
) {
    // 这是一个占位符组件，实际实现时需要根据具体的Rive集成方式来实现
    // 目前先显示动画状态信息
    
    val currentType by type
    
    androidx.compose.foundation.layout.Box(
        modifier = modifier,
        contentAlignment = androidx.compose.ui.Alignment.Center
    ) {
        androidx.compose.material3.Text(
            text = "动画: ${getAnimationDisplayName(currentType)}",
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            color = androidx.compose.ui.graphics.Color.White
        )
    }
    
    // 监听动画类型变化并触发状态回调
    LaunchedEffect(currentType) {
        val state = mapAnimationTypeToState(currentType)
        onStateChanged(state)
        
        // 模拟动画播放时间
        kotlinx.coroutines.delay(2000)
        onStateChanged(SimpleExampleAnimationState.Idle)
    }
}

// 获取动画显示名称
private fun getAnimationDisplayName(type: SimpleExampleAnimationType): String {
    return when (type) {
        SimpleExampleAnimationType.Idle -> "待机"
        SimpleExampleAnimationType.HandsUp -> "举手"
        SimpleExampleAnimationType.HandsDown -> "放下手"
        SimpleExampleAnimationType.Success -> "成功"
        SimpleExampleAnimationType.Fail -> "失败"
    }
}

// 将动画类型映射到状态
private fun mapAnimationTypeToState(type: SimpleExampleAnimationType): SimpleExampleAnimationState {
    return when (type) {
        SimpleExampleAnimationType.Idle -> SimpleExampleAnimationState.Idle
        SimpleExampleAnimationType.HandsUp -> SimpleExampleAnimationState.HandsUp
        SimpleExampleAnimationType.HandsDown -> SimpleExampleAnimationState.HandsDown
        SimpleExampleAnimationType.Success -> SimpleExampleAnimationState.Success
        SimpleExampleAnimationType.Fail -> SimpleExampleAnimationState.Fail
    }
} 