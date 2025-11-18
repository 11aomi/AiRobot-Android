package app.web.drjackycv.domain.service

import app.web.drjackycv.domain.emotion.EmotionManager
import app.web.drjackycv.domain.emotion.FunctionalEmotionAnalyzer
import app.web.drjackycv.domain.emotion.TimeQueryType
import app.web.drjackycv.domain.emotion.EmotionType
import kotlinx.coroutines.delay
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 时间服务接口
 * 提供时间查询和相关功能
 */
interface TimeService {
    /**
     * 报告当前时间
     * @return 时间报告文本
     */
    suspend fun reportCurrentTime(): String
    
    /**
     * 报告当前日期
     * @return 日期报告文本
     */
    suspend fun reportCurrentDate(): String
    
    /**
     * 设置闹钟提醒
     * @param time 闹钟时间
     * @param message 提醒消息
     * @return 设置结果
     */
    suspend fun setAlarm(time: String, message: String = ""): String
    
    /**
     * 解析时间查询命令并执行
     * @param command 语音命令
     * @return 处理结果
     */
    suspend fun processTimeCommand(command: String): String
}

/**
 * 时间服务实现
 * 集成表情分析功能，为不同的时间查询提供相应的表情反馈
 */
@Singleton
class TimeServiceImpl @Inject constructor(
    private val emotionManager: EmotionManager,
    private val functionalEmotionAnalyzer: FunctionalEmotionAnalyzer
) : TimeService {
    
    companion object {
        private const val TAG = "TimeService"
    }
    
    override suspend fun reportCurrentTime(): String {
        return try {
            Timber.d("$TAG: 开始时间查询")
            
            // 切换到查看时钟表情
            val emotion = functionalEmotionAnalyzer.analyzeTimeQuery(TimeQueryType.CURRENT_TIME)
            emotionManager.changeEmotion(emotion, "time_query")
            
            // 获取当前时间
            val currentTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            val response = "现在时间是 $currentTime"
            
            Timber.d("$TAG: 时间查询完成 - $response")
            
            // 播报完成后切换到满意表情
            delay(2000)
            emotionManager.changeEmotion(EmotionType.SATISFIED, "time_reported")
            
            response
        } catch (e: Exception) {
            Timber.e(e, "$TAG: 时间查询失败")
            // 查询失败，切换到错误表情
            emotionManager.changeEmotion(EmotionType.PANIC, "time_query_failed")
            "抱歉，获取时间失败"
        }
    }
    
    override suspend fun reportCurrentDate(): String {
        return try {
            Timber.d("$TAG: 开始日期查询")
            
            // 切换到查看日历表情
            val emotion = functionalEmotionAnalyzer.analyzeTimeQuery(TimeQueryType.CURRENT_DATE)
            emotionManager.changeEmotion(emotion, "date_query")
            
            // 获取当前日期
            val dateFormat = SimpleDateFormat("yyyy年MM月dd日 EEEE", Locale.CHINESE)
            val currentDate = dateFormat.format(Date())
            val response = "今天是 $currentDate"
            
            Timber.d("$TAG: 日期查询完成 - $response")
            
            // 播报完成后切换到满意表情
            delay(2000)
            emotionManager.changeEmotion(EmotionType.SATISFIED, "date_reported")
            
            response
        } catch (e: Exception) {
            Timber.e(e, "$TAG: 日期查询失败")
            // 查询失败，切换到错误表情
            emotionManager.changeEmotion(EmotionType.PANIC, "date_query_failed")
            "抱歉，获取日期失败"
        }
    }
    
    override suspend fun setAlarm(time: String, message: String): String {
        return try {
            Timber.d("$TAG: 设置闹钟 - 时间: $time, 消息: $message")
            
            // 切换到设置成功表情
            val emotion = functionalEmotionAnalyzer.analyzeTimeQuery(TimeQueryType.SET_ALARM)
            emotionManager.changeEmotion(emotion, "alarm_setting")
            
            // 这里可以实现具体的闹钟设置逻辑
            // 目前仅作为示例返回设置成功消息
            val response = if (message.isNotEmpty()) {
                "好的，我已经为您设置了${time}的提醒：$message"
            } else {
                "好的，我已经为您设置了${time}的闹钟"
            }
            
            Timber.d("$TAG: 闹钟设置完成 - $response")
            
            // 设置完成后保持满意表情
            delay(1000)
            emotionManager.changeEmotion(EmotionType.SATISFIED, "alarm_set_success")
            
            response
        } catch (e: Exception) {
            Timber.e(e, "$TAG: 设置闹钟失败")
            // 设置失败，切换到遗憾表情
            emotionManager.changeEmotion(EmotionType.SAD_NEW, "alarm_set_failed")
            "抱歉，设置闹钟失败"
        }
    }
    
    override suspend fun processTimeCommand(command: String): String {
        val lowerCommand = command.lowercase().trim()
        
        return when {
            // 时间查询命令
            lowerCommand.contains("几点") || lowerCommand.contains("时间") || 
            lowerCommand.contains("现在时间") || lowerCommand.contains("当前时间") -> {
                reportCurrentTime()
            }
            
            // 日期查询命令
            lowerCommand.contains("几号") || lowerCommand.contains("日期") || 
            lowerCommand.contains("今天") || lowerCommand.contains("现在日期") -> {
                reportCurrentDate()
            }
            
            // 闹钟设置命令
            lowerCommand.contains("闹钟") || lowerCommand.contains("提醒") || 
            lowerCommand.contains("定时") -> {
                // 简单的闹钟设置，可以扩展为更复杂的时间解析
                val time = extractTimeFromCommand(lowerCommand)
                val message = extractMessageFromCommand(lowerCommand)
                setAlarm(time, message)
            }
            
            // 其他时间相关查询
            lowerCommand.contains("星期") || lowerCommand.contains("周") -> {
                try {
                    val emotion = functionalEmotionAnalyzer.analyzeTimeQuery(TimeQueryType.CURRENT_DATE)
                    emotionManager.changeEmotion(emotion, "week_query")
                    
                    val weekFormat = SimpleDateFormat("EEEE", Locale.CHINESE)
                    val currentWeek = weekFormat.format(Date())
                    val response = "今天是$currentWeek"
                    
                    delay(1500)
                    emotionManager.changeEmotion(EmotionType.SATISFIED, "week_reported")
                    
                    response
                } catch (e: Exception) {
                    emotionManager.changeEmotion(EmotionType.PANIC, "week_query_failed")
                    "抱歉，获取星期信息失败"
                }
            }
            
            else -> {
                // 不是时间相关命令，返回null让其他服务处理
                Timber.d("$TAG: 不是时间相关命令: $command")
                ""
            }
        }
    }
    
    /**
     * 从命令中提取时间
     */
    private fun extractTimeFromCommand(command: String): String {
        // 简单的时间提取，可以扩展为更复杂的自然语言处理
        val timeRegex = """(\d{1,2}):(\d{2})""".toRegex()
        val match = timeRegex.find(command)
        return if (match != null) {
            "${match.groupValues[1]}:${match.groupValues[2]}"
        } else {
            // 如果没有找到具体时间，返回默认时间
            "30分钟后"
        }
    }
    
    /**
     * 从命令中提取提醒消息
     */
    private fun extractMessageFromCommand(command: String): String {
        // 简单的消息提取，可以扩展为更复杂的自然语言处理
        return when {
            command.contains("吃饭") -> "吃饭时间到了"
            command.contains("喝水") -> "该喝水了"
            command.contains("休息") -> "休息时间到了"
            command.contains("工作") -> "工作时间到了"
            command.contains("睡觉") -> "该睡觉了"
            else -> "时间到了"
        }
    }
    
    /**
     * 获取详细的时间信息
     */
    suspend fun getDetailedTimeInfo(): String {
        return try {
            val emotion = functionalEmotionAnalyzer.analyzeTimeQuery(TimeQueryType.CURRENT_TIME)
            emotionManager.changeEmotion(emotion, "detailed_time_query")
            
            val now = Date()
            val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
            val dateFormat = SimpleDateFormat("yyyy年MM月dd日", Locale.CHINESE)
            val weekFormat = SimpleDateFormat("EEEE", Locale.CHINESE)
            
            val response = buildString {
                append("现在时间是 ")
                append(timeFormat.format(now))
                append("，")
                append(dateFormat.format(now))
                append("，")
                append(weekFormat.format(now))
            }
            
            delay(2000)
            emotionManager.changeEmotion(EmotionType.SATISFIED, "detailed_time_reported")
            
            response
        } catch (e: Exception) {
            Timber.e(e, "$TAG: 获取详细时间信息失败")
            emotionManager.changeEmotion(EmotionType.PANIC, "detailed_time_query_failed")
            "抱歉，获取时间信息失败"
        }
    }
} 