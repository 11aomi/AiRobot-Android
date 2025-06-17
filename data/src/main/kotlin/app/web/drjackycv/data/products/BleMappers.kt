package app.web.drjackycv.data.products

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.le.ScanResult
import app.web.drjackycv.domain.base.ConnectionState
import app.web.drjackycv.domain.products.entity.BleDevice

/**
 * 将 BluetoothDevice 转换为 domain 层的 BleDevice 模型
 * @return BleDevice 包含设备名称和地址
 */
@SuppressLint("MissingPermission")
fun BluetoothDevice.toDomain(): BleDevice = BleDevice(
    name = this.name,
    address = this.address ?: throw IllegalArgumentException("设备地址不能为空"),
    rssi = 0, // 默认值，实际值需要从 ScanResult 中获取
    deviceType = this.getDeviceTypeLabel(),
    bondState = this.getBondStateLabel()
)

/**
 * 将 ScanResult 转换为 domain 层的 BleDevice 模型
 * @return BleDevice 包含设备名称、地址和信号强度
 */
@SuppressLint("MissingPermission")
fun ScanResult.toDomain(): BleDevice = BleDevice(
    name = device.name,
    address = device.address ?: throw IllegalArgumentException("设备地址不能为空"),
    rssi = rssi,
    deviceType = device.getDeviceTypeLabel(),
    bondState = device.getBondStateLabel(),
    lastSeen = System.currentTimeMillis()
)

/**
 * 将 ConnectionState 转换为用户友好的显示文本
 * @return String 对应的中文状态描述
 */
fun ConnectionState.toUiLabel(): String = when (this) {
    ConnectionState.Connecting -> "正在连接..."
    ConnectionState.Connected -> "已连接"
    ConnectionState.Disconnected -> "已断开"
    is ConnectionState.Error -> "连接失败: ${this.message}"
}

/**
 * 将蓝牙连接状态码转换为 domain 层的 ConnectionState
 * @param status 蓝牙连接状态码
 * @return ConnectionState 对应的连接状态
 */
fun Int.toConnectionState(): ConnectionState = when (this) {
    BluetoothGatt.GATT_SUCCESS -> ConnectionState.Connected
    BluetoothGatt.STATE_DISCONNECTED -> ConnectionState.Disconnected
    BluetoothGatt.GATT_FAILURE -> ConnectionState.Error("GATT操作失败")
    BluetoothGatt.GATT_INSUFFICIENT_AUTHENTICATION -> ConnectionState.Error("认证不足")
    BluetoothGatt.GATT_INSUFFICIENT_AUTHORIZATION -> ConnectionState.Error("授权不足")
    BluetoothGatt.GATT_INSUFFICIENT_ENCRYPTION -> ConnectionState.Error("加密不足")
    BluetoothGatt.GATT_INVALID_ATTRIBUTE_LENGTH -> ConnectionState.Error("属性长度无效")
    BluetoothGatt.GATT_INVALID_OFFSET -> ConnectionState.Error("偏移量无效")
    BluetoothGatt.GATT_READ_NOT_PERMITTED -> ConnectionState.Error("不允许读取")
    BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED -> ConnectionState.Error("请求不支持")
    BluetoothGatt.GATT_WRITE_NOT_PERMITTED -> ConnectionState.Error("不允许写入")
    else -> ConnectionState.Error("未知状态: $this")
}

/**
 * 将蓝牙设备类型转换为可读的字符串
 * @return String 设备类型描述
 */
@SuppressLint("MissingPermission")
fun BluetoothDevice.getDeviceTypeLabel(): String = when (type) {
    BluetoothDevice.DEVICE_TYPE_CLASSIC -> "经典蓝牙"
    BluetoothDevice.DEVICE_TYPE_LE -> "低功耗蓝牙"
    BluetoothDevice.DEVICE_TYPE_DUAL -> "双模蓝牙"
    BluetoothDevice.DEVICE_TYPE_UNKNOWN -> "未知类型"
    else -> "未知类型"
}

/**
 * 将蓝牙设备绑定状态转换为可读的字符串
 * @return String 绑定状态描述
 */
@SuppressLint("MissingPermission")
fun BluetoothDevice.getBondStateLabel(): String = when (bondState) {
    BluetoothDevice.BOND_BONDED -> "已配对"
    BluetoothDevice.BOND_BONDING -> "配对中"
    BluetoothDevice.BOND_NONE -> "未配对"
    else -> "未知状态"
}

/**
 * 获取RSSI信号强度的颜色指示
 * @return String 颜色描述
 */
fun Int.getRssiColorIndicator(): String = when {
    this >= -50 -> "green"
    this >= -70 -> "orange"
    this >= -90 -> "red"
    else -> "darkred"
} 