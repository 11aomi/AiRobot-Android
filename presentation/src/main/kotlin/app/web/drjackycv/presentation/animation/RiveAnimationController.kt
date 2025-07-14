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
import app.web.drjackycv.domain.emotion.EmotionManager
import app.web.drjackycv.domain.emotion.EmotionType

// Rive动画类型（基于ExampleAnimation）
sealed class RiveAnimationType {
    object Blink : RiveAnimationType()
    object LookLeft : RiveAnimationType()
    object LookRight : RiveAnimationType()
    object Satisfied : RiveAnimationType()
    object Panic : RiveAnimationType()
    object Sad : RiveAnimationType()
    object Repair : RiveAnimationType()
    object Surprise : RiveAnimationType() // 惊喜表情
}

// 动画状态
enum class RiveAnimationState {
    Blink,
    LookLeft,
    LookRight,
    Satisfied,
    Panic,
    Sad,
    Repair,
    Unknown
}

// 动画队列项
data class AnimationQueueItem(
    val animationType: RiveAnimationType,
    val duration: Long = 5000L, // 动画持续时间（毫秒）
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
    val currentAnimation: RiveAnimationType = RiveAnimationType.Blink,
    val animationQueue: List<AnimationQueueItem> = emptyList(),
    val isPlaying: Boolean = false,
    val lastReaction: ReactionTrigger? = null,
    val lastReactionTime: Long = 0L
)

// 状态数据类，用于MainPageViewModel
data class RiveAnimationControllerState(
    val currentAnimation: RiveAnimationType = RiveAnimationType.Blink,
    val queueLength: Int = 0,
    val isPlaying: Boolean = false,
    val lastTrigger: ReactionTrigger? = null
)

@HiltViewModel
class RiveAnimationController @Inject constructor(
    private val emotionManager: EmotionManager
) : ViewModel() {
    
    private val _controllerState = MutableStateFlow(AnimationControllerState())
    val controllerState: StateFlow<AnimationControllerState> = _controllerState.asStateFlow()
    
    // 当前动画类型的状态（用于ExampleAnimation）
    private val _currentAnimationType = mutableStateOf<RiveAnimationType>(RiveAnimationType.Blink)
    val currentAnimationType: State<RiveAnimationType> = _currentAnimationType
    
    init {
        // 监听表情管理器的状态变化
        viewModelScope.launch {
            emotionManager.currentEmotion
                .collect { emotion ->
                    Log.d("RiveAnimationController", "收到表情变化: ${emotion.displayName}")
                    
                    // 将EmotionType转换为RiveAnimationType
                    val riveAnimationType = mapEmotionTypeToRiveAnimationType(emotion)
                    
                    // 立即执行表情切换
                    queueAnimation(
                        AnimationQueueItem(
                            animationType = riveAnimationType,
                            duration = getEmotionDuration(emotion),
                            priority = AnimationPriority.HIGH
                        )
                    )
                }
        }
    }
    
    // 添加动画到队列
    fun queueAnimation(item: AnimationQueueItem) {
        viewModelScope.launch {
            Log.d("queueAnimation", ">>>>>>> ${item.animationType}, priority: ${item.priority}")
            
            // 队列长度限制：最多保留5个动画，防止堆积过多动画导致ANR
            val maxQueueSize = 5
            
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
                    // 插入队列前端，限制队列长度
                    val currentQueue = _controllerState.value.animationQueue
                    val newQueue = (listOf(item) + currentQueue).take(maxQueueSize)
                    _controllerState.value = _controllerState.value.copy(animationQueue = newQueue)
                    if (!_controllerState.value.isPlaying) {
                        executeNextAnimation()
                    }
                }
                else -> {
                    // 添加到队列末尾，限制队列长度
                    val currentQueue = _controllerState.value.animationQueue
                    val newQueue = (currentQueue + item).takeLast(maxQueueSize)
                    _controllerState.value = _controllerState.value.copy(animationQueue = newQueue)
                    if (!_controllerState.value.isPlaying) {
                        executeNextAnimation()
                    }
                }
            }
            
            val queueSize = _controllerState.value.animationQueue.size
            Log.d("queueAnimation", "动画队列更新，当前队列长度: $queueSize")
            
            // 如果队列过长，输出警告并自动清理
            if (queueSize > 3) {
                Log.w("queueAnimation", "⚠️ 动画队列过长: $queueSize 个动画等待中")
                
                // 如果队列太长，只保留最新的3个动画
                if (queueSize > 4) {
                    val trimmedQueue = _controllerState.value.animationQueue.takeLast(3)
                    _controllerState.value = _controllerState.value.copy(
                        animationQueue = trimmedQueue
                    )
                    Log.w("queueAnimation", "🧹 已自动清理动画队列，保留最新的3个动画")
                }
            }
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
                currentAnimation = RiveAnimationType.Blink
            )
            _currentAnimationType.value = RiveAnimationType.Blink
            return
        }
        
        try {
            val nextItem = queue.first()
            val remainingQueue = queue.drop(1)
            
            _controllerState.value = _controllerState.value.copy(
                currentAnimation = nextItem.animationType,
                animationQueue = remainingQueue,
                isPlaying = true
            )
            
            // 更新动画状态
            _currentAnimationType.value = nextItem.animationType
            
            // 限制动画持续时间，防止过长等待
            val safeDuration = kotlin.math.min(nextItem.duration, 2000L)
            
            // 等待动画完成
            delay(safeDuration)
            
            // 继续执行下一个动画
            executeNextAnimation()
        } catch (e: Exception) {
            Log.e("animation Controller", "执行动画时出错: ${e.message}", e)
            
            // 发生错误时，重置状态
            _controllerState.value = _controllerState.value.copy(
                isPlaying = false,
                currentAnimation = RiveAnimationType.Blink,
                animationQueue = emptyList()
            )
            _currentAnimationType.value = RiveAnimationType.Blink
        }
    }
    
    // 映射触发器到动画类型
    private fun mapTriggerToAnimation(trigger: ReactionTrigger): RiveAnimationType {
        return when (trigger) {
            ReactionTrigger.VoiceInteraction -> RiveAnimationType.Satisfied
            ReactionTrigger.TouchInteraction -> RiveAnimationType.Satisfied
            ReactionTrigger.FaceDetected -> RiveAnimationType.Satisfied
            ReactionTrigger.Success -> RiveAnimationType.Satisfied
            ReactionTrigger.Error -> RiveAnimationType.Panic
            ReactionTrigger.Greeting -> RiveAnimationType.LookLeft
            ReactionTrigger.Farewell -> RiveAnimationType.LookRight
            ReactionTrigger.ChassisMovement -> RiveAnimationType.Repair
            ReactionTrigger.EnvironmentChange -> RiveAnimationType.Blink
        }
    }
    
    // 获取动画持续时间
    private fun getAnimationDuration(animationType: RiveAnimationType): Long {
        return when (animationType) {
            RiveAnimationType.Satisfied -> 2000L
            RiveAnimationType.Panic -> 1000L
            RiveAnimationType.LookLeft -> 3000L
            RiveAnimationType.LookRight -> 3000L
            RiveAnimationType.Blink -> 2000L
            RiveAnimationType.Sad -> 4500L
            RiveAnimationType.Repair -> 3000L
            RiveAnimationType.Surprise -> 2000L
            else -> 2000L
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
            currentAnimation = RiveAnimationType.Blink
        )
        _currentAnimationType.value = RiveAnimationType.Blink
    }
    
    // 获取队列状态信息
    fun getQueueInfo(): String {
        val queue = _controllerState.value.animationQueue
        val current = _controllerState.value.currentAnimation
        return "当前: $current, 队列: ${queue.size}个动画等待"
    }
    
    // ===== 表情管理相关方法 =====
    
    /**
     * 将EmotionType转换为RiveAnimationType
     */
    private fun mapEmotionTypeToRiveAnimationType(emotion: EmotionType): RiveAnimationType {
        return when (emotion) {
            EmotionType.BLINK -> RiveAnimationType.Blink
            EmotionType.LOOK_LEFT -> RiveAnimationType.LookLeft
            EmotionType.LOOK_RIGHT -> RiveAnimationType.LookRight
            EmotionType.SATISFIED -> RiveAnimationType.Satisfied
            EmotionType.PANIC -> RiveAnimationType.Panic
            EmotionType.SAD -> RiveAnimationType.Sad
            EmotionType.REPAIR -> RiveAnimationType.Repair
        }
    }
    
    /**
     * 获取表情持续时间
     */
    private fun getEmotionDuration(emotion: EmotionType): Long {
        return when (emotion) {
            EmotionType.BLINK -> 3000L        // 眨眼持续3秒
            EmotionType.LOOK_LEFT -> 2500L    // 向左看2.5秒
            EmotionType.LOOK_RIGHT -> 2500L   // 向右看2.5秒
            EmotionType.SATISFIED -> 2000L    // 满意2秒
            EmotionType.PANIC -> 1500L        // 恐慌1.5秒
            EmotionType.SAD -> 3000L          // 悲伤3秒
            EmotionType.REPAIR -> 4000L       // 修复4秒
        }
    }
    
    /**
     * 手动切换表情（提供给外部调用）
     */
    fun changeEmotion(emotion: EmotionType) {
        val riveAnimationType = mapEmotionTypeToRiveAnimationType(emotion)
        queueAnimation(
            AnimationQueueItem(
                animationType = riveAnimationType,
                duration = getEmotionDuration(emotion),
                priority = AnimationPriority.IMMEDIATE
            )
        )
        Log.d("RiveAnimationController", "手动切换表情: ${emotion.displayName}")
    }
} 