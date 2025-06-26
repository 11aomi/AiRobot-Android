package app.web.drjackycv.presentation.animation

import android.util.Log
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

// Rive动画类型（基于ExampleAnimation）
sealed class RiveAnimationType {
    object Idle : RiveAnimationType()
    object HandsUp : RiveAnimationType()
    object HandsDown : RiveAnimationType()
    object Success : RiveAnimationType()
    object Fail : RiveAnimationType()
}

// 动画状态
enum class RiveAnimationState {
    Idle,
    HandsUp,
    HandsDown,
    Success,
    Fail,
    Unknown
}

// 动画队列项
data class AnimationQueueItem(
    val animationType: RiveAnimationType,
    val duration: Long = 2000L, // 动画持续时间（毫秒）
    val priority: AnimationPriority = AnimationPriority.NORMAL
)

// 动画优先级
enum class AnimationPriority {
    LOW,        // 低优先级，可被打断
    NORMAL,     // 普通优先级
    HIGH,       // 高优先级，不可被打断
    IMMEDIATE   // 立即执行，清空队列
}

// 反应触发器
sealed class ReactionTrigger {
    object VoiceInteraction : ReactionTrigger()      // 语音交互
    object TouchInteraction : ReactionTrigger()      // 触摸交互
    object FaceDetected : ReactionTrigger()          // 人脸识别
    object EnvironmentChange : ReactionTrigger()     // 环境变化
    object ChassisMovement : ReactionTrigger()       // 底盘移动
    object Success : ReactionTrigger()               // 成功操作
    object Error : ReactionTrigger()                 // 错误操作
    object Greeting : ReactionTrigger()              // 问候
    object Farewell : ReactionTrigger()              // 告别
}

data class AnimationControllerState(
    val currentAnimation: RiveAnimationType = RiveAnimationType.Idle,
    val animationQueue: List<AnimationQueueItem> = emptyList(),
    val isPlaying: Boolean = false,
    val lastReaction: ReactionTrigger? = null,
    val lastReactionTime: Long = 0L
)

// 状态数据类，用于MainPageViewModel
data class RiveAnimationControllerState(
    val currentAnimation: RiveAnimationType = RiveAnimationType.Idle,
    val queueLength: Int = 0,
    val isPlaying: Boolean = false,
    val lastTrigger: ReactionTrigger? = null
)

@HiltViewModel
class RiveAnimationController @Inject constructor() : ViewModel() {
    
    private val _controllerState = MutableStateFlow(AnimationControllerState())
    val controllerState: StateFlow<AnimationControllerState> = _controllerState.asStateFlow()
    
    // 当前动画类型的状态（用于ExampleAnimation）
    private val _currentAnimationType = mutableStateOf<RiveAnimationType>(RiveAnimationType.Idle)
    val currentAnimationType: State<RiveAnimationType> = _currentAnimationType
    
    // 添加动画到队列
    fun queueAnimation(item: AnimationQueueItem) {
        viewModelScope.launch {
            Log.d("queueAnimation", ">>>>>>> ${item.animationType}, priority: ${item.priority}")
            when (item.priority) {
                AnimationPriority.IMMEDIATE -> {
                    // 立即执行，清空队列
                    _controllerState.value = _controllerState.value.copy(
                        animationQueue = listOf(item),
                        currentAnimation = item.animationType
                    )
                    executeNextAnimation()
                }
                AnimationPriority.HIGH -> {
                    // 插入队列前端
                    val newQueue = listOf(item) + _controllerState.value.animationQueue
                    _controllerState.value = _controllerState.value.copy(animationQueue = newQueue)
                    if (!_controllerState.value.isPlaying) {
                        executeNextAnimation()
                    }
                }
                else -> {
                    // 添加到队列末尾
                    val newQueue = _controllerState.value.animationQueue + item
                    _controllerState.value = _controllerState.value.copy(animationQueue = newQueue)
                    if (!_controllerState.value.isPlaying) {
                        executeNextAnimation()
                    }
                }
            }
            Log.d("queueAnimation", "动画队列更新，当前队列长度: ${_controllerState.value.animationQueue.size}")
        }
    }
    
    // 根据触发器生成反应动画
    fun triggerReaction(trigger: ReactionTrigger) {
        val animationType = mapTriggerToAnimation(trigger)
        val priority = when (trigger) {
            ReactionTrigger.Error -> AnimationPriority.HIGH
            ReactionTrigger.Success -> AnimationPriority.HIGH
            ReactionTrigger.VoiceInteraction -> AnimationPriority.NORMAL
            ReactionTrigger.TouchInteraction -> AnimationPriority.NORMAL
            else -> AnimationPriority.LOW
        }
        
        queueAnimation(
            AnimationQueueItem(
                animationType = animationType,
                duration = getAnimationDuration(animationType),
                priority = priority
            )
        )
        
        _controllerState.value = _controllerState.value.copy(
            lastReaction = trigger,
            lastReactionTime = System.currentTimeMillis()
        )
    }
    
    // 执行下一个动画
    private suspend fun executeNextAnimation() {
        Log.d("animation Controller", "current animations waiting: ${getQueueInfo()}")
        val queue = _controllerState.value.animationQueue
        if (queue.isEmpty()) {
            // 队列为空，回到默认状态
            _controllerState.value = _controllerState.value.copy(
                isPlaying = false,
                currentAnimation = RiveAnimationType.Idle
            )
            _currentAnimationType.value = RiveAnimationType.Idle
            return
        }
        
        val nextItem = queue.first()
        val remainingQueue = queue.drop(1)
        
        _controllerState.value = _controllerState.value.copy(
            currentAnimation = nextItem.animationType,
            animationQueue = remainingQueue,
            isPlaying = true
        )
        
        // 更新动画状态
        _currentAnimationType.value = nextItem.animationType
        
        // 等待动画完成
        delay(nextItem.duration)
        
        // 继续执行下一个动画
        executeNextAnimation()
    }
    
    // 映射触发器到动画类型
    private fun mapTriggerToAnimation(trigger: ReactionTrigger): RiveAnimationType {
        return when (trigger) {
            ReactionTrigger.VoiceInteraction -> RiveAnimationType.Success
            ReactionTrigger.TouchInteraction -> RiveAnimationType.Success
            ReactionTrigger.FaceDetected -> RiveAnimationType.Success
            ReactionTrigger.Success -> RiveAnimationType.Success
            ReactionTrigger.Error -> RiveAnimationType.Fail
            ReactionTrigger.Greeting -> RiveAnimationType.HandsUp
            ReactionTrigger.Farewell -> RiveAnimationType.HandsDown
            ReactionTrigger.ChassisMovement -> RiveAnimationType.HandsDown
            ReactionTrigger.EnvironmentChange -> RiveAnimationType.Idle
        }
    }
    
    // 获取动画持续时间
    private fun getAnimationDuration(animationType: RiveAnimationType): Long {
        return when (animationType) {
            RiveAnimationType.Success -> 3000L
            RiveAnimationType.Fail -> 2500L
            RiveAnimationType.HandsUp -> 2000L
            RiveAnimationType.HandsDown -> 2000L
            RiveAnimationType.Idle -> 1000L
        }
    }
    
    // 清空动画队列
    fun clearQueue() {
        _controllerState.value = _controllerState.value.copy(
            animationQueue = emptyList()
        )
    }
    
    // 强制停止当前动画
    fun stopCurrentAnimation() {
        _controllerState.value = _controllerState.value.copy(
            isPlaying = false,
            currentAnimation = RiveAnimationType.Idle
        )
        _currentAnimationType.value = RiveAnimationType.Idle
    }
    
    // 获取队列状态信息
    fun getQueueInfo(): String {
        val queue = _controllerState.value.animationQueue
        val current = _controllerState.value.currentAnimation
        return "当前: $current, 队列: ${queue.size}个动画等待"
    }
} 