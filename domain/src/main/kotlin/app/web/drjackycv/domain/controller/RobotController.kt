package app.web.drjackycv.domain.controller

import app.web.drjackycv.domain.model.RobotStatus
import app.web.drjackycv.domain.products.entity.BleDevice
import kotlinx.coroutines.flow.Flow

/**
 * 机器人控制器接口
 * 
 * 负责统一管理小车的运动控制、状态监控和蓝牙通信
 * 整合BLE功能和小车控制逻辑，为上层提供简洁的控制接口
 */
interface RobotController {
    
    // ============ 连接管理 ============
    
    /**
     * 连接状态
     */
    val connectionState: Flow<RobotConnectionState>
    
    /**
     * 机器人状态数据流
     */
    val robotStatus: Flow<RobotStatus>
    
    /**
     * 连接到指定的蓝牙设备
     */
    suspend fun connectToDevice(device: BleDevice): Result<Unit>
    
    /**
     * 断开当前连接
     */
    suspend fun disconnect()
    
    /**
     * 检查是否已连接
     */
    fun isConnected(): Boolean
    
    /**
     * 扫描并自动连接指定名称的蓝牙设备
     * @param deviceName 目标设备名称，默认为"OpenBot: DIY_ESP32"
     * @param timeoutMs 扫描超时时间（毫秒），默认30秒
     * @return Result<BleDevice> 连接成功返回设备信息，失败返回错误
     */
    suspend fun scanAndConnectToOpenBot(
        deviceName: String = "OpenBot: DIY_ESP32",
        timeoutMs: Long = 30000L
    ): Result<BleDevice>
    
    /**
     * 扫描可用的蓝牙设备
     * @return Flow<List<BleDevice>> 发现的设备列表
     */
    fun scanDevices(): Flow<List<BleDevice>>
    
    /**
     * 停止设备扫描
     */
    suspend fun stopScanning()
    
    /**
     * 初始化控制器，自动扫描并连接OpenBot设备
     * 在控制器创建后调用，进行自动设备发现和连接
     * @param deviceName 目标设备名称，默认为"OpenBot: DIY_ESP32"
     * @param timeoutMs 扫描超时时间（毫秒），默认30秒
     * @return Result<Unit> 初始化成功返回Unit，失败返回错误
     */
    suspend fun initialize(
        deviceName: String = "OpenBot: DIY_ESP32",
        timeoutMs: Long = 30000L
    ): Result<Unit>
    
    // ============ 运动控制 ============
    
    /**
     * 控制小车前进
     * @param speed 速度值 (0.0 - 1.0)
     */
    suspend fun moveForward(speed: Float = 0.5f): Result<Unit>
    
    /**
     * 控制小车后退
     * @param speed 速度值 (0.0 - 1.0)
     */
    suspend fun moveBackward(speed: Float = 0.5f): Result<Unit>
    
    /**
     * 控制小车左转
     * @param speed 转向速度 (0.0 - 1.0)
     */
    suspend fun turnLeft(speed: Float = 0.5f): Result<Unit>
    
    /**
     * 控制小车右转
     * @param speed 转向速度 (0.0 - 1.0)
     */
    suspend fun turnRight(speed: Float = 0.5f): Result<Unit>
    
    /**
     * 停止小车
     */
    suspend fun stop(): Result<Unit>
    
    /**
     * 精确控制小车运动
     * @param leftSpeed 左轮速度 (-1.0 到 1.0，负值为后退)
     * @param rightSpeed 右轮速度 (-1.0 到 1.0，负值为后退)
     */
    suspend fun setWheelSpeeds(leftSpeed: Float, rightSpeed: Float): Result<Unit>
    
    /**
     * 摇杆控制接口
     * @param x 水平位置 (-1.0 到 1.0，负值为左)
     * @param y 垂直位置 (-1.0 到 1.0，负值为后退)
     */
    suspend fun controlWithJoystick(x: Float, y: Float): Result<Unit>
    
    // ============ 设备控制 ============
    
    /**
     * 控制头灯
     * @param on 是否开启
     */
    suspend fun setHeadlight(on: Boolean): Result<Unit>
    
    /**
     * 控制转向指示灯
     * @param direction 方向（"left", "right", "off"）
     */
    suspend fun setIndicator(direction: String): Result<Unit>
    
    /**
     * 设置前灯和尾灯亮度
     * @param frontBrightness 前灯亮度 (0-255)
     * @param backBrightness 尾灯亮度 (0-255)
     */
    suspend fun setLights(frontBrightness: Int, backBrightness: Int): Result<Unit>
    
    /**
     * 设置状态LED
     * @param color LED颜色字符 ('r'=红, 'g'=绿, 'b'=蓝, 'y'=黄, 'c'=青, 'm'=品红, 'w'=白)
     * @param state LED状态 (0=关闭, 1=常亮, 2=闪烁)
     */
    suspend fun setStatusLed(color: Char, state: Int): Result<Unit>
    
    // ============ 状态查询 ============
    
    /**
     * 获取当前机器人状态
     */
    suspend fun getCurrentStatus(): Result<RobotStatus>
    
    /**
     * 请求电池状态
     */
    suspend fun requestBatteryStatus(): Result<Unit>
    
    /**
     * 请求声纳数据
     */
    suspend fun requestSonarData(): Result<Unit>
    
    /**
     * 请求轮速数据
     */
    suspend fun requestWheelSpeed(): Result<Unit>
    
    // ============ 扩展功能接口 ============
    
    /**
     * 发送心跳包维持连接
     * @param timeout 超时时间（毫秒）
     */
    suspend fun sendHeartbeat(timeout: Int = 5000): Result<Unit>
    
    /**
     * 查询设备支持的功能
     */
    suspend fun requestFeatures(): Result<Unit>
    
    /**
     * 配置传感器上报频率
     * @param sensorType 传感器类型标识符
     * @param intervalMs 上报间隔（毫秒）
     */
    suspend fun configureSensorRate(sensorType: Char, intervalMs: Int): Result<Unit>
    
    /**
     * 启用基本传感器监控
     */
    suspend fun enableBasicSensors(): Result<Unit>
    
    /**
     * 启用完整传感器监控
     */
    suspend fun enableFullSensors(): Result<Unit>
    
    /**
     * 禁用所有传感器
     */
    suspend fun disableAllSensors(): Result<Unit>
    
    // ============ 原始命令接口 ============
    
    /**
     * 发送原始命令到设备
     * @param command 命令字符串
     */
    suspend fun sendRawCommand(command: String): Result<Unit>
    
    /**
     * 发送字节数据到设备
     * @param data 字节数组
     */
    suspend fun sendRawData(data: ByteArray): Result<Unit>
    
    // ============ 带执行时间的控制接口 ============
    
    /**
     * 定时前进
     * @param duration 前进持续时间（毫秒）
     * @param speed 前进速度 (0.0 - 1.0)
     */
    suspend fun moveForwardTimed(duration: Long, speed: Float = 0.5f): Result<Unit>
    
    /**
     * 定时后退
     * @param duration 后退持续时间（毫秒）
     * @param speed 后退速度 (0.0 - 1.0)
     */
    suspend fun moveBackwardTimed(duration: Long, speed: Float = 0.5f): Result<Unit>
    
    /**
     * 定时左转
     * @param duration 转向持续时间（毫秒）
     * @param speed 转向速度 (0.0 - 1.0)
     */
    suspend fun turnLeftTimed(duration: Long, speed: Float = 0.5f): Result<Unit>
    
    /**
     * 定时右转
     * @param duration 转向持续时间（毫秒）
     * @param speed 转向速度 (0.0 - 1.0)
     */
    suspend fun turnRightTimed(duration: Long, speed: Float = 0.5f): Result<Unit>
    
    /**
     * 执行方形路径运动
     * @param sideLength 每边的行驶时间（毫秒）
     * @param speed 行驶速度 (0.0 - 1.0)
     * @param turnSpeed 转向速度 (0.0 - 1.0)
     */
    suspend fun driveSquare(
        sideLength: Long = 2000L,
        speed: Float = 0.5f,
        turnSpeed: Float = 0.4f
    ): Result<Unit>
    
    /**
     * 执行圆形路径运动
     * @param duration 圆形运动持续时间（毫秒）
     * @param leftSpeed 左轮速度 (0.0 - 1.0)
     * @param rightSpeed 右轮速度 (0.0 - 1.0)
     */
    suspend fun driveCircle(
        duration: Long = 4000L,
        leftSpeed: Float = 0.6f,
        rightSpeed: Float = 0.3f
    ): Result<Unit>
    
    /**
     * 执行8字形路径运动
     * @param loopDuration 每个环的持续时间（毫秒）
     * @param speed 基础速度 (0.0 - 1.0)
     */
    suspend fun driveFigureEight(
        loopDuration: Long = 1000L,
        speed: Float = 0.5f
    ): Result<Unit>
    
    // ============ 系统控制接口 ============
    
    /**
     * 执行紧急停车序列
     */
    suspend fun emergencyStop(): Result<Unit>
    
    /**
     * 执行灯光测试序列
     */
    suspend fun lightTest(): Result<Unit>
    
    /**
     * 执行系统自检序列
     */
    suspend fun systemSelfTest(): Result<Unit>
    
    /**
     * 执行演示序列
     */
    suspend fun demoSequence(): Result<Unit>
    
    /**
     * 安全关机序列
     */
    suspend fun safeShutdown(): Result<Unit>
}

/**
 * 机器人连接状态
 */
sealed class RobotConnectionState {
    object Disconnected : RobotConnectionState()
    object Connecting : RobotConnectionState()
    data class Connected(val device: BleDevice) : RobotConnectionState()
    data class Error(val message: String) : RobotConnectionState()
    object Scanning : RobotConnectionState()
} 