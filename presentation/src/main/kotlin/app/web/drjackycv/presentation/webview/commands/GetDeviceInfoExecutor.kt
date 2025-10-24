package app.web.drjackycv.presentation.webview.commands

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import app.web.drjackycv.presentation.webview.WebResponse
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import timber.log.Timber
import javax.inject.Inject

/**
 * 获取设备信息命令执行器
 * 
 * 用于返回设备的基本信息，包括：
 * - Android ID
 * - 设备型号
 * - Android版本
 * - 应用版本
 * - 电量信息
 * 
 * Web端调用示例：
 * ```javascript
 * const command = {
 *   cmd: "getDeviceInfo",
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
 *     "androidId": "xxx",
 *     "model": "Pixel 6",
 *     "androidVersion": "13",
 *     "appVersion": "1.0.0",
 *     "batteryLevel": 85,
 *     "isCharging": true,
 *     "brand": "Google",
 *     "manufacturer": "Google"
 *   }
 * }
 * ```
 */
class GetDeviceInfoExecutor @Inject constructor(
    @ApplicationContext private val context: Context
) : CommandExecutor {
    
    override suspend fun execute(data: JsonObject): WebResponse {
        return try {
            val deviceInfo = buildJsonObject {
                // Android ID
                put("androidId", getAndroidId())
                
                // 设备信息
                put("model", Build.MODEL)
                put("brand", Build.BRAND)
                put("manufacturer", Build.MANUFACTURER)
                put("device", Build.DEVICE)
                
                // Android版本
                put("androidVersion", Build.VERSION.RELEASE)
                put("sdkVersion", Build.VERSION.SDK_INT)
                
                // 应用版本
                put("appVersion", getAppVersion())
                put("appVersionCode", getAppVersionCode())
                
                // 电量信息
                val batteryStatus = getBatteryStatus()
                put("batteryLevel", batteryStatus.level)
                put("isCharging", batteryStatus.isCharging)
                put("batteryHealth", batteryStatus.health)
                
                // 屏幕信息
                val displayMetrics = context.resources.displayMetrics
                put("screenWidth", displayMetrics.widthPixels)
                put("screenHeight", displayMetrics.heightPixels)
                put("screenDensity", displayMetrics.density)
            }
            
            Timber.d("getDeviceInfo成功")
            
            WebResponse.success(data = deviceInfo)
        } catch (e: Exception) {
            Timber.e(e, "getDeviceInfo失败")
            WebResponse.error(
                message = "Failed to get device info: ${e.message}"
            )
        }
    }
    
    /**
     * 获取Android ID
     */
    private fun getAndroidId(): String {
        return try {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ANDROID_ID
            ) ?: "unknown"
        } catch (e: Exception) {
            Timber.e(e, "获取Android ID失败")
            "unknown"
        }
    }
    
    /**
     * 获取应用版本名称
     */
    private fun getAppVersion(): String {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            packageInfo.versionName ?: "unknown"
        } catch (e: Exception) {
            Timber.e(e, "获取应用版本失败")
            "unknown"
        }
    }
    
    /**
     * 获取应用版本号
     */
    private fun getAppVersionCode(): Long {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toLong()
            }
        } catch (e: Exception) {
            Timber.e(e, "获取应用版本号失败")
            0L
        }
    }
    
    /**
     * 获取电池状态
     */
    private fun getBatteryStatus(): BatteryStatus {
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
                
                BatteryStatus(level = batteryPct, isCharging = isCharging, health = healthStr)
            } else {
                BatteryStatus(level = -1, isCharging = false, health = "unknown")
            }
        } catch (e: Exception) {
            Timber.e(e, "获取电池状态失败")
            BatteryStatus(level = -1, isCharging = false, health = "unknown")
        }
    }
    
    /**
     * 电池状态数据类
     */
    private data class BatteryStatus(
        val level: Int,
        val isCharging: Boolean,
        val health: String
    )
}

