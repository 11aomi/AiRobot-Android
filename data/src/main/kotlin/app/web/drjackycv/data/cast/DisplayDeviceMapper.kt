package app.web.drjackycv.data.cast

import android.hardware.display.DisplayManager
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
}

