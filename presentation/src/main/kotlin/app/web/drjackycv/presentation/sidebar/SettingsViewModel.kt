package app.web.drjackycv.presentation.sidebar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.web.drjackycv.domain.usecase.settings.SettingsUseCase
import app.web.drjackycv.domain.controller.RobotController
import app.web.drjackycv.domain.controller.RobotConnectionState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsUseCase: SettingsUseCase,
    private val robotController: RobotController
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()
    
    init {
        observeSettings()
        observeConnectionState()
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
    val errorMessage: String? = null
) 