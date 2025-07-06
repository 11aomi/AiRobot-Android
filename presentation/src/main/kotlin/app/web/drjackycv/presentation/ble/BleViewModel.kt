package app.web.drjackycv.presentation.ble

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.web.drjackycv.domain.base.ConnectionState
import app.web.drjackycv.domain.products.entity.BleDevice
import app.web.drjackycv.domain.products.usecase.ConnectBleDeviceUseCase
import app.web.drjackycv.domain.products.usecase.ReceiveBleDataUseCase
import app.web.drjackycv.domain.products.usecase.ScanBleDevicesUseCase
import app.web.drjackycv.domain.products.usecase.SendBleDataUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BleViewModel @Inject constructor(
    private val scanDevicesUseCase: ScanBleDevicesUseCase,
    private val connectDeviceUseCase: ConnectBleDeviceUseCase,
    private val sendDataUseCase: SendBleDataUseCase,
    private val receiveDataUseCase: ReceiveBleDataUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(BleUiState())
    val uiState: StateFlow<BleUiState> = _uiState.asStateFlow()

    private var currentDevice: BleDevice? = null
    private var scanJob: Job? = null
    private var connectJob: Job? = null
    private var receiveJob: Job? = null

    /**
     * 开始扫描蓝牙设备
     */
    fun startScan() {
        // 如果正在扫描，先停止
        stopScan()
        
        _uiState.update { it.copy(isScanning = true, error = null) }
        
        scanJob = viewModelScope.launch {
            scanDevicesUseCase()
                .onEach { devices ->
                    _uiState.update { it.copy(
                        devices = devices,
                        isScanning = false
                    ) }
                }
                .catch { error ->
                    _uiState.update { it.copy(
                        error = error.message ?: "扫描失败",
                        isScanning = false
                    ) }
                }
                .launchIn(viewModelScope)
        }
    }

    /**
     * 停止扫描蓝牙设备
     */
    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        _uiState.update { it.copy(isScanning = false) }
    }

    /**
     * 连接到指定的蓝牙设备
     */
    fun connect(device: BleDevice) {
        // 如果已经连接到其他设备，先断开
        disconnect()
        
        currentDevice = device
        _uiState.update { it.copy(
            selectedDevice = device,
            connectionState = ConnectionState.Connecting,
            error = null
        ) }
        
        connectJob = viewModelScope.launch {
            connectDeviceUseCase(device)
                .onEach { state ->
                    _uiState.update { it.copy(connectionState = state) }
                    
                    // 如果连接成功，开始接收数据
                    if (state is ConnectionState.Connected) {
                        startReceivingData(device)
                    } else if (state is ConnectionState.Disconnected) {
                        // 连接断开时停止接收数据
                        stopReceivingData()
                    }
                }
                .catch { error ->
                    _uiState.update { it.copy(
                        error = error.message ?: "连接失败",
                        connectionState = ConnectionState.Error(error.message ?: "连接失败")
                    ) }
                }
                .launchIn(viewModelScope)
        }
    }

    /**
     * 断开当前连接
     */
    fun disconnect() {
        connectJob?.cancel()
        connectJob = null
        stopReceivingData()
        currentDevice = null
        _uiState.update { it.copy(
            selectedDevice = null,
            connectionState = ConnectionState.Disconnected
        ) }
    }

    /**
     * 发送数据到当前连接的设备
     */
    fun sendData(data: ByteArray) {
        val device = currentDevice ?: run {
            _uiState.update { it.copy(error = "没有连接的设备") }
            return
        }
        
        if (_uiState.value.connectionState !is ConnectionState.Connected) {
            _uiState.update { it.copy(error = "设备未连接") }
            return
        }
        
        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true, error = null) }
            
            sendDataUseCase(device, data)
                .onEach { success ->
                    _uiState.update { it.copy(
                        isSending = false,
                        error = if (!success) "发送失败" else null
                    ) }
                }
                .catch { error ->
                    _uiState.update { it.copy(
                        isSending = false,
                        error = error.message ?: "发送失败"
                    ) }
                }
                .launchIn(viewModelScope)
        }
    }

    /**
     * 发送文本数据
     */
    fun sendText(text: String) {
        if (text.isBlank()) {
            _uiState.update { it.copy(error = "发送内容不能为空") }
            return
        }
        sendData(text.toByteArray(Charsets.UTF_8))
    }

    /**
     * 开始接收数据
     */
    private fun startReceivingData(device: BleDevice) {
        Log.d("BleViewModel", "🎬 开始设置数据接收...")
        Log.d("BleViewModel", "🎬 目标设备: ${device.getDisplayName()} (${device.address})")
        
        stopReceivingData() // 先停止之前的接收
        
        receiveJob = viewModelScope.launch {
            Log.d("BleViewModel", "🔗 启动数据接收协程...")
            receiveDataUseCase(device)
                .onEach { data ->
                    Log.d("BleViewModel", "📨 ViewModel收到数据!")
                    Log.d("BleViewModel", "📨 数据长度: ${data.size} 字节")
                    Log.d("BleViewModel", "📨 数据内容(HEX): ${data.joinToString(" ") { "%02X".format(it) }}")
                    
                    val textData = try {
                        String(data, Charsets.UTF_8)
                    } catch (e: Exception) {
                        data.joinToString(" ") { "%02X".format(it) }
                    }
                    
                    Log.d("BleViewModel", "📨 数据内容(文本): $textData")
                    Log.d("BleViewModel", "📨 更新UI状态...")
                    
                    _uiState.update { currentState ->
                        val newState = currentState.copy(
                            receivedData = data,
                            lastUpdateTime = System.currentTimeMillis()
                        )
                        Log.d("BleViewModel", "📨 UI状态已更新，最新数据: ${newState.receivedData?.size ?: 0} 字节")
                        newState
                    }
                }
                .catch { error ->
                    Log.e("BleViewModel", "❌ 数据接收异常: ${error.message}")
                    Log.e("BleViewModel", "❌ 异常详情: ", error)
                    
                    // 数据接收错误不应该影响连接状态，只显示错误信息
                    _uiState.update { it.copy(
                        error = "数据接收异常: ${error.message ?: "未知错误"}"
                    ) }
                    // 可选择是否重新开始接收数据
                    // startReceivingData(device) // 取消注释以自动重试
                }
                .launchIn(viewModelScope)
        }
        
        // 连接成功后发送一个测试命令来触发设备发送数据
        viewModelScope.launch {
            delay(2000) // 等待2秒让通知设置完成
            
            // 发送一个状态查询命令来触发设备响应
            Log.d("BleViewModel", "🚀 发送状态查询命令以触发设备数据传输...")
            sendText("STATUS") // 发送状态查询命令
            
            delay(1000)
            // 尝试发送其他可能的触发命令
            Log.d("BleViewModel", "🚀 发送心跳命令...")
            sendText("PING") // 发送心跳命令
            
            delay(1000)
            // 如果设备支持JSON格式，尝试发送JSON命令
            Log.d("BleViewModel", "🚀 发送JSON状态查询命令...")
            sendText("{\"cmd\":\"get_status\"}")
            
            Log.d("BleViewModel", "🚀 所有触发命令已发送，等待ESP32响应...")
        }
    }

    /**
     * 停止接收数据
     */
    private fun stopReceivingData() {
        receiveJob?.cancel()
        receiveJob = null
    }

    /**
     * 清除错误信息
     */
    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    /**
     * 清除接收到的数据
     */
    fun clearReceivedData() {
        _uiState.update { it.copy(receivedData = null, lastUpdateTime = 0L) }
    }

    /**
     * 获取接收到的数据的文本表示
     */
    fun getReceivedDataAsText(): String? {
        return _uiState.value.receivedData?.let { data ->
            try {
                String(data, Charsets.UTF_8)
            } catch (e: Exception) {
                // 如果不是有效的UTF-8文本，返回十六进制表示
                data.joinToString(" ") { "%02X".format(it) }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopScan()
        disconnect()
    }
}

/**
 * 蓝牙功能的 UI 状态
 */
data class BleUiState(
    val devices: List<BleDevice> = emptyList(),
    val selectedDevice: BleDevice? = null,
    val connectionState: ConnectionState = ConnectionState.Disconnected,
    val isScanning: Boolean = false,
    val isSending: Boolean = false,
    val receivedData: ByteArray? = null,
    val lastUpdateTime: Long = 0L,
    val error: String? = null
) {
    /**
     * 检查是否已连接
     */
    val isConnected: Boolean
        get() = connectionState is ConnectionState.Connected

    /**
     * 检查是否正在连接
     */
    val isConnecting: Boolean
        get() = connectionState is ConnectionState.Connecting

    /**
     * 获取连接状态的显示文本
     */
    fun getConnectionStateText(): String = when (connectionState) {
        ConnectionState.Connected -> "已连接"
        ConnectionState.Connecting -> "正在连接..."
        ConnectionState.Disconnected -> "未连接"
        is ConnectionState.Error -> "连接失败: ${connectionState.message}"
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as BleUiState

        if (devices != other.devices) return false
        if (selectedDevice != other.selectedDevice) return false
        if (connectionState != other.connectionState) return false
        if (isScanning != other.isScanning) return false
        if (isSending != other.isSending) return false
        if (receivedData != null) {
            if (other.receivedData == null) return false
            if (!receivedData.contentEquals(other.receivedData)) return false
        } else if (other.receivedData != null) return false
        if (lastUpdateTime != other.lastUpdateTime) return false
        if (error != other.error) return false

        return true
    }

    override fun hashCode(): Int {
        var result = devices.hashCode()
        result = 31 * result + (selectedDevice?.hashCode() ?: 0)
        result = 31 * result + connectionState.hashCode()
        result = 31 * result + isScanning.hashCode()
        result = 31 * result + isSending.hashCode()
        result = 31 * result + (receivedData?.contentHashCode() ?: 0)
        result = 31 * result + lastUpdateTime.hashCode()
        result = 31 * result + (error?.hashCode() ?: 0)
        return result
    }
} 