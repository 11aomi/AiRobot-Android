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
    Scared,
    Sleepy,
    Shy,
    SadNew,
    Repair,
    Satisfied,
    Panic,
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
    
    // 添加一个暂停标志，用于在页面退出时停止所有动画操作
    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()
    
    init {
        Log.d("🔵 RiveController", "===== ViewModel 初始化 =====")
        // 监听表情管理器的状态变化
        viewModelScope.launch {
            try {
                Log.d("🔵 RiveController", "开始监听表情变化")
                emotionManager.currentEmotion
                    .collect { emotion ->
                        Log.d("🔵 RiveController", "收到表情变化: ${emotion.displayName}")
                        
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
            } catch (e: kotlinx.coroutines.CancellationException) {
                Log.d("🔵 RiveController", "表情监听协程被取消（正常）")
                throw e
            } catch (e: Exception) {
                Log.e("🔵 RiveController", "表情监听出错: ${e.message}", e)
            }
        }
    }
    
    override fun onCleared() {
        Log.w("🔴 RiveController", "===== ViewModel onCleared 开始 =====")
        Log.w("🔴 RiveController", "当前动画队列长度: ${_controllerState.value.animationQueue.size}")
        Log.w("🔴 RiveController", "当前是否播放中: ${_controllerState.value.isPlaying}")
        
        // 先清空动画队列和状态，阻止新的操作
        _controllerState.value = _controllerState.value.copy(
            animationQueue = emptyList(),
            isPlaying = false,
            currentAnimation = RiveAnimationType.Blink
        )
        _currentAnimationType.value = RiveAnimationType.Blink
        Log.w("🔴 RiveController", "已清空队列和状态")
        
        // 然后才调用 super.onCleared() 取消所有协程
        // 这样可以确保正在运行的协程看到空队列，快速退出
        super.onCleared()
        
        Log.w("🔴 RiveController", "===== ViewModel onCleared 完成 =====")
    }
    
    // 添加动画到队列
    fun queueAnimation(item: AnimationQueueItem) {
        viewModelScope.launch {
            // 如果已暂停，直接返回
            if (_isPaused.value) {
                Log.w("🟢 queueAnimation", "控制器已暂停，忽略动画: ${item.animationType}")
                return@launch
            }
            
            Log.d("🟢 queueAnimation", ">>>>>>> ${item.animationType}, priority: ${item.priority}")
            Log.d("🟢 queueAnimation", "当前队列长度: ${_controllerState.value.animationQueue.size}, 是否播放中: ${_controllerState.value.isPlaying}")
            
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
    
    // 执行下一个动画（使用循环代替递归，避免栈溢出）
    private suspend fun executeNextAnimation() {
        Log.d("🟡 executeAnimation", "===== 开始执行动画循环 =====")
        var loopCount = 0
        
        try {
            while (true) {
                loopCount++
                
                // 如果已暂停，立即退出
                if (_isPaused.value) {
                    Log.w("🟡 executeAnimation", "控制器已暂停，退出动画循环（循环了 $loopCount 次）")
                    _controllerState.value = _controllerState.value.copy(
                        isPlaying = false,
                        currentAnimation = RiveAnimationType.Blink
                    )
                    _currentAnimationType.value = RiveAnimationType.Blink
                    break
                }
                
                Log.d("🟡 executeAnimation", "循环第 $loopCount 次, 队列信息: ${getQueueInfo()}")
                
                val queue = _controllerState.value.animationQueue
                
                if (queue.isEmpty()) {
                    // 队列为空，回到默认状态
                    Log.d("🟡 executeAnimation", "队列为空，准备退出循环")
                    _controllerState.value = _controllerState.value.copy(
                        isPlaying = false,
                        currentAnimation = RiveAnimationType.Blink
                    )
                    _currentAnimationType.value = RiveAnimationType.Blink
                    Log.d("🟡 executeAnimation", "===== 动画循环正常结束，共执行 $loopCount 次 =====")
                    break
                }
                
                val nextItem = queue.first()
                val remainingQueue = queue.drop(1)
                
                Log.d("🟡 executeAnimation", "准备播放动画: ${nextItem.animationType}, 持续时间: ${nextItem.duration}ms")
                
                _controllerState.value = _controllerState.value.copy(
                    currentAnimation = nextItem.animationType,
                    animationQueue = remainingQueue,
                    isPlaying = true
                )
                
                // 更新动画状态
                _currentAnimationType.value = nextItem.animationType
                
                // 限制动画持续时间，防止过长等待
                val safeDuration = kotlin.math.min(nextItem.duration, 2000L)
                
                Log.d("🟡 executeAnimation", "开始 delay ${safeDuration}ms...")
                
                // 🔧 关键修复：将长 delay 拆分成多个短 delay，每次检查暂停状态
                // 这样可以快速响应 pause() 调用，最坏情况 50ms 内退出
                val checkInterval = 50L  // 每 50ms 检查一次
                var elapsed = 0L
                
                while (elapsed < safeDuration) {
                    // 每次循环都检查是否暂停
                    if (_isPaused.value) {
                        Log.w("🟡 executeAnimation", "⏸️ delay 中检测到暂停，提前退出（已等待 ${elapsed}ms）")
                        break
                    }
                    
                    val remainingTime = safeDuration - elapsed
                    val delayTime = kotlin.math.min(checkInterval, remainingTime)
                    
                    try {
                        delay(delayTime)
                        elapsed += delayTime
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        Log.w("🟡 executeAnimation", "⏸️ delay 被取消（已等待 ${elapsed}ms）")
                        throw e
                    }
                }
                
                Log.d("🟡 executeAnimation", "delay 完成，继续下一个动画（总时长 ${elapsed}ms）")
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            // 协程被取消（页面退出等），这是正常情况
            Log.w("🟡 executeAnimation", "===== 动画循环被取消（协程取消）- 循环了 $loopCount 次 =====")
            Log.w("🟡 executeAnimation", "取消时队列剩余: ${_controllerState.value.animationQueue.size} 个动画")
            // 重新抛出异常，让协程框架正确处理取消
            throw e
        } catch (e: Exception) {
            // 其他真正的错误
            Log.e("🟡 executeAnimation", "===== 动画执行出现异常 =====", e)
            Log.e("🟡 executeAnimation", "异常类型: ${e.javaClass.simpleName}")
            Log.e("🟡 executeAnimation", "异常信息: ${e.message}")
            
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
            EmotionType.SCARED -> RiveAnimationType.Surprise // 暂时使用 Surprise 替代
            EmotionType.SLEEPY -> RiveAnimationType.Blink // 暂时使用 Blink 替代
            EmotionType.SHY -> RiveAnimationType.Sad // 暂时使用 Sad 替代
            EmotionType.SAD_NEW -> RiveAnimationType.Sad
            EmotionType.REPAIR -> RiveAnimationType.Repair
            EmotionType.SATISFIED -> RiveAnimationType.Satisfied
            EmotionType.PANIC -> RiveAnimationType.Panic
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
            EmotionType.SCARED -> 2000L       // 害怕2秒
            EmotionType.SLEEPY -> 3500L       // 困倦3.5秒
            EmotionType.SHY -> 2500L          // 害羞2.5秒
            EmotionType.SAD_NEW -> 3000L      // 悲伤3秒
            EmotionType.REPAIR -> 4000L       // 修复4秒
            EmotionType.SATISFIED -> 2000L    // 满意2秒
            EmotionType.PANIC -> 1500L        // 恐慌1.5秒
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
    
    /**
     * 暂停动画控制器
     * 用于在页面退出时停止所有动画操作
     */
    fun pause() {
        Log.w("⏸️ RiveController", "===== 暂停动画控制器 =====")
        _isPaused.value = true
        
        // 清空队列和停止播放
        _controllerState.value = _controllerState.value.copy(
            animationQueue = emptyList(),
            isPlaying = false
        )
        
        Log.w("⏸️ RiveController", "===== 动画控制器已暂停 =====")
    }
    
    /**
     * 恢复动画控制器
     * 用于在页面返回时重新启动动画
     */
    fun resume() {
        Log.d("▶️ RiveController", "===== 恢复动画控制器 =====")
        _isPaused.value = false
        
        // 重置到默认状态
        _currentAnimationType.value = RiveAnimationType.Blink
        _controllerState.value = _controllerState.value.copy(
            currentAnimation = RiveAnimationType.Blink
        )
        
        Log.d("▶️ RiveController", "===== 动画控制器已恢复 =====")
    }
} 