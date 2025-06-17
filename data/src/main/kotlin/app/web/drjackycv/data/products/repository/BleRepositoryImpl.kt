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
    }

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter
    private val bluetoothLeScanner: BluetoothLeScanner? = bluetoothAdapter?.bluetoothLeScanner
    
    private val connectedDevices = mutableMapOf<String, BluetoothGatt>()
    private val discoveredDevices = mutableMapOf<String, BleDevice>() // 改为Map以便更新设备信息
    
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
                                    Log.d(TAG, "所有必需的特征都已找到，连接成功！")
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
                            
                            Log.d(TAG, "连接成功！")
                            
                            // 连接成功后停止扫描
                            Log.d(TAG, "连接成功，停止蓝牙扫描以节省资源")
                            stopCurrentScan()
                            
                            // 标记连接完成并发送成功状态
                            connectionCompleted = true
                            if (continuation.isActive) {
                                continuation.resume(ConnectionState.Connected)
                            }
                        } else {
                            Log.e(TAG, "服务发现失败: $status")
                            connectionCompleted = true
                            if (continuation.isActive) {
                                continuation.resume(ConnectionState.Error("服务发现失败: $status"))
                            }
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
        Log.d(TAG, "=== 开始发送数据 ===")
        Log.d(TAG, "目标设备: ${device.getDisplayName()} (${device.address})")
        Log.d(TAG, "数据长度: ${data.size} 字节")
        Log.d(TAG, "数据内容: ${data.joinToString(" ") { "%02X".format(it) }}")
        
        val gatt = connectedDevices[device.address] 
            ?: throw IllegalStateException("设备未连接: ${device.address}")
        
        Log.d(TAG, "获取到GATT连接")
        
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
        
        // 使用写入特征进行数据发送
        val characteristic = service.getCharacteristic(WRITE_CHARACTERISTIC_UUID)
        if (characteristic == null) {
            Log.e(TAG, "未找到写入特征: $WRITE_CHARACTERISTIC_UUID")
            Log.e(TAG, "可用的特征:")
            service.characteristics.forEach { availableChar ->
                Log.e(TAG, "  - ${availableChar.uuid} (属性: ${availableChar.properties})")
            }
            throw IllegalStateException("未找到写入特征: $WRITE_CHARACTERISTIC_UUID\n请检查ESP32设备的特征配置是否正确")
        }
        
        Log.d(TAG, "找到写入特征: $WRITE_CHARACTERISTIC_UUID")
        Log.d(TAG, "特征属性: ${characteristic.properties}")
        
        // 检查特征是否支持写入（WriteWithoutResponse）
        if ((characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) == 0) {
            Log.e(TAG, "特征不支持WriteWithoutResponse操作")
            throw IllegalStateException("特征不支持WriteWithoutResponse操作")
        }
        
        Log.d(TAG, "特征支持WriteWithoutResponse操作")
        
        val gattCallback = object : BluetoothGattCallback() {
            override fun onCharacteristicWrite(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                status: Int
            ) {
                val success = status == BluetoothGatt.GATT_SUCCESS
                Log.d(TAG, "数据写入完成: ${if (success) "成功" else "失败"}, 状态码: $status")
                trySend(success)
                if (!success) {
                    Log.e(TAG, "写入失败，状态码: $status")
                    close(Exception("写入失败，状态码: $status"))
                }
            }
        }
        
        // 设置写入类型为WriteWithoutResponse
        characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        characteristic.value = data
        Log.d(TAG, "设置特征值和写入类型")
        
        val writeSuccess = gatt.writeCharacteristic(characteristic)
        Log.d(TAG, "写入操作启动: ${if (writeSuccess) "成功" else "失败"}")
        
        if (!writeSuccess) {
            Log.e(TAG, "无法启动写入操作")
            trySend(false)
            close(Exception("无法启动写入操作"))
        }
        
        awaitClose {
            Log.d(TAG, "数据发送清理完成")
        }
    }

    @SuppressLint("MissingPermission")
    override fun receiveData(device: BleDevice): Flow<ByteArray> = callbackFlow {
        Log.d(TAG, "=== 开始接收数据 ===")
        Log.d(TAG, "目标设备: ${device.getDisplayName()} (${device.address})")
        
        val gatt = connectedDevices[device.address] 
            ?: throw IllegalStateException("设备未连接: ${device.address}")
        
        Log.d(TAG, "获取到GATT连接")
        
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
        
        val gattCallback = object : BluetoothGattCallback() {
            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray
            ) {
                Log.d(TAG, "收到数据通知: ${value.size} 字节")
                Log.d(TAG, "数据内容: ${value.joinToString(" ") { "%02X".format(it) }}")
                trySend(value)
            }
            
            override fun onDescriptorWrite(
                gatt: BluetoothGatt,
                descriptor: BluetoothGattDescriptor,
                status: Int
            ) {
                Log.d(TAG, "描述符写入完成: ${if (status == BluetoothGatt.GATT_SUCCESS) "成功" else "失败"}, 状态码: $status")
                Log.d(TAG, "描述符UUID: ${descriptor.uuid}")
                Log.d(TAG, "写入的值: ${descriptor.value?.joinToString(" ") { "%02X".format(it) }}")
                
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    Log.e(TAG, "启用通知失败，状态码: $status")
                    close(Exception("启用通知失败，状态码: $status"))
                } else {
                    Log.d(TAG, "通知已成功启用，开始监听数据...")
                }
            }
        }
        
        // 启用通知
        Log.d(TAG, "启用特征通知...")
        val notificationEnabled = gatt.setCharacteristicNotification(characteristic, true)
        Log.d(TAG, "设置特征通知: ${if (notificationEnabled) "成功" else "失败"}")
        
        if (!notificationEnabled) {
            Log.e(TAG, "无法启用特征通知")
            throw IllegalStateException("无法启用特征通知")
        }
        
        Log.d(TAG, "写入客户端配置描述符以启用通知...")
        Log.d(TAG, "使用CLIENT_CHARACTERISTIC_CONFIG_UUID: $CLIENT_CHARACTERISTIC_CONFIG_UUID")
        
        descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        Log.d(TAG, "设置描述符值: ${BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE.joinToString(" ") { "%02X".format(it) }}")
        
        val descriptorWriteSuccess = gatt.writeDescriptor(descriptor)
        Log.d(TAG, "描述符写入操作启动: ${if (descriptorWriteSuccess) "成功" else "失败"}")
        
        if (!descriptorWriteSuccess) {
            Log.e(TAG, "无法写入描述符以启用通知")
            throw IllegalStateException("无法写入描述符以启用通知")
        }
        
        awaitClose {
            Log.d(TAG, "停止数据接收，清理资源...")
            try {
                Log.d(TAG, "禁用特征通知...")
                gatt.setCharacteristicNotification(characteristic, false)
                
                Log.d(TAG, "写入描述符以禁用通知...")
                descriptor.value = BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE
                Log.d(TAG, "设置描述符值: ${BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE.joinToString(" ") { "%02X".format(it) }}")
                
                gatt.writeDescriptor(descriptor)
                Log.d(TAG, "数据接收清理完成")
            } catch (e: Exception) {
                Log.e(TAG, "清理时发生异常: ${e.message}")
            }
        }
    } // 移除超时限制，让数据接收保持长连接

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
} 