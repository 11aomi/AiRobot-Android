package app.web.drjackycv.domain.cast.entity

/**
 * 外部显示设备实体（支持 Miracast / WiFi Direct）
 * @property id 设备唯一标识
 * @property name 设备名称
 * @property isAvailable 设备是否可用
 * @property displayId Android Display ID
 * @property deviceType 设备类型（如 "WiFi Direct", "Display" 等）
 * @property description 设备描述信息
 */
data class DisplayDevice(
    val id: String,
    val name: String,
    val isAvailable: Boolean,
    val displayId: Int,
    val deviceType: String = "Display",
    val description: String? = null
)

