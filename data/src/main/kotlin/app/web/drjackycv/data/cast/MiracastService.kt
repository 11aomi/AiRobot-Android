package app.web.drjackycv.data.cast

import android.app.Presentation
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import app.web.drjackycv.domain.cast.entity.CastContent
import app.web.drjackycv.domain.cast.entity.CastState
import app.web.drjackycv.domain.cast.entity.DisplayDevice
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * Miracast 服务类
 * 使用 Android 原生 API 实现投屏功能
 */
@Singleton
class MiracastService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val wifiP2pService: WifiP2pService,
    private val dlnaService: DlnaService
) {
    private val displayManager: DisplayManager = 
        context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    
    private var currentPresentation: Presentation? = null
    private var currentDisplay: Display? = null
    private var currentDevice: DisplayDevice? = null  // 记录当前投屏设备
    
    private val _castState = MutableStateFlow<CastState>(CastState.Idle)
    val castState: StateFlow<CastState> = _castState.asStateFlow()
    
    // 内存保存上次投屏成功的设备（不持久化）
    private val _lastSuccessDevice = MutableStateFlow<DisplayDevice?>(null)
    val lastSuccessDevice: StateFlow<DisplayDevice?> = _lastSuccessDevice.asStateFlow()
    
    /**
     * 扫描可用的外部显示设备（DisplayManager方式 - 已连接的设备）
     */
    fun scanDevices(): Flow<List<DisplayDevice>> = callbackFlow {
        _castState.value = CastState.Scanning
        
        val callback = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {
                Timber.d("Display added: $displayId")
                sendDeviceList()
            }
            
            override fun onDisplayRemoved(displayId: Int) {
                Timber.d("Display removed: $displayId")
                sendDeviceList()
            }
            
            override fun onDisplayChanged(displayId: Int) {
                Timber.d("Display changed: $displayId")
                sendDeviceList()
            }
            
            private fun sendDeviceList() {
                val devices = getAvailableDisplays()
                trySend(devices)
            }
        }
        
        // 注册监听器
        displayManager.registerDisplayListener(callback, null)
        
        // 发送初始设备列表
        trySend(getAvailableDisplays())
        
        awaitClose {
            displayManager.unregisterDisplayListener(callback)
            if (_castState.value == CastState.Scanning) {
                _castState.value = CastState.Idle
            }
        }
    }
    
    /**
     * 扫描WiFi P2P设备（主动发现未连接的Miracast设备）
     */
    fun scanP2pDevices(): Flow<List<DisplayDevice>> = callbackFlow {
        _castState.value = CastState.Scanning
        
        if (!wifiP2pService.isP2pSupported()) {
            Timber.w("WiFi P2P not supported, falling back to DisplayManager")
            _castState.value = CastState.Error("设备不支持WiFi Direct功能")
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        
        // 检查权限
        if (!wifiP2pService.hasLocationPermission()) {
            val errorMsg = wifiP2pService.getPermissionRequirementMessage()
            Timber.w("Location permission not granted: $errorMsg")
            _castState.value = CastState.Error(errorMsg)
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        
        try {
            wifiP2pService.discoverPeers()
                .collect { p2pDevices ->
                    val displayDevices = p2pDevices.map { p2pDevice ->
                        DisplayDeviceMapper.mapP2pToDomain(p2pDevice)
                    }
                    Timber.d("Scanned ${displayDevices.size} WiFi P2P devices")
                    trySend(displayDevices)
                }
        } catch (e: SecurityException) {
            Timber.e(e, "Security exception during P2P scan")
            _castState.value = CastState.Error(e.message ?: "权限不足")
            trySend(emptyList())
        } catch (e: IllegalStateException) {
            Timber.e(e, "Illegal state during P2P scan")
            _castState.value = CastState.Error(e.message ?: "扫描失败")
            trySend(emptyList())
        }
        
        awaitClose {
            if (_castState.value == CastState.Scanning) {
                _castState.value = CastState.Idle
            }
        }
    }
    
    /**
     * 扫描所有设备（DisplayManager + WiFi P2P + DLNA/UPnP）
     * 
     * 注意：如果其他app能快速发现设备并显示IP地址，说明使用的是DLNA/UPnP协议
     * 而不是Miracast。DLNA通过SSDP在局域网内发现设备，速度更快。
     */
    fun scanAllDevices(): Flow<List<DisplayDevice>> = callbackFlow {
        _castState.value = CastState.Scanning
        val allDevices = mutableSetOf<DisplayDevice>()
        
        Timber.d("========== Starting Multi-Method Device Scan ==========")
        Timber.d("Scanning methods: DisplayManager + DLNA/UPnP (Passive) + DLNA/UPnP (Active) + WiFi P2P")
        Timber.d("Note: If other apps show IP addresses, they're using DLNA/UPnP")
        
        // 1. 添加DisplayManager设备（已连接的设备）
        val displayManagerDevices = getAvailableDisplays()
        Timber.d("DisplayManager found ${displayManagerDevices.size} device(s)")
        displayManagerDevices.forEach { allDevices.add(it) }
        trySend(allDevices.toList())
        
        // 2. DLNA/UPnP 被动监听（最快！监听设备主动发送的NOTIFY消息）
        // 这种方式不需要等待M-SEARCH响应，设备会主动广播自己的存在
        try {
            Timber.d("Starting passive SSDP listener for NOTIFY messages...")
            dlnaService.listenForDevices()
                .collect { dlnaDevices ->
                    val displayDevices = dlnaDevices.map { dlnaDevice ->
                        DisplayDeviceMapper.mapDlnaToDomain(dlnaDevice)
                    }
                    Timber.d("DLNA/UPnP (Passive) found ${displayDevices.size} device(s)")
                    displayDevices.forEach { device ->
                        Timber.d("  ✓ ${device.name} - ${device.description}")
                    }
                    // 添加DLNA设备（使用Set避免重复）
                    allDevices.addAll(displayDevices)
                    Timber.d("Total devices: ${allDevices.size} (DisplayManager + DLNA)")
                    trySend(allDevices.toList())
                }
        } catch (e: Exception) {
            Timber.e(e, "Error in passive SSDP listener, falling back to active discovery")
            // 如果被动监听失败，降级到主动M-SEARCH发现
            try {
                dlnaService.discoverDevices()
                    .collect { dlnaDevices ->
                        val displayDevices = dlnaDevices.map { dlnaDevice ->
                            DisplayDeviceMapper.mapDlnaToDomain(dlnaDevice)
                        }
                        Timber.d("DLNA/UPnP (Active) found ${displayDevices.size} device(s)")
                        displayDevices.forEach { device ->
                            Timber.d("  ✓ ${device.name} - ${device.description}")
                        }
                        allDevices.addAll(displayDevices)
                        Timber.d("Total devices: ${allDevices.size} (DisplayManager + DLNA)")
                        trySend(allDevices.toList())
                    }
            } catch (e2: Exception) {
                Timber.e(e2, "Error in active DLNA discovery")
            }
        }
        
        // 3. 如果支持WiFi P2P且有权限，添加P2P设备（Miracast）
        if (wifiP2pService.isP2pSupported()) {
            if (!wifiP2pService.hasLocationPermission()) {
                val msg = wifiP2pService.getPermissionRequirementMessage()
                Timber.w("Cannot scan P2P devices: $msg")
            } else {
                try {
                    wifiP2pService.discoverPeers()
                        .collect { p2pDevices ->
                            val displayDevices = p2pDevices.map { p2pDevice ->
                                DisplayDeviceMapper.mapP2pToDomain(p2pDevice)
                            }
                            Timber.d("WiFi P2P found ${displayDevices.size} device(s)")
                            // 添加P2P设备（使用Set避免重复）
                            allDevices.addAll(displayDevices)
                            Timber.d("Total devices: ${allDevices.size} (DisplayManager + DLNA + WiFi P2P)")
                            trySend(allDevices.toList())
                        }
                } catch (e: Exception) {
                    Timber.e(e, "Error scanning P2P devices")
                }
            }
        }
        
        Timber.d("======================================================")
        
        awaitClose {
            if (_castState.value == CastState.Scanning) {
                _castState.value = CastState.Idle
            }
        }
    }
    
    /**
     * 获取可用的显示设备列表
     */
    private fun getAvailableDisplays(): List<DisplayDevice> {
        return try {
            val displays = displayManager.displays
            displays
                .filter { display ->
                    // 过滤出支持 Presentation 的外部显示器
                    display.flags and Display.FLAG_PRESENTATION != 0 &&
                    display.displayId != Display.DEFAULT_DISPLAY
                }
                .map { display ->
                    DisplayDeviceMapper.mapToDomain(display)
                }
        } catch (e: Exception) {
            Timber.e(e, "Failed to get available displays")
            emptyList()
        }
    }
    
    /**
     * 投屏内容到指定设备
     */
    suspend fun castContent(device: DisplayDevice, content: CastContent): Result<Unit> {
        return try {
            _castState.value = CastState.Connecting(device)
            
            // 如果是 DLNA/UPnP 设备，使用DLNA协议进行媒体播放
            if (device.deviceType == "DLNA/UPnP") {
                Timber.d("Casting to DLNA device: ${device.name}")
                return castToDlnaDevice(device, content)
            }
            
            // 如果是 WiFi P2P 设备（deviceType = "WiFi Direct"），需要先建立连接
            if (device.deviceType == "WiFi Direct" && device.description?.contains("Address:") == true) {
                Timber.d("Detected WiFi P2P device, establishing connection first...")
                
                // 从 description 中提取 device address
                val addressMatch = Regex("Address: ([0-9a-fA-F:]+)").find(device.description ?: "")
                val deviceAddress = addressMatch?.groupValues?.get(1)
                
                if (deviceAddress != null) {
                    // 建立 WiFi P2P 连接
                    val connected = connectToP2pDevice(deviceAddress)
                    if (!connected) {
                        val errorMsg = "Failed to connect to WiFi P2P device"
                        Timber.e(errorMsg)
                        _castState.value = CastState.Error(errorMsg)
                        _lastSuccessDevice.value = null  // 清除上次成功的设备
                        return Result.failure(Exception(errorMsg))
                    }
                    
                    // 等待设备在 DisplayManager 中注册（最多等待10秒）
                    Timber.d("Waiting for display to be registered...")
                    val display = waitForDisplayRegistration(device.name, maxWaitSeconds = 10)
                    
                    if (display == null) {
                        val errorMsg = "Display not registered after P2P connection"
                        Timber.e(errorMsg)
                        _castState.value = CastState.Error(errorMsg)
                        _lastSuccessDevice.value = null  // 清除上次成功的设备
                        return Result.failure(Exception(errorMsg))
                    }
                    
                    // 创建 Presentation
                    return createAndShowPresentation(display, device, content)
                }
            }
            
            // 对于已连接的 Display 设备，直接获取 Display 对象
            val display = displayManager.displays.find { it.displayId == device.displayId }
                ?: return Result.failure(Exception("Display not found"))
            
            createAndShowPresentation(display, device, content)
        } catch (e: Exception) {
            Timber.e(e, "Failed to cast content")
            _castState.value = CastState.Error(e.message ?: "Cast failed")
            _lastSuccessDevice.value = null  // 清除上次成功的设备
            Result.failure(e)
        }
    }
    
    /**
     * 连接到 WiFi P2P 设备
     */
    private suspend fun connectToP2pDevice(deviceAddress: String): Boolean {
        return suspendCoroutine { continuation ->
            // 创建临时的 WifiP2pDevice 对象
            val p2pDevice = android.net.wifi.p2p.WifiP2pDevice().apply {
                this.deviceAddress = deviceAddress
            }
            
            wifiP2pService.connectToDevice(p2pDevice) { success, error ->
                if (success) {
                    Timber.d("P2P connection initiated successfully")
                    continuation.resume(true)
                } else {
                    Timber.e("P2P connection failed: $error")
                    continuation.resume(false)
                }
            }
        }
    }
    
    /**
     * 等待 Display 在 DisplayManager 中注册
     */
    private suspend fun waitForDisplayRegistration(deviceName: String, maxWaitSeconds: Int): Display? {
        val startTime = System.currentTimeMillis()
        val maxWaitMillis = maxWaitSeconds * 1000L
        
        while (System.currentTimeMillis() - startTime < maxWaitMillis) {
            val displays = displayManager.displays
            val matchingDisplay = displays.find { display ->
                display.name?.contains(deviceName, ignoreCase = true) == true &&
                display.flags and Display.FLAG_PRESENTATION != 0 &&
                display.displayId != Display.DEFAULT_DISPLAY
            }
            
            if (matchingDisplay != null) {
                Timber.d("Display registered: ${matchingDisplay.name} (ID: ${matchingDisplay.displayId})")
                return matchingDisplay
            }
            
            // 每500ms检查一次
            delay(500)
        }
        
        return null
    }
    
    /**
     * 创建并显示 Presentation
     */
    private fun createAndShowPresentation(
        display: Display,
        device: DisplayDevice,
        content: CastContent
    ): Result<Unit> {
        return try {
            // 关闭之前的 Presentation
            currentPresentation?.dismiss()
            
            // 创建新的 Presentation
            val presentation = createPresentation(display, content)
            presentation.show()
            
            currentPresentation = presentation
            currentDisplay = display
            _castState.value = CastState.Casting(device, content)
            
            Timber.d("Successfully cast content to ${device.name}")
            Result.success(Unit)
        } catch (e: Exception) {
            Timber.e(e, "Failed to show presentation")
            _castState.value = CastState.Error(e.message ?: "Failed to show presentation")
            _lastSuccessDevice.value = null  // 清除上次成功的设备
            Result.failure(e)
        }
    }
    
    /**
     * 创建 Presentation
     */
    private fun createPresentation(display: Display, content: CastContent): Presentation {
        return object : Presentation(context, display) {
            override fun onCreate(savedInstanceState: Bundle?) {
                super.onCreate(savedInstanceState)
                
                // 根据内容类型设置不同的视图
                // 这里是简化实现，实际需要根据 CastContent 类型创建不同的视图
                // 在 Compose 中，可以使用 ComposeView 来渲染 Compose UI
                
                window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }
    
    /**
     * 投屏到DLNA设备（媒体播放）
     */
    private suspend fun castToDlnaDevice(device: DisplayDevice, content: CastContent): Result<Unit> {
        return try {
            // 从device.id提取IP和端口 (格式: "192.168.1.100:8008")
            val ipPort = device.id.split(":")
            if (ipPort.size != 2) {
                val error = "无效的DLNA设备ID: ${device.id}"
                Timber.e(error)
                _castState.value = CastState.Error(error)
                _lastSuccessDevice.value = null  // 清除上次成功的设备
                return Result.failure(Exception(error))
            }
            
            val deviceIp = ipPort[0]
            val devicePort = ipPort[1].toIntOrNull() ?: 8080
            
            // Extract location from description if available
            val locationPattern = Regex("Location: ([^,]+)")
            val deviceLocation = device.description?.let { desc ->
                locationPattern.find(desc)?.groupValues?.get(1)
            }
            
            // 确定媒体URL和MIME类型
            val (mediaUrl, mimeType) = when (content) {
                is CastContent.Image -> {
                    val url = content.imageUrl
                    // 检测图片MIME类型
                    val mime = when {
                        url.contains(".jpg", ignoreCase = true) || url.contains(".jpeg", ignoreCase = true) -> "image/jpeg"
                        url.contains(".png", ignoreCase = true) -> "image/png"
                        url.contains(".gif", ignoreCase = true) -> "image/gif"
                        url.contains(".webp", ignoreCase = true) -> "image/webp"
                        else -> "image/jpeg"
                    }
                    Pair(url, mime)
                }
                is CastContent.Video -> {
                    val url = content.videoUrl
                    // 检测视频MIME类型
                    val mime = when {
                        url.contains(".mp4", ignoreCase = true) -> "video/mp4"
                        url.contains(".mkv", ignoreCase = true) -> "video/x-matroska"
                        url.contains(".avi", ignoreCase = true) -> "video/x-msvideo"
                        url.contains(".webm", ignoreCase = true) -> "video/webm"
                        else -> "video/mp4"
                    }
                    Pair(url, mime)
                }
                is CastContent.CustomUI -> {
                    val error = "DLNA设备不支持自定义UI内容，只能播放图片和视频"
                    Timber.w(error)
                    _castState.value = CastState.Error(error)
                    _lastSuccessDevice.value = null  // 清除上次成功的设备
                    return Result.failure(Exception(error))
                }
            }
            
            if (mediaUrl.isNullOrBlank()) {
                val error = "媒体URL为空"
                Timber.e(error)
                _castState.value = CastState.Error(error)
                _lastSuccessDevice.value = null  // 清除上次成功的设备
                return Result.failure(Exception(error))
            }
            
            Timber.d("Playing media on DLNA device: $mediaUrl (MIME: $mimeType)")
            Timber.d("Device location: ${deviceLocation ?: "Not available"}")
            
            // 调用DlnaService播放媒体，传递MIME类型和设备位置
            val result = dlnaService.playMediaOnDevice(deviceIp, devicePort, mediaUrl, mimeType, deviceLocation)
            
            if (result) {
                currentDevice = device  // 记录当前设备
                _castState.value = CastState.Casting(device, content)
                
                // 保存为上次成功的设备（只在真正成功时保存）
                _lastSuccessDevice.value = device
                
                Timber.d("Successfully started playback on DLNA device")
                Timber.d("Saved last success device: ${device.name}")
                Result.success(Unit)
            } else {
                val error = "DLNA播放失败"
                _castState.value = CastState.Error(error)
                
                // 投屏失败时清除上次成功的设备，避免陷入死循环
                _lastSuccessDevice.value = null
                
                Timber.w("DLNA playback failed, cleared last success device")
                Result.failure(Exception(error))
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to cast to DLNA device")
            _castState.value = CastState.Error(e.message ?: "DLNA播放失败")
            
            // 异常时也清除上次成功的设备
            _lastSuccessDevice.value = null
            Timber.w("Exception occurred, cleared last success device")
            
            Result.failure(e)
        }
    }
    
    /**
     * 断开连接
     */
    suspend fun disconnect(): Result<Unit> {
        return try {
            Timber.d("========== Disconnecting Cast ==========")
            
            // 如果是DLNA设备，发送Stop命令
            currentDevice?.let { device ->
                if (device.deviceType == "DLNA/UPnP") {
                    Timber.d("Stopping DLNA device: ${device.name}")
                    try {
                        // 从device.id提取IP和端口
                        val ipPort = device.id.split(":")
                        if (ipPort.size == 2) {
                            val deviceIp = ipPort[0]
                            val devicePort = ipPort[1].toIntOrNull() ?: 8080
                            
                            // 从description提取location
                            val locationPattern = Regex("Location: ([^,]+)")
                            val deviceLocation = device.description?.let { desc ->
                                locationPattern.find(desc)?.groupValues?.get(1)
                            }
                            
                            // 发送Stop命令，传递设备位置
                            val stopped = dlnaService.stopPlayback(deviceIp, devicePort, deviceLocation)
                            if (stopped) {
                                Timber.d("✓ DLNA device stopped successfully")
                            } else {
                                Timber.w("Failed to stop DLNA device, but continuing disconnect")
                            }
                        }
                    } catch (e: Exception) {
                        Timber.e(e, "Error stopping DLNA device, but continuing disconnect")
                    }
                }
            }
            
            // 清理Presentation（用于DisplayManager设备）
            currentPresentation?.dismiss()
            currentPresentation = null
            currentDisplay = null
            currentDevice = null
            
            _castState.value = CastState.Disconnected
            Timber.d("✓ Disconnected successfully")
            Result.success(Unit)
        } catch (e: Exception) {
            Timber.e(e, "Failed to disconnect")
            Result.failure(e)
        }
    }
}

