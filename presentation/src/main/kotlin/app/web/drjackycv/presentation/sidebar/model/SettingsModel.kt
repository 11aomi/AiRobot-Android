package app.web.drjackycv.presentation.sidebar.model

import kotlinx.serialization.Serializable

@Serializable
data class AppSettings(
    // 主题设置
    val isDarkMode: Boolean = false,
    
    // 通知设置  
    val isNotificationsEnabled: Boolean = true,
    
    // 蓝牙连接设置
    val isBluetoothConnected: Boolean = false,
    val bluetoothDeviceName: String = "",
    val bluetoothDeviceAddress: String = "",
    val autoConnectBluetooth: Boolean = true,
    
    // 用户信息设置
    val userName: String = "用户",
    val userAvatarPath: String = "",
    
    // 机器人设置
    val robotVoiceVolume: Int = 50, // 0-100
    val robotResponseSpeed: Int = 1, // 1-5 (1最慢, 5最快)
    
    // 聊天设置
    val chatFontSize: Int = 16, // 字体大小 sp
    val chatBubbleStyle: ChatBubbleStyle = ChatBubbleStyle.MODERN,
    
    // 隐私设置
    val isDataCollectionEnabled: Boolean = false,
    val isLocationSharingEnabled: Boolean = false,
    
    // 云端同步设置
    val isCloudSyncEnabled: Boolean = false,
    val cloudSyncLastTime: String = ""
)

@Serializable
enum class ChatBubbleStyle(val displayName: String) {
    CLASSIC("经典"),
    MODERN("现代"),
    MINIMAL("简约")
}

// 设置分组，用于UI展示
sealed class SettingsGroup(val title: String) {
    object Theme : SettingsGroup("主题设置")
    object Notification : SettingsGroup("通知设置") 
    object Robot : SettingsGroup("机器人连接")
    object User : SettingsGroup("用户信息")
    object Chat : SettingsGroup("聊天设置")
    object Privacy : SettingsGroup("隐私设置")
    object CloudSync : SettingsGroup("云端同步")
    object About : SettingsGroup("关于")
} 