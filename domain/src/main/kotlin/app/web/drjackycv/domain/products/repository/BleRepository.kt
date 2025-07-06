package app.web.drjackycv.domain.products.repository

import app.web.drjackycv.domain.base.ConnectionState
import app.web.drjackycv.domain.products.entity.BleDevice
import kotlinx.coroutines.flow.Flow

interface BleRepository {
    /**
     * 扫描周围的蓝牙设备
     * @return 返回发现的蓝牙设备列表
     */
    fun scanDevices(): Flow<List<BleDevice>>

    /**
     * 连接到指定的蓝牙设备
     * @param device 要连接的蓝牙设备
     * @return 返回连接状态的变化流
     */
    fun connectToDevice(device: BleDevice): Flow<ConnectionState>

    /**
     * 向指定的蓝牙设备发送数据
     * @param device 目标蓝牙设备
     * @param data 要发送的数据
     * @return 返回发送是否成功的状态流
     */
    fun sendData(device: BleDevice, data: ByteArray): Flow<Boolean>

    /**
     * 从指定的蓝牙设备接收数据
     * @param device 源蓝牙设备
     * @return 返回接收到的数据流
     */
    fun receiveData(device: BleDevice): Flow<ByteArray>

    /**
     * 断开所有已连接的蓝牙设备（或当前设备）
     */
    suspend fun disconnectAll()
} 