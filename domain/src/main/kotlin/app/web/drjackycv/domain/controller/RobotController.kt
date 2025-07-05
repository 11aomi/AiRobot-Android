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