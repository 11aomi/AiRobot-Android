package app.web.drjackycv.presentation.sidebar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.web.drjackycv.domain.usecase.settings.SettingsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsUseCase: SettingsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()
    
    init {
        observeSettings()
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
        if (_uiState.value.isBluetoothConnected) {
            // 断开连接
            setBluetoothConnected(false)
            _uiState.value = _uiState.value.copy(
                isBluetoothConnecting = false
            )
        } else {
            // 开始连接
            _uiState.value = _uiState.value.copy(
                isBluetoothConnecting = true
            )
            
            viewModelScope.launch {
                // 模拟连接过程
                kotlinx.coroutines.delay(2000)
                setBluetoothConnected(true)
                _uiState.value = _uiState.value.copy(
                    isBluetoothConnecting = false
                )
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
        _uiState.value = _uiState.value.copy(importResult = null)
    }
}

/**
 * 设置页面UI状态
 */
data class SettingsUiState(
    val isDarkMode: Boolean = false,
    val isNotificationsEnabled: Boolean = true,
    val isBluetoothConnected: Boolean = false,
    val isBluetoothConnecting: Boolean = false,
    val userName: String = "用户",
    val robotVoiceVolume: Int = 50,
    val importResult: String? = null,
    val isLoading: Boolean = false
) 