package app.web.drjackycv.presentation.controller

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import app.web.drjackycv.domain.controller.RobotController
import dagger.hilt.android.qualifiers.ApplicationContext
import app.web.drjackycv.domain.controller.RobotConnectionState
import app.web.drjackycv.domain.model.RobotStatus
import app.web.drjackycv.domain.model.toRobotStatus
import app.web.drjackycv.domain.model.merge
import app.web.drjackycv.domain.products.entity.BleDevice
import app.web.drjackycv.domain.products.usecase.ConnectBleDeviceUseCase
import app.web.drjackycv.domain.products.usecase.ReceiveBleDataUseCase
import app.web.drjackycv.domain.products.usecase.ScanBleDevicesUseCase
import app.web.drjackycv.domain.products.usecase.SendBleDataUseCase
import app.web.drjackycv.domain.products.usecase.DisconnectBleDevicesUseCase
import app.web.drjackycv.domain.base.ConnectionState
import app.web.drjackycv.data.protocol.VehicleProtocol
import app.web.drjackycv.data.protocol.VehicleResponseParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.Job
import kotlin.math.*
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.getOrThrow

/**
 * 机器人控制器实现
 * 
 * 整合BLE通信和小车控制逻辑，提供统一的控制接口
 * 负责协议解析、状态管理和命令转换
 * 
 * 完整兼容性说明：
 * 
 * 1. VehicleProtocol.kt 兼容性：
 *    - 完全兼容 OpenBot ASCII 控制协议
 *    - 支持运动控制：move(left, right) 格式，范围 -255 到 255
 *    - 支持灯光控制：led(front, back) 和 indicate(left, right)
 *    - 支持传感器配置：setSensorRate(type, interval)
 *    - 支持心跳包和功能查询
 *    - 所有指令以 '\n' 结尾，确保与 ESP32 解析协议一致
 *    - 使用 VehicleProtocol.Validator 验证命令格式
 * 
 * 2. RobotStatus.kt 兼容性：
 *    - 使用 RobotStatus 数据类封装所有状态信息
 *    - 支持电池、声纳、轮速、准备状态和功能配置
 *    - 使用扩展函数进行状态解析和合并
 *    - 提供详细的状态摘要和描述信息
 * 
 * 3. VehicleResponseParser.kt 兼容性：
 *    - 使用 VehicleResponseParser 进行数据解析
 *    - 支持带统计的解析功能（parseWithStats）
 *    - 支持增量状态更新和智能合并
 *    - 提供解析验证和错误处理
 *    - 支持解析统计信息收集和监控
 * 
 * 新增功能：
 * - 心跳包机制维持连接稳定性
 * - 智能传感器配置和监控
 * - 状态LED控制
 * - 设备功能查询
 * - 批量传感器启用/禁用
 * - 数据解析统计和监控
 * - 响应格式验证
 * - 增量状态更新
 * - 命令格式验证
 * 
 * 数据流处理：
 * 1. 发送：命令 -> VehicleProtocol -> 格式验证 -> BLE传输
 * 2. 接收：BLE数据 -> VehicleResponseParser -> RobotStatus -> 状态合并
 * 3. 监控：解析统计 -> 错误率监控 -> 连接质量评估
 */
@Singleton
class RobotControllerImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val connectBleDeviceUseCase: ConnectBleDeviceUseCase,
    private val sendBleDataUseCase: SendBleDataUseCase,
    private val receiveBleDataUseCase: ReceiveBleDataUseCase,
    private val scanBleDevicesUseCase: ScanBleDevicesUseCase,
    private val disconnectBleDevicesUseCase: DisconnectBleDevicesUseCase
) : RobotController {
    
    companion object {
        private const val TAG = "RobotController"
        
        // 协议参数范围常量（与 VehicleProtocol 保持一致）
        private const val MIN_MOTOR_SPEED = -255
        private const val MAX_MOTOR_SPEED = 255
        private const val MIN_LED_BRIGHTNESS = 0
        private const val MAX_LED_BRIGHTNESS = 255
        
        // 传感器类型标识符
        private const val SENSOR_SPEED = 's'
        private const val SENSOR_VOLTAGE = 'v'
        private const val SENSOR_BATTERY = 'b'
        private const val SENSOR_WHEEL = 'w'
        private const val SENSOR_TEMPERATURE = 't'
        private const val SENSOR_ACCELEROMETER = 'a'
        private const val SENSOR_GYROSCOPE = 'g'
        private const val SENSOR_COMPASS = 'c'
    }
    
    private val controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    private var currentDevice: BleDevice? = null
    private var isReceivingData = false
    private var scanJob: Job? = null
    private var isInitialized = false
    
    // 连接状态管理
    private val _connectionState = MutableStateFlow<RobotConnectionState>(RobotConnectionState.Disconnected)
    override val connectionState: Flow<RobotConnectionState> = _connectionState.asStateFlow()
    
    // 机器人状态数据管理
    private val _robotStatus = MutableStateFlow(RobotStatus())
    override val robotStatus: Flow<RobotStatus> = _robotStatus.asStateFlow()
    
    // 接收到的原始状态数据缓存
    private val statusDataCache = mutableListOf<RobotStatus>()
    
    // ============ 权限检查 ============
    
    /**
     * 检查蓝牙权限是否已授予
     */
    private fun checkBluetoothPermissions(): Boolean {
        Log.d(TAG, "检查蓝牙权限...")
        
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                android.Manifest.permission.BLUETOOTH_SCAN,
                android.Manifest.permission.BLUETOOTH_CONNECT,
                android.Manifest.permission.ACCESS_FINE_LOCATION
            )
        } else {
            arrayOf(
                android.Manifest.permission.BLUETOOTH,
                android.Manifest.permission.BLUETOOTH_ADMIN,
                android.Manifest.permission.ACCESS_FINE_LOCATION
            )
        }
        
        val hasAllPermissions = permissions.all { permission ->
            val granted = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
            Log.d(TAG, "权限 $permission: ${if (granted) "已授予" else "未授予"}")
            granted
        }
        
        Log.d(TAG, "权限检查结果: ${if (hasAllPermissions) "通过" else "失败"}")
        return hasAllPermissions
    }
    
    // ============ 连接管理 ============
    
    override suspend fun initialize(
        deviceName: String,
        timeoutMs: Long
    ): Result<Unit> {
        return try {
            Log.d(TAG, "=== 初始化RobotController ===")
            Log.d(TAG, "目标设备名称: $deviceName")
            Log.d(TAG, "扫描超时时间: ${timeoutMs}ms")
            
            if (isInitialized) {
                Log.d(TAG, "控制器已初始化，跳过重复初始化")
                return Result.success(Unit)
            }
            
            // 检查蓝牙权限
            if (!checkBluetoothPermissions()) {
                val errorMsg = "蓝牙权限未授予，请在应用设置中授予蓝牙权限后重试"
                Log.w(TAG, "⚠️ $errorMsg")
                _connectionState.value = RobotConnectionState.Error(errorMsg)
                return Result.failure(Exception(errorMsg))
            }
            
            // 执行自动扫描和连接
            val scanResult = scanAndConnectToOpenBot(deviceName, timeoutMs)
            
            if (scanResult.isSuccess) {
                val device = scanResult.getOrNull()
                Log.d(TAG, "✅ 控制器初始化成功，已连接设备: ${device?.getDisplayName()}")
                isInitialized = true
                Result.success(Unit)
            } else {
                val error = scanResult.exceptionOrNull()
                Log.w(TAG, "⚠️ 控制器初始化失败: ${error?.message}")
                Log.w(TAG, "可能的原因:")
                Log.w(TAG, "1. 未找到名称包含 '$deviceName' 的设备")
                Log.w(TAG, "2. 设备未开机或蓝牙未启用") 
                Log.w(TAG, "3. 设备距离过远或信号被干扰")
                Log.w(TAG, "4. 设备已被其他应用连接")
                Log.w(TAG, "5. 蓝牙权限未授予")
                
                // 初始化失败不设置isInitialized为true，允许重试
                Result.failure(error ?: Exception("初始化失败"))
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ 控制器初始化异常: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun scanAndConnectToOpenBot(
        deviceName: String,
        timeoutMs: Long
    ): Result<BleDevice> {
        return try {
            Log.d(TAG, "开始扫描并连接目标设备: $deviceName (超时: ${timeoutMs}ms)")
            
            // 检查蓝牙权限
            if (!checkBluetoothPermissions()) {
                val errorMsg = "蓝牙权限未授予，请在应用设置中授予蓝牙权限"
                Log.w(TAG, "⚠️ $errorMsg")
                _connectionState.value = RobotConnectionState.Error(errorMsg)
                return Result.failure(Exception(errorMsg))
            }
            
            // 如果已经连接，先断开
            if (isConnected()) {
                Log.d(TAG, "已有连接存在，先断开当前连接")
                disconnect()
                delay(1000) // 等待断开完成
            }
            
            _connectionState.value = RobotConnectionState.Scanning
            
            // 使用超时机制扫描设备；一旦找到目标设备立即停止扫描
            val targetDevice = withTimeoutOrNull(timeoutMs) {
                scanDevices()
                    .onEach { devices ->
                        Log.d(TAG, "发现 ${devices.size} 个蓝牙设备")
                    }
                    .mapNotNull { devices ->
                        // 在当前批次中查找目标设备
                        devices.find { device ->
                            val matches = device.name?.contains(deviceName, ignoreCase = true) == true
                            Log.d(TAG, "检查设备: ${device.getDisplayName()} - 匹配: $matches")
                            matches
                        }
                    }
                    .firstOrNull().also { device ->
                        device?.let {
                            Log.d(TAG, "找到目标设备: ${it.getDisplayName()} (${it.address})")
                        }
                    }
            }
            
            // 停止扫描
            stopScanning()
            
            if (targetDevice == null) {
                val errorMsg = "在 ${timeoutMs}ms 内未找到名称包含 '$deviceName' 的设备"
                Log.w(TAG, errorMsg)
                _connectionState.value = RobotConnectionState.Error(errorMsg)
                return Result.failure(Exception(errorMsg))
            }
            
            Log.d(TAG, "开始连接目标设备: ${targetDevice.getDisplayName()}")
            
            // 连接设备
            val connectResult = connectToDevice(targetDevice)
            
            if (connectResult.isSuccess) {
                Log.d(TAG, "自动连接成功: ${targetDevice.getDisplayName()}")
                Result.success(targetDevice)
            } else {
                val error = connectResult.exceptionOrNull()
                Log.e(TAG, "自动连接失败: ${error?.message}")
                Result.failure(error ?: Exception("连接失败"))
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "扫描并连接设备异常: ${e.message}")
            _connectionState.value = RobotConnectionState.Error(e.message ?: "扫描连接异常")
            Result.failure(e)
        }
    }
    
    override fun scanDevices(): Flow<List<BleDevice>> {
        Log.d(TAG, "开始扫描蓝牙设备")
        
        // 检查蓝牙权限
        if (!checkBluetoothPermissions()) {
            Log.w(TAG, "蓝牙权限未授予，无法扫描设备")
            return flow {
                emit(emptyList<BleDevice>())
            }.onStart {
                _connectionState.value = RobotConnectionState.Error("蓝牙权限未授予，请在应用设置中授予蓝牙权限")
            }
        }
        
        // 取消之前的扫描任务
        scanJob?.cancel()
        
        return scanBleDevicesUseCase()
            .onStart {
                Log.d(TAG, "蓝牙扫描已启动")
                if (_connectionState.value !is RobotConnectionState.Connected) {
                    _connectionState.value = RobotConnectionState.Scanning
                }
            }
            .onCompletion { cause ->
                if (cause == null) {
                    Log.d(TAG, "蓝牙扫描正常完成")
                } else {
                    Log.e(TAG, "蓝牙扫描异常完成: ${cause.message}")
                }
                
                // 只有在扫描状态时才改变状态，避免覆盖连接状态
                if (_connectionState.value is RobotConnectionState.Scanning) {
                    _connectionState.value = RobotConnectionState.Disconnected
                }
            }
            .catch { error ->
                Log.e(TAG, "蓝牙扫描发生错误: ${error.message}")
                
                if (_connectionState.value is RobotConnectionState.Scanning) {
                    _connectionState.value = RobotConnectionState.Error("扫描失败: ${error.message}")
                }
                
                // 发射空列表以避免Flow中断
                emit(emptyList())
            }
    }
    
    override suspend fun stopScanning() {
        Log.d(TAG, "停止蓝牙设备扫描")
        
        scanJob?.cancel()
        scanJob = null
        
        // 只有在扫描状态时才改变状态
        if (_connectionState.value is RobotConnectionState.Scanning) {
            _connectionState.value = RobotConnectionState.Disconnected
        }
    }

    override suspend fun connectToDevice(device: BleDevice): Result<Unit> {
        return try {
            Log.d(TAG, "开始连接设备: ${device.getDisplayName()}")
            
            currentDevice = device
            _connectionState.value = RobotConnectionState.Connecting
            
            // 启动BLE连接
            connectBleDeviceUseCase(device)
                .catch { error ->
                    Log.e(TAG, "连接失败: ${error.message}")
                    _connectionState.value = RobotConnectionState.Error(error.message ?: "连接失败")
                }
                .collect { state ->
                    when (state) {
                        is ConnectionState.Connected -> {
                            Log.d(TAG, "BLE连接成功")
                            _connectionState.value = RobotConnectionState.Connected(device)
                            startReceivingData(device)
                        }
                        is ConnectionState.Connecting -> {
                            Log.d(TAG, "BLE连接中...")
                            _connectionState.value = RobotConnectionState.Connecting
                        }
                        is ConnectionState.Disconnected -> {
                            Log.d(TAG, "BLE连接断开")
                            _connectionState.value = RobotConnectionState.Disconnected
                            stopReceivingData()
                        }
                        is ConnectionState.Error -> {
                            Log.e(TAG, "BLE连接错误: ${state.message}")
                            _connectionState.value = RobotConnectionState.Error(state.message)
                        }
                    }
                }
            
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "连接异常: ${e.message}")
            _connectionState.value = RobotConnectionState.Error(e.message ?: "连接异常")
            Result.failure(e)
        }
    }
    
    override suspend fun disconnect() {
        Log.d(TAG, "断开连接")
        
        // 停止扫描
        stopScanning()
        
        // 断开底层GATT连接
        try {
            disconnectBleDevicesUseCase()
        } catch (e: Exception) {
            Log.e(TAG, "断开底层设备异常: ${e.message}")
        }
        
        currentDevice = null
        stopReceivingData()
        _connectionState.value = RobotConnectionState.Disconnected
        _robotStatus.value = RobotStatus()
    }
    
    override fun isConnected(): Boolean {
        return _connectionState.value is RobotConnectionState.Connected
    }
    
    // ============ 运动控制 ============
    
    override suspend fun moveForward(speed: Float): Result<Unit> {
        val clampedSpeed = speed.coerceIn(0f, 1f)
        val motorSpeed = (clampedSpeed * MAX_MOTOR_SPEED).toInt()
        val command = VehicleProtocol.move(motorSpeed, motorSpeed)
        Log.d(TAG, "发送前进命令: $command")
        return sendRawCommand(command)
    }
    
    override suspend fun moveBackward(speed: Float): Result<Unit> {
        val clampedSpeed = speed.coerceIn(0f, 1f)
        val motorSpeed = -(clampedSpeed * MAX_MOTOR_SPEED).toInt()
        val command = VehicleProtocol.move(motorSpeed, motorSpeed)
        Log.d(TAG, "发送后退命令: $command")
        return sendRawCommand(command)
    }
    
    override suspend fun turnLeft(speed: Float): Result<Unit> {
        val clampedSpeed = speed.coerceIn(0f, 1f)
        val motorSpeed = (clampedSpeed * MAX_MOTOR_SPEED).toInt()
        val command = VehicleProtocol.move(-motorSpeed, motorSpeed)
        Log.d(TAG, "发送左转命令: $command")
        return sendRawCommand(command)
    }
    
    override suspend fun turnRight(speed: Float): Result<Unit> {
        val clampedSpeed = speed.coerceIn(0f, 1f)
        val motorSpeed = (clampedSpeed * MAX_MOTOR_SPEED).toInt()
        val command = VehicleProtocol.move(motorSpeed, -motorSpeed)
        Log.d(TAG, "发送右转命令: $command")
        return sendRawCommand(command)
    }
    
    override suspend fun stop(): Result<Unit> {
        val command = VehicleProtocol.Commands.stop()
        Log.d(TAG, "发送停止命令: $command")
        return sendRawCommand(command)
    }
    
    override suspend fun setWheelSpeeds(leftSpeed: Float, rightSpeed: Float): Result<Unit> {
        val clampedLeft = leftSpeed.coerceIn(-1f, 1f)
        val clampedRight = rightSpeed.coerceIn(-1f, 1f)
        val leftMotorSpeed = (clampedLeft * MAX_MOTOR_SPEED).toInt()
        val rightMotorSpeed = (clampedRight * MAX_MOTOR_SPEED).toInt()
        val command = VehicleProtocol.move(leftMotorSpeed, rightMotorSpeed)
        Log.d(TAG, "发送轮速控制命令: $command")
        return sendRawCommand(command)
    }
    
    override suspend fun controlWithJoystick(x: Float, y: Float): Result<Unit> {
        // 摇杆控制逻辑：将x,y坐标转换为左右轮速度
        val clampedX = x.coerceIn(-1f, 1f)
        val clampedY = y.coerceIn(-1f, 1f)
        
        // 计算基础速度和转向
        val baseSpeed = clampedY  // Y轴控制前进后退
        val turnRate = clampedX   // X轴控制转向
        
        // 差动转向算法
        var leftSpeed = baseSpeed
        var rightSpeed = baseSpeed
        
        if (abs(turnRate) > 0.1f) {
            if (turnRate > 0) {
                // 右转：右轮减速或反转
                rightSpeed = baseSpeed * (1 - abs(turnRate))
            } else {
                // 左转：左轮减速或反转
                leftSpeed = baseSpeed * (1 - abs(turnRate))
            }
        }
        
        Log.d(TAG, "摇杆控制: x=$clampedX, y=$clampedY -> 左轮=$leftSpeed, 右轮=$rightSpeed")
        return setWheelSpeeds(leftSpeed, rightSpeed)
    }
    
    // ============ 设备控制 ============
    
    override suspend fun setHeadlight(on: Boolean): Result<Unit> {
        val brightness = if (on) MAX_LED_BRIGHTNESS else MIN_LED_BRIGHTNESS
        val command = VehicleProtocol.led(brightness, MIN_LED_BRIGHTNESS)
        Log.d(TAG, "发送头灯控制命令: $command")
        return sendRawCommand(command)
    }
    
    override suspend fun setIndicator(direction: String): Result<Unit> {
        val command = when (direction.lowercase()) {
            "left" -> VehicleProtocol.Commands.leftIndicator()
            "right" -> VehicleProtocol.Commands.rightIndicator()
            "hazard" -> VehicleProtocol.Commands.hazardLights()
            "off" -> VehicleProtocol.Commands.indicatorsOff()
            else -> VehicleProtocol.Commands.indicatorsOff()
        }
        Log.d(TAG, "发送转向灯控制命令: $command")
        return sendRawCommand(command)
    }
    
    // ============ 状态查询 ============
    
    override suspend fun getCurrentStatus(): Result<RobotStatus> {
        return try {
            // 合并缓存的状态数据
            val mergedStatus = if (statusDataCache.isNotEmpty()) {
                statusDataCache.merge()
            } else {
                _robotStatus.value
            }
            Result.success(mergedStatus)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    override suspend fun requestBatteryStatus(): Result<Unit> {
        Log.d(TAG, "请求电池状态")
        val command = VehicleProtocol.setSensorRate(SENSOR_VOLTAGE, 1000)
        return sendRawCommand(command)
    }
    
    override suspend fun requestSonarData(): Result<Unit> {
        Log.d(TAG, "请求声纳数据")
        val command = VehicleProtocol.setSensorRate(SENSOR_SPEED, 500)
        return sendRawCommand(command)
    }
    
    override suspend fun requestWheelSpeed(): Result<Unit> {
        Log.d(TAG, "请求轮速数据")
        val command = VehicleProtocol.setSensorRate(SENSOR_WHEEL, 200)
        return sendRawCommand(command)
    }
    
    // ============ VehicleProtocol 扩展功能 ============
    
    /**
     * 发送心跳包以维持连接
     */
    override suspend fun sendHeartbeat(timeout: Int): Result<Unit> {
        Log.d(TAG, "发送心跳包，超时: ${timeout}ms")
        val command = VehicleProtocol.heartbeat(timeout)
        return sendRawCommand(command)
    }
    
    /**
     * 查询设备支持的功能
     */
    override suspend fun requestFeatures(): Result<Unit> {
        Log.d(TAG, "查询设备功能")
        val command = VehicleProtocol.requestFeatures()
        return sendRawCommand(command)
    }
    
    /**
     * 设置状态LED
     */
    override suspend fun setStatusLed(color: Char, state: Int): Result<Unit> {
        Log.d(TAG, "设置状态LED: 颜色=$color, 状态=$state")
        val command = VehicleProtocol.statusLed(color, state)
        return sendRawCommand(command)
    }
    
    /**
     * 设置前灯和尾灯亮度
     */
    override suspend fun setLights(frontBrightness: Int, backBrightness: Int): Result<Unit> {
        Log.d(TAG, "设置灯光亮度: 前灯=$frontBrightness, 尾灯=$backBrightness")
        val command = VehicleProtocol.led(frontBrightness, backBrightness)
        return sendRawCommand(command)
    }
    
    /**
     * 配置传感器上报频率
     */
    override suspend fun configureSensorRate(sensorType: Char, intervalMs: Int): Result<Unit> {
        Log.d(TAG, "配置传感器: 类型=$sensorType, 间隔=${intervalMs}ms")
        val command = VehicleProtocol.setSensorRate(sensorType, intervalMs)
        return sendRawCommand(command)
    }
    
    /**
     * 启用基本传感器监控
     */
    override suspend fun enableBasicSensors(): Result<Unit> {
        Log.d(TAG, "启用基本传感器监控")
        return try {
            val commands = VehicleProtocol.Commands.enableBasicSensors()
            commands.forEach { command ->
                sendRawCommand(command).getOrThrow()
                delay(100) // 防止指令发送过快
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * 启用完整传感器监控
     */
    override suspend fun enableFullSensors(): Result<Unit> {
        Log.d(TAG, "启用完整传感器监控")
        return try {
            val commands = VehicleProtocol.Commands.enableFullSensors()
            commands.forEach { command ->
                sendRawCommand(command).getOrThrow()
                delay(100) // 防止指令发送过快
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * 禁用所有传感器
     */
    override suspend fun disableAllSensors(): Result<Unit> {
        Log.d(TAG, "禁用所有传感器")
        return try {
            val commands = VehicleProtocol.Commands.disableAllSensors()
            commands.forEach { command ->
                sendRawCommand(command).getOrThrow()
                delay(100) // 防止指令发送过快
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * 获取数据解析统计信息
     */
    fun getParseStatistics(): VehicleResponseParser.ParseStats {
        Log.d(TAG, "获取解析统计信息")
        return VehicleResponseParser.getParseStats()
    }
    
    /**
     * 重置数据解析统计
     */
    fun resetParseStatistics() {
        Log.d(TAG, "重置解析统计")
        VehicleResponseParser.resetParseStats()
    }
    
    /**
     * 验证响应格式是否有效
     */
    fun validateResponse(response: String): Boolean {
        return VehicleResponseParser.isValidResponse(response)
    }
    
    /**
     * 处理增量状态更新
     * 
     * 用于将新接收到的状态数据与当前状态智能合并
     */
    suspend fun processIncrementalUpdate(newData: ByteArray): Result<RobotStatus> {
        return try {
            val currentState = _robotStatus.value
            val updatedStatus = VehicleResponseParser.parseIncremental(currentState, newData)
            
            _robotStatus.value = updatedStatus
            Log.d(TAG, "增量状态更新: ${updatedStatus.getStatusSummary()}")
            
            Result.success(updatedStatus)
        } catch (e: Exception) {
            Log.e(TAG, "增量状态更新失败: ${e.message}")
            Result.failure(e)
        }
    }
    
    // ============ 原始命令接口 ============
    
    override suspend fun sendRawCommand(command: String): Result<Unit> {
        return try {
            val device = currentDevice
            if (device == null) {
                Log.w(TAG, "设备未连接，无法发送命令: $command")
                return Result.failure(Exception("设备未连接"))
            }
            
            if (!isConnected()) {
                Log.w(TAG, "连接状态异常，无法发送命令: $command")
                return Result.failure(Exception("连接状态异常"))
            }
            
            // 验证命令格式是否符合协议规范
            val isValidCommand = VehicleProtocol.Validator.isValidCommand(command)
            if (!isValidCommand) {
                Log.w(TAG, "警告：命令格式可能不符合协议规范: $command")
                // 注意：这里只是警告，不阻止发送，因为可能有未定义的扩展命令
            }
            
            Log.d(TAG, "发送命令: $command (格式验证: ${if (isValidCommand) "通过" else "警告"})")
            val data = command.toByteArray(Charsets.UTF_8)
            
            sendBleDataUseCase(device, data)
                .collect { success ->
                    if (!success) {
                        Log.e(TAG, "命令发送失败: $command")
                    } else {
                        Log.d(TAG, "命令发送成功: $command")
                    }
                }
            
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "发送命令异常: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun sendRawData(data: ByteArray): Result<Unit> {
        return try {
            val device = currentDevice
            if (device == null) {
                return Result.failure(Exception("设备未连接"))
            }
            
            if (!isConnected()) {
                return Result.failure(Exception("连接状态异常"))
            }
            
            sendBleDataUseCase(device, data)
                .collect { success ->
                    if (!success) {
                        Log.e(TAG, "数据发送失败")
                    }
                }
            
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    // ============ 私有方法 ============
    
    /**
     * 开始接收数据
     */
    private fun startReceivingData(device: BleDevice) {
        if (isReceivingData) return
        
        Log.d(TAG, "开始接收机器人状态数据")
        isReceivingData = true
        
        controllerScope.launch {
            try {
                receiveBleDataUseCase(device)
                    .catch { error ->
                        Log.e(TAG, "数据接收异常: ${error.message}")
                        isReceivingData = false
                    }
                    .collect { data ->
                        processReceivedData(data)
                    }
            } catch (e: Exception) {
                Log.e(TAG, "启动数据接收异常: ${e.message}")
                isReceivingData = false
            }
        }
        
        // 启动定期状态查询
//        startPeriodicStatusUpdate()
    }
    
    /**
     * 停止接收数据
     */
    private fun stopReceivingData() {
        Log.d(TAG, "停止接收数据")
        isReceivingData = false
        statusDataCache.clear()
    }
    
    /**
     * 处理接收到的数据
     */
    private fun processReceivedData(data: ByteArray) {
        try {
            Log.d(TAG, "接收到原始数据: ${data.size} 字节")
            
            // 使用 VehicleResponseParser 解析数据，包含统计和验证
            val robotStatus = VehicleResponseParser.parseWithStats(data)
            
            Log.d(TAG, "解析结果: ${robotStatus.getStatusSummary()}")
            
            // 检查是否有有效的解析结果
            if (robotStatus.battery != null || 
                robotStatus.sonar != null || 
                robotStatus.wheelSpeed != null || 
                robotStatus.readyState != null || 
                robotStatus.featureConfig != null) {
                
                // 添加到缓存
                statusDataCache.add(robotStatus)
                
                // 保持缓存大小合理
                if (statusDataCache.size > 10) {
                    statusDataCache.removeAt(0)
                }
                
                // 合并状态并更新
                val mergedStatus = statusDataCache.merge()
                _robotStatus.value = mergedStatus
                
                Log.d(TAG, "状态更新成功: ${mergedStatus.getStatusSummary()}")
            } else {
                // 即使没有解析出具体字段，也记录原始数据
                Log.d(TAG, "未解析出具体状态字段，原始数据: ${robotStatus.rawData}")
                if (robotStatus.rawData.isNotBlank()) {
                    statusDataCache.add(robotStatus)
                }
            }
            
            // 定期输出解析统计信息
            val stats = VehicleResponseParser.getParseStats()
            if (stats.totalReceived % 50 == 0) { // 每50个数据包输出一次统计
                Log.i(TAG, "解析统计: 总接收=${stats.totalReceived}, 成功=${stats.successfullyParsed}, " +
                          "错误=${stats.parseErrors}, 成功率=${String.format("%.1f", stats.successRate * 100)}%")
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "数据处理异常: ${e.message}")
            
            // 即使处理失败，也尝试保存原始数据
            try {
                val rawText = String(data, Charsets.UTF_8)
                val fallbackStatus = RobotStatus(rawData = rawText)
                statusDataCache.add(fallbackStatus)
            } catch (fallbackException: Exception) {
                Log.e(TAG, "备用数据处理也失败: ${fallbackException.message}")
            }
        }
    }
    
    /**
     * 启动定期状态更新
     */
    private fun startPeriodicStatusUpdate() {
        controllerScope.launch {
            // 首次连接时启用基本传感器监控
            try {
                enableBasicSensors()
                delay(1000)
                requestFeatures() // 查询设备功能
            } catch (e: Exception) {
                Log.e(TAG, "初始化传感器配置失败: ${e.message}")
            }
            
            while (isReceivingData && isConnected()) {
                try {
                    // 发送心跳包维持连接 (每2秒)
                    sendHeartbeat(2000)
                    delay(2000)
                    
                    // 定期检查传感器状态 (每10秒)
                    if (System.currentTimeMillis() % 10000 < 2000) {
                        requestBatteryStatus()
                        delay(500)
                        requestSonarData()
                        delay(500)
                        requestWheelSpeed()
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "定期状态更新异常: ${e.message}")
                    break
                }
            }
        }
    }
    
    // ============ 带执行时间的控制接口实现 ============
    
    override suspend fun moveForwardTimed(duration: Long, speed: Float): Result<Unit> {
        Log.d(TAG, "⬆️ 定时前进: 速度=$speed, 持续时间=${duration}ms")
        
        return try {
            moveForward(speed).getOrThrow()
            delay(duration)
            stop().getOrThrow()
            Log.d(TAG, "✅ 定时前进完成")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "❌ 定时前进失败: ${e.message}")
            stop()
            Result.failure(e)
        }
    }
    
    override suspend fun moveBackwardTimed(duration: Long, speed: Float): Result<Unit> {
        Log.d(TAG, "⬇️ 定时后退: 速度=$speed, 持续时间=${duration}ms")
        
        return try {
            moveBackward(speed).getOrThrow()
            delay(duration)
            stop().getOrThrow()
            Log.d(TAG, "✅ 定时后退完成")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "❌ 定时后退失败: ${e.message}")
            stop()
            Result.failure(e)
        }
    }
    
    override suspend fun turnLeftTimed(duration: Long, speed: Float): Result<Unit> {
        Log.d(TAG, "⬅️ 定时左转: 速度=$speed, 持续时间=${duration}ms")
        
        return try {
            turnRight(speed).getOrThrow()
            delay(duration)
            stop().getOrThrow()
            Log.d(TAG, "✅ 定时左转完成")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "❌ 定时左转失败: ${e.message}")
            stop()
            Result.failure(e)
        }
    }
    
    override suspend fun turnRightTimed(duration: Long, speed: Float): Result<Unit> {
        Log.d(TAG, "➡️ 定时右转: 速度=$speed, 持续时间=${duration}ms")
        
        return try {
            turnLeft(speed).getOrThrow()
            delay(duration)
            stop().getOrThrow()
            Log.d(TAG, "✅ 定时右转完成")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "❌ 定时右转失败: ${e.message}")
            stop()
            Result.failure(e)
        }
    }
    
    override suspend fun driveSquare(
        sideLength: Long,
        speed: Float,
        turnSpeed: Float
    ): Result<Unit> {
        Log.d(TAG, "🔲 执行方形路径运动: 边长=${sideLength}ms, 速度=$speed, 转向速度=$turnSpeed")
        
        return try {
            repeat(4) { side ->
                Log.d(TAG, "🔲 方形路径第${side + 1}边")
                
                // 前进一边
                moveForward(speed).getOrThrow()
                delay(sideLength)
                
                // 停止并转向
                stop().getOrThrow()
                delay(200) // 短暂停顿
                
                // 右转90度
                turnRight(turnSpeed).getOrThrow()
                delay(1000) // 转向时间
                
                stop().getOrThrow()
                delay(200) // 短暂停顿
            }
            
            Log.d(TAG, "✅ 方形路径运动完成")
            Result.success(Unit)
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ 方形路径运动失败: ${e.message}")
            stop()
            Result.failure(e)
        }
    }
    
    override suspend fun driveCircle(
        duration: Long,
        leftSpeed: Float,
        rightSpeed: Float
    ): Result<Unit> {
        Log.d(TAG, "⭕ 执行圆形路径运动: 持续时间=${duration}ms, 左轮=$leftSpeed, 右轮=$rightSpeed")
        
        return try {
            setWheelSpeeds(leftSpeed, rightSpeed).getOrThrow()
            delay(duration)
            stop().getOrThrow()
            
            Log.d(TAG, "✅ 圆形路径运动完成")
            Result.success(Unit)
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ 圆形路径运动失败: ${e.message}")
            stop()
            Result.failure(e)
        }
    }
    
    override suspend fun driveFigureEight(
        loopDuration: Long,
        speed: Float
    ): Result<Unit> {
        Log.d(TAG, "8️⃣ 执行8字形路径运动: 环持续时间=${loopDuration}ms, 基础速度=$speed")
        
        return try {
            // 第一个环（右转）
            Log.d(TAG, "8️⃣ 第一个环（右转）")
            val leftSpeedHigh = speed + 0.15f
            val rightSpeedLow = speed - 0.15f
            setWheelSpeeds(leftSpeedHigh.coerceIn(0f, 1f), rightSpeedLow.coerceIn(0f, 1f)).getOrThrow()
            delay(loopDuration)
            
            // 中间直行
            moveForward(speed).getOrThrow()
            delay(500)
            
            // 第二个环（左转）
            Log.d(TAG, "8️⃣ 第二个环（左转）")
            val leftSpeedLow = speed - 0.15f
            val rightSpeedHigh = speed + 0.15f
            setWheelSpeeds(leftSpeedLow.coerceIn(0f, 1f), rightSpeedHigh.coerceIn(0f, 1f)).getOrThrow()
            delay(loopDuration)
            
            stop().getOrThrow()
            
            Log.d(TAG, "✅ 8字形路径运动完成")
            Result.success(Unit)
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ 8字形路径运动失败: ${e.message}")
            stop()
            Result.failure(e)
        }
    }
    
    // ============ 系统控制接口实现 ============
    
    override suspend fun emergencyStop(): Result<Unit> {
        Log.d(TAG, "🚨 执行紧急停车序列")
        
        return try {
            // 立即停止
            stop().getOrThrow()
            
            // 开启警示灯
            setIndicator("hazard").getOrThrow()
            
            // 设置红色闪烁状态LED
            setStatusLed('r', 2).getOrThrow()
            
            // 关闭前灯，开启后灯
            setLights(0, 255).getOrThrow()
            
            Log.d(TAG, "✅ 紧急停车序列完成")
            Result.success(Unit)
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ 紧急停车序列失败: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun lightTest(): Result<Unit> {
        Log.d(TAG, "💡 执行灯光测试序列")
        
        return try {
            // 前灯测试
            Log.d(TAG, "💡 测试前灯")
            setLights(255, 0).getOrThrow()
            delay(500)
            
            // 后灯测试
            Log.d(TAG, "💡 测试后灯")
            setLights(0, 255).getOrThrow()
            delay(500)
            
            // 状态LED测试 - 各种颜色
            val colors = listOf('r', 'g', 'b', 'y', 'c', 'm', 'w')
            for (color in colors) {
                Log.d(TAG, "💡 测试状态LED: $color")
                setStatusLed(color, 1).getOrThrow()
                delay(200)
            }
            
            // 转向灯测试
            Log.d(TAG, "💡 测试左转向灯")
            setIndicator("left").getOrThrow()
            delay(500)
            
            Log.d(TAG, "💡 测试右转向灯")
            setIndicator("right").getOrThrow()
            delay(500)
            
            Log.d(TAG, "💡 测试双闪")
            setIndicator("hazard").getOrThrow()
            delay(500)
            
            // 关闭所有灯光
            setLights(0, 0).getOrThrow()
            setStatusLed('g', 1).getOrThrow() // 恢复绿色常亮
            setIndicator("off").getOrThrow()
            
            Log.d(TAG, "✅ 灯光测试序列完成")
            Result.success(Unit)
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ 灯光测试序列失败: ${e.message}")
            Result.failure(e)
        }
    }
    
    override suspend fun systemSelfTest(): Result<Unit> {
        Log.d(TAG, "🔍 执行系统自检序列")
        
        return try {
            // 设置黄色闪烁LED表示自检中
            setStatusLed('y', 2).getOrThrow()
            
            // 查询设备功能
            Log.d(TAG, "🔍 查询设备功能")
            requestFeatures().getOrThrow()
            delay(500)
            
            // 启用传感器
            Log.d(TAG, "🔍 启用传感器")
            enableBasicSensors().getOrThrow()
            delay(500)
            
            // 运动测试
            Log.d(TAG, "🔍 运动系统测试")
            moveForward(0.3f).getOrThrow()
            delay(200)
            stop().getOrThrow()
            delay(200)
            
            moveBackward(0.3f).getOrThrow()
            delay(200)
            stop().getOrThrow()
            delay(200)
            
            turnLeft(0.3f).getOrThrow()
            delay(200)
            stop().getOrThrow()
            delay(200)
            
            turnRight(0.3f).getOrThrow()
            delay(200)
            stop().getOrThrow()
            
            // 灯光快速测试
            Log.d(TAG, "🔍 灯光系统测试")
            setLights(128, 0).getOrThrow()
            delay(200)
            setLights(0, 128).getOrThrow()
            delay(200)
            setLights(0, 0).getOrThrow()
            
            // 自检完成，设置绿色常亮
            setStatusLed('g', 1).getOrThrow()
            
            Log.d(TAG, "✅ 系统自检序列完成")
            Result.success(Unit)
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ 系统自检序列失败: ${e.message}")
            // 自检失败，设置红色闪烁
            try {
                setStatusLed('r', 2)
            } catch (ignored: Exception) {}
            Result.failure(e)
        }
    }
    
    override suspend fun demoSequence(): Result<Unit> {
        Log.d(TAG, "🎭 执行演示序列")
        
        return try {
            // 设置蓝色闪烁表示演示模式
            setStatusLed('b', 2).getOrThrow()
            
            // 灯光展示
            Log.d(TAG, "🎭 灯光展示")
            lightTest().getOrThrow()
            delay(500)
            
            // 运动展示
            Log.d(TAG, "🎭 基础运动展示")
            moveForwardTimed(1000, 0.5f).getOrThrow()
            delay(500)
            
            moveBackwardTimed(1000, 0.5f).getOrThrow()
            delay(500)
            
            turnLeftTimed(1000, 0.4f).getOrThrow()
            delay(500)
            
            turnRightTimed(1000, 0.4f).getOrThrow()
            delay(500)
            
            // 路径演示
            Log.d(TAG, "🎭 路径运动展示")
            driveCircle(2000, 0.5f, 0.3f).getOrThrow()
            delay(500)
            
            // 演示完成
            setStatusLed('g', 1).getOrThrow()
            
            Log.d(TAG, "✅ 演示序列完成")
            Result.success(Unit)
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ 演示序列失败: ${e.message}")
            try {
                stop()
                setStatusLed('r', 1)
            } catch (ignored: Exception) {}
            Result.failure(e)
        }
    }
    
    override suspend fun safeShutdown(): Result<Unit> {
        Log.d(TAG, "🔒 执行安全关机序列")
        
        return try {
            // 立即停止运动
            stop().getOrThrow()
            
            // 关闭所有灯光
            setLights(0, 0).getOrThrow()
            setIndicator("off").getOrThrow()
            
            // 禁用传感器
            disableAllSensors().getOrThrow()
            
            // 设置白色常亮表示安全状态
            setStatusLed('w', 1).getOrThrow()
            
            delay(500)
            
            // 关闭状态LED
            setStatusLed('w', 0).getOrThrow()
            
            Log.d(TAG, "✅ 安全关机序列完成")
            Result.success(Unit)
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ 安全关机序列失败: ${e.message}")
            Result.failure(e)
        }
    }
} 