package app.web.drjackycv.presentation.sidebar

import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.web.drjackycv.domain.usecase.settings.SettingsUseCase
import app.web.drjackycv.domain.controller.RobotController
import app.web.drjackycv.domain.controller.RobotConnectionState
import app.web.drjackycv.data.command.PermissionService
import app.web.drjackycv.data.command.PermissionRequestHandler
import android.app.Application
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import timber.log.Timber
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State

@HiltViewModel
class SettingsViewModel @Inject constructor(
    application: Application,
    private val settingsUseCase: SettingsUseCase,
    private val robotController: RobotController,
    private val permissionService: PermissionService,
    private val permissionRequestHandler: PermissionRequestHandler
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()
    
    init {
        observeSettings()
        observeConnectionState()
        observePermissionStates()
    }
    
    private fun observeSettings() {
        viewModelScope.launch {
            settingsUseCase.observeAllSettings().collect { settingsState ->
                _uiState.value = _uiState.value.copy(
                    isDarkMode = settingsState.isDarkMode,
                    isNotificationsEnabled = settingsState.isNotificationsEnabled,
                    isBluetoothConnected = settingsState.isBluetoothConnected,
                    userName = settingsState.userName,
                    robotVoiceVolume = settingsState.robotVoiceVolume
                )
            }
        }
    }
    
    private fun observeConnectionState() {
        viewModelScope.launch {
            robotController.connectionState.collect { state ->
                val connected = state is RobotConnectionState.Connected
                val connecting = state is RobotConnectionState.Connecting || state is RobotConnectionState.Scanning
                val errorMsg = if (state is RobotConnectionState.Error) state.message else null

                _uiState.value = _uiState.value.copy(
                    isBluetoothConnected = connected,
                    isBluetoothConnecting = connecting,
                    errorMessage = errorMsg
                )

                // Persist to settings so that other view-models can consume
                settingsUseCase.setBluetoothConnected(connected)
            }
        }
    }
    
    // 主题设置
    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsUseCase.setDarkMode(enabled)
        }
    }
    
    // 通知设置
    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsUseCase.setNotificationsEnabled(enabled)
        }
    }
    
    // 蓝牙设置
    fun setBluetoothConnected(connected: Boolean) {
        viewModelScope.launch {
            settingsUseCase.setBluetoothConnected(connected)
        }
    }
    
    fun connectBluetooth() {
        viewModelScope.launch {
            if (_uiState.value.isBluetoothConnected) {
                // 已连接 -> 断开
                robotController.disconnect()
            } else {
                // 触发扫描并连接流程
                _uiState.value = _uiState.value.copy(isBluetoothConnecting = true)
                val result = robotController.scanAndConnectToOpenBot()
                if (result.isFailure) {
                    _uiState.value = _uiState.value.copy(
                        isBluetoothConnecting = false,
                        errorMessage = result.exceptionOrNull()?.message
                    )
                }
            }
        }
    }
    
    // 用户信息设置
    fun setUserName(name: String) {
        viewModelScope.launch {
            settingsUseCase.setUserName(name)
        }
    }
    
    // 机器人设置
    fun setRobotVoiceVolume(volume: Int) {
        viewModelScope.launch {
            settingsUseCase.setRobotVoiceVolume(volume)
        }
    }
    
    // 导出/导入设置
    fun exportSettings(): String {
        var result = ""
        viewModelScope.launch {
            result = settingsUseCase.exportAllSettings()
        }
        return result
    }
    
    fun importSettings(jsonData: String) {
        viewModelScope.launch {
            val result = settingsUseCase.importAllSettings(jsonData)
            _uiState.value = _uiState.value.copy(
                importResult = if (result.isSuccess) "导入成功" else "导入失败: ${result.exceptionOrNull()?.message}"
            )
        }
    }
    
    fun clearImportResult() {
        _uiState.value = _uiState.value.copy(importResult = null, errorMessage = null)
    }
    
    // ========== 权限管理相关方法 ==========
    
    private fun observePermissionStates() {
        viewModelScope.launch {
            permissionService.permissionCheckState.collect { state ->
                _uiState.value = _uiState.value.copy(
                    permissionCheckState = state,
                    missingPermissions = permissionService.missingPermissions.value
                )
            }
        }
    }
    
    /**
     * 刷新权限状态
     */
    fun refreshPermissions() {
        viewModelScope.launch {
            permissionService.checkAllPermissions()
        }
    }
    
    /**
     * 请求所有缺失的权限
     */
    fun requestAllMissingPermissions() {
        viewModelScope.launch {
            permissionService.requestMissingPermissions { results ->
                val granted = results.count { it.value }
                val failed = results.count { !it.value }
                _uiState.value = _uiState.value.copy(
                    permissionRequestResult = "权限请求完成 - 成功:$granted, 失败:$failed"
                )
            }
        }
    }
    
    /**
     * 请求单个权限
     */
    fun requestPermission(permission: String) {
        viewModelScope.launch {
            permissionService.requestPermission(permission) { perm, granted ->
                _uiState.value = _uiState.value.copy(
                    permissionRequestResult = "权限 $perm ${if (granted) "已授予" else "被拒绝"}"
                )
            }
        }
    }
    
    /**
     * 清除权限请求结果
     */
    fun clearPermissionRequestResult() {
        _uiState.value = _uiState.value.copy(permissionRequestResult = null)
    }
    
    // ========== 亮度设置相关方法 ==========
    
    /**
     * 更新最大亮度值
     */
    fun updateMaxBrightnessValue(maxValue: Int) {
        _uiState.value = _uiState.value.copy(maxBrightnessValue = maxValue)
        // 重新计算当前亮度百分比
        getCurrentBrightnessPercentage()
    }
    
    /**
     * 设置亮度百分比
     */
    fun setBrightnessPercentage(percentage: Int) {
        viewModelScope.launch {
            try {
                val maxBrightness = _uiState.value.maxBrightnessValue
                val brightnessValue = (percentage * maxBrightness / 100).coerceIn(1, maxBrightness)
                
                // 调用系统设置亮度的方法
                setBrightnessValue(brightnessValue)
                
                _uiState.value = _uiState.value.copy(currentBrightnessPercentage = percentage)
            } catch (e: Exception) {
                Timber.e(e, "设置亮度失败")
            }
        }
    }
    
    /**
     * 获取当前亮度百分比
     */
    private fun getCurrentBrightnessPercentage() {
        viewModelScope.launch {
            try {
                val currentBrightness = getCurrentBrightnessValue()
                val maxBrightness = _uiState.value.maxBrightnessValue
                val percentage = (currentBrightness * 100 / maxBrightness).coerceIn(0, 100)
                _uiState.value = _uiState.value.copy(currentBrightnessPercentage = percentage)
            } catch (e: Exception) {
                Timber.e(e, "获取当前亮度失败")
            }
        }
    }
    
    /**
     * 设置系统亮度值
     */
    private suspend fun setBrightnessValue(brightnessValue: Int) {
        try {
            val context = getApplication<Application>()
            // 确保自动亮度关闭
            android.provider.Settings.System.putInt(
                context.contentResolver,
                android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE,
                android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            
            // 设置亮度值
            android.provider.Settings.System.putInt(
                context.contentResolver,
                android.provider.Settings.System.SCREEN_BRIGHTNESS,
                brightnessValue
            )
            
            Timber.d("亮度已设置为: $brightnessValue (最大值: ${_uiState.value.maxBrightnessValue})")
        } catch (e: Exception) {
            Timber.e(e, "设置系统亮度失败")
            throw e
        }
    }
    
    /**
     * 获取当前系统亮度值
     */
    private suspend fun getCurrentBrightnessValue(): Int {
        return try {
            val context = getApplication<Application>()
            android.provider.Settings.System.getInt(
                context.contentResolver,
                android.provider.Settings.System.SCREEN_BRIGHTNESS,
                128
            )
        } catch (e: Exception) {
            Timber.e(e, "获取当前亮度失败")
            128 // 默认值
        }
    }
    
    /**
     * 获取系统亮度范围
     * 针对不同厂商和Android版本进行适配
     */
    private fun getBrightnessRange(): Pair<Int, Int> {
        return try {
            val context = getApplication<Application>()
            
            // 检查是否为MIUI系统
            val isMIUI = isMIUISystem()
            
            // 尝试从系统资源获取亮度范围
            val resources = context.resources
            var minBrightness = 1
            var maxBrightness = 255
            
            try {
                // 尝试获取系统定义的最小亮度
                val minResId = resources.getIdentifier("config_screenBrightnessSettingMinimum", "integer", "android")
                if (minResId != 0) {
                    minBrightness = resources.getInteger(minResId)
                }
                
                // 尝试获取系统定义的最大亮度
                val maxResId = resources.getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android")
                if (maxResId != 0) {
                    maxBrightness = resources.getInteger(maxResId)
                }
            } catch (e: Exception) {
                Timber.d("无法从资源获取亮度范围，使用默认值")
            }
            
            // MIUI系统特殊处理
            if (isMIUI) {
                // MIUI系统的亮度范围可能扩展到更高值
                minBrightness = maxOf(minBrightness, 10) // MIUI最小亮度通常为10
                maxBrightness = 1500 // MIUI系统使用更高的最大亮度
                Timber.d("检测到MIUI系统，使用扩展亮度范围: $minBrightness-$maxBrightness")
            }
            
            // 确保范围合理
            if (minBrightness >= maxBrightness) {
                minBrightness = 1
                maxBrightness = 255
            }
            
            Timber.d("系统亮度范围: $minBrightness-$maxBrightness")
            Pair(minBrightness, maxBrightness)
        } catch (e: Exception) {
            Timber.e(e, "获取亮度范围失败，使用默认值")
            Pair(1, 255)
        }
    }
    
    /**
     * 检测是否为MIUI系统
     */
    private fun isMIUISystem(): Boolean {
        return try {
            val property = Class.forName("android.os.SystemProperties")
                .getMethod("get", String::class.java)
                .invoke(null, "ro.miui.ui.version.name") as String
            property.isNotEmpty()
        } catch (e: Exception) {
            false
        }
    }

    // 处理亮度降低
    fun handleBrightnessDown() {
        viewModelScope.launch {
            try {
                val (_, maxSystemBrightness) = getBrightnessRange()
                val currentPercentage = _uiState.value.currentBrightnessPercentage
                val currentMaxBrightness = _uiState.value.maxBrightnessValue
                
                // 如果当前最大亮度值小于系统最大亮度，可以考虑调整
                if (currentMaxBrightness < maxSystemBrightness && currentPercentage >= 90) {
                    // 当亮度接近当前最大值时，建议使用更高的最大亮度值
                    Timber.d("建议使用更高的最大亮度值，当前: $currentMaxBrightness, 系统支持: $maxSystemBrightness")
                }
                
                val newPercentage = (currentPercentage - 10).coerceAtLeast(1)
                setBrightnessPercentage(newPercentage)
            } catch (e: Exception) {
                Timber.e(e, "处理亮度降低失败")
                // 降级到简单处理
                val currentPercentage = _uiState.value.currentBrightnessPercentage
                val newPercentage = (currentPercentage - 10).coerceAtLeast(1)
                setBrightnessPercentage(newPercentage)
            }
        }
    }
    
    // 处理亮度提高
    fun handleBrightnessUp() {
        viewModelScope.launch {
            try {
                val (_, maxSystemBrightness) = getBrightnessRange()
                val currentPercentage = _uiState.value.currentBrightnessPercentage
                val currentMaxBrightness = _uiState.value.maxBrightnessValue
                
                // 如果当前最大亮度值小于系统最大亮度，可以考虑调整
                if (currentMaxBrightness < maxSystemBrightness && currentPercentage >= 90) {
                    // 当亮度接近当前最大值时，建议使用更高的最大亮度值
                    Timber.d("建议使用更高的最大亮度值，当前: $currentMaxBrightness, 系统支持: $maxSystemBrightness")
                }
                
                val newPercentage = (currentPercentage + 10).coerceAtMost(100)
                setBrightnessPercentage(newPercentage)
            } catch (e: Exception) {
                Timber.e(e, "处理亮度提高失败")
                // 降级到简单处理
                val currentPercentage = _uiState.value.currentBrightnessPercentage
                val newPercentage = (currentPercentage + 10).coerceAtMost(100)
                setBrightnessPercentage(newPercentage)
            }
        }
    }
}

/**
 * 设置页面UI状态
 */
data class SettingsUiState(
    val isDarkMode: Boolean = true,
    val isNotificationsEnabled: Boolean = true,
    val isBluetoothConnected: Boolean = false,
    val isBluetoothConnecting: Boolean = false,
    val userName: String = "用户",
    val robotVoiceVolume: Int = 50,
    val importResult: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    // 权限管理相关状态
    val permissionCheckState: PermissionService.PermissionCheckState = PermissionService.PermissionCheckState.Idle,
    val missingPermissions: List<String> = emptyList(),
    val permissionRequestResult: String? = null,
    // 亮度设置相关状态
    val maxBrightnessValue: Int = 255,
    val currentBrightnessPercentage: Int = 50
) 