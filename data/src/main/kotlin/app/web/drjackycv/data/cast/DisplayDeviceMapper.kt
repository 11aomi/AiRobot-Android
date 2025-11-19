package app.web.drjackycv.data.cast

import android.hardware.display.DisplayManager
import android.net.wifi.p2p.WifiP2pDevice
import android.view.Display
import app.web.drjackycv.domain.cast.entity.DisplayDevice

/**
 * 显示设备映射器
 */
object DisplayDeviceMapper {
    
    /**
     * 将 Android Display 映射为领域层的 DisplayDevice
     */
    fun mapToDomain(display: Display): DisplayDevice {
        return DisplayDevice(
            id = display.displayId.toString(),
            name = display.name ?: "External Display ${display.displayId}",
            isAvailable = display.state == Display.STATE_ON,
            displayId = display.displayId
        )
    }
    
    /**
     * 将 WiFi P2P 设备映射为领域层的 DisplayDevice
     */
    fun mapP2pToDomain(p2pDevice: WifiP2pDevice): DisplayDevice {
        val statusText = when (p2pDevice.status) {
            WifiP2pDevice.AVAILABLE -> "Available"
            WifiP2pDevice.INVITED -> "Invited"
            WifiP2pDevice.CONNECTED -> "Connected"
            WifiP2pDevice.FAILED -> "Failed"
            WifiP2pDevice.UNAVAILABLE -> "Unavailable"
            else -> "Unknown"
        }
        
        return DisplayDevice(
            id = p2pDevice.deviceAddress,
            name = p2pDevice.deviceName.takeIf { it.isNotBlank() } 
                ?: "WiFi Direct Device",
            isAvailable = p2pDevice.status == WifiP2pDevice.AVAILABLE ||
                         p2pDevice.status == WifiP2pDevice.CONNECTED,
            displayId = p2pDevice.deviceAddress.hashCode(),
            deviceType = "WiFi Direct",
            description = "Status: $statusText, Address: ${p2pDevice.deviceAddress}"
        )
    }
    
    /**
     * 将 DLNA 设备映射为领域层的 DisplayDevice
     */
    fun mapDlnaToDomain(dlnaDevice: DlnaDevice): DisplayDevice {
        return DisplayDevice(
            id = "${dlnaDevice.ip}:${dlnaDevice.port}",
            name = dlnaDevice.friendlyName ?: dlnaDevice.name,  // 优先使用friendlyName
            isAvailable = true,
            displayId = "${dlnaDevice.ip}:${dlnaDevice.port}".hashCode(),
            deviceType = "DLNA/UPnP",
            description = "IP: ${dlnaDevice.ip}:${dlnaDevice.port}, Type: ${dlnaDevice.deviceType}, Location: ${dlnaDevice.location ?: "N/A"}"
        )
    }
}

