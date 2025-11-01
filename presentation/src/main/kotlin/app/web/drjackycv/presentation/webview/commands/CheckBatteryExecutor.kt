package app.web.drjackycv.presentation.webview.commands

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import app.web.drjackycv.presentation.webview.WebResponse
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import timber.log.Timber
import javax.inject.Inject
import kotlin.random.Random

/**
 * 查询电量命令执行器（Demo版本）
 * 
 * 功能说明：
 * - 获取手机电量（通过系统API）
 * - 获取机器人电量（通过与主控通信）
 * 
 * 当前Demo实现：
 * - 获取真实的手机电量
 * - 模拟机器人电量数据
 * - 完整实现需要与机器人主控通信
 * 
 * Web端调用示例：
 * ```javascript
 * const command = {
 *   cmd: "checkBattery",
 *   data: {}
 * };
 * window.AndroidBridge.executeCommand(JSON.stringify(command));
 * ```
 * 
 * 响应示例：
 * ```json
 * {
 *   "code": 1,
 *   "data": {
 *     "mobile": 85,
 *     "robot": 72,
 *     "mobileCharging": true,
 *     "robotCharging": false
 *   }
 * }
 * ```
 */
class CheckBatteryExecutor @Inject constructor(
    @ApplicationContext private val context: Context
) : CommandExecutor {
    
    override suspend fun execute(data: JsonObject): WebResponse {
        return try {
            // 获取手机电量
            val mobileBattery = getMobileBatteryLevel()
            
            // Demo实现：模拟机器人电量
            // TODO: 完整实现需要：
            // 1. 通过串口/USB与机器人主控通信
            // 2. 获取真实的机器人电量数据
            // 3. 获取充电状态
            val robotBattery = getRobotBatteryLevel()
            
            Timber.d("checkBattery: mobile=$mobileBattery%, robot=$robotBattery%")
            
            WebResponse.success(
                data = buildJsonObject {
                    put("mobile", mobileBattery.level)
                    put("robot", robotBattery.level)
                    put("mobileCharging", mobileBattery.isCharging)
                    put("robotCharging", robotBattery.isCharging)
                    put("mobileHealth", mobileBattery.health)
                    put("robotStatus", robotBattery.status)
                    put("timestamp", System.currentTimeMillis())
                }
            )
        } catch (e: Exception) {
            Timber.e(e, "checkBattery失败")
            WebResponse.error(
                message = "Failed to check battery: ${e.message}"
            )
        }
    }
    
    /**
     * 获取手机电量
     */
    private fun getMobileBatteryLevel(): BatteryInfo {
        return try {
            val batteryIntent = context.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            )
            
            if (batteryIntent != null) {
                val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val batteryPct = if (scale > 0) {
                    (level * 100 / scale)
                } else {
                    -1
                }
                
                val status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                
                val health = batteryIntent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)
                val healthStr = when (health) {
                    BatteryManager.BATTERY_HEALTH_GOOD -> "good"
                    BatteryManager.BATTERY_HEALTH_OVERHEAT -> "overheat"
                    BatteryManager.BATTERY_HEALTH_DEAD -> "dead"
                    BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "over_voltage"
                    BatteryManager.BATTERY_HEALTH_COLD -> "cold"
                    else -> "unknown"
                }
                
                BatteryInfo(
                    level = batteryPct,
                    isCharging = isCharging,
                    health = healthStr,
                    status = "normal"
                )
            } else {
                BatteryInfo(
                    level = -1,
                    isCharging = false,
                    health = "unknown",
                    status = "unavailable"
                )
            }
        } catch (e: Exception) {
            Timber.e(e, "获取手机电量失败")
            BatteryInfo(
                level = -1,
                isCharging = false,
                health = "error",
                status = "error"
            )
        }
    }
    
    /**
     * 获取机器人电量（Demo实现）
     */
    private fun getRobotBatteryLevel(): BatteryInfo {
        // Demo实现：生成模拟数据
        // TODO: 完整实现需要与机器人主控通信
        return BatteryInfo(
            level = Random.nextInt(60, 95),
            isCharging = Random.nextBoolean(),
            health = "good",
            status = "demo_mode"
        )
    }
    
    /**
     * 电池信息数据类
     */
    private data class BatteryInfo(
        val level: Int,
        val isCharging: Boolean,
        val health: String,
        val status: String
    )
}

