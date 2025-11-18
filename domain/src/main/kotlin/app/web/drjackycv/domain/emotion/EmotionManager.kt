package app.web.drjackycv.domain.emotion

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 表情管理器接口
 */
interface EmotionManager {
    val currentEmotion: StateFlow<EmotionType>
    val emotionHistory: StateFlow<List<EmotionChangeRecord>>
    
    suspend fun changeEmotion(emotion: EmotionType, reason: String = "manual")
    suspend fun changeEmotionWithDelay(emotion: EmotionType, delayMs: Long = 0L, reason: String = "delayed")
    suspend fun forceChangeEmotion(emotion: EmotionType, reason: String = "force")
    fun getCurrentEmotion(): EmotionType
    fun getEmotionHistory(): List<EmotionChangeRecord>
    fun clearHistory()
}

/**
 * 表情管理器实现
 */
@Singleton
class EmotionManagerImpl @Inject constructor() : EmotionManager {

    companion object {
        private const val TAG = "EmotionManager"
        private const val MAX_HISTORY_SIZE = 50
    }

    // 当前表情状态
    private val _currentEmotion = MutableStateFlow(EmotionType.BLINK)
    override val currentEmotion: StateFlow<EmotionType> = _currentEmotion.asStateFlow()

    // 表情变化历史
    private val _emotionHistory = MutableStateFlow<List<EmotionChangeRecord>>(emptyList())
    override val emotionHistory: StateFlow<List<EmotionChangeRecord>> = _emotionHistory.asStateFlow()

    /**
     * 切换表情
     */
    override suspend fun changeEmotion(emotion: EmotionType, reason: String) {
        val currentTime = System.currentTimeMillis()
        val previousEmotion = _currentEmotion.value
        
        // 检查是否为相同表情的重复设置
        if (previousEmotion == emotion) {
            Timber.d("$TAG: 重复设置相同表情 ${emotion.displayName} (原因: $reason) - 重新触发动画")
            
            // 即使是相同表情，也要重新触发动画以提供用户反馈
            // 通过临时切换到眨眼然后立即切换回目标表情来实现
            if (emotion != EmotionType.BLINK) {
                _currentEmotion.value = EmotionType.BLINK
                kotlinx.coroutines.delay(100) // 短暂延迟
            }
            
            // 强制更新到目标表情
            _currentEmotion.value = emotion
            
            // 记录重复设置的历史
            val changeRecord = EmotionChangeRecord(
                fromEmotion = previousEmotion,
                toEmotion = emotion,
                timestamp = currentTime,
                reason = "${reason}_repeat",
                duration = 0L
            )
            addToHistory(changeRecord)
            return
        }
        
        Timber.i("$TAG: 表情切换: ${previousEmotion.displayName} -> ${emotion.displayName} (原因: $reason)")
        
        // 更新当前表情
        _currentEmotion.value = emotion
        
        // 记录变化历史
        val changeRecord = EmotionChangeRecord(
            fromEmotion = previousEmotion,
            toEmotion = emotion,
            timestamp = currentTime,
            reason = reason,
            duration = 0L // 初始化，实际duration在下次切换时计算
        )
        
        addToHistory(changeRecord)
    }

    /**
     * 延迟切换表情
     */
    override suspend fun changeEmotionWithDelay(emotion: EmotionType, delayMs: Long, reason: String) {
        if (delayMs > 0) {
            kotlinx.coroutines.delay(delayMs)
        }
        changeEmotion(emotion, reason)
    }

    /**
     * 强制切换表情 - 即使是相同表情也会触发明显的动画反馈
     */
    override suspend fun forceChangeEmotion(emotion: EmotionType, reason: String) {
        val currentTime = System.currentTimeMillis()
        val previousEmotion = _currentEmotion.value
        
        Timber.i("$TAG: 强制表情切换: ${previousEmotion.displayName} -> ${emotion.displayName} (原因: $reason)")
        
        // 强制触发动画反馈，通过一个明显的表情序列
        if (previousEmotion == emotion) {
            // 先切换到一个对比明显的临时表情
            val tempEmotion = when (emotion) {
                EmotionType.SATISFIED -> EmotionType.BLINK
                EmotionType.LOOK_LEFT -> EmotionType.BLINK  
                EmotionType.LOOK_RIGHT -> EmotionType.BLINK
                EmotionType.SCARED -> EmotionType.BLINK
                EmotionType.SLEEPY -> EmotionType.BLINK
                EmotionType.SHY -> EmotionType.BLINK
                EmotionType.SAD_NEW -> EmotionType.BLINK
                EmotionType.REPAIR -> EmotionType.BLINK
                EmotionType.PANIC -> EmotionType.BLINK
                EmotionType.BLINK -> EmotionType.SATISFIED
            }
            
            _currentEmotion.value = tempEmotion
            kotlinx.coroutines.delay(200) // 稍长的延迟确保动画可见
        }
        
        // 切换到目标表情
        _currentEmotion.value = emotion
        
        // 记录强制切换的历史
        val changeRecord = EmotionChangeRecord(
            fromEmotion = previousEmotion,
            toEmotion = emotion,
            timestamp = currentTime,
            reason = "${reason}_forced",
            duration = 0L
        )
        
        addToHistory(changeRecord)
    }

    /**
     * 获取当前表情
     */
    override fun getCurrentEmotion(): EmotionType {
        return _currentEmotion.value
    }

    /**
     * 获取表情历史
     */
    override fun getEmotionHistory(): List<EmotionChangeRecord> {
        return _emotionHistory.value
    }

    /**
     * 清除历史记录
     */
    override fun clearHistory() {
        Timber.d("$TAG: 清除表情历史记录")
        _emotionHistory.value = emptyList()
    }

    /**
     * 添加到历史记录
     */
    private fun addToHistory(record: EmotionChangeRecord) {
        val currentHistory = _emotionHistory.value.toMutableList()
        
        // 更新上一条记录的持续时间
        if (currentHistory.isNotEmpty()) {
            val lastRecord = currentHistory.last()
            val updatedLastRecord = lastRecord.copy(
                duration = record.timestamp - lastRecord.timestamp
            )
            currentHistory[currentHistory.lastIndex] = updatedLastRecord
        }
        
        // 添加新记录
        currentHistory.add(record)
        
        // 限制历史记录大小
        if (currentHistory.size > MAX_HISTORY_SIZE) {
            currentHistory.removeAt(0)
        }
        
        _emotionHistory.value = currentHistory
    }
}

/**
 * 表情变化记录
 */
data class EmotionChangeRecord(
    val fromEmotion: EmotionType,
    val toEmotion: EmotionType,
    val timestamp: Long,
    val reason: String,
    val duration: Long // 该表情持续的时间（毫秒）
) {
    /**
     * 格式化显示
     */
    fun toDisplayString(): String {
        val durationSeconds = duration / 1000.0
        return "${fromEmotion.displayName} -> ${toEmotion.displayName} " +
                "(${reason}, 持续 ${String.format("%.1f", durationSeconds)}s)"
    }
}

/**
 * 表情转换器 - 负责与rivekit模块的ExampleAnimationType互转
 */
object EmotionConverter {
    
    /**
     * 将Domain层的EmotionType转换为rivekit的ExampleAnimationType
     * 注意：需要在调用处导入rivekit模块的类型
     */
    fun toRiveAnimationType(emotionType: EmotionType): String {
        return when (emotionType) {
            EmotionType.BLINK -> "Blink"
            EmotionType.LOOK_LEFT -> "LookLeft"
            EmotionType.LOOK_RIGHT -> "LookRight"
            EmotionType.SCARED -> "Scared"
            EmotionType.SLEEPY -> "Sleepy"
            EmotionType.SHY -> "Shy"
            EmotionType.SAD_NEW -> "SadNew"
            EmotionType.REPAIR -> "Repair"
            EmotionType.SATISFIED -> "Satisfied"
            EmotionType.PANIC -> "Panic"
        }
    }
    
    /**
     * 从rivekit的表情状态名称转换为Domain层的EmotionType
     */
    fun fromRiveAnimationType(riveTypeName: String): EmotionType? {
        return when (riveTypeName) {
            "Blink" -> EmotionType.BLINK
            "LookLeft" -> EmotionType.LOOK_LEFT
            "LookRight" -> EmotionType.LOOK_RIGHT
            "Scared" -> EmotionType.SCARED
            "Sleepy" -> EmotionType.SLEEPY
            "Shy" -> EmotionType.SHY
            "SadNew" -> EmotionType.SAD_NEW
            "Repair" -> EmotionType.REPAIR
            "Satisfied" -> EmotionType.SATISFIED
            "Panic" -> EmotionType.PANIC
            else -> null
        }
    }
}

/**
 * 表情切换策略
 */
enum class EmotionSwitchStrategy {
    IMMEDIATE,    // 立即切换
    SMOOTH,       // 平滑切换
    DELAYED       // 延迟切换
}

/**
 * 表情切换配置
 */
data class EmotionSwitchConfig(
    val strategy: EmotionSwitchStrategy = EmotionSwitchStrategy.IMMEDIATE,
    val delayMs: Long = 0L,
    val minimumDuration: Long = 1000L, // 表情最小持续时间
    val allowInterruption: Boolean = true // 是否允许中断当前表情
) 