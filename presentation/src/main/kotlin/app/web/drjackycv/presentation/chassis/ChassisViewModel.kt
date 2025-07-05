package app.web.drjackycv.presentation.chassis

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import dagger.hilt.android.lifecycle.HiltViewModel
import app.web.drjackycv.domain.controller.RobotController
import app.web.drjackycv.domain.controller.RobotConnectionState
import app.web.drjackycv.domain.model.RobotStatus
import app.web.drjackycv.domain.products.entity.BleDevice
import kotlinx.coroutines.flow.stateIn
import timber.log.Timber
import javax.inject.Inject

data class ChassisControlState(
    val speed: Float = 0f,
    val distance: Float = 0f,
    val angle: Int = 30,
    val isHeadlightOn: Boolean = false,
    val leftFrontCliff: Boolean = false,
    val rightFrontCliff: Boolean = false,
    val leftArmour: Boolean = false,
    val rightArmour: Boolean = false,
    val leftRearCliff: Boolean = false,
    val rightRearCliff: Boolean = false,
    val joystickX: Float = 0f,
    val joystickY: Float = 0f,
    val isConnected: Boolean = false,
    // 新增字段
    val robotStatus: RobotStatus? = null,
    val connectionState: RobotConnectionState = RobotConnectionState.Disconnected,
    val batteryLevel: Int = 0,
    val sonarDistance: Float = 0f,
    val leftWheelSpeed: Float = 0f,
    val rightWheelSpeed: Float = 0f,
    val errorMessage: String? = null
)

@HiltViewModel
class ChassisViewModel @Inject constructor(
    private val robotController: RobotController
) : ViewModel() {
    
    private val _controlState = MutableStateFlow(ChassisControlState())
    
    // 组合机器人控制器状态和本地状态
    val controlState: StateFlow<ChassisControlState> = combine(
        _controlState,
        robotController.connectionState,
        robotController.robotStatus
    ) { localState, connectionState, robotStatus ->
        localState.copy(
            isConnected = connectionState is RobotConnectionState.Connected,
            connectionState = connectionState,
            robotStatus = robotStatus,
            batteryLevel = robotStatus.battery?.getPercentage() ?: 0,
            sonarDistance = robotStatus.sonar?.distance?.toFloat() ?: 0f,
            leftWheelSpeed = robotStatus.wheelSpeed?.leftSpeed?.toFloat() ?: 0f,
            rightWheelSpeed = robotStatus.wheelSpeed?.rightSpeed?.toFloat() ?: 0f,
            distance = robotStatus.sonar?.distance?.toFloat() ?: localState.distance,
            errorMessage = if (connectionState is RobotConnectionState.Error) connectionState.message else null
        )
    }.stateIn(
        scope = viewModelScope,
        started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000),
        initialValue = ChassisControlState()
    )
    
    companion object {
        private const val TAG = "ChassisViewModel"
    }
    
    // ============ 连接管理 ============
    
    /**
     * 连接到蓝牙设备
     */
    fun connectToDevice(device: BleDevice) {
        Log.d(TAG, "连接到设备: ${device.getDisplayName()}")
        viewModelScope.launch {
            try {
                val result = robotController.connectToDevice(device)
                if (result.isFailure) {
                    Log.e(TAG, "连接失败: ${result.exceptionOrNull()?.message}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "连接异常: ${e.message}")
            }
        }
    }
    
    /**
     * 断开连接
     */
    fun disconnect() {
        Log.d(TAG, "断开连接")
        viewModelScope.launch {
            robotController.disconnect()
        }
    }
    
    // ============ 运动控制 ============
    
    /**
     * 更新摇杆位置并控制机器人
     */
    fun updateJoystickPosition(x: Float, y: Float) {
        val newSpeed = calculateSpeed(x, y)
        _controlState.value = _controlState.value.copy(
            joystickX = x,
            joystickY = y,
            speed = newSpeed
        )
        
        // 通过机器人控制器发送摇杆控制命令
        viewModelScope.launch {
            try {
                val result = robotController.controlWithJoystick(x, y)
                if (result.isFailure) {
                    Log.e(TAG, "摇杆控制失败: ${result.exceptionOrNull()?.message}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "摇杆控制异常: ${e.message}")
            }
        }
    }
    
    /**
     * 前进
     */
    fun moveForward(speed: Float = 0.5f) {
        Log.d(TAG, "前进 速度: $speed")
        viewModelScope.launch {
            try {
                val result = robotController.moveForward(speed)
                if (result.isFailure) {
                    Log.e(TAG, "前进命令失败: ${result.exceptionOrNull()?.message}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "前进命令异常: ${e.message}")
            }
        }
    }
    
    /**
     * 后退
     */
    fun moveBackward(speed: Float = 0.5f) {
        Timber.tag(TAG).d("后退 速度: $speed")
        viewModelScope.launch {
            try {
                val result = robotController.moveBackward(speed)
                if (result.isFailure) {
                    Log.e(TAG, "后退命令失败: ${result.exceptionOrNull()?.message}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "后退命令异常: ${e.message}")
            }
        }
    }
    
    /**
     * 左转
     */
    fun turnLeft(speed: Float = 0.5f) {
        Log.d(TAG, "左转 速度: $speed")
        viewModelScope.launch {
            try {
                val result = robotController.turnLeft(speed)
                if (result.isFailure) {
                    Log.e(TAG, "左转命令失败: ${result.exceptionOrNull()?.message}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "左转命令异常: ${e.message}")
            }
        }
    }
    
    /**
     * 右转
     */
    fun turnRight(speed: Float = 0.5f) {
        Log.d(TAG, "右转 速度: $speed")
        viewModelScope.launch {
            try {
                val result = robotController.turnRight(speed)
                if (result.isFailure) {
                    Log.e(TAG, "右转命令失败: ${result.exceptionOrNull()?.message}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "右转命令异常: ${e.message}")
            }
        }
    }
    
    /**
     * 停止
     */
    fun stop() {
        Log.d(TAG, "停止")
        viewModelScope.launch {
            try {
                val result = robotController.stop()
                if (result.isFailure) {
                    Log.e(TAG, "停止命令失败: ${result.exceptionOrNull()?.message}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "停止命令异常: ${e.message}")
            }
        }
        
        // 同时重置摇杆状态
        _controlState.value = _controlState.value.copy(
            joystickX = 0f,
            joystickY = 0f,
            speed = 0f
        )
    }
    
    // ============ 设备控制 ============
    
    /**
     * 切换头灯
     */
    fun toggleHeadlight() {
        val newState = !_controlState.value.isHeadlightOn
        _controlState.value = _controlState.value.copy(isHeadlightOn = newState)
        
        Log.d(TAG, "切换头灯: $newState")
        viewModelScope.launch {
            try {
                val result = robotController.setHeadlight(newState)
                if (result.isFailure) {
                    Log.e(TAG, "头灯控制失败: ${result.exceptionOrNull()?.message}")
                    // 回滚状态
                    _controlState.value = _controlState.value.copy(isHeadlightOn = !newState)
                }
            } catch (e: Exception) {
                Log.e(TAG, "头灯控制异常: ${e.message}")
                // 回滚状态
                _controlState.value = _controlState.value.copy(isHeadlightOn = !newState)
            }
        }
    }
    
    /**
     * 设置头灯状态
     */
    fun setHeadlight(on: Boolean) {
        _controlState.value = _controlState.value.copy(isHeadlightOn = on)
        
        Log.d(TAG, "设置头灯: $on")
        viewModelScope.launch {
            try {
                val result = robotController.setHeadlight(on)
                if (result.isFailure) {
                    Log.e(TAG, "头灯控制失败: ${result.exceptionOrNull()?.message}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "头灯控制异常: ${e.message}")
            }
        }
    }
    
    // ============ 状态管理 ============
    
    /**
     * 更新角度（保留原有功能）
     */
    fun updateAngle(newAngle: Int) {
        _controlState.value = _controlState.value.copy(angle = newAngle)
        Log.d(TAG, "更新角度: $newAngle")
    }
    
    /**
     * 更新传感器状态（保留原有功能）
     */
    fun updateSensorStatus(
        leftFrontCliff: Boolean? = null,
        rightFrontCliff: Boolean? = null,
        leftArmour: Boolean? = null,
        rightArmour: Boolean? = null,
        leftRearCliff: Boolean? = null,
        rightRearCliff: Boolean? = null
    ) {
        _controlState.value = _controlState.value.copy(
            leftFrontCliff = leftFrontCliff ?: _controlState.value.leftFrontCliff,
            rightFrontCliff = rightFrontCliff ?: _controlState.value.rightFrontCliff,
            leftArmour = leftArmour ?: _controlState.value.leftArmour,
            rightArmour = rightArmour ?: _controlState.value.rightArmour,
            leftRearCliff = leftRearCliff ?: _controlState.value.leftRearCliff,
            rightRearCliff = rightRearCliff ?: _controlState.value.rightRearCliff
        )
    }
    
    /**
     * 更新距离（保留原有功能）
     */
    fun updateDistance(newDistance: Float) {
        _controlState.value = _controlState.value.copy(distance = newDistance)
    }
    
    /**
     * 请求机器人状态更新
     */
    fun requestStatusUpdate() {
        Log.d(TAG, "请求状态更新")
        viewModelScope.launch {
            try {
                robotController.requestBatteryStatus()
                robotController.requestSonarData()
                robotController.requestWheelSpeed()
            } catch (e: Exception) {
                Log.e(TAG, "状态更新请求异常: ${e.message}")
            }
        }
    }
    
    /**
     * 获取机器人状态摘要
     */
    fun getStatusSummary(): String {
        return _controlState.value.robotStatus?.getStatusSummary() ?: "无状态数据"
    }
    
    // ============ 辅助方法 ============
    
    private fun calculateSpeed(x: Float, y: Float): Float {
        return kotlin.math.sqrt(x * x + y * y) * 100 // 转换为cm/s
    }
    
    /**
     * 重置控制状态
     */
    fun resetControl() {
        Log.d(TAG, "重置控制状态")
        _controlState.value = ChassisControlState()
        
        // 发送停止命令
        viewModelScope.launch {
            try {
                robotController.stop()
            } catch (e: Exception) {
                Log.e(TAG, "重置时停止命令异常: ${e.message}")
            }
        }
    }
    
    /**
     * 检查是否已连接
     */
    fun isConnected(): Boolean {
        return robotController.isConnected()
    }
} 