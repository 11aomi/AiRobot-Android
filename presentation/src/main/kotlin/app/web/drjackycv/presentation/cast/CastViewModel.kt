package app.web.drjackycv.presentation.cast

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.web.drjackycv.domain.cast.entity.CastContent
import app.web.drjackycv.domain.cast.entity.CastState
import app.web.drjackycv.domain.cast.entity.DisplayDevice
import app.web.drjackycv.domain.cast.usecase.CastContentUseCase
import app.web.drjackycv.domain.cast.usecase.DisconnectCastUseCase
import app.web.drjackycv.domain.cast.usecase.GetCastStateUseCase
import app.web.drjackycv.domain.cast.usecase.ScanDisplayDevicesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * 投屏功能 ViewModel
 */
@HiltViewModel
class CastViewModel @Inject constructor(
    private val scanDisplayDevicesUseCase: ScanDisplayDevicesUseCase,
    private val castContentUseCase: CastContentUseCase,
    private val getCastStateUseCase: GetCastStateUseCase,
    private val disconnectCastUseCase: DisconnectCastUseCase
) : ViewModel() {
    
    private val _devices = MutableStateFlow<List<DisplayDevice>>(emptyList())
    val devices: StateFlow<List<DisplayDevice>> = _devices.asStateFlow()
    
    private val _castState = MutableStateFlow<CastState>(CastState.Idle)
    val castState: StateFlow<CastState> = _castState.asStateFlow()
    
    private var scanJob: Job? = null
    
    init {
        // 订阅投屏状态
        getCastStateUseCase()
            .onEach { state ->
                _castState.value = state
                Timber.d("Cast state updated: $state")
            }
            .launchIn(viewModelScope)
    }
    
    /**
     * 开始扫描设备
     */
    fun startScan() {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            scanDisplayDevicesUseCase()
                .onEach { deviceList ->
                    _devices.value = deviceList
                    Timber.d("Found ${deviceList.size} display devices")
                }
                .launchIn(viewModelScope)
        }
    }
    
    /**
     * 停止扫描设备
     */
    fun stopScan() {
        scanJob?.cancel()
        scanDisplayDevicesUseCase.stopScanning()
        Timber.d("Stopped device scanning")
    }
    
    /**
     * 投屏内容
     */
    fun castContent(device: DisplayDevice, content: CastContent) {
        viewModelScope.launch {
            val result = castContentUseCase(device, content)
            result.onSuccess {
                Timber.d("Successfully cast content to ${device.name}")
            }.onFailure { error ->
                Timber.e(error, "Failed to cast content to ${device.name}")
                _castState.value = CastState.Error(
                    error.message ?: "Cast failed",
                    error
                )
            }
        }
    }
    
    /**
     * 断开连接
     */
    fun disconnect() {
        viewModelScope.launch {
            val result = disconnectCastUseCase()
            result.onSuccess {
                Timber.d("Successfully disconnected")
            }.onFailure { error ->
                Timber.e(error, "Failed to disconnect")
            }
        }
    }
    
    /**
     * 重置状态
     */
    fun resetState() {
        _castState.value = CastState.Idle
    }
    
    override fun onCleared() {
        super.onCleared()
        stopScan()
    }
}

