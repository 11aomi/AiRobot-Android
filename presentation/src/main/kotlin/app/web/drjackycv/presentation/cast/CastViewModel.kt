package app.web.drjackycv.presentation.cast

import android.Manifest
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.web.drjackycv.data.cast.CastAvailability
import app.web.drjackycv.data.cast.CastPermissionHelper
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
    private val disconnectCastUseCase: DisconnectCastUseCase,
    private val permissionHelper: CastPermissionHelper,
    private val miracastService: app.web.drjackycv.data.cast.MiracastService
) : ViewModel() {
    
    private val _devices = MutableStateFlow<List<DisplayDevice>>(emptyList())
    val devices: StateFlow<List<DisplayDevice>> = _devices.asStateFlow()
    
    private val _castState = MutableStateFlow<CastState>(CastState.Idle)
    val castState: StateFlow<CastState> = _castState.asStateFlow()
    
    private val _permissionState = MutableStateFlow<PermissionState>(PermissionState.Unknown)
    val permissionState: StateFlow<PermissionState> = _permissionState.asStateFlow()
    
    // 从 MiracastService 获取上次成功的设备（内存中）
    val lastDevice: StateFlow<DisplayDevice?> = miracastService.lastSuccessDevice
    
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
     * 检查权限状态
     */
    fun checkPermissions() {
        val availability = permissionHelper.checkCastAvailability()
        _permissionState.value = when (availability) {
            is CastAvailability.Available -> PermissionState.Granted
            is CastAvailability.NotSupported -> PermissionState.NotSupported(availability.reason)
            is CastAvailability.PermissionDenied -> PermissionState.NeedPermission(
                permissions = availability.missingPermissions,
                rationale = availability.rationale
            )
            is CastAvailability.LocationServiceDisabled -> PermissionState.NeedLocationService(
                availability.message
            )
        }
        Timber.d("Permission state: ${_permissionState.value}")
    }
    
    /**
     * 获取需要的权限列表
     */
    fun getRequiredPermissions(): List<String> {
        return permissionHelper.getRequiredPermissions().filter { permission ->
            when {
                Build.VERSION.SDK_INT < Build.VERSION_CODES.M -> false
                Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && 
                    permission == Manifest.permission.NEARBY_WIFI_DEVICES -> false
                else -> true
            }
        }
    }
    
    /**
     * 权限被授予后的回调
     */
    fun onPermissionGranted() {
        _permissionState.value = PermissionState.Granted
        Timber.d("Permissions granted, ready to scan")
    }
    
    /**
     * 权限被拒绝后的回调
     */
    fun onPermissionDenied(permissions: List<String>) {
        val rationale = permissions.firstOrNull()?.let { 
            permissionHelper.getPermissionRationale(it) 
        } ?: "需要权限才能使用投屏功能"
        _permissionState.value = PermissionState.PermissionDenied(rationale)
        Timber.w("Permissions denied: $permissions")
    }
    
    /**
     * 开始扫描设备（会先检查权限）
     */
    fun startScan() {
        // 先检查权限
        checkPermissions()
        
        when (val state = _permissionState.value) {
            is PermissionState.Granted -> {
                // 有权限，开始扫描
                performScan()
            }
            is PermissionState.NeedPermission -> {
                Timber.w("Cannot scan: need permissions")
                _castState.value = CastState.Error(state.rationale)
            }
            is PermissionState.NeedLocationService -> {
                Timber.w("Cannot scan: location service disabled")
                _castState.value = CastState.Error(state.message)
            }
            is PermissionState.NotSupported -> {
                Timber.e("Cannot scan: ${state.reason}")
                _castState.value = CastState.Error(state.reason)
            }
            is PermissionState.PermissionDenied -> {
                Timber.w("Cannot scan: permission denied - ${state.message}")
                _castState.value = CastState.Error(state.message)
            }
            PermissionState.Unknown -> {
                Timber.w("Cannot scan: permission state unknown")
            }
        }
    }
    
    /**
     * 执行实际的扫描操作
     */
    private fun performScan() {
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
    
    /**
     * 尝试连接上次使用的设备
     */
    fun connectToLastDevice(content: CastContent) {
        val device = lastDevice.value
        
        if (device == null) {
            Timber.w("No last device found")
            _castState.value = CastState.Error("没有上次使用的设备记录")
            return
        }
        
        Timber.d("Connecting to last success device: ${device.name}")
        castContent(device, content)
    }
    
    override fun onCleared() {
        super.onCleared()
        stopScan()
    }
}

/**
 * 权限状态
 */
sealed class PermissionState {
    object Unknown : PermissionState()
    object Granted : PermissionState()
    data class NeedPermission(
        val permissions: List<String>,
        val rationale: String
    ) : PermissionState()
    data class NeedLocationService(val message: String) : PermissionState()
    data class NotSupported(val reason: String) : PermissionState()
    data class PermissionDenied(val message: String) : PermissionState()
}

