package app.web.drjackycv.domain.products.entity

data class BleDevice(
    val address: String,
    val name: String?,
    val rssi: Int,
    val isConnected: Boolean = false,
    val deviceType: String? = null,
    val bondState: String? = null,
    val lastSeen: Long = System.currentTimeMillis()
) {
    /**
     * 获取显示名称，如果设备名称为空则显示地址
     */
    fun getDisplayName(): String = name?.takeIf { it.isNotBlank() } ?: "未知设备 ($address)"
    
    /**
     * 获取信号强度描述
     */
    fun getSignalStrengthDescription(): String = when {
        rssi >= -50 -> "信号强"
        rssi >= -70 -> "信号中等"
        rssi >= -90 -> "信号弱"
        else -> "信号很弱"
    }
    
    /**
     * 判断设备是否在近期被发现（5分钟内）
     */
    fun isRecentlyDiscovered(): Boolean {
        return System.currentTimeMillis() - lastSeen < 5 * 60 * 1000 // 5分钟
    }
} 