package app.web.drjackycv.data.cast

import android.content.Context
import android.net.wifi.WifiManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.StringReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import javax.xml.parsers.DocumentBuilderFactory
import org.xml.sax.InputSource

/**
 * DLNA/UPnP 设备发现服务
 * 使用 SSDP (Simple Service Discovery Protocol) 协议在局域网内发现投屏设备
 */
@Singleton
class DlnaService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaUriHelper: MediaUriHelper
) {
    companion object {
        private const val SSDP_MULTICAST_IP = "239.255.255.250"
        private const val SSDP_PORT = 1900
        private const val SSDP_MX = 3 // Maximum wait time in seconds
        
        // SSDP M-SEARCH 请求
        private const val M_SEARCH_REQUEST = """
M-SEARCH * HTTP/1.1
HOST: 239.255.255.250:1900
MAN: "ssdp:discover"
ST: urn:dial-multiscreen-org:service:dial:1
MX: $SSDP_MX

"""
        
        // 也搜索 MediaRenderer 设备（DLNA 投屏设备）
        private const val M_SEARCH_MEDIA_RENDERER = """
M-SEARCH * HTTP/1.1
HOST: 239.255.255.250:1900
MAN: "ssdp:discover"
ST: urn:schemas-upnp-org:device:MediaRenderer:1
MX: $SSDP_MX

"""
    }
    
    /**
     * 被动监听SSDP NOTIFY消息（推荐使用）
     * 监听设备主动发送的广播消息，比主动M-SEARCH更快更可靠
     */
    fun listenForDevices(): Flow<List<DlnaDevice>> = callbackFlow {
        Timber.d("========== Starting Passive SSDP Listener (NOTIFY) ==========")
        
        val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val isWifiEnabled = wifiManager?.isWifiEnabled == true
        
        if (!isWifiEnabled) {
            Timber.e("WiFi is not enabled, SSDP listener requires WiFi")
            trySend(emptyList())
            close(IllegalStateException("WiFi not enabled"))
            return@callbackFlow
        }
        
        // 获取WiFi多播锁（Android需要）
        val multicastLock = wifiManager?.createMulticastLock("SSPDPassiveListener")
        multicastLock?.setReferenceCounted(false)
        multicastLock?.acquire()
        Timber.d("WiFi multicast lock acquired for passive listening")
        
        val discoveredDevices = mutableMapOf<String, DlnaDevice>()
        val isRunning = AtomicBoolean(true)
        var multicastSocket: MulticastSocket? = null
        
        // 启动被动监听线程
        val listenerThread = Thread {
            try {
                // 创建MulticastSocket并加入SSDP多播组
                multicastSocket = MulticastSocket(SSDP_PORT).apply {
                    reuseAddress = true
                    soTimeout = 10000  // 10秒超时，持续监听
                    
                    // 加入SSDP多播组
                    val group = InetAddress.getByName(SSDP_MULTICAST_IP)
                    
                    // 尝试获取WiFi网络接口
                    try {
                        val wifiInfo = wifiManager?.connectionInfo
                        val wifiIpInt = wifiInfo?.ipAddress ?: 0
                        if (wifiIpInt != 0) {
                            val wifiIp = String.format(
                                "%d.%d.%d.%d",
                                wifiIpInt and 0xff,
                                wifiIpInt shr 8 and 0xff,
                                wifiIpInt shr 16 and 0xff,
                                wifiIpInt shr 24 and 0xff
                            )
                            val wifiAddress = InetAddress.getByName(wifiIp)
                            val networkInterface = NetworkInterface.getByInetAddress(wifiAddress)
                            
                            if (networkInterface != null) {
                                joinGroup(java.net.SocketAddress::class.java.cast(
                                    java.net.InetSocketAddress(group, SSDP_PORT)
                                ), networkInterface)
                                Timber.d("Joined SSDP multicast group on interface: ${networkInterface.name}")
                            } else {
                                // 降级：使用默认接口
                                joinGroup(group)
                                Timber.d("Joined SSDP multicast group (default interface)")
                            }
                        } else {
                            joinGroup(group)
                            Timber.d("Joined SSDP multicast group (default interface)")
                        }
                    } catch (e: Exception) {
                        Timber.w(e, "Failed to join with specific interface, using default")
                        joinGroup(group)
                    }
                }
                
                val socket = multicastSocket!!
                Timber.d("Passive SSDP listener started on port $SSDP_PORT")
                Timber.d("Listening for NOTIFY messages from devices...")
                
                // 持续监听NOTIFY消息
                while (isRunning.get()) {
                    try {
                        val buffer = ByteArray(4096)
                        val packet = DatagramPacket(buffer, buffer.size)
                        socket.receive(packet)
                        
                        val message = String(packet.data, 0, packet.length)
                        val deviceIp = packet.address.hostAddress
                        
                        // 检查是否是NOTIFY消息
                        if (message.startsWith("NOTIFY", ignoreCase = true)) {
                            Timber.d("📢 Received SSDP NOTIFY from $deviceIp")
                            Timber.d("Message: ${message.take(300)}...")
                            
                            // 解析NOTIFY消息
                            val device = parseSsdpNotify(message, deviceIp)
                            if (device != null) {
                                val key = "${device.ip}:${device.port}"
                                if (!discoveredDevices.containsKey(key)) {
                                    // 先添加基本信息，立即显示给用户
                                    discoveredDevices[key] = device
                                    Timber.d("✓ Discovered device via NOTIFY: ${device.name} at ${device.ip}:${device.port}")
                                    trySend(discoveredDevices.values.toList())
                                    
                                    // 异步获取友好名称并更新
                                    if (!device.location.isNullOrEmpty()) {
                                        launch(Dispatchers.IO) {
                                            try {
                                                val deviceWithName = updateDeviceWithFriendlyName(device)
                                                if (deviceWithName.friendlyName != null) {
                                                    discoveredDevices[key] = deviceWithName
                                                    Timber.d("✓ Updated device name: ${deviceWithName.displayName}")
                                                    trySend(discoveredDevices.values.toList())
                                                }
                                            } catch (e: Exception) {
                                                Timber.w(e, "Failed to fetch friendly name for ${device.ip}")
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (message.contains("M-SEARCH", ignoreCase = true)) {
                            // 忽略其他设备发送的M-SEARCH请求
                            Timber.v("Ignored M-SEARCH from $deviceIp")
                        }
                    } catch (e: java.net.SocketTimeoutException) {
                        // 超时是正常的，继续监听
                        if (discoveredDevices.isNotEmpty()) {
                            Timber.v("Listening... (${discoveredDevices.size} devices found)")
                        }
                    } catch (e: java.net.SocketException) {
                        if (isRunning.get()) {
                            Timber.e(e, "Socket error during passive listening")
                        }
                        break
                    } catch (e: Exception) {
                        if (isRunning.get()) {
                            Timber.e(e, "Error receiving NOTIFY message")
                        }
                    }
                }
                
                Timber.d("Passive listener stopped, total devices discovered: ${discoveredDevices.size}")
                
                // 离开多播组并关闭socket
                try {
                    val group = InetAddress.getByName(SSDP_MULTICAST_IP)
                    socket.leaveGroup(group)
                } catch (e: Exception) {
                    Timber.w(e, "Error leaving multicast group")
                }
                socket.close()
                multicastSocket = null
            } catch (e: Exception) {
                Timber.e(e, "Failed to start passive SSDP listener")
                trySend(emptyList())
                multicastSocket?.close()
                multicastSocket = null
            }
        }
        
        listenerThread.start()
        
        awaitClose {
            isRunning.set(false)
            multicastSocket?.close()
            listenerThread.interrupt()
            try {
                listenerThread.join(1000)
            } catch (e: InterruptedException) {
                // Ignore
            }
            multicastLock?.release()
            Timber.d("Passive SSDP listener stopped, multicast lock released")
        }
    }
    
    /**
     * 发现DLNA/UPnP设备（主动M-SEARCH）
     */
    fun discoverDevices(): Flow<List<DlnaDevice>> = callbackFlow {
        Timber.d("========== Starting DLNA/UPnP Device Discovery ==========")
        
        val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val isWifiEnabled = wifiManager?.isWifiEnabled == true
        
        if (!isWifiEnabled) {
            Timber.e("WiFi is not enabled, DLNA discovery requires WiFi")
            trySend(emptyList())
            close(IllegalStateException("WiFi not enabled"))
            return@callbackFlow
        }
        
        // 获取WiFi多播锁（Android需要）
        val multicastLock = wifiManager?.createMulticastLock("DLNADiscovery")
        multicastLock?.setReferenceCounted(false)
        multicastLock?.acquire()
        Timber.d("WiFi multicast lock acquired")
        
        val discoveredDevices = mutableMapOf<String, DlnaDevice>()
        val isRunning = AtomicBoolean(true)
        var listenerSocket: DatagramSocket? = null
        
        // 启动UDP监听和发送线程
        val listenerThread = Thread {
            try {
                // 创建socket但不绑定到特定端口（使用临时端口）
                // 这样可以避免 EADDRINUSE 错误
                listenerSocket = DatagramSocket().apply {
                    broadcast = true
                    reuseAddress = true
                    soTimeout = 5000  // 5秒超时
                }
                
                val socket = listenerSocket!!
                Timber.d("UDP listener started on port ${socket.localPort}")
                
                // 发送M-SEARCH请求（在后台线程中）
                try {
                    val multicastAddress = InetAddress.getByName(SSDP_MULTICAST_IP)
                    
                    // 发送 DIAL 协议搜索
                    val mSearchBytes = M_SEARCH_REQUEST.toByteArray()
                    val packet = DatagramPacket(
                        mSearchBytes,
                        mSearchBytes.size,
                        multicastAddress,
                        SSDP_PORT
                    )
                    socket.send(packet)
                    Timber.d("Sent M-SEARCH request (DIAL)")
                    
                    // 发送 MediaRenderer 搜索
                    val mediaRendererBytes = M_SEARCH_MEDIA_RENDERER.toByteArray()
                    val mediaRendererPacket = DatagramPacket(
                        mediaRendererBytes,
                        mediaRendererBytes.size,
                        multicastAddress,
                        SSDP_PORT
                    )
                    socket.send(mediaRendererPacket)
                    Timber.d("Sent M-SEARCH request (MediaRenderer)")
                    
                } catch (e: Exception) {
                    Timber.e(e, "Failed to send M-SEARCH request")
                }
                
                // 开始监听响应
                val startTime = System.currentTimeMillis()
                val discoveryDuration = (SSDP_MX + 1) * 1000L  // MX + 1秒缓冲
                
                while (isRunning.get() && System.currentTimeMillis() - startTime < discoveryDuration) {
                    try {
                        val buffer = ByteArray(4096)
                        val receivePacket = DatagramPacket(buffer, buffer.size)
                        socket.receive(receivePacket)
                        
                        val response = String(receivePacket.data, 0, receivePacket.length)
                        val deviceIp = receivePacket.address.hostAddress
                        
                        Timber.d("Received SSDP response from $deviceIp")
                        Timber.d("Response: ${response.take(200)}...")
                        
                        // 解析SSDP响应
                        val device = parseSsdpResponse(response, deviceIp)
                        if (device != null) {
                            val key = "${device.ip}:${device.port}"
                            if (!discoveredDevices.containsKey(key)) {
                                // 先添加基本信息，立即显示给用户
                                discoveredDevices[key] = device
                                Timber.d("✓ Discovered DLNA device: ${device.name} at ${device.ip}:${device.port}")
                                trySend(discoveredDevices.values.toList())
                                
                                // 异步获取友好名称并更新
                                if (!device.location.isNullOrEmpty()) {
                                    launch(Dispatchers.IO) {
                                        try {
                                            val deviceWithName = updateDeviceWithFriendlyName(device)
                                            if (deviceWithName.friendlyName != null) {
                                                discoveredDevices[key] = deviceWithName
                                                Timber.d("✓ Updated device name: ${deviceWithName.displayName}")
                                                trySend(discoveredDevices.values.toList())
                                            }
                                        } catch (e: Exception) {
                                            Timber.w(e, "Failed to fetch friendly name for ${device.ip}")
                                        }
                                    }
                                }
                            }
                        }
                    } catch (e: java.net.SocketTimeoutException) {
                        // 超时是正常的，继续监听直到发现时间结束
                    } catch (e: java.net.SocketException) {
                        if (isRunning.get()) {
                            Timber.e(e, "Socket error during receive")
                        }
                        break
                    } catch (e: Exception) {
                        if (isRunning.get()) {
                            Timber.e(e, "Error receiving SSDP response")
                        }
                    }
                }
                
                Timber.d("Discovery completed, found ${discoveredDevices.size} device(s)")
                if (discoveredDevices.isEmpty()) {
                    Timber.w("⚠️ No DLNA devices found")
                    Timber.w("Please ensure:")
                    Timber.w("  1. Phone and projector are on the same WiFi network")
                    Timber.w("  2. Projector's DLNA/UPnP is enabled")
                    Timber.w("  3. Firewall is not blocking UDP port 1900")
                }
                
                socket.close()
                listenerSocket = null
            } catch (e: Exception) {
                Timber.e(e, "Failed to start UDP listener")
                trySend(emptyList())
                listenerSocket?.close()
                listenerSocket = null
            }
        }
        
        listenerThread.start()
        
        awaitClose {
            isRunning.set(false)
            listenerSocket?.close()
            listenerThread.interrupt()
            try {
                listenerThread.join(1000) // 等待最多1秒让线程结束
            } catch (e: InterruptedException) {
                // Ignore
            }
            multicastLock?.release()
            Timber.d("DLNA discovery stopped, multicast lock released")
        }
    }
    
    /**
     * 解析SSDP NOTIFY消息
     */
    private fun parseSsdpNotify(notify: String, deviceIp: String): DlnaDevice? {
        try {
            val lines = notify.split("\r\n", "\n")
            var name: String? = null
            var location: String? = null
            var server: String? = null
            var nt: String? = null  // Notification Type
            var nts: String? = null // Notification Sub Type
            
            // 检查第一行是否是NOTIFY
            if (lines.firstOrNull()?.startsWith("NOTIFY", ignoreCase = true) != true) {
                return null
            }
            
            for (line in lines) {
                when {
                    line.startsWith("LOCATION:", ignoreCase = true) -> {
                        location = line.substringAfter(":").trim()
                    }
                    line.startsWith("SERVER:", ignoreCase = true) -> {
                        server = line.substringAfter(":").trim()
                    }
                    line.startsWith("NT:", ignoreCase = true) -> {
                        nt = line.substringAfter(":").trim()
                    }
                    line.startsWith("NTS:", ignoreCase = true) -> {
                        nts = line.substringAfter(":").trim()
                    }
                    line.startsWith("USN:", ignoreCase = true) -> {
                        val usn = line.substringAfter(":").trim()
                        if (name == null) {
                            name = extractDeviceNameFromUsn(usn)
                        }
                    }
                }
            }
            
            // 只处理 ssdp:alive 消息（设备上线），忽略 ssdp:byebye（设备下线）
            if (nts?.contains("byebye", ignoreCase = true) == true) {
                Timber.d("Device going offline: $deviceIp")
                return null
            }
            
            // 从LOCATION或SERVER中提取设备名称
            if (name == null) {
                name = extractDeviceName(location ?: server ?: "")
            }
            
            // 从LOCATION中提取端口
            val port = extractPort(location) ?: 8080
            
            // 检查是否是投屏相关设备
            val isCastDevice = nt?.contains("MediaRenderer", ignoreCase = true) == true ||
                              nt?.contains("dial", ignoreCase = true) == true ||
                              server?.contains("DLNA", ignoreCase = true) == true ||
                              server?.contains("UPnP", ignoreCase = true) == true ||
                              name?.contains("TV", ignoreCase = true) == true ||
                              name?.contains("Projector", ignoreCase = true) == true ||
                              name?.contains("Display", ignoreCase = true) == true ||
                              name?.contains("JMGO", ignoreCase = true) == true ||
                              name?.contains("极米", ignoreCase = true) == true
            
            if (isCastDevice || name != null) {
                return DlnaDevice(
                    name = name ?: "Unknown Device",
                    ip = deviceIp,
                    port = port,
                    location = location,
                    server = server,
                    deviceType = nt ?: "Unknown"
                )
            }
            
            return null
        } catch (e: Exception) {
            Timber.e(e, "Failed to parse SSDP NOTIFY")
            return null
        }
    }
    
    /**
     * 解析SSDP响应（M-SEARCH响应）
     */
    private fun parseSsdpResponse(response: String, deviceIp: String): DlnaDevice? {
        try {
            val lines = response.split("\r\n", "\n")
            var name: String? = null
            var location: String? = null
            var server: String? = null
            var st: String? = null
            
            for (line in lines) {
                when {
                    line.startsWith("LOCATION:", ignoreCase = true) -> {
                        location = line.substringAfter(":").trim()
                    }
                    line.startsWith("SERVER:", ignoreCase = true) -> {
                        server = line.substringAfter(":").trim()
                    }
                    line.startsWith("ST:", ignoreCase = true) -> {
                        st = line.substringAfter(":").trim()
                    }
                    line.startsWith("USN:", ignoreCase = true) -> {
                        // USN可能包含设备名称
                        val usn = line.substringAfter(":").trim()
                        if (name == null) {
                            name = extractDeviceNameFromUsn(usn)
                        }
                    }
                }
            }
            
            // 从LOCATION或SERVER中提取设备名称
            if (name == null) {
                name = extractDeviceName(location ?: server ?: "")
            }
            
            // 从LOCATION中提取端口
            val port = extractPort(location) ?: 8080
            
            // 检查是否是投屏相关设备
            val isCastDevice = st?.contains("MediaRenderer", ignoreCase = true) == true ||
                              st?.contains("dial", ignoreCase = true) == true ||
                              server?.contains("DLNA", ignoreCase = true) == true ||
                              server?.contains("UPnP", ignoreCase = true) == true ||
                              name?.contains("TV", ignoreCase = true) == true ||
                              name?.contains("Projector", ignoreCase = true) == true ||
                              name?.contains("Display", ignoreCase = true) == true ||
                              name?.contains("JMGO", ignoreCase = true) == true ||
                              name?.contains("极米", ignoreCase = true) == true
            
            if (isCastDevice || name != null) {
                return DlnaDevice(
                    name = name ?: "Unknown Device",
                    ip = deviceIp,
                    port = port,
                    location = location,
                    server = server,
                    deviceType = st ?: "Unknown"
                )
            }
            
            return null
        } catch (e: Exception) {
            Timber.e(e, "Failed to parse SSDP response")
            return null
        }
    }
    
    /**
     * 从USN中提取设备名称
     */
    private fun extractDeviceNameFromUsn(usn: String): String? {
        // USN格式通常是: uuid:device-uuid::device-type
        // 或者: uuid:device-uuid:device-type:device-version
        val parts = usn.split("::", ":")
        if (parts.size > 2) {
            // 尝试从设备类型中提取名称
            val deviceType = parts.lastOrNull() ?: ""
            return when {
                deviceType.contains("MediaRenderer", ignoreCase = true) -> "DLNA Media Renderer"
                deviceType.contains("dial", ignoreCase = true) -> "DIAL Device"
                else -> null
            }
        }
        return null
    }
    
    /**
     * 从字符串中提取设备名称
     */
    private fun extractDeviceName(text: String): String? {
        // 尝试从URL或服务器字符串中提取设备名称
        val patterns = listOf(
            Regex("/([^/]+)/description\\.xml", RegexOption.IGNORE_CASE),
            Regex("([A-Za-z0-9-]+)/.*", RegexOption.IGNORE_CASE)
        )
        
        for (pattern in patterns) {
            val match = pattern.find(text)
            if (match != null) {
                return match.groupValues[1]
            }
        }
        
        return null
    }
    
    /**
     * 从LOCATION URL中提取端口
     */
    private fun extractPort(location: String?): Int? {
        if (location == null) return null
        
        val portMatch = Regex(":([0-9]+)/").find(location)
        return portMatch?.groupValues?.get(1)?.toIntOrNull()
    }
    
    /**
     * 通过HTTP GET请求获取设备描述XML并解析友好名称
     * LOCATION字段指向UPnP设备描述文件，包含详细的设备信息
     */
    suspend fun fetchDeviceFriendlyName(location: String): String? = withContext(Dispatchers.IO) {
        try {
            Timber.d("Fetching device description from: $location")
            
            val url = URL(location)
            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 5000  // 5秒连接超时
            connection.readTimeout = 5000     // 5秒读取超时
            connection.requestMethod = "GET"
            
            if (connection.responseCode == 200) {
                val xml = connection.inputStream.bufferedReader().use { it.readText() }
                Timber.d("Received device description XML (${xml.length} bytes)")
                
                val friendlyName = parseDeviceDescriptionXml(xml)
                if (friendlyName != null) {
                    Timber.d("✓ Parsed friendly name: $friendlyName")
                } else {
                    Timber.w("Could not parse friendly name from XML")
                }
                return@withContext friendlyName
            } else {
                Timber.w("Failed to fetch device description: HTTP ${connection.responseCode}")
                return@withContext null
            }
        } catch (e: Exception) {
            Timber.e(e, "Error fetching device description from $location")
            return@withContext null
        }
    }
    
    /**
     * 解析UPnP设备描述XML，提取friendlyName
     * 
     * 典型的UPnP设备描述XML格式：
     * ```xml
     * <?xml version="1.0"?>
     * <root xmlns="urn:schemas-upnp-org:device-1-0">
     *   <device>
     *     <friendlyName>JMGO N1 Ultra</friendlyName>
     *     <manufacturer>JMGO</manufacturer>
     *     <modelName>N1 Ultra</modelName>
     *   </device>
     * </root>
     * ```
     */
    private fun parseDeviceDescriptionXml(xml: String): String? {
        try {
            val factory = DocumentBuilderFactory.newInstance()
            factory.isNamespaceAware = true
            val builder = factory.newDocumentBuilder()
            val doc = builder.parse(InputSource(StringReader(xml)))
            
            // 查找 <friendlyName> 标签
            val friendlyNameNodes = doc.getElementsByTagName("friendlyName")
            if (friendlyNameNodes.length > 0) {
                val friendlyName = friendlyNameNodes.item(0).textContent?.trim()
                if (!friendlyName.isNullOrEmpty()) {
                    return friendlyName
                }
            }
            
            // 如果没有friendlyName，尝试组合manufacturer + modelName
            val manufacturerNodes = doc.getElementsByTagName("manufacturer")
            val modelNameNodes = doc.getElementsByTagName("modelName")
            
            val manufacturer = manufacturerNodes.item(0)?.textContent?.trim()
            val modelName = modelNameNodes.item(0)?.textContent?.trim()
            
            return when {
                !manufacturer.isNullOrEmpty() && !modelName.isNullOrEmpty() -> "$manufacturer $modelName"
                !modelName.isNullOrEmpty() -> modelName
                !manufacturer.isNullOrEmpty() -> manufacturer
                else -> null
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to parse device description XML")
            return null
        }
    }
    
    /**
     * 更新设备的友好名称（异步获取LOCATION描述）
     */
    suspend fun updateDeviceWithFriendlyName(device: DlnaDevice): DlnaDevice {
        if (device.location.isNullOrEmpty()) {
            Timber.d("Device ${device.ip} has no LOCATION, skipping friendly name fetch")
            return device
        }
        
        val friendlyName = fetchDeviceFriendlyName(device.location)
        return if (friendlyName != null) {
            device.copy(
                name = friendlyName,
                friendlyName = friendlyName
            )
        } else {
            device
        }
    }
    
    /**
     * 在DLNA设备上播放媒体
     * 使用AVTransport服务的SetAVTransportURI和Play操作
     * @param mimeType 媒体MIME类型，如 "image/jpeg", "video/mp4"
     */
    suspend fun playMediaOnDevice(
        deviceIp: String, 
        devicePort: Int, 
        mediaUrl: String,
        mimeType: String? = null,
        deviceLocation: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            Timber.d("========== Starting DLNA Playback ==========")
            Timber.d("Device: $deviceIp:$devicePort")
            Timber.d("Original Media URL: $mediaUrl")
            
            // 转换本地URI为HTTP URL（如果需要）
            val accessibleMediaUrl = if (mediaUriHelper.isLocalUri(mediaUrl)) {
                Timber.d("Detected local URI, converting to HTTP URL...")
                val convertedUrl = mediaUriHelper.convertToDlnaAccessibleUrl(mediaUrl)
                if (convertedUrl == null) {
                    Timber.e("Failed to convert local URI to HTTP URL")
                    return@withContext false
                }
                Timber.d("Converted URL: $convertedUrl")
                convertedUrl
            } else {
                Timber.d("URL is already accessible (HTTP)")
                mediaUrl
            }
            
            Timber.d("Accessible Media URL: $accessibleMediaUrl")
            
            // 获取MIME类型（如果未提供）
            val detectedMimeType = if (mimeType.isNullOrEmpty()) {
                detectMimeType(accessibleMediaUrl)
            } else {
                mimeType
            }
            Timber.d("MIME Type: $detectedMimeType")
            
            // 1. 获取设备描述并提取AVTransport控制URL
            val deviceUrl = "http://$deviceIp:$devicePort"
            Timber.d("Fetching device description from: $deviceUrl")
            
            val controlUrl = getAVTransportControlUrl(deviceIp, devicePort, deviceLocation)
            if (controlUrl == null) {
                Timber.e("Failed to get AVTransport control URL, trying default paths")
                // 尝试常见的默认路径
                val defaultPaths = listOf(
                    "/AVTransport/control",
                    "/upnp/control/AVTransport",
                    "/MediaRenderer/AVTransport/Control",
                    "/AVTransport/action"
                )
                
                for (path in defaultPaths) {
                    val testUrl = "http://$deviceIp:$devicePort$path"
                    Timber.d("Trying control URL: $testUrl")
                    
                    if (sendDlnaSetAVTransportURI(testUrl, accessibleMediaUrl, detectedMimeType)) {
                        delay(500)
                        if (sendDlnaPlay(testUrl)) {
                            Timber.d("✓ DLNA playback started successfully with $path")
                            return@withContext true
                        }
                    }
                }
                
                Timber.e("All control URL attempts failed")
                return@withContext false
            }
            
            val fullControlUrl = if (controlUrl.startsWith("http")) {
                controlUrl
            } else {
                "http://$deviceIp:$devicePort$controlUrl"
            }
            
            Timber.d("Using control URL: $fullControlUrl")
            
            // 2. 发送SetAVTransportURI请求
            val setUriSuccess = sendDlnaSetAVTransportURI(fullControlUrl, accessibleMediaUrl, detectedMimeType)
            if (!setUriSuccess) {
                Timber.e("Failed to set media URI")
                return@withContext false
            }
            
            // 等待一下让设备准备
            delay(500)
            
            // 3. 发送Play请求
            val playSuccess = sendDlnaPlay(fullControlUrl)
            if (!playSuccess) {
                Timber.e("Failed to start playback")
                return@withContext false
            }
            
            Timber.d("✓ DLNA playback started successfully")
            return@withContext true
        } catch (e: Exception) {
            Timber.e(e, "Error playing media on DLNA device")
            return@withContext false
        }
    }
    
    /**
     * 从设备描述XML中获取AVTransport服务的控制URL
     */
    private fun getAVTransportControlUrl(
        deviceIp: String, 
        devicePort: Int,
        deviceLocation: String? = null
    ): String? {
        try {
            // Try deviceLocation first if provided
            val deviceDescUrl = deviceLocation ?: "http://$deviceIp:$devicePort/description.xml"
            Timber.d("Fetching device description from: $deviceDescUrl")
            
            val connection = URL(deviceDescUrl).openConnection() as HttpURLConnection
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.requestMethod = "GET"
            
            if (connection.responseCode != 200) {
                Timber.w("Failed to fetch device description: HTTP ${connection.responseCode}")
                return null
            }
            
            val xml = connection.inputStream.bufferedReader().use { it.readText() }
            Timber.d("Got device description XML (${xml.length} bytes)")
            
            // 解析XML查找AVTransport服务
            val factory = DocumentBuilderFactory.newInstance()
            factory.isNamespaceAware = true
            val builder = factory.newDocumentBuilder()
            val doc = builder.parse(InputSource(StringReader(xml)))
            
            // 查找serviceType包含AVTransport的服务
            val serviceNodes = doc.getElementsByTagName("service")
            for (i in 0 until serviceNodes.length) {
                val service = serviceNodes.item(i)
                val serviceTypeNode = service.childNodes
                var serviceType = ""
                var controlURL = ""
                
                for (j in 0 until serviceTypeNode.length) {
                    val node = serviceTypeNode.item(j)
                    when (node.nodeName) {
                        "serviceType" -> serviceType = node.textContent?.trim() ?: ""
                        "controlURL" -> controlURL = node.textContent?.trim() ?: ""
                    }
                }
                
                if (serviceType.contains("AVTransport", ignoreCase = true)) {
                    Timber.d("Found AVTransport service: $serviceType")
                    Timber.d("Control URL: $controlURL")
                    return controlURL
                }
            }
            
            Timber.w("AVTransport service not found in device description")
            return null
        } catch (e: Exception) {
            Timber.e(e, "Error getting AVTransport control URL")
            return null
        }
    }
    
    /**
     * 发送DLNA SetAVTransportURI SOAP请求（带DIDL-Lite metadata）
     */
    private fun sendDlnaSetAVTransportURI(controlUrl: String, mediaUrl: String, mimeType: String?): Boolean {
        try {
            // XML转义URL中的特殊字符
            val escapedMediaUrl = mediaUrl
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;")
            
            // 生成DIDL-Lite metadata
            val metadata = generateDidlMetadata(escapedMediaUrl, mimeType)
            
            Timber.d("========== DLNA SetAVTransportURI ==========")
            Timber.d("Original URL: $mediaUrl")
            Timber.d("Escaped URL: $escapedMediaUrl")
            Timber.d("MIME Type: $mimeType")
            Timber.d("Metadata: $metadata")
            Timber.d("============================================")
            
            val soapAction = "urn:schemas-upnp-org:service:AVTransport:1#SetAVTransportURI"
            val soapBody = """
                <?xml version="1.0" encoding="utf-8"?>
                <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
                    <s:Body>
                        <u:SetAVTransportURI xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
                            <InstanceID>0</InstanceID>
                            <CurrentURI>$escapedMediaUrl</CurrentURI>
                            <CurrentURIMetaData>$metadata</CurrentURIMetaData>
                        </u:SetAVTransportURI>
                    </s:Body>
                </s:Envelope>
            """.trimIndent()
            
            return sendSoapRequest(controlUrl, soapAction, soapBody)
        } catch (e: Exception) {
            Timber.e(e, "Failed to send SetAVTransportURI")
            return false
        }
    }
    
    /**
     * 发送DLNA Play SOAP请求
     */
    private fun sendDlnaPlay(controlUrl: String): Boolean {
        try {
            val soapAction = "urn:schemas-upnp-org:service:AVTransport:1#Play"
            val soapBody = """
                <?xml version="1.0" encoding="utf-8"?>
                <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
                    <s:Body>
                        <u:Play xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
                            <InstanceID>0</InstanceID>
                            <Speed>1</Speed>
                        </u:Play>
                    </s:Body>
                </s:Envelope>
            """.trimIndent()
            
            return sendSoapRequest(controlUrl, soapAction, soapBody)
        } catch (e: Exception) {
            Timber.e(e, "Failed to send Play command")
            return false
        }
    }
    
    /**
     * 停止DLNA设备播放
     */
    suspend fun stopPlayback(
        deviceIp: String, 
        devicePort: Int,
        deviceLocation: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            Timber.d("========== Stopping DLNA Playback ==========")
            Timber.d("Device: $deviceIp:$devicePort")
            Timber.d("Device location: ${deviceLocation ?: "Not available"}")
            
            // 获取控制URL
            val controlUrl = getAVTransportControlUrl(deviceIp, devicePort, deviceLocation)
            if (controlUrl == null) {
                Timber.e("Failed to get AVTransport control URL for stop, trying default paths")
                // 尝试默认路径
                val defaultPaths = listOf(
                    "/AVTransport/control",
                    "/upnp/control/AVTransport",
                    "/MediaRenderer/AVTransport/Control",
                    "/AVTransport/action"
                )
                
                for (path in defaultPaths) {
                    val testUrl = "http://$deviceIp:$devicePort$path"
                    Timber.d("Trying control URL for stop: $testUrl")
                    
                    if (sendDlnaStop(testUrl)) {
                        Timber.d("✓ DLNA playback stopped successfully with $path")
                        return@withContext true
                    }
                }
                
                Timber.e("All stop attempts failed")
                return@withContext false
            }
            
            val fullControlUrl = if (controlUrl.startsWith("http")) {
                controlUrl
            } else {
                "http://$deviceIp:$devicePort$controlUrl"
            }
            
            Timber.d("Using control URL for stop: $fullControlUrl")
            
            // 发送Stop请求
            val stopSuccess = sendDlnaStop(fullControlUrl)
            if (stopSuccess) {
                Timber.d("✓ DLNA playback stopped successfully")
            } else {
                Timber.e("Failed to stop playback")
            }
            
            return@withContext stopSuccess
        } catch (e: Exception) {
            Timber.e(e, "Error stopping DLNA playback")
            return@withContext false
        }
    }
    
    /**
     * 发送DLNA Stop SOAP请求
     */
    private fun sendDlnaStop(controlUrl: String): Boolean {
        try {
            val soapAction = "urn:schemas-upnp-org:service:AVTransport:1#Stop"
            val soapBody = """
                <?xml version="1.0" encoding="utf-8"?>
                <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
                    <s:Body>
                        <u:Stop xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
                            <InstanceID>0</InstanceID>
                        </u:Stop>
                    </s:Body>
                </s:Envelope>
            """.trimIndent()
            
            Timber.d("Sending DLNA Stop command")
            return sendSoapRequest(controlUrl, soapAction, soapBody)
        } catch (e: Exception) {
            Timber.e(e, "Failed to send Stop command")
            return false
        }
    }
    
    /**
     * 发送SOAP请求到DLNA设备
     */
    private fun sendSoapRequest(url: String, soapAction: String, soapBody: String): Boolean {
        try {
            Timber.d("Sending SOAP request to: $url")
            Timber.d("SOAP Action: $soapAction")
            
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            connection.setRequestProperty("Content-Type", "text/xml; charset=utf-8")
            connection.setRequestProperty("SOAPAction", "\"$soapAction\"")
            
            // 发送请求body
            connection.outputStream.use { output ->
                output.write(soapBody.toByteArray(Charsets.UTF_8))
            }
            
            val responseCode = connection.responseCode
            Timber.d("SOAP Response code: $responseCode")
            
            if (responseCode == 200) {
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                Timber.d("SOAP Response: ${response.take(200)}")
                return true
            } else {
                val errorResponse = connection.errorStream?.bufferedReader()?.use { it.readText() }
                Timber.w("SOAP request failed: $responseCode, Response: $errorResponse")
                return false
            }
        } catch (e: Exception) {
            Timber.e(e, "Error sending SOAP request")
            return false
        }
    }
    
    /**
     * 检测媒体的MIME类型
     */
    private fun detectMimeType(url: String): String {
        return when {
            url.contains(".jpg", ignoreCase = true) || url.contains(".jpeg", ignoreCase = true) -> "image/jpeg"
            url.contains(".png", ignoreCase = true) -> "image/png"
            url.contains(".gif", ignoreCase = true) -> "image/gif"
            url.contains(".webp", ignoreCase = true) -> "image/webp"
            url.contains(".bmp", ignoreCase = true) -> "image/bmp"
            url.contains(".mp4", ignoreCase = true) -> "video/mp4"
            url.contains(".mkv", ignoreCase = true) -> "video/x-matroska"
            url.contains(".avi", ignoreCase = true) -> "video/x-msvideo"
            url.contains(".webm", ignoreCase = true) -> "video/webm"
            url.contains(".3gp", ignoreCase = true) -> "video/3gpp"
            url.contains(".mov", ignoreCase = true) -> "video/quicktime"
            // 默认视频类型（因为视频通常能自动识别）
            else -> "video/mp4"
        }
    }
    
    /**
     * 生成DIDL-Lite metadata XML
     * DLNA设备（特别是图片）需要这个metadata来正确识别媒体类型
     */
    private fun generateDidlMetadata(escapedUrl: String, mimeType: String?): String {
        val mime = mimeType ?: "video/mp4"
        val isImage = mime.startsWith("image/")
        val isVideo = mime.startsWith("video/")
        
        // 确定upnp:class
        val upnpClass = when {
            isImage -> "object.item.imageItem"
            isVideo -> "object.item.videoItem"
            else -> "object.item.videoItem"
        }
        
        // 确定protocolInfo
        val protocolInfo = "http-get:*:$mime:*"
        
        // 生成DIDL-Lite XML（需要XML转义）
        val didlXml = """
            &lt;DIDL-Lite xmlns=&quot;urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/&quot; xmlns:dc=&quot;http://purl.org/dc/elements/1.1/&quot; xmlns:upnp=&quot;urn:schemas-upnp-org:metadata-1-0/upnp/&quot;&gt;
                &lt;item id=&quot;0&quot; parentID=&quot;-1&quot; restricted=&quot;1&quot;&gt;
                    &lt;dc:title&gt;Media&lt;/dc:title&gt;
                    &lt;upnp:class&gt;$upnpClass&lt;/upnp:class&gt;
                    &lt;res protocolInfo=&quot;$protocolInfo&quot;&gt;$escapedUrl&lt;/res&gt;
                &lt;/item&gt;
            &lt;/DIDL-Lite&gt;
        """.trimIndent().replace("\n", "").replace("  ", "")
        
        return didlXml
    }
}

/**
 * DLNA设备信息
 */
data class DlnaDevice(
    val name: String,
    val ip: String,
    val port: Int,
    val location: String?,
    val server: String?,
    val deviceType: String,
    val friendlyName: String? = null  // 从设备描述XML获取的友好名称
) {
    val displayName: String
        get() = "${friendlyName ?: name} ($ip:$port)"
}

