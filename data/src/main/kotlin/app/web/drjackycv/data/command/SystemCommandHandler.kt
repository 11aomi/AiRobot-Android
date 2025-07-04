package app.web.drjackycv.data.command

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import android.net.wifi.WifiManager
import android.bluetooth.BluetoothAdapter
import android.media.AudioManager
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraCharacteristics
import app.web.drjackycv.domain.command.*
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 系统控制指令处理器
 */
@Singleton
class SystemCommandHandler @Inject constructor(
    @ApplicationContext private val context: Context
) : CommandHandler<Command> {

    override suspend fun handle(command: Command, input: String, context: CommandContext): CommandResult {
        return when (command.code.fullCode) {
            "F0301" -> handleBrightnessControl(command, input, context)
            "F0302" -> handleWiFiControl(command, input, context)
            "F0303" -> handleBluetoothControl(command, input, context)
            "F0304" -> handleSilentMode(command, input, context)
            "F0305" -> handleAirplaneMode(command, input, context)
            "F0306" -> handleFlashlight(command, input, context)
            "F0307" -> handleAutoRotate(command, input, context)
            "F0308" -> handleMobileData(command, input, context)
            "F0309" -> handleHotspot(command, input, context)
            "F0310" -> handleSystemReboot(command, input, context)
            else -> CommandResult(false, "未知的系统控制指令: ${command.code.fullCode}")
        }
    }

    override fun canHandle(command: Command): Boolean {
        return command.code.category == CommandCategory.FUNCTION && 
               command.code.id.startsWith("03") // F03xx系列为系统控制指令
    }

    /**
     * 处理亮度调节
     */
    private suspend fun handleBrightnessControl(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val matchResult = command.matches(input, context)
            val action = matchResult.extractedParams["action"] as? String ?: "toggle"
            val currentBrightness = Settings.System.getInt(
                this.context.contentResolver, 
                Settings.System.SCREEN_BRIGHTNESS, 
                128
            )
            
            val newBrightness = when (action) {
                "increase" -> (currentBrightness + 30).coerceAtMost(255)
                "decrease" -> (currentBrightness - 30).coerceAtLeast(1)
                else -> if (currentBrightness < 128) 200 else 50
            }
            
            val canWrite = Settings.System.canWrite(this.context)
            if (!canWrite) {
                return CommandResult(
                    success = false,
                    response = "需要系统设置权限才能调节亮度，请在设置中授权",
                    shouldSpeak = true,
                    nextAction = NextAction.ExecuteFunction("requestWriteSettings", emptyMap())
                )
            }
            
            Settings.System.putInt(
                this.context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                newBrightness
            )
            
            val percentage = (newBrightness * 100 / 255)
            CommandResult(
                success = true,
                response = "屏幕亮度已调节至 $percentage%",
                shouldSpeak = true,
                additionalData = mapOf("brightness" to newBrightness)
            )
        } catch (e: Exception) {
            Timber.e(e, "调节亮度失败")
            CommandResult(false, "调节亮度失败: ${e.message}")
        }
    }

    /**
     * 处理WiFi控制
     */
    private suspend fun handleWiFiControl(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val matchResult = command.matches(input, context)
            val action = matchResult.extractedParams["action"] as? String ?: "toggle"
            val wifiManager = this.context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            
            val result = when (action) {
                "enable" -> {
                    if (wifiManager.isWifiEnabled) {
                        "WiFi已经是开启状态"
                    } else {
                        wifiManager.isWifiEnabled = true
                        "正在开启WiFi..."
                    }
                }
                "disable" -> {
                    if (!wifiManager.isWifiEnabled) {
                        "WiFi已经是关闭状态"
                    } else {
                        wifiManager.isWifiEnabled = false
                        "正在关闭WiFi..."
                    }
                }
                else -> {
                    wifiManager.isWifiEnabled = !wifiManager.isWifiEnabled
                    if (wifiManager.isWifiEnabled) "正在开启WiFi..." else "正在关闭WiFi..."
                }
            }
            
            CommandResult(
                success = true,
                response = result,
                shouldSpeak = true,
                additionalData = mapOf("wifiEnabled" to wifiManager.isWifiEnabled)
            )
        } catch (e: Exception) {
            Timber.e(e, "WiFi控制失败")
            CommandResult(false, "WiFi控制失败，可能需要更高权限")
        }
    }

    /**
     * 处理蓝牙控制
     */
    @SuppressLint("MissingPermission")
    private suspend fun handleBluetoothControl(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val matchResult = command.matches(input, context)
            val action = matchResult.extractedParams["action"] as? String ?: "toggle"
            val bluetoothAdapter = BluetoothAdapter.getDefaultAdapter()
            
            if (bluetoothAdapter == null) {
                return CommandResult(false, "设备不支持蓝牙功能")
            }
            
            val result = when (action) {
                "enable" -> {
                    if (bluetoothAdapter.isEnabled) {
                        "蓝牙已经是开启状态"
                    } else {
                        try {
                            bluetoothAdapter.enable()
                            "正在开启蓝牙..."
                        } catch (securityException: SecurityException) {
                            "开启蓝牙需要权限，请在设置中手动开启"
                        }
                    }
                }
                "disable" -> {
                    if (!bluetoothAdapter.isEnabled) {
                        "蓝牙已经是关闭状态"
                    } else {
                        try {
                            bluetoothAdapter.disable()
                            "正在关闭蓝牙..."
                        } catch (securityException: SecurityException) {
                            "关闭蓝牙需要权限，请在设置中手动关闭"
                        }
                    }
                }
                else -> {
                    if (bluetoothAdapter.isEnabled) {
                        try {
                            bluetoothAdapter.disable()
                            "正在关闭蓝牙..."
                        } catch (securityException: SecurityException) {
                            "关闭蓝牙需要权限，请在设置中手动关闭"
                        }
                    } else {
                        try {
                            bluetoothAdapter.enable()
                            "正在开启蓝牙..."
                        } catch (securityException: SecurityException) {
                            "开启蓝牙需要权限，请在设置中手动开启"
                        }
                    }
                }
            }
            
            CommandResult(
                success = true,
                response = result,
                shouldSpeak = true,
                additionalData = mapOf("bluetoothEnabled" to bluetoothAdapter.isEnabled)
            )
        } catch (e: Exception) {
            Timber.e(e, "蓝牙控制失败")
            CommandResult(false, "蓝牙控制失败，可能需要更高权限")
        }
    }

    /**
     * 处理静音模式
     */
    private suspend fun handleSilentMode(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val matchResult = command.matches(input, context)
            val action = matchResult.extractedParams["action"] as? String ?: "toggle"
            val audioManager = this.context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            
            val currentMode = audioManager.ringerMode
            val result = when (action) {
                "enable" -> {
                    if (currentMode == AudioManager.RINGER_MODE_SILENT) {
                        "设备已经是静音状态"
                    } else {
                        audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
                        "已开启静音模式"
                    }
                }
                "disable" -> {
                    if (currentMode != AudioManager.RINGER_MODE_SILENT) {
                        "静音模式已经关闭"
                    } else {
                        audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
                        "已关闭静音模式"
                    }
                }
                else -> {
                    if (currentMode == AudioManager.RINGER_MODE_SILENT) {
                        audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
                        "已关闭静音模式"
                    } else {
                        audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
                        "已开启静音模式"
                    }
                }
            }
            
            CommandResult(
                success = true,
                response = result,
                shouldSpeak = true,
                additionalData = mapOf("ringerMode" to audioManager.ringerMode)
            )
        } catch (e: Exception) {
            Timber.e(e, "静音模式控制失败")
            CommandResult(false, "静音模式控制失败")
        }
    }

    /**
     * 处理飞行模式
     */
    private suspend fun handleAirplaneMode(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val matchResult = command.matches(input, context)
            val action = matchResult.extractedParams["action"] as? String ?: "toggle"
            val isEnabled = Settings.Global.getInt(
                this.context.contentResolver,
                Settings.Global.AIRPLANE_MODE_ON, 0
            ) != 0
            
            val result = when (action) {
                "enable" -> {
                    if (isEnabled) "飞行模式已经开启" else "飞行模式需要在设置中手动开启"
                }
                "disable" -> {
                    if (!isEnabled) "飞行模式已经关闭" else "飞行模式需要在设置中手动关闭"
                }
                else -> {
                    "当前飞行模式状态: ${if (isEnabled) "开启" else "关闭"}，需要在设置中手动切换"
                }
            }
            
            CommandResult(
                success = true,
                response = result,
                shouldSpeak = true,
                nextAction = NextAction.ExecuteFunction("openAirplaneSettings", emptyMap()),
                additionalData = mapOf("airplaneModeEnabled" to isEnabled)
            )
        } catch (e: Exception) {
            Timber.e(e, "飞行模式查询失败")
            CommandResult(false, "飞行模式控制失败")
        }
    }

    /**
     * 处理手电筒控制
     */
    private suspend fun handleFlashlight(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val matchResult = command.matches(input, context)
            val action = matchResult.extractedParams["action"] as? String ?: "toggle"
            val cameraManager = this.context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            
            // 获取后置摄像头ID
            val cameraId = cameraManager.cameraIdList.find { id ->
                val characteristics = cameraManager.getCameraCharacteristics(id)
                characteristics.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK &&
                characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            
            if (cameraId == null) {
                return CommandResult(false, "设备不支持手电筒功能")
            }
            
            val result = when (action) {
                "enable" -> {
                    cameraManager.setTorchMode(cameraId, true)
                    "手电筒已开启"
                }
                "disable" -> {
                    cameraManager.setTorchMode(cameraId, false)
                    "手电筒已关闭"
                }
                else -> {
                    // 由于无法直接查询手电筒状态，这里默认切换
                    cameraManager.setTorchMode(cameraId, true)
                    "手电筒已开启"
                }
            }
            
            CommandResult(
                success = true,
                response = result,
                shouldSpeak = true,
                additionalData = mapOf("flashlightEnabled" to (action != "disable"))
            )
        } catch (e: Exception) {
            Timber.e(e, "手电筒控制失败")
            CommandResult(false, "手电筒控制失败: ${e.message}")
        }
    }

    /**
     * 处理自动旋转
     */
    private suspend fun handleAutoRotate(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val matchResult = command.matches(input, context)
            val action = matchResult.extractedParams["action"] as? String ?: "toggle"
            val currentSetting = Settings.System.getInt(
                this.context.contentResolver,
                Settings.System.ACCELEROMETER_ROTATION, 0
            )
            
            val result = when (action) {
                "enable" -> {
                    if (currentSetting == 1) {
                        "自动旋转已经开启"
                    } else {
                        "自动旋转需要在设置中手动开启"
                    }
                }
                "disable" -> {
                    if (currentSetting == 0) {
                        "自动旋转已经关闭"
                    } else {
                        "自动旋转需要在设置中手动关闭"
                    }
                }
                else -> {
                    "当前自动旋转状态: ${if (currentSetting == 1) "开启" else "关闭"}，需要在设置中切换"
                }
            }
            
            CommandResult(
                success = true,
                response = result,
                shouldSpeak = true,
                nextAction = NextAction.ExecuteFunction("openDisplaySettings", emptyMap()),
                additionalData = mapOf("autoRotateEnabled" to (currentSetting == 1))
            )
        } catch (e: Exception) {
            Timber.e(e, "自动旋转控制失败")
            CommandResult(false, "自动旋转控制失败")
        }
    }

    /**
     * 处理移动数据
     */
    private suspend fun handleMobileData(command: Command, input: String, context: CommandContext): CommandResult {
        return CommandResult(
            success = true,
            response = "移动数据开关需要在设置中手动控制",
            shouldSpeak = true,
            nextAction = NextAction.ExecuteFunction("openMobileDataSettings", emptyMap())
        )
    }

    /**
     * 处理热点控制
     */
    private suspend fun handleHotspot(command: Command, input: String, context: CommandContext): CommandResult {
        return CommandResult(
            success = true,
            response = "WiFi热点需要在设置中手动控制",
            shouldSpeak = true,
            nextAction = NextAction.ExecuteFunction("openHotspotSettings", emptyMap())
        )
    }

    /**
     * 处理系统重启
     */
    private suspend fun handleSystemReboot(command: Command, input: String, context: CommandContext): CommandResult {
        val matchResult = command.matches(input, context)
        val confirmRequired = matchResult.extractedParams["confirmRequired"] as? Boolean ?: true
        
        return if (confirmRequired) {
            CommandResult(
                success = true,
                response = "确认要重启设备吗？请说'确认重启'来执行操作",
                shouldSpeak = true,
                nextAction = NextAction.ContinueListening
            )
        } else {
            CommandResult(
                success = true,
                response = "系统重启需要管理员权限，请在设置中手动重启",
                shouldSpeak = true,
                nextAction = NextAction.ExecuteFunction("openPowerSettings", emptyMap())
            )
        }
    }
} 