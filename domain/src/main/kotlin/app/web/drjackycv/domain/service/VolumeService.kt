package app.web.drjackycv.domain.service

import app.web.drjackycv.domain.emotion.EmotionManager
import app.web.drjackycv.domain.emotion.FunctionalEmotionAnalyzer
import app.web.drjackycv.domain.emotion.VolumeAction
import app.web.drjackycv.domain.emotion.EmotionType
import kotlinx.coroutines.delay
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 音量控制服务接口
 * 提供音量调节和相关功能
 */
interface VolumeService {
    /**
     * 增大音量
     * @param step 增大步长(0-1)
     * @return 操作结果
     */
    suspend fun volumeUp(step: Float = 0.1f): String
    
    /**
     * 减小音量
     * @param step 减小步长(0-1)
     * @return 操作结果
     */
    suspend fun volumeDown(step: Float = 0.1f): String
    
    /**
     * 设置音量到指定级别
     * @param level 音量级别(0-1)
     * @return 操作结果
     */
    suspend fun setVolume(level: Float): String
    
    /**
     * 静音
     * @return 操作结果
     */
    suspend fun mute(): String
    
    /**
     * 取消静音
     * @return 操作结果
     */
    suspend fun unmute(): String
    
    /**
     * 获取当前音量
     * @return 当前音量信息
     */
    suspend fun getCurrentVolume(): String
    
    /**
     * 解析音量控制命令并执行
     * @param command 语音命令
     * @return 处理结果
     */
    suspend fun processVolumeCommand(command: String): String
}

/**
 * 音量控制服务实现
 * 集成表情分析功能，为不同的音量操作提供相应的表情反馈
 */
@Singleton
class VolumeServiceImpl @Inject constructor(
    private val emotionManager: EmotionManager,
    private val functionalEmotionAnalyzer: FunctionalEmotionAnalyzer
) : VolumeService {
    
    companion object {
        private const val TAG = "VolumeService"
        private const val MIN_VOLUME = 0.0f
        private const val MAX_VOLUME = 1.0f
        private const val DEFAULT_STEP = 0.1f
    }
    
    // 模拟音量状态（实际项目中应该使用系统音量管理器）
    private var currentVolumeLevel = 0.7f
    private var isMuted = false
    private var volumeBeforeMute = 0.7f
    
    override suspend fun volumeUp(step: Float): String {
        return try {
            Timber.d("$TAG: 增大音量 - 步长: $step")
            
            // 分析并切换表情
            val emotion = functionalEmotionAnalyzer.analyzeVolumeControl(VolumeAction.VOLUME_UP)
            emotionManager.changeEmotion(emotion, "volume_up")
            
            // 计算新音量
            val newVolume = (currentVolumeLevel + step).coerceIn(MIN_VOLUME, MAX_VOLUME)
            val actualIncrease = newVolume - currentVolumeLevel
            
            currentVolumeLevel = newVolume
            isMuted = false // 调节音量时取消静音
            
            val response = when {
                actualIncrease > 0 -> {
                    val percentage = (currentVolumeLevel * 100).toInt()
                    "好的，音量已调高到${percentage}%"
                }
                currentVolumeLevel >= MAX_VOLUME -> {
                    "音量已达到最大值100%"
                }
                else -> {
                    val percentage = (currentVolumeLevel * 100).toInt()
                    "当前音量${percentage}%"
                }
            }
            
            Timber.d("$TAG: 音量调高完成 - $response")
            
            // 操作完成后保持满意表情
            delay(1500)
            emotionManager.changeEmotion(EmotionType.SATISFIED, "volume_adjusted")
            
            response
        } catch (e: Exception) {
            Timber.e(e, "$TAG: 增大音量失败")
            emotionManager.changeEmotion(EmotionType.PANIC, "volume_operation_failed")
            "抱歉，音量调节失败"
        }
    }
    
    override suspend fun volumeDown(step: Float): String {
        return try {
            Timber.d("$TAG: 减小音量 - 步长: $step")
            
            // 分析并切换表情
            val emotion = functionalEmotionAnalyzer.analyzeVolumeControl(VolumeAction.VOLUME_DOWN)
            emotionManager.changeEmotion(emotion, "volume_down")
            
            // 计算新音量
            val newVolume = (currentVolumeLevel - step).coerceIn(MIN_VOLUME, MAX_VOLUME)
            val actualDecrease = currentVolumeLevel - newVolume
            
            currentVolumeLevel = newVolume
            isMuted = false // 调节音量时取消静音
            
            val response = when {
                actualDecrease > 0 -> {
                    val percentage = (currentVolumeLevel * 100).toInt()
                    "好的，音量已调低到${percentage}%"
                }
                currentVolumeLevel <= MIN_VOLUME -> {
                    "音量已达到最小值0%"
                }
                else -> {
                    val percentage = (currentVolumeLevel * 100).toInt()
                    "当前音量${percentage}%"
                }
            }
            
            Timber.d("$TAG: 音量调低完成 - $response")
            
            // 操作完成后保持满意表情
            delay(1500)
            emotionManager.changeEmotion(EmotionType.SATISFIED, "volume_adjusted")
            
            response
        } catch (e: Exception) {
            Timber.e(e, "$TAG: 减小音量失败")
            emotionManager.changeEmotion(EmotionType.PANIC, "volume_operation_failed")
            "抱歉，音量调节失败"
        }
    }
    
    override suspend fun setVolume(level: Float): String {
        return try {
            Timber.d("$TAG: 设置音量 - 级别: $level")
            
            // 分析并切换表情
            val emotion = functionalEmotionAnalyzer.analyzeVolumeControl(VolumeAction.SET_VOLUME)
            emotionManager.changeEmotion(emotion, "volume_set")
            
            val validLevel = level.coerceIn(MIN_VOLUME, MAX_VOLUME)
            currentVolumeLevel = validLevel
            isMuted = false // 设置音量时取消静音
            
            val percentage = (currentVolumeLevel * 100).toInt()
            val response = "好的，音量已设置为${percentage}%"
            
            Timber.d("$TAG: 音量设置完成 - $response")
            
            // 操作完成后保持满意表情
            delay(1500)
            emotionManager.changeEmotion(EmotionType.SATISFIED, "volume_set_success")
            
            response
        } catch (e: Exception) {
            Timber.e(e, "$TAG: 设置音量失败")
            emotionManager.changeEmotion(EmotionType.PANIC, "volume_operation_failed")
            "抱歉，音量设置失败"
        }
    }
    
    override suspend fun mute(): String {
        return try {
            Timber.d("$TAG: 静音操作")
            
            // 分析并切换表情
            val emotion = functionalEmotionAnalyzer.analyzeVolumeControl(VolumeAction.MUTE)
            emotionManager.changeEmotion(emotion, "volume_mute")
            
            if (!isMuted) {
                volumeBeforeMute = currentVolumeLevel
                isMuted = true
                
                val response = "好的，已静音"
                
                Timber.d("$TAG: 静音操作完成 - $response")
                
                // 静音后保持悲伤表情更长时间
                delay(2500)
                emotionManager.changeEmotion(EmotionType.BLINK, "mute_completed")
                
                response
            } else {
                "当前已经是静音状态"
            }
        } catch (e: Exception) {
            Timber.e(e, "$TAG: 静音操作失败")
            emotionManager.changeEmotion(EmotionType.PANIC, "volume_operation_failed")
            "抱歉，静音操作失败"
        }
    }
    
    override suspend fun unmute(): String {
        return try {
            Timber.d("$TAG: 取消静音操作")
            
            // 分析并切换表情
            val emotion = functionalEmotionAnalyzer.analyzeVolumeControl(VolumeAction.UNMUTE)
            emotionManager.changeEmotion(emotion, "volume_unmute")
            
            if (isMuted) {
                currentVolumeLevel = volumeBeforeMute
                isMuted = false
                
                val percentage = (currentVolumeLevel * 100).toInt()
                val response = "好的，已恢复声音，当前音量${percentage}%"
                
                Timber.d("$TAG: 取消静音完成 - $response")
                
                // 恢复声音后显示高兴表情
                delay(1500)
                emotionManager.changeEmotion(EmotionType.SATISFIED, "unmute_success")
                
                response
            } else {
                "当前不是静音状态"
            }
        } catch (e: Exception) {
            Timber.e(e, "$TAG: 取消静音失败")
            emotionManager.changeEmotion(EmotionType.PANIC, "volume_operation_failed")
            "抱歉，取消静音失败"
        }
    }
    
    override suspend fun getCurrentVolume(): String {
        return try {
            Timber.d("$TAG: 查询当前音量")
            
            // 查询音量时使用系统查询表情
            emotionManager.changeEmotion(EmotionType.LOOK_LEFT, "volume_query")
            
            val response = if (isMuted) {
                "当前处于静音状态"
            } else {
                val percentage = (currentVolumeLevel * 100).toInt()
                "当前音量为${percentage}%"
            }
            
            Timber.d("$TAG: 音量查询完成 - $response")
            
            delay(1500)
            emotionManager.changeEmotion(EmotionType.SATISFIED, "volume_query_success")
            
            response
        } catch (e: Exception) {
            Timber.e(e, "$TAG: 查询音量失败")
            emotionManager.changeEmotion(EmotionType.PANIC, "volume_query_failed")
            "抱歉，音量查询失败"
        }
    }
    
    override suspend fun processVolumeCommand(command: String): String {
        val lowerCommand = command.lowercase().trim()
        
        return when {
            // 音量调高命令
            (lowerCommand.contains("音量") && (lowerCommand.contains("大") || lowerCommand.contains("高"))) ||
            lowerCommand.contains("声音大") || lowerCommand.contains("大声点") -> {
                val step = extractVolumeStep(lowerCommand)
                volumeUp(step)
            }
            
            // 音量调低命令
            (lowerCommand.contains("音量") && (lowerCommand.contains("小") || lowerCommand.contains("低"))) ||
            lowerCommand.contains("声音小") || lowerCommand.contains("小声点") -> {
                val step = extractVolumeStep(lowerCommand)
                volumeDown(step)
            }
            
            // 设置具体音量命令
            lowerCommand.contains("音量") && (lowerCommand.contains("设置为") || lowerCommand.contains("调到")) -> {
                val level = extractVolumeLevel(lowerCommand)
                setVolume(level)
            }
            
            // 静音命令
            lowerCommand.contains("静音") || lowerCommand.contains("关声音") || lowerCommand.contains("闭嘴") -> {
                mute()
            }
            
            // 取消静音命令
            lowerCommand.contains("取消静音") || lowerCommand.contains("恢复声音") || 
            lowerCommand.contains("开声音") || lowerCommand.contains("打开声音") -> {
                unmute()
            }
            
            // 查询音量命令
            lowerCommand.contains("音量多少") || lowerCommand.contains("当前音量") || 
            lowerCommand.contains("音量是多少") -> {
                getCurrentVolume()
            }
            
            else -> {
                // 不是音量控制命令
                Timber.d("$TAG: 不是音量控制命令: $command")
                ""
            }
        }
    }
    
    /**
     * 从命令中提取音量调节步长
     */
    private fun extractVolumeStep(command: String): Float {
        return when {
            command.contains("一点点") || command.contains("稍微") -> 0.05f
            command.contains("一点") || command.contains("少") -> 0.1f
            command.contains("很多") || command.contains("大幅") -> 0.3f
            else -> DEFAULT_STEP
        }
    }
    
    /**
     * 从命令中提取音量级别
     */
    private fun extractVolumeLevel(command: String): Float {
        // 查找百分比数字
        val percentageRegex = """(\d{1,3})%""".toRegex()
        val percentageMatch = percentageRegex.find(command)
        if (percentageMatch != null) {
            val percentage = percentageMatch.groupValues[1].toIntOrNull()
            if (percentage != null) {
                return (percentage / 100.0f).coerceIn(MIN_VOLUME, MAX_VOLUME)
            }
        }
        
        // 查找普通数字
        val numberRegex = """(\d{1,3})""".toRegex()
        val numberMatch = numberRegex.find(command)
        if (numberMatch != null) {
            val number = numberMatch.groupValues[1].toIntOrNull()
            if (number != null) {
                return when {
                    number <= 10 -> number / 10.0f  // 1-10 转换为 0.1-1.0
                    number <= 100 -> number / 100.0f  // 1-100 转换为 0.01-1.0
                    else -> MAX_VOLUME
                }
            }
        }
        
        // 查找描述性词汇
        return when {
            command.contains("最大") || command.contains("最高") -> MAX_VOLUME
            command.contains("最小") || command.contains("最低") -> MIN_VOLUME
            command.contains("中等") || command.contains("一半") -> 0.5f
            else -> 0.5f // 默认中等音量
        }
    }
    
    /**
     * 获取当前音量状态（用于调试）
     */
    fun getVolumeStatus(): VolumeStatus {
        return VolumeStatus(
            level = currentVolumeLevel,
            isMuted = isMuted,
            volumeBeforeMute = volumeBeforeMute
        )
    }
}

/**
 * 音量状态数据类
 */
data class VolumeStatus(
    val level: Float,
    val isMuted: Boolean,
    val volumeBeforeMute: Float
) 