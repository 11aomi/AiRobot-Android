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

/**
 * 机器人控制器实现
 * 
 * 整合BLE通信和小车控制逻辑，提供统一的控制接口
 * 负责协议解析、状态管理和命令转换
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
        
        // 控制命令协议
        private const val CMD_MOVE_FORWARD = "c1,%.1f,%.1f"      // 前进: c1,leftSpeed,rightSpeed
        private const val CMD_MOVE_BACKWARD = "c2,%.1f,%.1f"     // 后退: c2,leftSpeed,rightSpeed
        private const val CMD_TURN_LEFT = "c3,%.1f"              // 左转: c3,speed
        private const val CMD_TURN_RIGHT = "c4,%.1f"             // 右转: c4,speed
        private const val CMD_STOP = "c0"                        // 停止: c0
        private const val CMD_SET_WHEELS = "w%.1f,%.1f"          // 设置轮速: w<left>,<right>
        private const val CMD_HEADLIGHT_ON = "lf1"               // 开头灯: lf1
        private const val CMD_HEADLIGHT_OFF = "lf0"              // 关头灯: lf0
        private const val CMD_INDICATOR_LEFT = "il1"             // 左转向灯: il1
        private const val CMD_INDICATOR_RIGHT = "ir1"            // 右转向灯: ir1
        private const val CMD_INDICATOR_OFF = "i0"               // 关转向灯: i0
        private const val CMD_REQUEST_STATUS = "s"               // 请求状态
        private const val CMD_REQUEST_BATTERY = "v"              // 请求电池状态
        private const val CMD_REQUEST_SONAR = "s"                // 请求声纳数据
        private const val CMD_REQUEST_WHEELS = "w"               // 请求轮速数据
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
        val command = CMD_MOVE_FORWARD.format(clampedSpeed * 255, clampedSpeed * 255)
        Log.d(TAG, "发送前进命令: $command")
        return sendRawCommand(command)
    }
    
    override suspend fun moveBackward(speed: Float): Result<Unit> {
        val clampedSpeed = speed.coerceIn(0f, 1f)
        val command = CMD_MOVE_BACKWARD.format(clampedSpeed * 255, clampedSpeed * 255)
        Log.d(TAG, "发送后退命令: $command")
        return sendRawCommand(command)
    }
    
    override suspend fun turnLeft(speed: Float): Result<Unit> {
        val clampedSpeed = speed.coerceIn(0f, 1f)
        val command = CMD_TURN_LEFT.format(clampedSpeed * 255)
        Log.d(TAG, "发送左转命令: $command")
        return sendRawCommand(command)
    }
    
    override suspend fun turnRight(speed: Float): Result<Unit> {
        val clampedSpeed = speed.coerceIn(0f, 1f)
        val command = CMD_TURN_RIGHT.format(clampedSpeed * 255)
        Log.d(TAG, "发送右转命令: $command")
        return sendRawCommand(command)
    }
    
    override suspend fun stop(): Result<Unit> {
        Log.d(TAG, "发送停止命令: $CMD_STOP")
        return sendRawCommand(CMD_STOP)
    }
    
    override suspend fun setWheelSpeeds(leftSpeed: Float, rightSpeed: Float): Result<Unit> {
        val clampedLeft = leftSpeed.coerceIn(-1f, 1f) * 255
        val clampedRight = rightSpeed.coerceIn(-1f, 1f) * 255
        val command = CMD_SET_WHEELS.format(clampedLeft, clampedRight)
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
        val command = if (on) CMD_HEADLIGHT_ON else CMD_HEADLIGHT_OFF
        Log.d(TAG, "发送头灯控制命令: $command")
        return sendRawCommand(command)
    }
    
    override suspend fun setIndicator(direction: String): Result<Unit> {
        val command = when (direction.lowercase()) {
            "left" -> CMD_INDICATOR_LEFT
            "right" -> CMD_INDICATOR_RIGHT
            "off" -> CMD_INDICATOR_OFF
            else -> CMD_INDICATOR_OFF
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
        return sendRawCommand(CMD_REQUEST_BATTERY)
    }
    
    override suspend fun requestSonarData(): Result<Unit> {
        Log.d(TAG, "请求声纳数据")
        return sendRawCommand(CMD_REQUEST_SONAR)
    }
    
    override suspend fun requestWheelSpeed(): Result<Unit> {
        Log.d(TAG, "请求轮速数据")
        return sendRawCommand(CMD_REQUEST_WHEELS)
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
            
            Log.d(TAG, "发送命令: $command")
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
        startPeriodicStatusUpdate()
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
            val text = String(data, Charsets.UTF_8).trim()
            Log.d(TAG, "接收到数据: $text")
            
            if (text.isNotEmpty()) {
                // 解析机器人状态
                val robotStatus = text.toRobotStatus()
                
                // 添加到缓存
                statusDataCache.add(robotStatus)
                
                // 保持缓存大小合理
                if (statusDataCache.size > 10) {
                    statusDataCache.removeAt(0)
                }
                
                // 合并状态并更新
                val mergedStatus = statusDataCache.merge()
                _robotStatus.value = mergedStatus
                
                Log.d(TAG, "状态更新: ${mergedStatus.getStatusSummary()}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "数据处理异常: ${e.message}")
        }
    }
    
    /**
     * 启动定期状态更新
     */
    private fun startPeriodicStatusUpdate() {
        controllerScope.launch {
            while (isReceivingData && isConnected()) {
                try {
                    // 每5秒请求一次状态更新
                    delay(5000)
                    requestBatteryStatus()
                    delay(1000)
                    requestSonarData()
                    delay(1000)
                    requestWheelSpeed()
                } catch (e: Exception) {
                    Log.e(TAG, "定期状态更新异常: ${e.message}")
                    break
                }
            }
        }
    }
} 