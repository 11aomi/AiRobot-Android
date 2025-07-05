package app.web.drjackycv.data.control

import android.util.Log
import kotlinx.coroutines.delay
import timber.log.Timber

/**
 * 车辆控制工具类
 * 
 * 提供便捷的车辆控制操作和预设的控制模式，
 * 包括复杂的运动模式、自动化控制序列等。
 */
object VehicleControlUtils {
    
    private const val TAG = "VehicleControlUtils"
    
    /**
     * 预设的速度值
     */
    object Speed {
        const val SLOW = 80
        const val NORMAL = 150
        const val FAST = 220
        const val MAX = 255
        
        const val TURN_SLOW = 60
        const val TURN_NORMAL = 100
        const val TURN_FAST = 150
    }
    
    /**
     * 预设的延迟时间（毫秒）
     */
    object Timing {
        const val QUICK = 200L
        const val SHORT = 500L
        const val NORMAL = 1000L
        const val LONG = 2000L
        const val SLOW = 3000L
    }
    
    /**
     * LED 亮度预设
     */
    object Brightness {
        const val OFF = 0
        const val DIM = 64
        const val NORMAL = 128
        const val BRIGHT = 192
        const val MAX = 255
    }
    
    /**
     * 执行左转动作
     * 
     * @param controlManager 车辆控制管理器
     * @param duration 转向持续时间（毫秒）
     * @param speed 转向速度
     */
    suspend fun turnLeftTimed(
        controlManager: VehicleControlManager,
        duration: Long = Timing.NORMAL,
        speed: Int = Speed.TURN_NORMAL
    ): Boolean {
        Log.d(TAG, "⬅️ 定时左转: 速度=$speed, 持续时间=${duration}ms")
        
        return try {
            controlManager.turnLeft(speed)
            delay(duration)
            controlManager.stop()
        } catch (e: Exception) {
            Log.e(TAG, "❌ 定时左转失败: ${e.message}", e)
            controlManager.stop()
            false
        }
    }
    
    /**
     * 执行右转动作
     * 
     * @param controlManager 车辆控制管理器
     * @param duration 转向持续时间（毫秒）
     * @param speed 转向速度
     */
    suspend fun turnRightTimed(
        controlManager: VehicleControlManager,
        duration: Long = Timing.NORMAL,
        speed: Int = Speed.TURN_NORMAL
    ): Boolean {
        Log.d(TAG, "➡️ 定时右转: 速度=$speed, 持续时间=${duration}ms")
        
        return try {
            controlManager.turnRight(speed)
            delay(duration)
            controlManager.stop()
        } catch (e: Exception) {
            Log.e(TAG, "❌ 定时右转失败: ${e.message}", e)
            controlManager.stop()
            false
        }
    }
    
    /**
     * 执行前进动作
     * 
     * @param controlManager 车辆控制管理器
     * @param duration 前进持续时间（毫秒）
     * @param speed 前进速度
     */
    suspend fun forwardTimed(
        controlManager: VehicleControlManager,
        duration: Long = Timing.NORMAL,
        speed: Int = Speed.NORMAL
    ): Boolean {
        Log.d(TAG, "⬆️ 定时前进: 速度=$speed, 持续时间=${duration}ms")
        
        return try {
            controlManager.forward(speed)
            delay(duration)
            controlManager.stop()
        } catch (e: Exception) {
            Log.e(TAG, "❌ 定时前进失败: ${e.message}", e)
            controlManager.stop()
            false
        }
    }
    
    /**
     * 执行后退动作
     * 
     * @param controlManager 车辆控制管理器
     * @param duration 后退持续时间（毫秒）
     * @param speed 后退速度
     */
    suspend fun backwardTimed(
        controlManager: VehicleControlManager,
        duration: Long = Timing.NORMAL,
        speed: Int = Speed.NORMAL
    ): Boolean {
        Log.d(TAG, "⬇️ 定时后退: 速度=$speed, 持续时间=${duration}ms")
        
        return try {
            controlManager.backward(speed)
            delay(duration)
            controlManager.stop()
        } catch (e: Exception) {
            Log.e(TAG, "❌ 定时后退失败: ${e.message}", e)
            controlManager.stop()
            false
        }
    }
    
    /**
     * 执行方形路径运动
     * 
     * @param controlManager 车辆控制管理器
     * @param sideLength 每边的行驶时间（毫秒）
     * @param speed 行驶速度
     * @param turnSpeed 转向速度
     */
    suspend fun driveSquare(
        controlManager: VehicleControlManager,
        sideLength: Long = Timing.LONG,
        speed: Int = Speed.NORMAL,
        turnSpeed: Int = Speed.TURN_NORMAL
    ): Boolean {
        Log.d(TAG, "🔲 执行方形路径运动")
        
        return try {
            repeat(4) { side ->
                Log.d(TAG, "🔲 方形路径第${side + 1}边")
                
                // 前进一边
                controlManager.forward(speed)
                delay(sideLength)
                
                // 停止并转向
                controlManager.stop()
                delay(Timing.QUICK)
                
                // 右转90度
                controlManager.turnRight(turnSpeed)
                delay(Timing.NORMAL)
                
                controlManager.stop()
                delay(Timing.QUICK)
            }
            
            Log.d(TAG, "✅ 方形路径运动完成")
            true
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ 方形路径运动失败: ${e.message}", e)
            controlManager.stop()
            false
        }
    }
    
    /**
     * 执行圆形路径运动
     * 
     * @param controlManager 车辆控制管理器
     * @param duration 圆形运动持续时间（毫秒）
     * @param leftSpeed 左轮速度
     * @param rightSpeed 右轮速度
     */
    suspend fun driveCircle(
        controlManager: VehicleControlManager,
        duration: Long = Timing.LONG * 2,
        leftSpeed: Int = Speed.NORMAL,
        rightSpeed: Int = Speed.SLOW
    ): Boolean {
        Log.d(TAG, "⭕ 执行圆形路径运动: 持续时间=${duration}ms")
        
        return try {
            controlManager.move(leftSpeed, rightSpeed)
            delay(duration)
            controlManager.stop()
            
            Log.d(TAG, "✅ 圆形路径运动完成")
            true
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ 圆形路径运动失败: ${e.message}", e)
            controlManager.stop()
            false
        }
    }
    
    /**
     * 执行8字形路径运动
     * 
     * @param controlManager 车辆控制管理器
     * @param loopDuration 每个环的持续时间（毫秒）
     * @param speed 基础速度
     */
    suspend fun driveFigureEight(
        controlManager: VehicleControlManager,
        loopDuration: Long = Timing.LONG,
        speed: Int = Speed.NORMAL
    ): Boolean {
        Log.d(TAG, "8️⃣ 执行8字形路径运动")
        
        return try {
            // 第一个环（右转）
            Log.d(TAG, "8️⃣ 第一个环（右转）")
            controlManager.move(speed + 30, speed - 30)
            delay(loopDuration)
            
            // 中间直行
            controlManager.forward(speed)
            delay(Timing.SHORT)
            
            // 第二个环（左转）
            Log.d(TAG, "8️⃣ 第二个环（左转）")
            controlManager.move(speed - 30, speed + 30)
            delay(loopDuration)
            
            controlManager.stop()
            
            Log.d(TAG, "✅ 8字形路径运动完成")
            true
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ 8字形路径运动失败: ${e.message}", e)
            controlManager.stop()
            false
        }
    }
    
    /**
     * 执行紧急停车序列
     * 
     * @param controlManager 车辆控制管理器
     */
    suspend fun emergencyStop(
        controlManager: VehicleControlManager
    ): Boolean {
        Log.d(TAG, "🚨 执行紧急停车序列")
        
        return try {
            // 立即停止
            controlManager.stop()
            
            // 开启警示灯
            controlManager.hazardLights()
            
            // 设置红色闪烁状态LED
            controlManager.setStatusLed('r', 2)
            
            // 关闭前灯，开启后灯
            controlManager.setLed(Brightness.OFF, Brightness.MAX)
            
            Log.d(TAG, "✅ 紧急停车序列完成")
            true
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ 紧急停车序列失败: ${e.message}", e)
            false
        }
    }
    
    /**
     * 执行灯光测试序列
     * 
     * @param controlManager 车辆控制管理器
     */
    suspend fun lightTest(
        controlManager: VehicleControlManager
    ): Boolean {
        Log.d(TAG, "💡 执行灯光测试序列")
        
        return try {
            // 前灯测试
            Log.d(TAG, "💡 测试前灯")
            controlManager.setLed(Brightness.MAX, Brightness.OFF)
            delay(Timing.SHORT)
            
            // 后灯测试
            Log.d(TAG, "💡 测试后灯")
            controlManager.setLed(Brightness.OFF, Brightness.MAX)
            delay(Timing.SHORT)
            
            // 状态LED测试 - 各种颜色
            val colors = listOf('r', 'g', 'b', 'y', 'c', 'm', 'w')
            for (color in colors) {
                Log.d(TAG, "💡 测试状态LED: $color")
                controlManager.setStatusLed(color, 1)
                delay(Timing.QUICK)
            }
            
            // 转向灯测试
            Log.d(TAG, "💡 测试左转向灯")
            controlManager.setIndicators(1, 0)
            delay(Timing.SHORT)
            
            Log.d(TAG, "💡 测试右转向灯")
            controlManager.setIndicators(0, 1)
            delay(Timing.SHORT)
            
            Log.d(TAG, "💡 测试双闪")
            controlManager.setIndicators(1, 1)
            delay(Timing.SHORT)
            
            // 关闭所有灯光
            controlManager.lightsOff()
            controlManager.setStatusLed('g', 1) // 恢复绿色常亮
            controlManager.setIndicators(0, 0)
            
            Log.d(TAG, "✅ 灯光测试序列完成")
            true
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ 灯光测试序列失败: ${e.message}", e)
            false
        }
    }
    
    /**
     * 执行系统自检序列
     * 
     * @param controlManager 车辆控制管理器
     */
    suspend fun systemSelfTest(
        controlManager: VehicleControlManager
    ): Boolean {
        Log.d(TAG, "🔍 执行系统自检序列")
        
        return try {
            // 设置黄色闪烁LED表示自检中
            controlManager.setStatusLed('y', 2)
            
            // 查询设备功能
            Log.d(TAG, "🔍 查询设备功能")
            controlManager.requestFeatures()
            delay(Timing.SHORT)
            
            // 启用传感器
            Log.d(TAG, "🔍 启用传感器")
            controlManager.enableBasicSensors()
            delay(Timing.SHORT)
            
            // 运动测试
            Log.d(TAG, "🔍 运动系统测试")
            controlManager.forward(Speed.SLOW)
            delay(Timing.QUICK)
            controlManager.stop()
            delay(Timing.QUICK)
            
            controlManager.backward(Speed.SLOW)
            delay(Timing.QUICK)
            controlManager.stop()
            delay(Timing.QUICK)
            
            controlManager.turnLeft(Speed.TURN_SLOW)
            delay(Timing.QUICK)
            controlManager.stop()
            delay(Timing.QUICK)
            
            controlManager.turnRight(Speed.TURN_SLOW)
            delay(Timing.QUICK)
            controlManager.stop()
            
            // 灯光快速测试
            Log.d(TAG, "🔍 灯光系统测试")
            controlManager.setLed(Brightness.NORMAL, Brightness.OFF)
            delay(Timing.QUICK)
            controlManager.setLed(Brightness.OFF, Brightness.NORMAL)
            delay(Timing.QUICK)
            controlManager.lightsOff()
            
            // 自检完成，设置绿色常亮
            controlManager.setStatusLed('g', 1)
            
            Log.d(TAG, "✅ 系统自检序列完成")
            true
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ 系统自检序列失败: ${e.message}", e)
            // 自检失败，设置红色闪烁
            try {
                controlManager.setStatusLed('r', 2)
            } catch (ignored: Exception) {}
            false
        }
    }
    
    /**
     * 执行演示序列
     * 
     * @param controlManager 车辆控制管理器
     */
    suspend fun demoSequence(
        controlManager: VehicleControlManager
    ): Boolean {
        Log.d(TAG, "🎭 执行演示序列")
        
        return try {
            // 设置蓝色闪烁表示演示模式
            controlManager.setStatusLed('b', 2)
            
            // 灯光展示
            Log.d(TAG, "🎭 灯光展示")
            lightTest(controlManager)
            delay(Timing.SHORT)
            
            // 运动展示
            Log.d(TAG, "🎭 基础运动展示")
            forwardTimed(controlManager, Timing.NORMAL, Speed.NORMAL)
            delay(Timing.SHORT)
            
            backwardTimed(controlManager, Timing.NORMAL, Speed.NORMAL)
            delay(Timing.SHORT)
            
            turnLeftTimed(controlManager, Timing.NORMAL, Speed.TURN_NORMAL)
            delay(Timing.SHORT)
            
            turnRightTimed(controlManager, Timing.NORMAL, Speed.TURN_NORMAL)
            delay(Timing.SHORT)
            
            // 路径演示
            Log.d(TAG, "🎭 路径运动展示")
            driveCircle(controlManager, Timing.LONG, Speed.NORMAL, Speed.SLOW)
            delay(Timing.SHORT)
            
            // 演示完成
            controlManager.setStatusLed('g', 1)
            
            Log.d(TAG, "✅ 演示序列完成")
            true
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ 演示序列失败: ${e.message}", e)
            try {
                controlManager.stop()
                controlManager.setStatusLed('r', 1)
            } catch (ignored: Exception) {}
            false
        }
    }
    
    /**
     * 安全关机序列
     * 
     * @param controlManager 车辆控制管理器
     */
    suspend fun safeShutdown(
        controlManager: VehicleControlManager
    ): Boolean {
        Log.d(TAG, "🔒 执行安全关机序列")
        
        return try {
            // 立即停止运动
            controlManager.stop()
            
            // 关闭所有灯光
            controlManager.lightsOff()
            controlManager.setIndicators(0, 0)
            
            // 禁用传感器
            controlManager.disableAllSensors()
            
            // 设置白色常亮表示安全状态
            controlManager.setStatusLed('w', 1)
            
            delay(Timing.SHORT)
            
            // 关闭状态LED
            controlManager.setStatusLed('w', 0)
            
            Log.d(TAG, "✅ 安全关机序列完成")
            true
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ 安全关机序列失败: ${e.message}", e)
            false
        }
    }
    
    /**
     * 根据距离障碍物自动调整速度
     * 
     * @param controlManager 车辆控制管理器
     * @param sonarDistance 声纳检测到的距离（厘米）
     * @param targetSpeed 目标速度
     * @return 调整后的速度
     */
    fun adjustSpeedByDistance(
        controlManager: VehicleControlManager,
        sonarDistance: Float?,
        targetSpeed: Int
    ): Int {
        if (sonarDistance == null) return targetSpeed
        
        return when {
            sonarDistance < 10 -> {
                Log.w(TAG, "⚠️ 距离过近 (${sonarDistance}cm)，停止")
                0
            }
            sonarDistance < 20 -> {
                val adjustedSpeed = (targetSpeed * 0.3).toInt()
                Log.d(TAG, "⚠️ 距离较近 (${sonarDistance}cm)，减速至 $adjustedSpeed")
                adjustedSpeed
            }
            sonarDistance < 30 -> {
                val adjustedSpeed = (targetSpeed * 0.6).toInt()
                Log.d(TAG, "⚠️ 距离中等 (${sonarDistance}cm)，减速至 $adjustedSpeed")
                adjustedSpeed
            }
            else -> {
                Log.d(TAG, "✅ 距离安全 (${sonarDistance}cm)，保持速度 $targetSpeed")
                targetSpeed
            }
        }
    }
    
    /**
     * 基于电池电压调整性能
     * 
     * @param batteryVoltage 电池电压
     * @param targetSpeed 目标速度
     * @return 调整后的速度
     */
    fun adjustSpeedByBattery(
        batteryVoltage: Float?,
        targetSpeed: Int
    ): Int {
        if (batteryVoltage == null) return targetSpeed
        
        return when {
            batteryVoltage < 11.0 -> {
                val adjustedSpeed = (targetSpeed * 0.5).toInt()
                Log.w(TAG, "🔋 电池电压低 (${batteryVoltage}V)，限制速度至 $adjustedSpeed")
                adjustedSpeed
            }
            batteryVoltage < 11.5 -> {
                val adjustedSpeed = (targetSpeed * 0.7).toInt()
                Log.w(TAG, "🔋 电池电压偏低 (${batteryVoltage}V)，减速至 $adjustedSpeed")
                adjustedSpeed
            }
            batteryVoltage < 12.0 -> {
                val adjustedSpeed = (targetSpeed * 0.9).toInt()
                Log.d(TAG, "🔋 电池电压正常 (${batteryVoltage}V)，轻微减速至 $adjustedSpeed")
                adjustedSpeed
            }
            else -> {
                Log.d(TAG, "🔋 电池电压充足 (${batteryVoltage}V)，保持速度 $targetSpeed")
                targetSpeed
            }
        }
    }
} 