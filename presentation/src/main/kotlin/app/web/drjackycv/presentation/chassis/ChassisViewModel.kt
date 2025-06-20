package app.web.drjackycv.presentation.chassis

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import dagger.hilt.android.lifecycle.HiltViewModel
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
    val isConnected: Boolean = true
)

@HiltViewModel
class ChassisViewModel @Inject constructor() : ViewModel() {
    
    private val _controlState = MutableStateFlow(ChassisControlState())
    val controlState: StateFlow<ChassisControlState> = _controlState.asStateFlow()
    
    fun updateJoystickPosition(x: Float, y: Float) {
        val newSpeed = calculateSpeed(x, y)
        _controlState.value = _controlState.value.copy(
            joystickX = x,
            joystickY = y,
            speed = newSpeed
        )
        // 这里可以添加实际的机器人控制逻辑
    }
    
    fun updateAngle(newAngle: Int) {
        _controlState.value = _controlState.value.copy(angle = newAngle)
        // 这里可以添加实际的角度控制逻辑
    }
    
    fun toggleHeadlight() {
        _controlState.value = _controlState.value.copy(
            isHeadlightOn = !_controlState.value.isHeadlightOn
        )
        // 这里可以添加实际的头灯控制逻辑
    }
    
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
    
    fun updateDistance(newDistance: Float) {
        _controlState.value = _controlState.value.copy(distance = newDistance)
    }
    
    private fun calculateSpeed(x: Float, y: Float): Float {
        return kotlin.math.sqrt(x * x + y * y) * 100 // 转换为cm/s
    }
    
    fun resetControl() {
        _controlState.value = ChassisControlState()
    }
} 