package app.web.drjackycv.domain.cast.entity

/**
 * 外部显示设备实体（支持 Miracast）
 * @property id 设备唯一标识
 * @property name 设备名称
 * @property isAvailable 设备是否可用
 * @property displayId Android Display ID
 */
data class DisplayDevice(
    val id: String,
    val name: String,
    val isAvailable: Boolean,
    val displayId: Int
)

