package app.web.drjackycv.domain.usecase.settings

import app.web.drjackycv.domain.repository.LocalSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 设置管理使用案例
 * 封装设置相关的业务逻辑
 */
@Singleton
class SettingsUseCase @Inject constructor(
    private val localRepository: LocalSettingsRepository
) {
    
    // 主题设置
    suspend fun setDarkMode(enabled: Boolean) {
        localRepository.setBooleanSetting("night_mode", enabled)
    }
    
    fun isDarkMode(): Flow<Boolean> = 
        localRepository.getBooleanSetting("night_mode", false)
    
    // 通知设置
    suspend fun setNotificationsEnabled(enabled: Boolean) {
        localRepository.setBooleanSetting("notifications_enabled", enabled)
    }
    
    fun isNotificationsEnabled(): Flow<Boolean> = 
        localRepository.getBooleanSetting("notifications_enabled", true)
    
    // 蓝牙设置
    suspend fun setBluetoothConnected(connected: Boolean) {
        localRepository.setBooleanSetting("bluetooth_connected", connected)
    }
    
    fun isBluetoothConnected(): Flow<Boolean> = 
        localRepository.getBooleanSetting("bluetooth_connected", false)
    
    suspend fun setBluetoothDevice(name: String, address: String) {
        localRepository.setStringSetting("bluetooth_device_name", name)
        localRepository.setStringSetting("bluetooth_device_address", address)
    }
    
    fun getBluetoothDeviceName(): Flow<String> = 
        localRepository.getStringSetting("bluetooth_device_name", "")
    
    fun getBluetoothDeviceAddress(): Flow<String> = 
        localRepository.getStringSetting("bluetooth_device_address", "")
    
    // 用户信息设置
    suspend fun setUserName(name: String) {
        localRepository.setStringSetting("user_name", name)
    }
    
    fun getUserName(): Flow<String> = 
        localRepository.getStringSetting("user_name", "用户")
    
    suspend fun setUserAvatarPath(path: String) {
        localRepository.setStringSetting("user_avatar_path", path)
    }
    
    fun getUserAvatarPath(): Flow<String> = 
        localRepository.getStringSetting("user_avatar_path", "")
    
    // 机器人设置
    suspend fun setRobotVoiceVolume(volume: Int) {
        localRepository.setIntSetting("robot_voice_volume", volume.coerceIn(0, 100))
    }
    
    fun getRobotVoiceVolume(): Flow<Int> = 
        localRepository.getIntSetting("robot_voice_volume", 50)
    
    suspend fun setRobotResponseSpeed(speed: Int) {
        localRepository.setIntSetting("robot_response_speed", speed.coerceIn(1, 5))
    }
    
    fun getRobotResponseSpeed(): Flow<Int> = 
        localRepository.getIntSetting("robot_response_speed", 1)
    
    // 批量操作
    suspend fun exportAllSettings(): String {
        return localRepository.exportSettings()
    }
    
    suspend fun importAllSettings(jsonData: String): Result<Boolean> {
        return localRepository.importSettings(jsonData)
    }
    
    // 综合状态监听
    fun observeAllSettings(): Flow<SettingsState> {
        return combine(
            isDarkMode(),
            isNotificationsEnabled(),
            isBluetoothConnected(),
            getUserName(),
            getRobotVoiceVolume()
        ) { darkMode, notifications, bluetooth, userName, volume ->
            SettingsState(
                isDarkMode = darkMode,
                isNotificationsEnabled = notifications,
                isBluetoothConnected = bluetooth,
                userName = userName,
                robotVoiceVolume = volume
            )
        }
    }
}

/**
 * 设置状态数据类
 */
data class SettingsState(
    val isDarkMode: Boolean = false,
    val isNotificationsEnabled: Boolean = true,
    val isBluetoothConnected: Boolean = false,
    val userName: String = "用户",
    val robotVoiceVolume: Int = 50
) 