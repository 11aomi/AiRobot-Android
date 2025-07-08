package app.web.drjackycv.domain.service

import app.web.drjackycv.domain.emotion.EmotionManager
import app.web.drjackycv.domain.emotion.FunctionalEmotionAnalyzer
import app.web.drjackycv.domain.emotion.SystemQueryType
import app.web.drjackycv.domain.emotion.ErrorType
import app.web.drjackycv.domain.emotion.EmotionType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 系统监控服务接口
 * 提供系统状态监控和查询功能
 */
interface SystemMonitorService {
    /**
     * 获取电池状态
     * @return 电池状态信息
     */
    suspend fun getBatteryStatus(): String
    
    /**
     * 获取网络状态
     * @return 网络状态信息
     */
    suspend fun getNetworkStatus(): String
    
    /**
     * 获取天气信息
     * @return 天气信息
     */
    suspend fun getWeatherInfo(): String
    
    /**
     * 获取系统信息
     * @return 系统信息
     */
    suspend fun getSystemInfo(): String
    
    /**
     * 处理系统查询命令
     * @param command 语音命令
     * @return 处理结果
     */
    suspend fun processSystemQuery(command: String): String
    
    /**
     * 电池电量变化事件处理
     * @param batteryLevel 电量百分比(0-100)
     */
    suspend fun onBatteryLevelChanged(batteryLevel: Int)
    
    /**
     * 网络连接状态变化事件处理
     * @param isConnected 是否连接
     */
    suspend fun onNetworkConnectionChanged(isConnected: Boolean)
    
    /**
     * 系统错误事件处理
     * @param errorType 错误类型
     * @param errorMessage 错误消息
     */
    suspend fun onSystemError(errorType: ErrorType, errorMessage: String)
    
    /**
     * 获取系统状态流
     */
    val systemStatus: StateFlow<SystemStatus>
}

/**
 * 系统监控服务实现
 * 集成表情分析功能，为不同的系统状态提供相应的表情反馈
 */
@Singleton
class SystemMonitorServiceImpl @Inject constructor(
    private val emotionManager: EmotionManager,
    private val functionalEmotionAnalyzer: FunctionalEmotionAnalyzer
) : SystemMonitorService {
    
    companion object {
        private const val TAG = "SystemMonitorService"
        private const val LOW_BATTERY_THRESHOLD = 20
        private const val CRITICAL_BATTERY_THRESHOLD = 10
    }
    
    // 系统状态
    private val _systemStatus = MutableStateFlow(SystemStatus())
    override val systemStatus: StateFlow<SystemStatus> = _systemStatus.asStateFlow()
    
    override suspend fun getBatteryStatus(): String {
        return try {
            Timber.d("$TAG: 查询电池状态")
            
            // 分析并切换表情
            val emotion = functionalEmotionAnalyzer.analyzeSystemQuery(SystemQueryType.BATTERY_STATUS)
            emotionManager.changeEmotion(emotion, "battery_status_query")
            
            // 模拟获取电池状态（实际项目中应该从系统API获取）
            val currentStatus = _systemStatus.value
            val batteryLevel = currentStatus.batteryLevel
            val isCharging = currentStatus.isCharging
            
            val response = buildString {
                append("当前电量 ${batteryLevel}%")
                if (isCharging) {
                    append("，正在充电")
                }
                when {
                    batteryLevel <= CRITICAL_BATTERY_THRESHOLD -> append("，电量严重不足，请立即充电")
                    batteryLevel <= LOW_BATTERY_THRESHOLD -> append("，电量偏低，建议充电")
                    batteryLevel >= 90 -> append("，电量充足")
                }
            }
            
            Timber.d("$TAG: 电池状态查询完成 - $response")
            
            // 根据电量状态切换表情
            delay(1500)
            when {
                batteryLevel <= CRITICAL_BATTERY_THRESHOLD -> 
                    emotionManager.changeEmotion(EmotionType.PANIC, "battery_critical")
                batteryLevel <= LOW_BATTERY_THRESHOLD -> 
                    emotionManager.changeEmotion(EmotionType.PANIC, "battery_low")
                else -> 
                    emotionManager.changeEmotion(EmotionType.SATISFIED, "battery_status_ok")
            }
            
            response
        } catch (e: Exception) {
            Timber.e(e, "$TAG: 查询电池状态失败")
            emotionManager.changeEmotion(EmotionType.PANIC, "battery_query_failed")
            "抱歉，获取电池状态失败"
        }
    }
    
    override suspend fun getNetworkStatus(): String {
        return try {
            Timber.d("$TAG: 查询网络状态")
            
            // 分析并切换表情
            val emotion = functionalEmotionAnalyzer.analyzeSystemQuery(SystemQueryType.NETWORK_STATUS)
            emotionManager.changeEmotion(emotion, "network_status_query")
            
            // 模拟获取网络状态
            val currentStatus = _systemStatus.value
            val isNetworkConnected = currentStatus.isNetworkConnected
            val wifiSignalStrength = currentStatus.wifiSignalStrength
            
            val response = if (isNetworkConnected) {
                when {
                    wifiSignalStrength >= 80 -> "网络连接正常，信号强度很好"
                    wifiSignalStrength >= 60 -> "网络连接正常，信号强度良好"
                    wifiSignalStrength >= 40 -> "网络连接正常，信号强度一般"
                    else -> "网络连接正常，但信号较弱"
                }
            } else {
                "网络未连接，请检查网络设置"
            }
            
            Timber.d("$TAG: 网络状态查询完成 - $response")
            
            // 根据网络状态切换表情
            delay(1500)
            if (isNetworkConnected) {
                emotionManager.changeEmotion(EmotionType.SATISFIED, "network_status_ok")
            } else {
                emotionManager.changeEmotion(EmotionType.PANIC, "network_disconnected")
            }
            
            response
        } catch (e: Exception) {
            Timber.e(e, "$TAG: 查询网络状态失败")
            emotionManager.changeEmotion(EmotionType.PANIC, "network_query_failed")
            "抱歉，获取网络状态失败"
        }
    }
    
    override suspend fun getWeatherInfo(): String {
        return try {
            Timber.d("$TAG: 查询天气信息")
            
            // 分析并切换表情
            val emotion = functionalEmotionAnalyzer.analyzeSystemQuery(SystemQueryType.WEATHER_INFO)
            emotionManager.changeEmotion(emotion, "weather_info_query")
            
            // 模拟获取天气信息（实际项目中应该调用天气API）
            val weatherResponses = listOf(
                "今天天气晴朗，温度25度，适合出行",
                "今天多云，温度22度，空气质量良好",
                "今天有小雨，温度18度，记得带伞",
                "今天天气不错，温度适宜，湿度适中",
                "今天阳光明媚，温度27度，紫外线较强"
            )
            val response = weatherResponses.random()
            
            Timber.d("$TAG: 天气信息查询完成 - $response")
            
            delay(2000)
            emotionManager.changeEmotion(EmotionType.SATISFIED, "weather_info_provided")
            
            response
        } catch (e: Exception) {
            Timber.e(e, "$TAG: 查询天气信息失败")
            emotionManager.changeEmotion(EmotionType.PANIC, "weather_query_failed")
            "抱歉，获取天气信息失败"
        }
    }
    
    override suspend fun getSystemInfo(): String {
        return try {
            Timber.d("$TAG: 查询系统信息")
            
            // 分析并切换表情
            val emotion = functionalEmotionAnalyzer.analyzeSystemQuery(SystemQueryType.SYSTEM_INFO)
            emotionManager.changeEmotion(emotion, "system_info_query")
            
            // 模拟获取系统信息
            val currentStatus = _systemStatus.value
            val response = buildString {
                append("系统版本：Android ${currentStatus.androidVersion}")
                append("，设备型号：${currentStatus.deviceModel}")
                append("，运行时间：${formatUptime(currentStatus.uptime)}")
                append("，内存使用：${currentStatus.memoryUsage}%")
            }
            
            Timber.d("$TAG: 系统信息查询完成 - $response")
            
            delay(2000)
            emotionManager.changeEmotion(EmotionType.SATISFIED, "system_info_provided")
            
            response
        } catch (e: Exception) {
            Timber.e(e, "$TAG: 查询系统信息失败")
            emotionManager.changeEmotion(EmotionType.PANIC, "system_info_query_failed")
            "抱歉，获取系统信息失败"
        }
    }
    
    override suspend fun processSystemQuery(command: String): String {
        val lowerCommand = command.lowercase().trim()
        
        return when {
            // 电池状态查询
            lowerCommand.contains("电量") || lowerCommand.contains("电池") || 
            lowerCommand.contains("还能用多久") -> {
                getBatteryStatus()
            }
            
            // 网络状态查询
            lowerCommand.contains("网络") || lowerCommand.contains("连接") || 
            lowerCommand.contains("wifi") || lowerCommand.contains("网络状态") -> {
                getNetworkStatus()
            }
            
            // 天气信息查询
            lowerCommand.contains("天气") || lowerCommand.contains("温度") || 
            lowerCommand.contains("气温") -> {
                getWeatherInfo()
            }
            
            // 系统信息查询
            lowerCommand.contains("系统") || lowerCommand.contains("版本") || 
            lowerCommand.contains("设备信息") || lowerCommand.contains("配置") -> {
                getSystemInfo()
            }
            
            else -> {
                // 不是系统查询命令
                Timber.d("$TAG: 不是系统查询命令: $command")
                ""
            }
        }
    }
    
    override suspend fun onBatteryLevelChanged(batteryLevel: Int) {
        Timber.d("$TAG: 电池电量变化 - $batteryLevel%")
        
        // 更新系统状态
        _systemStatus.value = _systemStatus.value.copy(batteryLevel = batteryLevel)
        
        // 根据电量变化切换表情
        when {
            batteryLevel <= CRITICAL_BATTERY_THRESHOLD -> {
                // 电量极低，切换到恐慌表情
                val errorType = ErrorType.LOW_BATTERY
                val emotion = functionalEmotionAnalyzer.analyzeErrorScenario(errorType)
                emotionManager.changeEmotion(emotion, "battery_critical_$batteryLevel")
            }
            batteryLevel <= LOW_BATTERY_THRESHOLD -> {
                // 电量不足，切换到恐慌表情
                val errorType = ErrorType.LOW_BATTERY
                val emotion = functionalEmotionAnalyzer.analyzeErrorScenario(errorType)
                emotionManager.changeEmotion(emotion, "battery_low_$batteryLevel")
            }
            batteryLevel >= 80 -> {
                // 电量充足，切换到满意表情
                emotionManager.changeEmotion(EmotionType.SATISFIED, "battery_good_$batteryLevel")
            }
        }
    }
    
    override suspend fun onNetworkConnectionChanged(isConnected: Boolean) {
        Timber.d("$TAG: 网络连接状态变化 - ${if (isConnected) "已连接" else "已断开"}")
        
        // 更新系统状态
        _systemStatus.value = _systemStatus.value.copy(isNetworkConnected = isConnected)
        
        if (isConnected) {
            // 网络连接恢复，切换到满意表情
            emotionManager.changeEmotion(EmotionType.SATISFIED, "network_restored")
        } else {
            // 网络连接丢失，切换到恐慌表情
            val errorType = ErrorType.NETWORK_ERROR
            val emotion = functionalEmotionAnalyzer.analyzeErrorScenario(errorType)
            emotionManager.changeEmotion(emotion, "network_lost")
        }
    }
    
    override suspend fun onSystemError(errorType: ErrorType, errorMessage: String) {
        Timber.d("$TAG: 系统错误 - $errorType: $errorMessage")
        
        // 根据错误类型切换表情
        val emotion = functionalEmotionAnalyzer.analyzeErrorScenario(errorType)
        emotionManager.changeEmotion(emotion, "system_error_${errorType.name.lowercase()}")
    }
    
    /**
     * 格式化运行时间
     */
    private fun formatUptime(uptimeMs: Long): String {
        val seconds = uptimeMs / 1000
        val minutes = seconds / 60
        val hours = minutes / 60
        val days = hours / 24
        
        return when {
            days > 0 -> "${days}天${hours % 24}小时"
            hours > 0 -> "${hours}小时${minutes % 60}分钟"
            minutes > 0 -> "${minutes}分钟"
            else -> "${seconds}秒"
        }
    }
    
    /**
     * 模拟更新系统状态（用于测试）
     */
    fun updateSystemStatus(status: SystemStatus) {
        _systemStatus.value = status
    }
}

/**
 * 系统状态数据类
 */
data class SystemStatus(
    val batteryLevel: Int = 75, // 电池电量百分比
    val isCharging: Boolean = false, // 是否正在充电
    val isNetworkConnected: Boolean = true, // 网络是否连接
    val wifiSignalStrength: Int = 70, // WiFi信号强度(0-100)
    val androidVersion: String = "12", // Android版本
    val deviceModel: String = "AiRobot", // 设备型号
    val uptime: Long = System.currentTimeMillis(), // 运行时间
    val memoryUsage: Int = 45, // 内存使用百分比
    val temperature: Int = 25 // 设备温度(摄氏度)
) 