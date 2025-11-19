package app.web.drjackycv.data.cast

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pDeviceList
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * WiFi Direct (P2P) 服务类
 * 用于发现和连接Miracast设备（如极米投影仪）
 */
@Singleton
class WifiP2pService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val wifiP2pManager: WifiP2pManager? = 
        context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    
    private var p2pChannel: WifiP2pManager.Channel? = null
    
    init {
        if (wifiP2pManager != null) {
            p2pChannel = wifiP2pManager?.initialize(context, Looper.getMainLooper(), null)
            Timber.d("WiFi P2P initialized successfully")
        } else {
            Timber.e("WiFi P2P not supported on this device")
        }
    }
    
    /**
     * 扫描WiFi Direct设备（包括Miracast投影仪）
     */
    fun discoverPeers(): Flow<List<WifiP2pDevice>> = callbackFlow {
        if (wifiP2pManager == null || p2pChannel == null) {
            Timber.e("WiFi P2P not supported on this device")
            trySend(emptyList())
            close(IllegalStateException("WiFi P2P not supported"))
            return@callbackFlow
        }
        
        // 检查WiFi是否开启（WiFi P2P需要WiFi开启）
        val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val isWifiEnabled = wifiManager?.isWifiEnabled == true
        Timber.d("WiFi enabled: $isWifiEnabled")
        
        if (!isWifiEnabled) {
            val errorMsg = "WiFi未开启，请先开启WiFi才能使用WiFi Direct功能"
            Timber.e(errorMsg)
            trySend(emptyList())
            close(IllegalStateException(errorMsg))
            return@callbackFlow
        }
        
        // 检查位置权限（Android 6.0+必需）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val hasLocationPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            
            if (!hasLocationPermission) {
                val errorMsg = if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
                    "Android 10需要位置权限才能扫描WiFi设备"
                } else {
                    "需要位置权限才能扫描WiFi设备"
                }
                Timber.e(errorMsg)
                trySend(emptyList())
                close(SecurityException(errorMsg))
                return@callbackFlow
            }
        }
        
        // 检查位置服务是否开启（Android 10特别需要）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (!isLocationServiceEnabled()) {
                val errorMsg = "需要开启位置服务才能扫描WiFi设备"
                Timber.e(errorMsg)
                trySend(emptyList())
                close(IllegalStateException(errorMsg))
                return@callbackFlow
            }
        }
        
        val deviceList = mutableListOf<WifiP2pDevice>()
        var isP2pEnabled = false
        var discoveryStarted = false
        
        // 开始发现的函数
        fun startDiscovery() {
            if (discoveryStarted) return
            discoveryStarted = true
            
            Timber.d("========== Starting WiFi P2P Discovery ==========")
            Timber.d("Prerequisites checklist:")
            Timber.d("  ✓ WiFi turned on: $isWifiEnabled")
            Timber.d("  ✓ Location permission granted")
            Timber.d("  ✓ Location service enabled")
            Timber.d("  ${if (isP2pEnabled) "✓" else "✗"} WiFi P2P enabled: $isP2pEnabled")
            Timber.d("")
            Timber.d("Important notes:")
            Timber.d("  • On MIUI/Xiaomi devices, WiFi P2P may need manual enabling")
            Timber.d("  • If WiFi P2P is disabled, discovery will not work")
            Timber.d("  • Some apps can discover devices because they trigger system WiFi P2P")
            Timber.d("")
            Timber.d("Please ensure:")
            Timber.d("  • Projector's Miracast/Wireless Display is enabled")
            Timber.d("  • Projector is in discoverable/pairing mode")
            Timber.d("  • You are within range (< 10 meters)")
            Timber.d("================================================")
            
            if (!isP2pEnabled) {
                Timber.w("⚠️ WiFi P2P is disabled, discovery may fail")
                Timber.w("On MIUI devices, you may need to enable WiFi Direct manually")
            }
            
            wifiP2pManager?.discoverPeers(p2pChannel!!, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    Timber.d("✓ Peer discovery initiated successfully")
                    Timber.d("Scanning for devices... (may take 5-15 seconds)")
                    Timber.d("Note: On some devices, discovery may take longer")
                }
                
                override fun onFailure(reason: Int) {
                    val errorMsg = when (reason) {
                        WifiP2pManager.P2P_UNSUPPORTED -> "WiFi P2P not supported on this device"
                        WifiP2pManager.ERROR -> "Internal error occurred"
                        WifiP2pManager.BUSY -> "Busy - another operation in progress. Try stopping scan first."
                        else -> "Unknown error code: $reason"
                    }
                    Timber.e("✗ Peer discovery failed: $errorMsg")
                    Timber.e("If other apps can discover devices but this app cannot,")
                    Timber.e("it may be because:")
                    Timber.e("  1. WiFi P2P is disabled (check system settings)")
                    Timber.e("  2. System restrictions on MIUI/Xiaomi devices")
                    Timber.e("  3. Other apps triggered system-level WiFi P2P discovery")
                    trySend(emptyList())
                }
            })
        }
        
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                        val state = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1)
                        isP2pEnabled = state == WifiP2pManager.WIFI_P2P_STATE_ENABLED
                        Timber.d("========== WiFi P2P State Changed ==========")
                        Timber.d("WiFi P2P enabled: $isP2pEnabled")
                        Timber.d("State code: $state")
                        Timber.d("===========================================")
                        
                        if (!isP2pEnabled) {
                            Timber.e("⚠️ WiFi P2P is DISABLED!")
                            Timber.e("On MIUI/Xiaomi devices, WiFi P2P may be disabled by default.")
                            Timber.e("Please try:")
                            Timber.e("  1. Go to Settings > WiFi > WiFi Direct (if available)")
                            Timber.e("  2. Or enable it via: Settings > More connection settings > WiFi Direct")
                            Timber.e("  3. Some devices require WiFi P2P to be enabled manually")
                        } else if (!discoveryStarted) {
                            // WiFi P2P刚启用，开始发现
                            Timber.d("WiFi P2P is now enabled, starting discovery...")
                            startDiscovery()
                        }
                    }
                    
                    WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                        // 请求对等设备列表
                        wifiP2pManager?.requestPeers(p2pChannel!!) { peers: WifiP2pDeviceList ->
                            deviceList.clear()
                            deviceList.addAll(peers.deviceList)
                            
                            Timber.d("========== WiFi P2P Scan Results ==========")
                            Timber.d("Found ${deviceList.size} WiFi P2P devices in total")
                            
                            // 打印所有设备详情
                            if (deviceList.isEmpty()) {
                                Timber.w("⚠️ No WiFi P2P devices found!")
                                Timber.w("Please check:")
                                Timber.w("  1. Is the projector's Miracast/Wireless Display turned ON?")
                                Timber.w("  2. Is the projector in pairing/discoverable mode?")
                                Timber.w("  3. Are you within range (usually < 10 meters)?")
                                Timber.w("  4. Try restarting the projector's WiFi Direct feature")
                            } else {
                                deviceList.forEachIndexed { index, device ->
                                    Timber.d("----------")
                                    Timber.d("Device #${index + 1}:")
                                    Timber.d("  Name: ${device.deviceName}")
                                    Timber.d("  Address (MAC): ${device.deviceAddress}")
                                    Timber.d("  Status: ${getStatusString(device.status)}")
                                    Timber.d("  Is Group Owner: ${device.isGroupOwner}")
                                    Timber.d("  Primary Device Type: ${device.primaryDeviceType}")
                                    Timber.d("  Secondary Device Type: ${device.secondaryDeviceType}")
                                    Timber.d("  ⚠️ Note: IP address only available after connection is established")
                                }
                            }
                            
                            // 过滤出可能的Miracast设备
                            Timber.d("----------")
                            Timber.d("Applying Miracast filter...")
                            val miracastDevices = deviceList.filter { device ->
                                isMiracastDevice(device)
                            }
                            
                            Timber.d("----------")
                            if (miracastDevices.isEmpty()) {
                                Timber.w("⚠️ No Miracast devices after filtering!")
                                Timber.w("All ${deviceList.size} devices were filtered out")
                                Timber.w("This might mean:")
                                Timber.w("  1. Projector name doesn't match keywords (check device names above)")
                                Timber.w("  2. Projector is in wrong state")
                                Timber.w("Showing ALL devices to help diagnose...")
                                // 为了调试，显示所有设备
                                trySend(deviceList)
                            } else {
                                Timber.d("✓ Found ${miracastDevices.size} potential Miracast device(s):")
                                miracastDevices.forEach { device ->
                                    Timber.d("  ✓ ${device.deviceName} (${device.deviceAddress})")
                                }
                                trySend(miracastDevices)
                            }
                            Timber.d("===========================================")
                        }
                    }
                    
                    WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                        Timber.d("WiFi P2P connection changed")
                        // 连接变化时获取 IP 地址信息
                        val networkInfo = intent.getParcelableExtra<android.net.NetworkInfo>(
                            WifiP2pManager.EXTRA_NETWORK_INFO
                        )
                        if (networkInfo?.isConnected == true) {
                            Timber.d("✓ WiFi P2P connection established, requesting connection info...")
                            wifiP2pManager?.requestConnectionInfo(p2pChannel!!) { info ->
                                if (info != null) {
                                    Timber.d("========== WiFi P2P Connection Info ==========")
                                    Timber.d("  Group Owner IP: ${info.groupOwnerAddress?.hostAddress ?: "N/A"}")
                                    Timber.d("  Is Group Owner: ${info.isGroupOwner}")
                                    Timber.d("  Group Formed: ${info.groupFormed}")
                                    Timber.d("==============================================")
                                } else {
                                    Timber.w("Connection info is null")
                                }
                            }
                        } else {
                            Timber.d("WiFi P2P disconnected or not connected yet")
                        }
                    }
                    
                    WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION -> {
                        val device = intent.getParcelableExtra<WifiP2pDevice>(
                            WifiP2pManager.EXTRA_WIFI_P2P_DEVICE
                        )
                        Timber.d("This device changed: ${device?.deviceName}")
                    }
                }
            }
        }
        
        // 注册广播接收器
        val intentFilter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
        }
        context.registerReceiver(receiver, intentFilter)
        
        // 检查当前WiFi P2P状态（通过WiFi状态推测）
        val currentState = checkP2pState()
        isP2pEnabled = currentState
        
        // 如果WiFi P2P可能已启用，立即开始发现；否则等待状态变化
        if (isP2pEnabled) {
            startDiscovery()
        } else {
            Timber.w("WiFi P2P may be disabled, waiting for state confirmation...")
            Timber.w("On MIUI devices, you may need to enable WiFi Direct manually")
            // 即使WiFi P2P可能未启用，也尝试开始发现（有些设备可能自动启用）
            startDiscovery()
        }
        
        awaitClose {
            try {
                context.unregisterReceiver(receiver)
                wifiP2pManager?.stopPeerDiscovery(p2pChannel!!, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() {
                        Timber.d("Peer discovery stopped")
                    }
                    
                    override fun onFailure(reason: Int) {
                        Timber.w("Failed to stop peer discovery: $reason")
                    }
                })
            } catch (e: Exception) {
                Timber.e(e, "Error during cleanup")
            }
        }
    }
    
    /**
     * 判断是否为Miracast设备
     * 通过设备名称和状态进行判断
     */
    private fun isMiracastDevice(device: WifiP2pDevice): Boolean {
        val deviceName = device.deviceName.lowercase()
        
        // 检查常见投影仪和显示设备品牌
        val miracastKeywords = listOf(
            "jmgo",          // 极米
            "极米",
            "xgimi",         // 极米英文名
            "miracast",
            "display",
            "projector",
            "tv",
            "smart",
            "cast",
            "screen",
            "epson",         // 爱普生
            "benq",          // 明基
            "sony",          // 索尼
            "lg",
            "samsung",
            "wireless",      // 无线显示
            "direct",        // WiFi Direct
            "xiaomi",        // 小米
            "mi",            // 小米
            "roku",          // Roku
            "chromecast",    // Chromecast
            "fire",          // Fire TV
            "apple",         // Apple TV
            "airplay"        // AirPlay
        )
        
        // 检查设备名称是否包含关键词
        val hasKeyword = miracastKeywords.any { keyword ->
            deviceName.contains(keyword)
        }
        
        // 检查设备状态（可用的设备更可能是投屏设备）
        val isAvailable = device.status == WifiP2pDevice.AVAILABLE ||
                         device.status == WifiP2pDevice.INVITED ||
                         device.status == WifiP2pDevice.CONNECTED
        
        val matches = hasKeyword || (isAvailable && device.isGroupOwner)
        
        // 详细日志
        if (!matches) {
            Timber.d("Device '${device.deviceName}' filtered out:")
            Timber.d("  Has keyword: $hasKeyword")
            Timber.d("  Is available: $isAvailable")
            Timber.d("  Is group owner: ${device.isGroupOwner}")
        }
        
        return matches
    }
    
    /**
     * 获取设备状态的字符串描述
     */
    private fun getStatusString(status: Int): String {
        return when (status) {
            WifiP2pDevice.AVAILABLE -> "AVAILABLE"
            WifiP2pDevice.INVITED -> "INVITED"
            WifiP2pDevice.CONNECTED -> "CONNECTED"
            WifiP2pDevice.FAILED -> "FAILED"
            WifiP2pDevice.UNAVAILABLE -> "UNAVAILABLE"
            else -> "UNKNOWN($status)"
        }
    }
    
    /**
     * 连接到WiFi Direct设备
     */
    fun connectToDevice(device: WifiP2pDevice, callback: (Boolean, String?) -> Unit) {
        if (wifiP2pManager == null || p2pChannel == null) {
            callback(false, "WiFi P2P not supported")
            return
        }
        
        val config = android.net.wifi.p2p.WifiP2pConfig().apply {
            deviceAddress = device.deviceAddress
        }
        
        Timber.d("Attempting to connect to ${device.deviceName} (${device.deviceAddress})")
        
        wifiP2pManager?.connect(p2pChannel!!, config, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                Timber.d("Connection to ${device.deviceName} initiated successfully")
                callback(true, null)
            }
            
            override fun onFailure(reason: Int) {
                val errorMsg = when (reason) {
                    WifiP2pManager.P2P_UNSUPPORTED -> "P2P unsupported"
                    WifiP2pManager.ERROR -> "Internal error"
                    WifiP2pManager.BUSY -> "Busy (another connection in progress)"
                    else -> "Unknown error: $reason"
                }
                Timber.e("Connection to ${device.deviceName} failed: $errorMsg")
                callback(false, errorMsg)
            }
        })
    }
    
    /**
     * 断开当前连接
     */
    fun disconnect(callback: (Boolean) -> Unit) {
        if (wifiP2pManager == null || p2pChannel == null) {
            callback(false)
            return
        }
        
        wifiP2pManager?.removeGroup(p2pChannel!!, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                Timber.d("Disconnected from WiFi P2P group")
                callback(true)
            }
            
            override fun onFailure(reason: Int) {
                Timber.w("Failed to disconnect: $reason")
                callback(false)
            }
        })
    }
    
    /**
     * 检查WiFi P2P是否可用
     */
    fun isP2pSupported(): Boolean {
        return wifiP2pManager != null && p2pChannel != null
    }
    
    /**
     * 检查WiFi P2P当前是否已启用
     * 注意：这个方法通过发送广播来检查状态，可能不够准确
     * 更准确的状态需要通过 BroadcastReceiver 监听 WIFI_P2P_STATE_CHANGED_ACTION
     */
    private fun checkP2pState(): Boolean {
        // 由于无法直接查询WiFi P2P状态，我们假设如果WiFi开启，P2P可能可用
        // 实际状态需要通过广播接收器获取
        val wifiManager = context.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        return wifiManager?.isWifiEnabled == true
    }
    
    /**
     * 检查位置服务是否已开启
     */
    private fun isLocationServiceEnabled(): Boolean {
        return try {
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            locationManager?.let {
                it.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                it.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            } ?: false
        } catch (e: Exception) {
            Timber.e(e, "Failed to check location service status")
            false
        }
    }
    
    /**
     * 检查是否有位置权限
     */
    fun hasLocationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return true // Android 6.0以下不需要运行时权限
        }
        
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }
    
    /**
     * 获取权限缺失的原因描述
     */
    fun getPermissionRequirementMessage(): String {
        return when {
            !isP2pSupported() -> "设备不支持WiFi Direct功能"
            Build.VERSION.SDK_INT < Build.VERSION_CODES.M -> "设备系统版本过低"
            !hasLocationPermission() -> when {
                Build.VERSION.SDK_INT == Build.VERSION_CODES.Q -> 
                    "Android 10要求必须授予位置权限才能扫描WiFi设备。\n\n" +
                    "我们不会收集您的位置信息，此权限仅用于发现附近的投屏设备。"
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> 
                    "需要位置权限才能扫描WiFi设备。\n\n" +
                    "此权限仅用于发现附近的投屏设备。"
                else -> "需要位置权限"
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !isLocationServiceEnabled() -> 
                "需要开启位置服务才能扫描WiFi设备。\n\n" +
                "请在系统设置中开启位置服务。"
            else -> "未知错误"
        }
    }
}

/**
 * WiFi P2P权限检查结果
 */
sealed class P2pPermissionStatus {
    object Granted : P2pPermissionStatus()
    data class Denied(val reason: String) : P2pPermissionStatus()
    data class NeedLocationService(val message: String) : P2pPermissionStatus()
    data class NotSupported(val reason: String) : P2pPermissionStatus()
}

