package app.web.drjackycv.domain.emotion

/**
 * 小车控制动作枚举
 * 定义了各种小车控制操作类型
 */
enum class VehicleAction(
    val displayName: String,
    val description: String
) {
    // 运动控制
    MOVE_FORWARD("前进", "小车向前移动"),
    MOVE_BACKWARD("后退", "小车向后移动"),
    TURN_LEFT("左转", "小车向左转向"),
    TURN_RIGHT("右转", "小车向右转向"),
    STOP("停止", "停止小车运动"),
    
    // 设备控制
    HEADLIGHT_ON("开灯", "打开前大灯"),
    HEADLIGHT_OFF("关灯", "关闭前大灯"),
    STATUS_QUERY("状态查询", "查询小车状态"),
    
    // 智能功能
    PATROL("巡逻", "自动巡逻模式"),
    FOLLOW("跟随", "跟随用户模式"),
    RETURN_CHARGE("返回充电", "回到充电站充电")
}

/**
 * 时间查询类型枚举
 * 定义了各种时间相关的查询操作
 */
enum class TimeQueryType(
    val displayName: String,
    val description: String
) {
    CURRENT_TIME("当前时间", "查询当前具体时间"),
    CURRENT_DATE("当前日期", "查询当前日期信息"),
    SET_ALARM("设置闹钟", "设置定时提醒闹钟")
}

/**
 * 音量控制动作枚举
 * 定义了各种音量控制操作
 */
enum class VolumeAction(
    val displayName: String,
    val description: String
) {
    VOLUME_UP("音量调高", "增大系统音量"),
    VOLUME_DOWN("音量调低", "减小系统音量"),
    SET_VOLUME("设置音量", "设置到指定音量级别"),
    MUTE("静音", "将系统设为静音"),
    UNMUTE("取消静音", "取消静音状态")
}

/**
 * 系统查询类型枚举
 * 定义了各种系统状态查询操作
 */
enum class SystemQueryType(
    val displayName: String,
    val description: String
) {
    BATTERY_STATUS("电量状态", "查询电池电量信息"),
    WEATHER_INFO("天气信息", "查询天气预报信息"),
    NETWORK_STATUS("网络状态", "查询网络连接状态"),
    SYSTEM_INFO("系统信息", "查询系统版本和设备信息")
}

/**
 * 错误类型枚举
 * 定义了各种错误和异常场景
 */
enum class ErrorType(
    val displayName: String,
    val description: String,
    val severity: ErrorSeverity
) {
    CONNECTION_LOST("连接丢失", "设备连接断开", ErrorSeverity.HIGH),
    LOW_BATTERY("电量不足", "电池电量过低", ErrorSeverity.HIGH),
    COMMAND_FAILED("命令失败", "操作执行失败", ErrorSeverity.MEDIUM),
    PERMISSION_DENIED("权限拒绝", "缺少必要权限", ErrorSeverity.MEDIUM),
    NETWORK_ERROR("网络错误", "网络通信异常", ErrorSeverity.HIGH),
    SYSTEM_MAINTENANCE("系统维护", "系统需要维护", ErrorSeverity.LOW)
}

/**
 * 错误严重性级别
 */
enum class ErrorSeverity {
    LOW,    // 低级别：不影响核心功能
    MEDIUM, // 中等级别：影响部分功能
    HIGH    // 高级别：影响核心功能或需要立即处理
}

/**
 * 功能类型枚举
 * 定义了系统的主要功能模块
 */
enum class FunctionType(
    val displayName: String,
    val description: String
) {
    VEHICLE_CONTROL("小车控制", "机器人移动和设备控制功能"),
    TIME_QUERY("时间查询", "时间和日期相关查询功能"),
    VOLUME_CONTROL("音量控制", "音频音量控制功能"),
    SYSTEM_QUERY("系统查询", "系统状态和信息查询功能"),
    ERROR_SCENARIO("错误场景", "错误处理和异常情况")
}

/**
 * 功能场景分析结果
 * 包含场景分析的详细信息
 */
data class FunctionalAnalysisResult(
    val functionType: FunctionType,
    val action: Any, // 具体的动作类型（VehicleAction, TimeQueryType等）
    val recommendedEmotion: EmotionType,
    val confidence: Float,
    val reasoning: String // 推荐理由
)

/**
 * 场景匹配配置
 * 定义场景识别的配置参数
 */
data class ScenarioMatchConfig(
    val enableVehicleControl: Boolean = true,
    val enableTimeQuery: Boolean = true,
    val enableVolumeControl: Boolean = true,
    val enableSystemQuery: Boolean = true,
    val enableErrorDetection: Boolean = true,
    val confidenceThreshold: Float = 0.7f
) 