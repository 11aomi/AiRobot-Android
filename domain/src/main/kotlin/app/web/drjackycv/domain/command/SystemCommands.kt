package app.web.drjackycv.domain.command

/**
 * F03xx系列 - 系统控制指令
 */

/**
 * F0301 - 亮度调节指令
 */
class BrightnessControlCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0301")
    override val name = "亮度调节"
    override val description = "调节屏幕亮度"
    override val triggerPatterns = listOf("调亮度", "亮度调高", "亮度调低", "屏幕亮一点", "屏幕暗一点")
    override val contextKeywords = listOf("亮度", "屏幕", "明亮", "昏暗")
    override val requiredPermissions = listOf("android.permission.WRITE_SETTINGS")
    
    override fun extractParameters(input: String): Map<String, Any> {
        val action = when {
            input.contains("调高") || input.contains("亮一点") || input.contains("增加") -> "increase"
            input.contains("调低") || input.contains("暗一点") || input.contains("降低") -> "decrease"
            else -> "toggle"
        }
        return mapOf("action" to action)
    }
}

/**
 * F0302 - WiFi控制指令
 */
class WiFiControlCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0302")
    override val name = "WiFi控制"
    override val description = "开启或关闭WiFi"
    override val triggerPatterns = listOf("打开WiFi", "关闭WiFi", "开启无线网", "关闭无线网")
    override val contextKeywords = listOf("WiFi", "无线网", "网络")
    override val requiredPermissions = listOf("android.permission.CHANGE_WIFI_STATE")
    
    override fun extractParameters(input: String): Map<String, Any> {
        val action = when {
            input.contains("打开") || input.contains("开启") || input.contains("启用") -> "enable"
            input.contains("关闭") || input.contains("禁用") || input.contains("断开") -> "disable"
            else -> "toggle"
        }
        return mapOf("action" to action)
    }
}

/**
 * F0303 - 蓝牙控制指令
 */
class BluetoothControlCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0303")
    override val name = "蓝牙控制"
    override val description = "开启或关闭蓝牙"
    override val triggerPatterns = listOf("打开蓝牙", "关闭蓝牙", "开启蓝牙", "蓝牙开关")
    override val contextKeywords = listOf("蓝牙", "Bluetooth")
    override val requiredPermissions = listOf("android.permission.BLUETOOTH_ADMIN")
    
    override fun extractParameters(input: String): Map<String, Any> {
        val action = when {
            input.contains("打开") || input.contains("开启") || input.contains("启用") -> "enable"
            input.contains("关闭") || input.contains("禁用") -> "disable"
            else -> "toggle"
        }
        return mapOf("action" to action)
    }
}

/**
 * F0304 - 静音模式指令
 */
class SilentModeCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0304")
    override val name = "静音模式"
    override val description = "切换静音模式"
    override val triggerPatterns = listOf("静音", "取消静音", "开启静音", "关闭静音", "勿扰模式")
    override val contextKeywords = listOf("静音", "勿扰", "免打扰")
    override val requiredPermissions = listOf("android.permission.ACCESS_NOTIFICATION_POLICY")
    
    override fun extractParameters(input: String): Map<String, Any> {
        val action = when {
            input.contains("开启") || input.contains("打开") -> "enable"
            input.contains("关闭") || input.contains("取消") -> "disable"
            else -> "toggle"
        }
        return mapOf("action" to action)
    }
}

/**
 * F0305 - 飞行模式指令
 */
class AirplaneModeCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0305")
    override val name = "飞行模式"
    override val description = "开启或关闭飞行模式"
    override val triggerPatterns = listOf("飞行模式", "开启飞行模式", "关闭飞行模式", "航空模式")
    override val contextKeywords = listOf("飞行", "航空", "离线")
    override val requiredPermissions = listOf("android.permission.WRITE_SETTINGS")
    
    override fun extractParameters(input: String): Map<String, Any> {
        val action = when {
            input.contains("开启") || input.contains("打开") -> "enable"
            input.contains("关闭") || input.contains("禁用") -> "disable"
            else -> "toggle"
        }
        return mapOf("action" to action)
    }
}

/**
 * F0306 - 手电筒控制指令
 */
class FlashlightCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0306")
    override val name = "手电筒控制"
    override val description = "开启或关闭手电筒"
    override val triggerPatterns = listOf("打开手电筒", "关闭手电筒", "开灯", "关灯", "手电筒")
    override val contextKeywords = listOf("手电筒", "闪光灯", "照明")
    override val requiredPermissions = listOf("android.permission.CAMERA", "android.permission.FLASHLIGHT")
    
    override fun extractParameters(input: String): Map<String, Any> {
        val action = when {
            input.contains("打开") || input.contains("开启") || input.contains("开灯") -> "enable"
            input.contains("关闭") || input.contains("关灯") -> "disable"
            else -> "toggle"
        }
        return mapOf("action" to action)
    }
}

/**
 * F0307 - 自动旋转控制指令
 */
class AutoRotateCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0307")
    override val name = "自动旋转"
    override val description = "控制屏幕自动旋转"
    override val triggerPatterns = listOf("自动旋转", "锁定屏幕", "解锁旋转", "屏幕旋转")
    override val contextKeywords = listOf("旋转", "屏幕", "方向", "锁定")
    override val requiredPermissions = listOf("android.permission.WRITE_SETTINGS")
    
    override fun extractParameters(input: String): Map<String, Any> {
        val action = when {
            input.contains("开启") || input.contains("启用") || input.contains("解锁") -> "enable"
            input.contains("关闭") || input.contains("禁用") || input.contains("锁定") -> "disable"
            else -> "toggle"
        }
        return mapOf("action" to action)
    }
}

/**
 * F0308 - 数据网络控制指令
 */
class MobileDataCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0308")
    override val name = "移动数据"
    override val description = "控制移动数据开关"
    override val triggerPatterns = listOf("移动数据", "数据网络", "开启数据", "关闭数据", "流量")
    override val contextKeywords = listOf("数据", "流量", "网络", "4G", "5G")
    override val requiredPermissions = listOf("android.permission.CHANGE_NETWORK_STATE")
    
    override fun extractParameters(input: String): Map<String, Any> {
        val action = when {
            input.contains("开启") || input.contains("打开") -> "enable"
            input.contains("关闭") || input.contains("禁用") -> "disable"
            else -> "toggle"
        }
        return mapOf("action" to action)
    }
}

/**
 * F0309 - 热点控制指令
 */
class HotspotCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0309")
    override val name = "热点控制"
    override val description = "开启或关闭WiFi热点"
    override val triggerPatterns = listOf("开启热点", "关闭热点", "WiFi热点", "个人热点")
    override val contextKeywords = listOf("热点", "共享", "WiFi")
    override val requiredPermissions = listOf("android.permission.CHANGE_WIFI_STATE")
    
    override fun extractParameters(input: String): Map<String, Any> {
        val action = when {
            input.contains("开启") || input.contains("打开") -> "enable"
            input.contains("关闭") || input.contains("禁用") -> "disable"
            else -> "toggle"
        }
        return mapOf("action" to action)
    }
}

/**
 * F0310 - 系统重启指令
 */
class SystemRebootCommand : BaseCommand() {
    override val code = CommandCode(CommandCategory.FUNCTION, "0310")
    override val name = "系统重启"
    override val description = "重启设备系统"
    override val triggerPatterns = listOf("重启", "重启设备", "重新启动", "重启系统")
    override val contextKeywords = listOf("重启", "重新启动", "系统")
    override val requiredPermissions = listOf("android.permission.REBOOT")
    
    override fun extractParameters(input: String): Map<String, Any> {
        val confirmRequired = !input.contains("确认") && !input.contains("立即")
        return mapOf("confirmRequired" to confirmRequired)
    }
} 