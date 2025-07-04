package app.web.drjackycv.data.products.repository

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import app.web.drjackycv.data.products.toDomain
import app.web.drjackycv.domain.base.ConnectionState
import app.web.drjackycv.domain.products.entity.BleDevice
import app.web.drjackycv.domain.products.repository.BleRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.timeout
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.currentCoroutineContext

@Singleton
class BleRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : BleRepository {

    companion object {
        private const val TAG = "BleRepositoryImpl"
        // ESP32 OpenBot设备的UUID配置
        private val SERVICE_UUID = UUID.fromString("61653dc3-4021-4d1e-ba83-8b4eec61d613") // 自定义服务
        private val NOTIFY_CHARACTERISTIC_UUID = UUID.fromString("9BF1103B-834C-47CF-B149-C9E4BCF778A7") // 通知特征（接收数据）
        private val WRITE_CHARACTERISTIC_UUID = UUID.fromString("06386C14-86EA-4D71-811C-48F97C58F8C9") // 写入特征（发送数据）
        private val CLIENT_CHARACTERISTIC_CONFIG_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb") // 标准客户端配置描述符
        
        // MTU相关常量
        private const val DEFAULT_MTU = 23  // 默认MTU大小
        private const val REQUESTED_MTU = 512  // 请求的MTU大小
        private const val ATT_HEADER_SIZE = 3  // ATT协议头部大小
    }

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter
    private val bluetoothLeScanner: BluetoothLeScanner? = bluetoothAdapter?.bluetoothLeScanner
    
    private val connectedDevices = mutableMapOf<String, BluetoothGatt>()
    private val discoveredDevices = mutableMapOf<String, BleDevice>() // 改为Map以便更新设备信息
    private val deviceMtuSizes = mutableMapOf<String, Int>() // 存储每个设备的MTU大小
    
    // 扫描状态管理
    private var currentScanCallback: ScanCallback? = null
    private var isScanning = false

    init {
        Log.d(TAG, "=== BleRepositoryImpl 初始化 ===")
        Log.d(TAG, "蓝牙适配器状态: ${bluetoothAdapter?.isEnabled}")
        Log.d(TAG, "蓝牙扫描器可用: ${bluetoothLeScanner != null}")
        Log.d(TAG, "服务UUID: $SERVICE_UUID")
        Log.d(TAG, "通知特征UUID: $NOTIFY_CHARACTERISTIC_UUID")
        Log.d(TAG, "写入特征UUID: $WRITE_CHARACTERISTIC_UUID")
        Log.d(TAG, "客户端配置描述符UUID: $CLIENT_CHARACTERISTIC_CONFIG_UUID")
        Log.d(TAG, "默认MTU: $DEFAULT_MTU 字节")
        Log.d(TAG, "请求MTU: $REQUESTED_MTU 字节")
    }

    /**
     * 检查蓝牙权限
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

    @SuppressLint("MissingPermission")
    override fun scanDevices(): Flow<List<BleDevice>> = callbackFlow {
        Log.d(TAG, "=== 开始扫描蓝牙设备 ===")
        
        // 检查权限
        if (!checkBluetoothPermissions()) {
            Log.e(TAG, "权限检查失败，无法扫描设备")
            close(Exception("缺少蓝牙权限，请在设置中授予权限"))
            return@callbackFlow
        }
        
        // 检查蓝牙是否可用
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
            Log.e(TAG, "蓝牙不可用 - 适配器: ${bluetoothAdapter != null}, 已启用: ${bluetoothAdapter?.isEnabled}")
            close(Exception("蓝牙不可用或未开启"))
            return@callbackFlow
        }
        
        Log.d(TAG, "清空已发现设备列表")
        discoveredDevices.clear()
        
        val scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device
                device.address?.let { address ->
                    val bleDevice = result.toDomain()
                    Log.d(TAG, "发现设备: ${bleDevice.getDisplayName()} (${address}) RSSI: ${bleDevice.rssi}dBm")
                    
                    // 更新或添加设备信息（包括RSSI更新）
                    discoveredDevices[address] = bleDevice
                    Log.d(TAG, "当前已发现设备数量: ${discoveredDevices.size}")
                    trySend(discoveredDevices.values.toList())
                }
            }

            override fun onScanFailed(errorCode: Int) {
                val errorMessage = when (errorCode) {
                    SCAN_FAILED_ALREADY_STARTED -> "扫描已经开始"
                    SCAN_FAILED_APPLICATION_REGISTRATION_FAILED -> "应用注册失败"
                    SCAN_FAILED_FEATURE_UNSUPPORTED -> "设备不支持此功能"
                    SCAN_FAILED_INTERNAL_ERROR -> "内部错误"
                    else -> "扫描失败: $errorCode"
                }
                Log.e(TAG, "扫描失败: $errorMessage (错误码: $errorCode)")
                isScanning = false
                currentScanCallback = null
                close(Exception(errorMessage))
            }
        }

        // 保存扫描回调引用
        currentScanCallback = scanCallback
        isScanning = true
        
        Log.d(TAG, "启动BLE扫描...")
        bluetoothLeScanner?.startScan(scanCallback)
        
        awaitClose {
            Log.d(TAG, "停止BLE扫描")
            try {
                bluetoothLeScanner?.stopScan(scanCallback)
                Log.d(TAG, "扫描已停止")
            } catch (e: Exception) {
                Log.e(TAG, "停止扫描时发生异常: ${e.message}")
            }
            isScanning = false
            currentScanCallback = null
            discoveredDevices.clear()
            Log.d(TAG, "已清空设备列表")
        }
    }

    @SuppressLint("MissingPermission")
    override fun connectToDevice(device: BleDevice): Flow<ConnectionState> = flow {
        Log.d(TAG, "=== 开始连接设备 ===")
        Log.d(TAG, "设备信息: ${device.getDisplayName()} (${device.address})")
        
        // 检查权限
        if (!checkBluetoothPermissions()) {
            Log.e(TAG, "权限检查失败，无法连接设备")
            emit(ConnectionState.Error("缺少蓝牙权限，请在设置中授予权限"))
            return@flow
        }
        
        val bluetoothDevice = bluetoothAdapter?.getRemoteDevice(device.address)
            ?: throw IllegalStateException("蓝牙适配器不可用")
        
        Log.d(TAG, "获取到蓝牙设备: ${bluetoothDevice.address}")
        
        // 首先发送连接中状态
        emit(ConnectionState.Connecting)
        
        // 使用withTimeoutOrNull来处理超时
        val result = withTimeoutOrNull(60.seconds) {
            suspendCancellableCoroutine<ConnectionState> { continuation ->
                var gatt: BluetoothGatt? = null
                var isConnected = false
                var connectionCompleted = false
                
                val gattCallback = object : BluetoothGattCallback() {
                    override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                        Log.d(TAG, "连接状态变化: status=$status, newState=$newState")
                        
                        // 如果连接已经完成，忽略后续回调
                        if (connectionCompleted) {
                            Log.d(TAG, "连接已完成，忽略状态变化回调")
                            return
                        }
                        
                        when (newState) {
                            BluetoothGatt.STATE_CONNECTED -> {
                                Log.d(TAG, "设备已连接")
                                if (status == BluetoothGatt.GATT_SUCCESS) {
                                    connectedDevices[device.address] = gatt
                                    isConnected = true
                                    Log.d(TAG, "开始发现服务...")
                                    // 发现服务
                                    if (!gatt.discoverServices()) {
                                        Log.e(TAG, "无法开始服务发现")
                                        connectionCompleted = true
                                        if (continuation.isActive) {
                                            continuation.resume(ConnectionState.Error("无法开始服务发现"))
                                        }
                                    }
                                } else {
                                    Log.e(TAG, "连接失败，状态码: $status")
                                    connectionCompleted = true
                                    if (continuation.isActive) {
                                        continuation.resume(ConnectionState.Error("连接失败，状态码: $status"))
                                    }
                                }
                            }
                            BluetoothGatt.STATE_DISCONNECTED -> {
                                Log.d(TAG, "设备已断开连接")
                                connectedDevices.remove(device.address)
                                isConnected = false
                                if (!connectionCompleted) {
                                    connectionCompleted = true
                                    if (status != BluetoothGatt.GATT_SUCCESS) {
                                        Log.e(TAG, "连接断开，状态码: $status")
                                        if (continuation.isActive) {
                                            continuation.resume(ConnectionState.Error("连接断开，状态码: $status"))
                                        }
                                    } else {
                                        Log.d(TAG, "正常断开连接")
                                        if (continuation.isActive) {
                                            continuation.resume(ConnectionState.Disconnected)
                                        }
                                    }
                                }
                            }
                            BluetoothGatt.STATE_CONNECTING -> {
                                Log.d(TAG, "正在连接...")
                                // 对于连接中状态，我们不需要resume continuation
                            }
                        }
                    }

                    override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                        Log.d(TAG, "服务发现完成: status=$status")
                        
                        // 如果连接已经完成，忽略回调
                        if (connectionCompleted) {
                            Log.d(TAG, "连接已完成，忽略服务发现回调")
                            return
                        }
                        
                        if (status == BluetoothGatt.GATT_SUCCESS) {
                            val services = gatt.services
                            Log.d(TAG, "发现 ${services.size} 个服务:")
                            services.forEach { service ->
                                Log.d(TAG, "  服务UUID: ${service.uuid}")
                                service.characteristics.forEach { characteristic ->
                                    Log.d(TAG, "    特征UUID: ${characteristic.uuid}, 属性: ${characteristic.properties}")
                                    characteristic.descriptors.forEach { descriptor ->
                                        Log.d(TAG, "      描述符UUID: ${descriptor.uuid}")
                                    }
                                }
                            }
                            
                            // 分析设备服务配置
                            val analysis = analyzeDeviceServices(gatt)
                            
                            // 检查是否找到预期的服务
                            val targetService = gatt.getService(SERVICE_UUID)
                            if (targetService != null) {
                                Log.d(TAG, "✓ 找到目标服务: $SERVICE_UUID")
                                
                                // 检查特征
                                val writeChar = targetService.getCharacteristic(WRITE_CHARACTERISTIC_UUID)
                                val notifyChar = targetService.getCharacteristic(NOTIFY_CHARACTERISTIC_UUID)
                                
                                Log.d(TAG, "写入特征: ${if (writeChar != null) "✓ 找到" else "✗ 未找到"}")
                                Log.d(TAG, "通知特征: ${if (notifyChar != null) "✓ 找到" else "✗ 未找到"}")
                                
                                if (writeChar != null && notifyChar != null) {
                                    Log.d(TAG, "所有必需的特征都已找到")
                                } else {
                                    Log.w(TAG, "部分特征缺失，但连接仍然成功")
                                }
                            } else {
                                Log.w(TAG, "⚠️ 未找到目标服务: $SERVICE_UUID")
                                Log.w(TAG, "这可能是正常的，如果设备使用不同的服务UUID")
                                Log.w(TAG, "建议检查ESP32设备的服务配置")
                                
                                // 显示分析结果
                                if (analysis.service != null) {
                                    Log.i(TAG, "🔍 自动检测到可用的服务: ${analysis.service.uuid}")
                                    Log.i(TAG, "  - 写入特征: ${analysis.writeCharacteristic?.uuid ?: "未找到"}")
                                    Log.i(TAG, "  - 通知特征: ${analysis.notifyCharacteristic?.uuid ?: "未找到"}")
                                    Log.i(TAG, "建议更新代码中的UUID配置以匹配实际设备")
                                } else {
                                    Log.w(TAG, "⚠️ 未找到任何可用的服务和特征")
                                }
                            }
                            
                            // 开始MTU协商
                            Log.d(TAG, "🔄 开始MTU协商...")
                            Log.d(TAG, "🔄 当前MTU: ${DEFAULT_MTU}字节（默认），请求MTU: ${REQUESTED_MTU}字节")
                            
                            // 存储默认MTU值
                            deviceMtuSizes[device.address] = DEFAULT_MTU
                            
                            val mtuRequested = gatt.requestMtu(REQUESTED_MTU)
                            if (mtuRequested) {
                                Log.d(TAG, "✅ MTU请求已发送，等待结果...")
                            } else {
                                Log.w(TAG, "⚠️ MTU请求发送失败，将使用默认MTU: ${DEFAULT_MTU}字节")
                                // 即使MTU请求失败，连接仍然成功
                                completeConnection(device)
                            }
                        } else {
                            Log.e(TAG, "服务发现失败: $status")
                            connectionCompleted = true
                            if (continuation.isActive) {
                                continuation.resume(ConnectionState.Error("服务发现失败: $status"))
                            }
                        }
                    }
                    
                    override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
                        Log.d(TAG, "📡 MTU变化回调: mtu=$mtu, status=$status")
                        
                        if (connectionCompleted) {
                            Log.d(TAG, "连接已完成，忽略MTU变化回调")
                            return
                        }
                        
                        if (status == BluetoothGatt.GATT_SUCCESS) {
                            // 存储实际协商的MTU值
                            deviceMtuSizes[device.address] = mtu
                            val maxDataSize = mtu - ATT_HEADER_SIZE
                            
                            Log.d(TAG, "🎉 MTU协商成功！")
                            Log.d(TAG, "🎉 协商的MTU: ${mtu}字节")
                            Log.d(TAG, "🎉 ATT头部开销: ${ATT_HEADER_SIZE}字节")
                            Log.d(TAG, "🎉 最大应用数据大小: ${maxDataSize}字节")
                            Log.d(TAG, "🎉 相比默认20字节提升: ${maxDataSize - 20}字节")
                            
                            completeConnection(device)
                        } else {
                            Log.w(TAG, "⚠️ MTU协商失败: $status，使用默认MTU: ${DEFAULT_MTU}字节")
                            deviceMtuSizes[device.address] = DEFAULT_MTU
                            completeConnection(device)
                        }
                    }
                    
                    private fun completeConnection(device: BleDevice) {
                        if (connectionCompleted) return
                            
                            Log.d(TAG, "连接成功！")
                            
                            // 连接成功后停止扫描
                            Log.d(TAG, "连接成功，停止蓝牙扫描以节省资源")
                            stopCurrentScan()
                            
                            // 标记连接完成并发送成功状态
                            connectionCompleted = true
                            if (continuation.isActive) {
                                continuation.resume(ConnectionState.Connected)
                        }
                    }
                }
                
                // 设置取消回调
                continuation.invokeOnCancellation {
                    Log.d(TAG, "连接被取消，清理资源...")
                    connectionCompleted = true
                    try {
                        if (isConnected) {
                            Log.d(TAG, "断开GATT连接")
                            gatt?.disconnect()
                        }
                        gatt?.close()
                        Log.d(TAG, "GATT资源已释放")
                    } catch (e: Exception) {
                        Log.e(TAG, "取消连接时发生异常: ${e.message}")
                    }
                    connectedDevices.remove(device.address)
                    Log.d(TAG, "连接取消清理完成")
                }
                
                Log.d(TAG, "发送连接请求...")
                gatt = bluetoothDevice.connectGatt(context, false, gattCallback)
                
                if (gatt == null) {
                    Log.e(TAG, "无法创建GATT连接")
                    connectionCompleted = true
                    if (continuation.isActive) {
                        continuation.resume(ConnectionState.Error("无法创建GATT连接"))
                    }
                } else {
                    Log.d(TAG, "GATT连接已创建")
                }
            }
        }
        
        // 处理超时结果
        if (result == null) {
            Log.e(TAG, "连接超时 - 60秒内未收到响应")
            Log.e(TAG, "可能的原因:")
            Log.e(TAG, "1. 设备未开机或不在可发现模式")
            Log.e(TAG, "2. 蓝牙信号干扰或距离过远")
            Log.e(TAG, "3. 设备已被其他应用连接")
            Log.e(TAG, "4. 设备蓝牙栈出现问题")
            Log.e(TAG, "5. Android系统蓝牙服务异常")
            emit(ConnectionState.Error("连接超时，请检查：\n• 设备是否开机并可发现\n• 蓝牙是否启用\n• 距离是否过远\n• 是否有信号干扰\n• 设备是否已被其他应用连接"))
        } else {
            Log.d(TAG, "连接完成，结果: $result")
            emit(result)
        }
    }

    @SuppressLint("MissingPermission")
    override fun sendData(device: BleDevice, data: ByteArray): Flow<Boolean> = callbackFlow {
        Log.d(TAG, "准备发送数据，数据大小: ${data.size} 字节")
        
        // 获取设备的MTU大小并计算最大有效负载
        val deviceMtu = deviceMtuSizes[device.address] ?: DEFAULT_MTU
        val maxPayloadSize = deviceMtu - ATT_HEADER_SIZE
        
        Log.d(TAG, "📏 设备${device.address}的MTU信息:")
        Log.d(TAG, "📏 当前MTU: ${deviceMtu}字节")
        Log.d(TAG, "📏 ATT头部开销: ${ATT_HEADER_SIZE}字节")
        Log.d(TAG, "📏 最大有效负载: ${maxPayloadSize}字节")
        
        if (data.size > maxPayloadSize) {
            Log.w(TAG, "⚠️ 数据大小(${data.size}字节)超过最大有效负载(${maxPayloadSize}字节)")
            Log.w(TAG, "⚠️ 需要分包发送或减少数据大小")
            trySend(false)
            close()
            return@callbackFlow
        }
        
        Log.d(TAG, "✅ 数据大小符合MTU限制，可以发送")
        
        val gatt = connectedDevices[device.address] 
        if (gatt == null) {
            Log.e(TAG, "设备未连接")
            trySend(false)
            close()
            return@callbackFlow
        }
        
        val service = gatt.getService(SERVICE_UUID)
        if (service == null) {
            Log.e(TAG, "未找到服务")
            trySend(false)
            close()
            return@callbackFlow
        }

        val characteristic = service.getCharacteristic(WRITE_CHARACTERISTIC_UUID)
        if (characteristic == null) {
            Log.e(TAG, "未找到写入特征")
            trySend(false)
            close()
            return@callbackFlow
        }

        try {
            writeCharacteristic(gatt, characteristic, data) { success ->
                Log.d(TAG, "发送结果: ${if (success) "成功" else "失败"}")
                trySend(success)
                close()
            }
        } catch (e: Exception) {
            Log.e(TAG, "发送数据时发生异常", e)
            trySend(false)
            close()
        }
        
        awaitClose {
            Log.d(TAG, "发送数据流关闭")
        }
    }

    @SuppressLint("MissingPermission")
    override fun receiveData(device: BleDevice): Flow<ByteArray> = callbackFlow {
        Log.d(TAG, "=== 开始接收数据 ===")
        Log.d(TAG, "目标设备: ${device.getDisplayName()} (${device.address})")
        
        val gatt = connectedDevices[device.address] 
            ?: throw IllegalStateException("设备未连接: ${device.address}")
        
        Log.d(TAG, "获取到GATT连接")
        
        // 先分析所有服务和特征
        Log.d(TAG, "=== 设备服务分析 ===")
        gatt.services.forEach { service ->
            Log.d(TAG, "服务: ${service.uuid}")
            service.characteristics.forEach { char ->
                Log.d(TAG, "  特征: ${char.uuid}, 属性: ${char.properties}")
                // 检查是否支持通知
                if ((char.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) {
                    Log.d(TAG, "    ✓ 支持通知")
                }
                if ((char.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) {
                    Log.d(TAG, "    ✓ 支持指示")
                }
            }
        }
        
        val service = gatt.getService(SERVICE_UUID)
        if (service == null) {
            Log.e(TAG, "未找到服务: $SERVICE_UUID")
            Log.e(TAG, "可用的服务:")
            gatt.services.forEach { availableService ->
                Log.e(TAG, "  - ${availableService.uuid}")
            }
            throw IllegalStateException("未找到服务: $SERVICE_UUID\n请检查ESP32设备的服务配置是否正确")
        }
            
        Log.d(TAG, "找到服务: $SERVICE_UUID")
        
        // 使用通知特征进行数据接收
        val characteristic = service.getCharacteristic(NOTIFY_CHARACTERISTIC_UUID)
        if (characteristic == null) {
            Log.e(TAG, "未找到通知特征: $NOTIFY_CHARACTERISTIC_UUID")
            Log.e(TAG, "可用的特征:")
            service.characteristics.forEach { availableChar ->
                Log.e(TAG, "  - ${availableChar.uuid} (属性: ${availableChar.properties})")
            }
            throw IllegalStateException("未找到通知特征: $NOTIFY_CHARACTERISTIC_UUID\n请检查ESP32设备的特征配置是否正确")
        }
            
        Log.d(TAG, "找到通知特征: $NOTIFY_CHARACTERISTIC_UUID")
        Log.d(TAG, "通知特征属性: ${characteristic.properties}")
        
        // 获取标准的客户端特征配置描述符
        val descriptor = characteristic.getDescriptor(CLIENT_CHARACTERISTIC_CONFIG_UUID)
        if (descriptor == null) {
            Log.e(TAG, "未找到客户端配置描述符: $CLIENT_CHARACTERISTIC_CONFIG_UUID")
            Log.e(TAG, "可用的描述符:")
            characteristic.descriptors.forEach { availableDesc ->
                Log.e(TAG, "  - ${availableDesc.uuid}")
            }
            throw IllegalStateException("未找到客户端配置描述符: $CLIENT_CHARACTERISTIC_CONFIG_UUID\n请检查ESP32设备的描述符配置是否正确")
        }
        
        Log.d(TAG, "找到客户端配置描述符: $CLIENT_CHARACTERISTIC_CONFIG_UUID")
        Log.d(TAG, "描述符权限: ${descriptor.permissions}")
        
        // 检查特征是否支持通知
        if ((characteristic.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) == 0) {
            Log.e(TAG, "特征不支持通知")
            throw IllegalStateException("特征不支持通知")
        }
        
        Log.d(TAG, "特征支持通知")
        
        // 保存原始回调并创建新的增强回调
        var originalCallback: BluetoothGattCallback? = null
        try {
            val field = gatt.javaClass.getDeclaredField("mCallback")
            field.isAccessible = true
            originalCallback = field.get(gatt) as? BluetoothGattCallback
            Log.d(TAG, "成功获取原始回调: ${originalCallback?.javaClass?.simpleName}")
        } catch (e: Exception) {
            Log.w(TAG, "无法获取原始回调: ${e.message}")
        }
        var descriptorWritten = false
        var notificationSetup = false
        
        val enhancedCallback = object : BluetoothGattCallback() {
            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic
            ) {
                Log.d(TAG, "🎯🎯🎯 收到数据通知！🎯🎯🎯")
                val value = characteristic.value ?: byteArrayOf()
                Log.d(TAG, "🎯 数据长度: ${value.size} 字节")
                Log.d(TAG, "🎯 数据内容(HEX): ${value.joinToString(" ") { "%02X".format(it) }}")
                Log.d(TAG, "🎯 数据内容(ASCII): ${String(value, Charsets.UTF_8).replace(Regex("[\\p{Cntrl}&&[^\\n\\r]]"), "?")}")
                Log.d(TAG, "🎯 来源特征UUID: ${characteristic.uuid}")
                Log.d(TAG, "🎯 接收时间戳: ${System.currentTimeMillis()}")
                Log.d(TAG, "🎯 GATT对象: ${gatt.device?.address}")
                
                // 发送数据到Flow
                val result = trySend(value)
                if (result.isSuccess) {
                    Log.d(TAG, "✅ 数据已成功传递到Flow")
                } else {
                    Log.e(TAG, "❌ 传递数据到Flow失败: ${result.exceptionOrNull()?.message}")
                }
                
                // 同时调用原始回调
                try {
                    originalCallback?.onCharacteristicChanged(gatt, characteristic)
                    Log.d(TAG, "✅ 已调用原始回调的onCharacteristicChanged")
                } catch (e: Exception) {
                    Log.w(TAG, "调用原始回调的onCharacteristicChanged失败: ${e.message}")
                }
            }
            
            override fun onCharacteristicWrite(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                status: Int
            ) {
                Log.d(TAG, "📤 特征写入回调: status=$status")
                // 调用原始回调（如果存在）
                try {
                    originalCallback?.onCharacteristicWrite(gatt, characteristic, status)
                } catch (e: Exception) {
                    Log.w(TAG, "调用原始回调失败: ${e.message}")
                }
            }
            
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                Log.d(TAG, "🔄 连接状态变化回调: status=$status, newState=$newState")
                // 调用原始回调（如果存在）
                try {
                    originalCallback?.onConnectionStateChange(gatt, status, newState)
                } catch (e: Exception) {
                    Log.w(TAG, "调用原始回调失败: ${e.message}")
                }
            }
            
            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                Log.d(TAG, "🔍 服务发现回调: status=$status")
                // 调用原始回调（如果存在）
                try {
                    originalCallback?.onServicesDiscovered(gatt, status)
                } catch (e: Exception) {
                    Log.w(TAG, "调用原始回调失败: ${e.message}")
                }
            }
            
            override fun onDescriptorWrite(
                gatt: BluetoothGatt,
                descriptor: BluetoothGattDescriptor,
                status: Int
            ) {
                Log.d(TAG, "📝 描述符写入回调执行")
                Log.d(TAG, "📝 描述符UUID: ${descriptor.uuid}")
                Log.d(TAG, "📝 写入状态: ${if (status == BluetoothGatt.GATT_SUCCESS) "成功" else "失败"} (状态码: $status)")
                Log.d(TAG, "📝 写入的值: ${descriptor.value?.joinToString(" ") { "%02X".format(it) } ?: "null"}")
                
                descriptorWritten = true
                
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    Log.d(TAG, "🎉 通知已成功启用！")
                    Log.d(TAG, "🎉 现在应该可以接收来自ESP32的心跳包和数据了")
                    Log.d(TAG, "🎉 如果ESP32设备正在发送数据，onCharacteristicChanged回调应该会被触发")
                } else {
                    Log.e(TAG, "❌ 启用通知失败，状态码: $status")
                    close(Exception("启用通知失败，状态码: $status"))
                }
                
                // 调用原始回调（如果存在）
                try {
                    originalCallback?.onDescriptorWrite(gatt, descriptor, status)
                } catch (e: Exception) {
                    Log.w(TAG, "调用原始回调失败: ${e.message}")
                }
            }
        }
        
        // 首先设置增强的回调 - 这个步骤必须在启用通知之前完成！
        Log.d(TAG, "🔧 设置增强的GATT回调...")
        var callbackSetSuccess = false
        try {
            val field = gatt.javaClass.getDeclaredField("mCallback")
            field.isAccessible = true
            field.set(gatt, enhancedCallback)
            callbackSetSuccess = true
            Log.d(TAG, "✅ 增强回调设置成功")
            
            // 验证回调是否真的被设置
            val currentCallback = field.get(gatt)
            Log.d(TAG, "🔍 当前回调类型: ${currentCallback?.javaClass?.simpleName}")
            Log.d(TAG, "🔍 是否为我们的增强回调: ${currentCallback === enhancedCallback}")
        } catch (e: Exception) {
            Log.e(TAG, "❌ 无法设置增强回调: ${e.message}")
            Log.e(TAG, "❌ 这可能导致无法接收数据通知")
            // 不要抛出异常，继续尝试其他方法
        }
        
        // 如果回调设置失败，尝试备用方案：直接监听所有特征
        if (!callbackSetSuccess) {
            Log.w(TAG, "⚠️ 回调设置失败，尝试备用方案...")
            // 这里可以添加备用的监听逻辑
        }
        
        // 启用特征通知
        Log.d(TAG, "🔔 启用特征通知...")
        val notificationEnabled = gatt.setCharacteristicNotification(characteristic, true)
        Log.d(TAG, "🔔 设置特征通知结果: ${if (notificationEnabled) "成功" else "失败"}")
        
        if (!notificationEnabled) {
            Log.e(TAG, "❌ 无法启用特征通知")
            throw IllegalStateException("无法启用特征通知")
        }
        
        notificationSetup = true
        
        // 写入客户端配置描述符以正式启用通知
        Log.d(TAG, "📝 写入客户端配置描述符...")
        Log.d(TAG, "📝 目标描述符UUID: $CLIENT_CHARACTERISTIC_CONFIG_UUID")
        
        descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        Log.d(TAG, "📝 设置描述符值: ${BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE.joinToString(" ") { "%02X".format(it) }}")
        
        val descriptorWriteSuccess = gatt.writeDescriptor(descriptor)
        Log.d(TAG, "📝 描述符写入操作启动: ${if (descriptorWriteSuccess) "成功" else "失败"}")
        
        if (!descriptorWriteSuccess) {
            Log.e(TAG, "❌ 无法启动描述符写入操作")
            throw IllegalStateException("无法启动描述符写入操作")
        }
        
        // 添加心跳检测任务
        val heartbeatJob = kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            kotlinx.coroutines.delay(5000) // 等待5秒让通知设置完成
            var heartbeatCount = 0
            while (coroutineContext[kotlinx.coroutines.Job]?.isActive == true) {
                heartbeatCount++
                Log.d(TAG, "❤️ 心跳检测 #$heartbeatCount")
                Log.d(TAG, "❤️ 通知状态: ${if (notificationSetup) "已设置" else "未设置"}")
                Log.d(TAG, "❤️ 描述符状态: ${if (descriptorWritten) "已写入" else "未写入"}")
                Log.d(TAG, "❤️ 回调设置状态: ${if (callbackSetSuccess) "成功" else "失败"}")
                Log.d(TAG, "❤️ 等待ESP32设备发送数据...")
                Log.d(TAG, "❤️ 如果看到onNotify但没有🎯标志，说明回调替换可能失败")
                kotlinx.coroutines.delay(30000) // 每30秒检测一次
            }
        }
        
        Log.d(TAG, "🚀 数据接收设置完成，等待ESP32设备发送数据...")
        Log.d(TAG, "🚀 如果设备有心跳包，现在应该能在日志中看到 '🎯🎯🎯 收到数据通知！🎯🎯🎯' 的消息")
        
        awaitClose {
            Log.d(TAG, "🛑 开始清理数据接收资源...")
            heartbeatJob.cancel()
            
            try {
                if (notificationSetup) {
                    Log.d(TAG, "🔔 禁用特征通知...")
                    gatt.setCharacteristicNotification(characteristic, false)
                }
                
                if (descriptorWritten) {
                    Log.d(TAG, "📝 写入描述符以禁用通知...")
                    descriptor.value = BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE
                    gatt.writeDescriptor(descriptor)
                }
                
                // 恢复原始回调
                if (callbackSetSuccess) {
                    try {
                        val field = gatt.javaClass.getDeclaredField("mCallback")
                        field.isAccessible = true
                        field.set(gatt, originalCallback)
                        Log.d(TAG, "✅ 已恢复原始GATT回调")
                    } catch (e: Exception) {
                        Log.w(TAG, "⚠️ 无法恢复原始回调: ${e.message}")
                    }
                }
                
                Log.d(TAG, "✅ 数据接收清理完成")
            } catch (e: Exception) {
                Log.e(TAG, "❌ 清理时发生异常: ${e.message}")
            }
        }
    }

    /**
     * 断开所有连接的设备
     */
    @SuppressLint("MissingPermission")
    fun disconnectAllDevices() {
        Log.d(TAG, "断开所有连接的设备...")
        
        // 停止扫描
        stopCurrentScan()
        
        connectedDevices.values.forEach { gatt ->
            try {
                gatt.disconnect()
                gatt.close()
            } catch (e: Exception) {
                Log.e(TAG, "断开设备连接时发生异常: ${e.message}")
            }
        }
        connectedDevices.clear()
        Log.d(TAG, "所有设备已断开连接")
    }

    /**
     * 停止当前的蓝牙扫描
     */
    @SuppressLint("MissingPermission")
    private fun stopCurrentScan() {
        if (isScanning && currentScanCallback != null) {
            Log.d(TAG, "停止当前扫描...")
            try {
                bluetoothLeScanner?.stopScan(currentScanCallback)
                Log.d(TAG, "扫描已停止")
            } catch (e: Exception) {
                Log.e(TAG, "停止扫描时发生异常: ${e.message}")
            }
            isScanning = false
            currentScanCallback = null
        } else {
            Log.d(TAG, "当前没有进行扫描")
        }
    }

    /**
     * 手动停止蓝牙扫描
     */
    @SuppressLint("MissingPermission")
    fun stopScanning() {
        Log.d(TAG, "手动停止扫描")
        stopCurrentScan()
    }

    /**
     * 检查是否正在扫描
     */
    fun isCurrentlyScanning(): Boolean {
        return isScanning
    }

    /**
     * 自动检测设备的服务和特征配置
     */
    private fun analyzeDeviceServices(gatt: BluetoothGatt): ServiceAnalysis {
        Log.d(TAG, "=== 分析设备服务配置 ===")
        
        val services = gatt.services
        Log.d(TAG, "设备总共有 ${services.size} 个服务")
        
        var writeCharacteristic: BluetoothGattCharacteristic? = null
        var notifyCharacteristic: BluetoothGattCharacteristic? = null
        var targetService: BluetoothGattService? = null
        
        services.forEach { service ->
            Log.d(TAG, "服务: ${service.uuid}")
            service.characteristics.forEach { characteristic ->
                val properties = characteristic.properties
                Log.d(TAG, "  特征: ${characteristic.uuid}")
                Log.d(TAG, "    属性: $properties")
                
                // 查找写入特征
                if (properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0) {
                    Log.d(TAG, "    ✓ 支持WriteWithoutResponse")
                    if (writeCharacteristic == null) {
                        writeCharacteristic = characteristic
                        targetService = service
                        Log.d(TAG, "    → 选择为写入特征")
                    }
                }
                
                // 查找通知特征
                if (properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) {
                    Log.d(TAG, "    ✓ 支持Notify")
                    if (notifyCharacteristic == null) {
                        notifyCharacteristic = characteristic
                        if (targetService == null) targetService = service
                        Log.d(TAG, "    → 选择为通知特征")
                    }
                }
                
                // 显示描述符
                characteristic.descriptors.forEach { descriptor ->
                    Log.d(TAG, "      描述符: ${descriptor.uuid}")
                }
            }
        }
        
        return ServiceAnalysis(
            service = targetService,
            writeCharacteristic = writeCharacteristic,
            notifyCharacteristic = notifyCharacteristic
        )
    }
    
    /**
     * 服务分析结果
     */
    private data class ServiceAnalysis(
        val service: BluetoothGattService?,
        val writeCharacteristic: BluetoothGattCharacteristic?,
        val notifyCharacteristic: BluetoothGattCharacteristic?
    )
    
    /**
     * 写入特征值的辅助函数
     */
    @SuppressLint("MissingPermission")
    private fun writeCharacteristic(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        data: ByteArray,
        callback: (Boolean) -> Unit
    ) {
        Log.d(TAG, "=== 开始写入特征 ===")
        Log.d(TAG, "目标特征: ${characteristic.uuid}")
        Log.d(TAG, "数据长度: ${data.size} 字节")
        Log.d(TAG, "数据内容: ${data.joinToString(" ") { "%02X".format(it) }}")
        
        // 检查特征是否支持写入
        if ((characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) == 0) {
            Log.e(TAG, "特征不支持WriteWithoutResponse操作")
            callback(false)
            return
        }
        
        Log.d(TAG, "特征支持WriteWithoutResponse操作")
        
        // 创建临时回调来处理写入结果
        val originalCallback = try {
            val field = gatt.javaClass.getDeclaredField("mCallback")
            field.isAccessible = true
            field.get(gatt) as? BluetoothGattCallback
        } catch (e: Exception) {
            Log.w(TAG, "无法获取原始回调: ${e.message}")
            null
        }
        
        val writeCallback = object : BluetoothGattCallback() {
            override fun onCharacteristicWrite(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                status: Int
            ) {
                val success = status == BluetoothGatt.GATT_SUCCESS
                Log.d(TAG, "数据写入完成: ${if (success) "成功" else "失败"}, 状态码: $status")
                
                // 恢复原始回调
                try {
                    if (originalCallback != null) {
                        val field = gatt.javaClass.getDeclaredField("mCallback")
                        field.isAccessible = true
                        field.set(gatt, originalCallback)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "恢复原始回调失败: ${e.message}")
                }
                
                callback(success)
                
                // 调用原始回调
                try {
                    originalCallback?.onCharacteristicWrite(gatt, characteristic, status)
                } catch (e: Exception) {
                    Log.w(TAG, "调用原始回调失败: ${e.message}")
                }
            }
            
            // 保留其他回调方法，转发给原始回调
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                originalCallback?.onConnectionStateChange(gatt, status, newState)
            }
            
            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                originalCallback?.onServicesDiscovered(gatt, status)
            }
            
            override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                originalCallback?.onCharacteristicChanged(gatt, characteristic)
            }
            
            override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
                originalCallback?.onDescriptorWrite(gatt, descriptor, status)
            }
        }
        
        // 设置临时回调
        try {
            val field = gatt.javaClass.getDeclaredField("mCallback")
            field.isAccessible = true
            field.set(gatt, writeCallback)
        } catch (e: Exception) {
            Log.e(TAG, "设置写入回调失败: ${e.message}")
            callback(false)
            return
        }
        
        // 设置写入类型和数据
        characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        characteristic.value = data
        Log.d(TAG, "设置特征值和写入类型")
        
        // 执行写入操作
        val writeSuccess = gatt.writeCharacteristic(characteristic)
        Log.d(TAG, "写入操作启动: ${if (writeSuccess) "成功" else "失败"}")
        
        if (!writeSuccess) {
            Log.e(TAG, "无法启动写入操作")
            // 恢复原始回调
            try {
                if (originalCallback != null) {
                    val field = gatt.javaClass.getDeclaredField("mCallback")
                    field.isAccessible = true
                    field.set(gatt, originalCallback)
                }
            } catch (e: Exception) {
                Log.w(TAG, "恢复原始回调失败: ${e.message}")
            }
            callback(false)
        }
    }
} 