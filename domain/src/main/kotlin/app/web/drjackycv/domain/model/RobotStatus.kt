package app.web.drjackycv.domain.model

import kotlin.math.abs

/**
 * OpenBot 机器人状态数据类
 * 
 * 用于封装从 OpenBot ESP32 设备接收到的各种状态信息。
 * 支持解析电压、声纳、轮速、准备状态和功能配置等数据。
 */
data class RobotStatus(
    /** 电池/电源状态 */
    val battery: Battery? = null,
    
    /** 声纳传感器数据 */
    val sonar: SonarData? = null,
    
    /** 轮子速度数据 */
    val wheelSpeed: WheelSpeed? = null,
    
    /** 设备准备状态 */
    val readyState: ReadyState? = null,
    
    /** 功能配置信息 */
    val featureConfig: FeatureConfig? = null,
    
    /** 原始接收到的数据字符串 */
    val rawData: String = "",
    
    /** 数据接收时间戳 */
    val timestamp: Long = System.currentTimeMillis()
) {
    
    /**
     * 电池/电源状态
     */
    data class Battery(
        /** 电压值（伏特） */
        val voltage: Double,
        
        /** 电池状态评估 */
        val status: BatteryStatus = when {
            voltage >= 12.0 -> BatteryStatus.GOOD
            voltage >= 11.0 -> BatteryStatus.MEDIUM
            voltage >= 10.0 -> BatteryStatus.LOW
            else -> BatteryStatus.CRITICAL
        }
    ) {
        enum class BatteryStatus {
            GOOD,       // 电池状态良好
            MEDIUM,     // 电池状态中等
            LOW,        // 电池电量低
            CRITICAL    // 电池电量危险
        }
        
        /** 获取电池百分比估算 */
        fun getPercentage(): Int {
            return when {
                voltage >= 12.6 -> 100
                voltage >= 12.0 -> ((voltage - 12.0) / 0.6 * 20 + 80).toInt()
                voltage >= 11.0 -> ((voltage - 11.0) / 1.0 * 60 + 20).toInt()
                voltage >= 10.0 -> ((voltage - 10.0) / 1.0 * 20).toInt()
                else -> 0
            }.coerceIn(0, 100)
        }
    }
    
    /**
     * 声纳传感器数据
     */
    data class SonarData(
        /** 距离值（厘米） */
        val distance: Double,
        
        /** 障碍物检测状态 */
        val obstacleStatus: ObstacleStatus = when {
            distance < 10.0 -> ObstacleStatus.IMMEDIATE_DANGER
            distance < 30.0 -> ObstacleStatus.CLOSE
            distance < 100.0 -> ObstacleStatus.DETECTED
            else -> ObstacleStatus.CLEAR
        }
    ) {
        enum class ObstacleStatus {
            CLEAR,              // 路径畅通
            DETECTED,           // 检测到障碍物
            CLOSE,              // 障碍物较近
            IMMEDIATE_DANGER    // 立即危险
        }
        
        /** 是否需要停止 */
        fun shouldStop(): Boolean = obstacleStatus == ObstacleStatus.IMMEDIATE_DANGER
        
        /** 是否需要减速 */
        fun shouldSlowDown(): Boolean = obstacleStatus in listOf(
            ObstacleStatus.CLOSE, 
            ObstacleStatus.IMMEDIATE_DANGER
        )
    }
    
    /**
     * 轮子速度数据
     */
    data class WheelSpeed(
        /** 左轮速度 */
        val leftSpeed: Double,
        
        /** 右轮速度 */
        val rightSpeed: Double
    ) {
        /** 平均速度 */
        val averageSpeed: Double get() = (leftSpeed + rightSpeed) / 2.0
        
        /** 速度差异（用于转向检测） */
        val speedDifference: Double get() = abs(leftSpeed - rightSpeed)
        
        /** 运动状态 - 改进的判断逻辑 */
        val motionState: MotionState get() = when {
            // 停止状态：平均速度接近0
            abs(averageSpeed) < 0.1 -> MotionState.STOPPED
            
            // 直线运动：速度差异小于阈值
            speedDifference < 5.0 -> {
                when {
                    averageSpeed > 0 -> MotionState.FORWARD
                    averageSpeed < 0 -> MotionState.BACKWARD
                    else -> MotionState.STOPPED
                }
            }
            
            // 转向运动：基于速度差异判断
            else -> {
                when {
                    // 原地转向或一侧轮子速度明显快于另一侧
                    leftSpeed > rightSpeed + 5.0 -> MotionState.TURNING_RIGHT
                    rightSpeed > leftSpeed + 5.0 -> MotionState.TURNING_LEFT
                    
                    // 复杂运动模式（如弧线转向）
                    averageSpeed > 0 && leftSpeed > rightSpeed -> MotionState.TURNING_RIGHT
                    averageSpeed > 0 && rightSpeed > leftSpeed -> MotionState.TURNING_LEFT
                    averageSpeed < 0 && leftSpeed < rightSpeed -> MotionState.TURNING_RIGHT
                    averageSpeed < 0 && rightSpeed < leftSpeed -> MotionState.TURNING_LEFT
                    
                    // 无法明确判断的状态
                    else -> MotionState.UNKNOWN
                }
            }
        }
        
        enum class MotionState {
            STOPPED,        // 停止
            FORWARD,        // 前进
            BACKWARD,       // 后退
            TURNING_LEFT,   // 左转
            TURNING_RIGHT,  // 右转
            UNKNOWN         // 未知状态
        }
        
        /**
         * 获取运动描述
         */
        fun getMotionDescription(): String {
            return when (motionState) {
                MotionState.STOPPED -> "停止"
                MotionState.FORWARD -> "前进 (平均速度: ${String.format("%.1f", abs(averageSpeed))})"
                MotionState.BACKWARD -> "后退 (平均速度: ${String.format("%.1f", abs(averageSpeed))})"
                MotionState.TURNING_LEFT -> "左转 (速度差: ${String.format("%.1f", speedDifference)})"
                MotionState.TURNING_RIGHT -> "右转 (速度差: ${String.format("%.1f", speedDifference)})"
                MotionState.UNKNOWN -> "复杂运动 (L:${String.format("%.1f", leftSpeed)}, R:${String.format("%.1f", rightSpeed)})"
            }
        }
    }
    
    /**
     * 设备准备状态
     */
    data class ReadyState(
        /** 是否准备就绪 */
        val isReady: Boolean = true,
        
        /** 状态描述 */
        val description: String = if (isReady) "设备已就绪" else "设备未就绪"
    )
    
    /**
     * 功能配置信息
     */
    data class FeatureConfig(
        /** 原始功能字符串 */
        val rawFeatures: String,
        
        /** 解析后的功能映射 */
        val features: Map<String, Boolean>
    ) {
        /** 是否支持遥控 */
        val supportsRemoteControl: Boolean get() = features["RTR_TT"] == true
        
        /** 是否支持电压监测 */
        val supportsVoltageMonitoring: Boolean get() = features["v"] == true
        
        /** 是否支持转向指示 */
        val supportsIndicators: Boolean get() = features["i"] == true
        
        /** 是否支持声纳 */
        val supportsSonar: Boolean get() = features["s"] == true
        
        /** 是否支持LED前灯 */
        val supportsLedFront: Boolean get() = features["lf"] == true
        
        /** 获取支持的功能列表 */
        fun getSupportedFeatures(): List<String> {
            return features.filter { it.value }.keys.toList()
        }
        
        /** 获取功能描述 */
        fun getFeatureDescription(feature: String): String {
            return when (feature) {
                "RTR_TT" -> "遥控/遥测"
                "v" -> "电压监测"
                "i" -> "转向指示"
                "s" -> "声纳传感器"
                "lf" -> "LED前灯"
                else -> "未知功能: $feature"
            }
        }
    }
    
    /** 获取整体状态摘要 */
    fun getStatusSummary(): String {
        val components = mutableListOf<String>()
        
        battery?.let { 
            components.add("电压: ${String.format("%.2f", it.voltage)}V (${it.status.name})")
        }
        
        sonar?.let {
            components.add("距离: ${String.format("%.1f", it.distance)}cm (${it.obstacleStatus.name})")
        }
        
        wheelSpeed?.let {
            components.add("速度: L${String.format("%.1f", it.leftSpeed)}, R${String.format("%.1f", it.rightSpeed)} (${it.motionState.name})")
        }
        
        readyState?.let {
            components.add("状态: ${it.description}")
        }
        
        featureConfig?.let {
            components.add("功能: ${it.getSupportedFeatures().joinToString(", ")}")
        }
        
        return if (components.isNotEmpty()) {
            components.joinToString(" | ")
        } else {
            "无状态数据"
        }
    }
}

/**
 * 字符串解析扩展函数
 * 将从 OpenBot 设备接收到的原始字符串解析为 RobotStatus 对象
 */
fun String.toRobotStatus(): RobotStatus {
    val trimmedData = this.trim()
    
    return when {
        // 解析电压数据: 'v11.85'
        trimmedData.startsWith('v') && trimmedData.length > 1 -> {
            val voltageStr = trimmedData.substring(1)
            val voltage = voltageStr.toDoubleOrNull()
            
            if (voltage != null) {
                RobotStatus(
                    battery = RobotStatus.Battery(voltage),
                    rawData = this
                )
            } else {
                RobotStatus(rawData = this)
            }
        }
        
        // 解析声纳数据: 's25.4'
        trimmedData.startsWith('s') && trimmedData.length > 1 -> {
            val distanceStr = trimmedData.substring(1)
            val distance = distanceStr.toDoubleOrNull()
            
            if (distance != null) {
                RobotStatus(
                    sonar = RobotStatus.SonarData(distance),
                    rawData = this
                )
            } else {
                RobotStatus(rawData = this)
            }
        }
        
        // 解析轮速数据: 'w125.5,130.2'
        trimmedData.startsWith('w') && trimmedData.length > 1 -> {
            val speedData = trimmedData.substring(1)
            val speeds = speedData.split(',')
            
            if (speeds.size == 2) {
                val leftSpeed = speeds[0].toDoubleOrNull()
                val rightSpeed = speeds[1].toDoubleOrNull()
                
                if (leftSpeed != null && rightSpeed != null) {
                    RobotStatus(
                        wheelSpeed = RobotStatus.WheelSpeed(leftSpeed, rightSpeed),
                        rawData = this
                    )
                } else {
                    RobotStatus(rawData = this)
                }
            } else {
                RobotStatus(rawData = this)
            }
        }
        
        // 解析准备状态: 'r'
        trimmedData == "r" -> {
            RobotStatus(
                readyState = RobotStatus.ReadyState(isReady = true),
                rawData = this
            )
        }
        
        // 解析功能配置: 'fRTR_TT:v:i:s:lf:'
        trimmedData.startsWith('f') && trimmedData.length > 1 -> {
            val featuresStr = trimmedData.substring(1)
            val featureList = featuresStr.split(':').filter { it.isNotBlank() }
            
            // 创建功能映射
            val featuresMap = mutableMapOf<String, Boolean>()
            featureList.forEach { feature ->
                featuresMap[feature] = true
            }
            
            RobotStatus(
                featureConfig = RobotStatus.FeatureConfig(
                    rawFeatures = featuresStr,
                    features = featuresMap
                ),
                rawData = this
            )
        }
        
        // 无法识别的数据格式
        else -> {
            RobotStatus(rawData = this)
        }
    }
}

/**
 * 批量解析多行状态数据
 * 用于解析包含多个状态信息的数据包
 */
fun String.toRobotStatusList(): List<RobotStatus> {
    return this.split('\n')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { it.toRobotStatus() }
}

/**
 * 合并多个 RobotStatus 对象为一个完整状态
 * 用于将分别接收的不同类型状态数据合并
 */
fun List<RobotStatus>.merge(): RobotStatus {
    if (this.isEmpty()) return RobotStatus()
    
    val latest = this.last()
    val battery = this.mapNotNull { it.battery }.lastOrNull()
    val sonar = this.mapNotNull { it.sonar }.lastOrNull()
    val wheelSpeed = this.mapNotNull { it.wheelSpeed }.lastOrNull()
    val readyState = this.mapNotNull { it.readyState }.lastOrNull()
    val featureConfig = this.mapNotNull { it.featureConfig }.lastOrNull()
    
    val allRawData = this.map { it.rawData }.filter { it.isNotBlank() }.joinToString("\n")
    
    return RobotStatus(
        battery = battery,
        sonar = sonar,
        wheelSpeed = wheelSpeed,
        readyState = readyState,
        featureConfig = featureConfig,
        rawData = allRawData,
        timestamp = latest.timestamp
    )
} 