package app.web.drjackycv.domain.emotion

import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

/**
 * 功能场景表情分析器
 * 根据具体的功能场景推荐合适的表情
 * 
 * 该分析器为不同功能模块提供智能的表情推荐：
 * - 小车控制：运动方向相关的表情
 * - 时间查询：查看时钟相关的表情  
 * - 音量控制：音量操作相关的表情
 * - 系统查询：系统检查相关的表情
 * - 错误场景：错误严重程度相关的表情
 */
@Singleton
class FunctionalEmotionAnalyzer @Inject constructor() {
    
    companion object {
        private const val TAG = "FunctionalEmotionAnalyzer"
    }
    
    /**
     * 分析小车控制功能的表情
     * 
     * @param command 原始语音命令
     * @param action 小车控制动作
     * @return 推荐的表情类型
     */
    fun analyzeVehicleControl(command: String, action: VehicleAction): EmotionType {
        Timber.d("$TAG: 分析小车控制表情 - 动作: ${action.displayName}, 命令: $command")
        
        return when (action) {
            // 运动控制 - 使用方向性表情观察路况
            VehicleAction.MOVE_FORWARD, VehicleAction.MOVE_BACKWARD -> {
                // 前进/后退时随机选择左右看，模拟观察路况
                if (Random.nextBoolean()) EmotionType.LOOK_LEFT else EmotionType.LOOK_RIGHT
            }
            VehicleAction.TURN_LEFT -> EmotionType.LOOK_LEFT // 左转时向左看
            VehicleAction.TURN_RIGHT -> EmotionType.LOOK_RIGHT // 右转时向右看
            VehicleAction.STOP -> EmotionType.SATISFIED // 停止成功显示满意
            
            // 设备控制
            VehicleAction.HEADLIGHT_ON -> EmotionType.SATISFIED // 开灯成功
            VehicleAction.HEADLIGHT_OFF -> EmotionType.BLINK // 关灯后返回默认状态
            VehicleAction.STATUS_QUERY -> EmotionType.LOOK_LEFT // 查看状态信息
            
            // 智能功能
            VehicleAction.PATROL -> {
                // 巡逻时左右看交替，增加观察感
                if (Random.nextBoolean()) EmotionType.LOOK_LEFT else EmotionType.LOOK_RIGHT
            }
            VehicleAction.FOLLOW -> EmotionType.SATISFIED // 准备跟随主人
            VehicleAction.RETURN_CHARGE -> EmotionType.REPAIR // 返回充电站进行维护
        }
    }
    
    /**
     * 分析时间查询功能的表情
     * 
     * @param queryType 时间查询类型
     * @return 推荐的表情类型
     */
    fun analyzeTimeQuery(queryType: TimeQueryType): EmotionType {
        Timber.d("$TAG: 分析时间查询表情 - 类型: ${queryType.displayName}")
        
        return when (queryType) {
            TimeQueryType.CURRENT_TIME -> EmotionType.LOOK_LEFT // 向左看查看时钟
            TimeQueryType.CURRENT_DATE -> EmotionType.LOOK_RIGHT // 向右看查看日历
            TimeQueryType.SET_ALARM -> EmotionType.SATISFIED // 设置成功显示满意
        }
    }
    
    /**
     * 分析音量控制功能的表情
     * 
     * @param action 音量控制动作
     * @return 推荐的表情类型
     */
    fun analyzeVolumeControl(action: VolumeAction): EmotionType {
        Timber.d("$TAG: 分析音量控制表情 - 动作: ${action.displayName}")
        
        return when (action) {
            VolumeAction.VOLUME_UP, 
            VolumeAction.VOLUME_DOWN, 
            VolumeAction.SET_VOLUME -> EmotionType.SATISFIED // 音量调节成功
            VolumeAction.MUTE -> EmotionType.SAD_NEW // 静音时显示遗憾（无法发声）
            VolumeAction.UNMUTE -> EmotionType.SATISFIED // 恢复声音显示高兴
        }
    }
    
    /**
     * 分析系统查询功能的表情
     * 
     * @param queryType 系统查询类型
     * @return 推荐的表情类型
     */
    fun analyzeSystemQuery(queryType: SystemQueryType): EmotionType {
        Timber.d("$TAG: 分析系统查询表情 - 类型: ${queryType.displayName}")
        
        return when (queryType) {
            SystemQueryType.BATTERY_STATUS, 
            SystemQueryType.NETWORK_STATUS -> EmotionType.LOOK_LEFT // 向左检查系统状态
            SystemQueryType.WEATHER_INFO -> EmotionType.LOOK_RIGHT // 向右查看天气信息
            SystemQueryType.SYSTEM_INFO -> EmotionType.REPAIR // 系统信息查询显示维护状态
        }
    }
    
    /**
     * 分析错误和异常场景的表情
     * 
     * @param errorType 错误类型
     * @return 推荐的表情类型
     */
    fun analyzeErrorScenario(errorType: ErrorType): EmotionType {
        Timber.d("$TAG: 分析错误场景表情 - 类型: ${errorType.displayName}, 严重程度: ${errorType.severity}")
        
        return when (errorType.severity) {
            ErrorSeverity.HIGH -> EmotionType.PANIC // 高严重性错误显示恐慌
            ErrorSeverity.MEDIUM -> EmotionType.SAD_NEW // 中等严重性错误显示悲伤
            ErrorSeverity.LOW -> EmotionType.REPAIR // 低严重性错误显示维护状态
        }
    }
    
    /**
     * 综合分析功能场景并推荐表情
     * 
     * @param functionType 功能类型
     * @param action 具体动作
     * @param context 上下文信息（可选）
     * @return 功能分析结果
     */
    fun analyzeFunctionalScenario(
        functionType: FunctionType,
        action: Any,
        context: String = ""
    ): FunctionalAnalysisResult {
        Timber.d("$TAG: 综合分析功能场景 - 功能: ${functionType.displayName}, 动作: $action")
        
        val emotion = when (functionType) {
            FunctionType.VEHICLE_CONTROL -> {
                analyzeVehicleControl(context, action as VehicleAction)
            }
            FunctionType.TIME_QUERY -> {
                analyzeTimeQuery(action as TimeQueryType)
            }
            FunctionType.VOLUME_CONTROL -> {
                analyzeVolumeControl(action as VolumeAction)
            }
            FunctionType.SYSTEM_QUERY -> {
                analyzeSystemQuery(action as SystemQueryType)
            }
            FunctionType.ERROR_SCENARIO -> {
                analyzeErrorScenario(action as ErrorType)
            }
        }
        
        val confidence = calculateConfidence(functionType, action)
        val reasoning = generateReasoning(functionType, action, emotion)
        
        return FunctionalAnalysisResult(
            functionType = functionType,
            action = action,
            recommendedEmotion = emotion,
            confidence = confidence,
            reasoning = reasoning
        )
    }
    
    /**
     * 根据命令文本自动识别功能类型和动作
     * 
     * @param command 语音命令或文本
     * @return 功能分析结果，如果无法识别则返回null
     */
    fun autoAnalyzeCommand(command: String): FunctionalAnalysisResult? {
        val cleanCommand = command.trim().lowercase()
        Timber.d("$TAG: 自动分析命令 - $cleanCommand")
        
        // 尝试识别小车控制命令
        getVehicleAction(cleanCommand)?.let { action ->
            return analyzeFunctionalScenario(FunctionType.VEHICLE_CONTROL, action, command)
        }
        
        // 尝试识别时间查询命令
        getTimeQueryType(cleanCommand)?.let { queryType ->
            return analyzeFunctionalScenario(FunctionType.TIME_QUERY, queryType, command)
        }
        
        // 尝试识别音量控制命令
        getVolumeAction(cleanCommand)?.let { action ->
            return analyzeFunctionalScenario(FunctionType.VOLUME_CONTROL, action, command)
        }
        
        // 尝试识别系统查询命令
        getSystemQueryType(cleanCommand)?.let { queryType ->
            return analyzeFunctionalScenario(FunctionType.SYSTEM_QUERY, queryType, command)
        }
        
        // 尝试识别错误关键词
        getErrorType(cleanCommand)?.let { errorType ->
            return analyzeFunctionalScenario(FunctionType.ERROR_SCENARIO, errorType, command)
        }
        
        return null // 无法识别的命令
    }
    
    /**
     * 从命令中识别小车控制动作
     */
    private fun getVehicleAction(command: String): VehicleAction? {
        return when {
            command.contains("前进") || command.contains("向前") -> VehicleAction.MOVE_FORWARD
            command.contains("后退") || command.contains("向后") || command.contains("倒车") -> VehicleAction.MOVE_BACKWARD
            command.contains("左转") || command.contains("向左") -> VehicleAction.TURN_LEFT
            command.contains("右转") || command.contains("向右") -> VehicleAction.TURN_RIGHT
            command.contains("停止") || command.contains("停车") -> VehicleAction.STOP
            command.contains("开灯") || command.contains("头灯") -> VehicleAction.HEADLIGHT_ON
            command.contains("关灯") -> VehicleAction.HEADLIGHT_OFF
            command.contains("巡逻") -> VehicleAction.PATROL
            command.contains("跟随") -> VehicleAction.FOLLOW
            command.contains("充电") || command.contains("回家") -> VehicleAction.RETURN_CHARGE
            command.contains("状态") -> VehicleAction.STATUS_QUERY
            else -> null
        }
    }
    
    /**
     * 从命令中识别时间查询类型
     */
    private fun getTimeQueryType(command: String): TimeQueryType? {
        return when {
            command.contains("几点") || command.contains("时间") -> TimeQueryType.CURRENT_TIME
            command.contains("日期") || command.contains("几号") -> TimeQueryType.CURRENT_DATE
            command.contains("闹钟") || command.contains("提醒") -> TimeQueryType.SET_ALARM
            else -> null
        }
    }
    
    /**
     * 从命令中识别音量控制动作
     */
    private fun getVolumeAction(command: String): VolumeAction? {
        return when {
            command.contains("音量") && (command.contains("大") || command.contains("高")) -> VolumeAction.VOLUME_UP
            command.contains("音量") && (command.contains("小") || command.contains("低")) -> VolumeAction.VOLUME_DOWN
            command.contains("静音") -> VolumeAction.MUTE
            command.contains("取消静音") || command.contains("恢复声音") -> VolumeAction.UNMUTE
            else -> null
        }
    }
    
    /**
     * 从命令中识别系统查询类型
     */
    private fun getSystemQueryType(command: String): SystemQueryType? {
        return when {
            command.contains("电量") || command.contains("电池") -> SystemQueryType.BATTERY_STATUS
            command.contains("天气") -> SystemQueryType.WEATHER_INFO
            command.contains("网络") || command.contains("连接") -> SystemQueryType.NETWORK_STATUS
            command.contains("系统") || command.contains("版本") -> SystemQueryType.SYSTEM_INFO
            else -> null
        }
    }
    
    /**
     * 从命令中识别错误类型
     */
    private fun getErrorType(command: String): ErrorType? {
        return when {
            command.contains("连接") && (command.contains("断开") || command.contains("丢失")) -> ErrorType.CONNECTION_LOST
            command.contains("电量不足") || command.contains("电池低") -> ErrorType.LOW_BATTERY
            command.contains("失败") -> ErrorType.COMMAND_FAILED
            command.contains("权限") -> ErrorType.PERMISSION_DENIED
            command.contains("网络错误") -> ErrorType.NETWORK_ERROR
            command.contains("维护") -> ErrorType.SYSTEM_MAINTENANCE
            else -> null
        }
    }
    
    /**
     * 计算推荐置信度
     */
    private fun calculateConfidence(functionType: FunctionType, action: Any): Float {
        // 基础置信度根据功能类型设定
        val baseConfidence = when (functionType) {
            FunctionType.VEHICLE_CONTROL -> 0.9f
            FunctionType.TIME_QUERY -> 0.85f
            FunctionType.VOLUME_CONTROL -> 0.8f
            FunctionType.SYSTEM_QUERY -> 0.75f
            FunctionType.ERROR_SCENARIO -> 0.95f
        }
        
        return baseConfidence
    }
    
    /**
     * 生成推荐理由
     */
    private fun generateReasoning(functionType: FunctionType, action: Any, emotion: EmotionType): String {
        return when (functionType) {
            FunctionType.VEHICLE_CONTROL -> {
                val vehicleAction = action as VehicleAction
                when (vehicleAction) {
                    VehicleAction.MOVE_FORWARD, VehicleAction.MOVE_BACKWARD -> 
                        "运动时需要观察路况，使用${emotion.displayName}表情"
                    VehicleAction.TURN_LEFT -> "左转时向左观察，使用向左看表情"
                    VehicleAction.TURN_RIGHT -> "右转时向右观察，使用向右看表情"
                    VehicleAction.STOP -> "停止成功，使用满意表情表示完成"
                    VehicleAction.HEADLIGHT_ON -> "开灯成功，使用满意表情"
                    VehicleAction.HEADLIGHT_OFF -> "关灯后返回默认状态"
                    VehicleAction.STATUS_QUERY -> "查询状态时需要检查信息"
                    VehicleAction.PATROL -> "巡逻时需要环顾四周"
                    VehicleAction.FOLLOW -> "准备跟随用户，表示友好"
                    VehicleAction.RETURN_CHARGE -> "返回充电站进行维护"
                }
            }
            FunctionType.TIME_QUERY -> {
                val timeQuery = action as TimeQueryType
                when (timeQuery) {
                    TimeQueryType.CURRENT_TIME -> "查看时钟信息"
                    TimeQueryType.CURRENT_DATE -> "查看日历信息"
                    TimeQueryType.SET_ALARM -> "设置成功表示满意"
                }
            }
            FunctionType.VOLUME_CONTROL -> {
                val volumeAction = action as VolumeAction
                when (volumeAction) {
                    VolumeAction.VOLUME_UP, VolumeAction.VOLUME_DOWN, VolumeAction.SET_VOLUME -> 
                        "音量调节成功"
                    VolumeAction.MUTE -> "静音时无法发声，表示遗憾"
                    VolumeAction.UNMUTE -> "恢复声音表示高兴"
                }
            }
            FunctionType.SYSTEM_QUERY -> {
                val systemQuery = action as SystemQueryType
                when (systemQuery) {
                    SystemQueryType.BATTERY_STATUS, SystemQueryType.NETWORK_STATUS -> 
                        "检查系统状态信息"
                    SystemQueryType.WEATHER_INFO -> "查看天气预报"
                    SystemQueryType.SYSTEM_INFO -> "系统信息查询"
                }
            }
            FunctionType.ERROR_SCENARIO -> {
                val errorType = action as ErrorType
                "根据错误严重程度(${errorType.severity})选择对应表情"
            }
        }
    }
} 