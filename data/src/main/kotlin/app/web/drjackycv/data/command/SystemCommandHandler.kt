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
import app.web.drjackycv.data.command.PermissionManagerImpl
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 系统控制指令处理器
 */
@Singleton
class SystemCommandHandler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissionManager: PermissionManager
) : CommandHandler<Command> {

    override suspend fun handle(command: Command, input: String, context: CommandContext): CommandResult {
        return when (command.code.fullCode) {
            "F0301" -> handleBrightnessUp(command, input, context)
            "F0302" -> handleBrightnessDown(command, input, context)
            "F0303" -> handleBrightnessSet(command, input, context)
            "F0304" -> handleAutoBrightness(command, input, context)
            "F0305" -> handleWiFiControl(command, input, context)
            "F0306" -> handleBluetoothControl(command, input, context)
            "F0307" -> handleSilentMode(command, input, context)
            "F0308" -> handleAirplaneMode(command, input, context)
            "F0309" -> handleFlashlight(command, input, context)
            "F0310" -> handleAutoRotate(command, input, context)
            "F0311" -> handleMobileData(command, input, context)
            "F0312" -> handleHotspot(command, input, context)
            "F0313" -> handleSystemReboot(command, input, context)
            else -> CommandResult(false, "未知的系统控制指令: ${command.code.fullCode}")
        }
    }

    override fun canHandle(command: Command): Boolean {
        return command.code.category == CommandCategory.FUNCTION && 
               command.code.id.startsWith("03") // F03xx系列为系统控制指令
    }

    /**
     * 处理亮度调高
     */
    private suspend fun handleBrightnessUp(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val matchResult = command.matches(input, context)
            val increaseAmount = matchResult.extractedParams["increaseAmount"] as? Int ?: 30
            val isImmediate = matchResult.extractedParams["isImmediate"] as? Boolean ?: false
            
            val currentBrightness = Settings.System.getInt(
                this.context.contentResolver, 
                Settings.System.SCREEN_BRIGHTNESS, 
                128
            )
            
            val newBrightness = (currentBrightness + increaseAmount).coerceAtMost(1000)
            
            if (!permissionManager.hasPermission(PermissionManagerImpl.WRITE_SETTINGS)) {
                return CommandResult(
                    success = false,
                    response = permissionManager.getPermissionRequestMessage(PermissionManagerImpl.WRITE_SETTINGS),
                    shouldSpeak = true,
                    nextAction = NextAction.ExecuteFunction("requestPermission", mapOf("permission" to PermissionManagerImpl.WRITE_SETTINGS))
                )
            }
            
            Settings.System.putInt(
                this.context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                newBrightness
            )
            
            val percentage = (newBrightness * 100 / 1000)
            val response = if (isImmediate) {
                "屏幕亮度已立即调高至 $percentage%"
            } else {
                "屏幕亮度已调高至 $percentage%"
            }
            
            CommandResult(
                success = true,
                response = response,
                shouldSpeak = true,
                additionalData = mapOf("brightness" to newBrightness, "increaseAmount" to increaseAmount)
            )
        } catch (e: Exception) {
            Timber.e(e, "调高亮度失败")
            CommandResult(false, "调高亮度失败: ${e.message}")
        }
    }

    /**
     * 处理亮度调低
     */
    private suspend fun handleBrightnessDown(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val matchResult = command.matches(input, context)
            val decreaseAmount = matchResult.extractedParams["decreaseAmount"] as? Int ?: 30
            val isImmediate = matchResult.extractedParams["isImmediate"] as? Boolean ?: false
            
            val currentBrightness = Settings.System.getInt(
                this.context.contentResolver, 
                Settings.System.SCREEN_BRIGHTNESS, 
                128
            )
            
            val newBrightness = (currentBrightness - decreaseAmount).coerceAtLeast(1)
            
            if (!permissionManager.hasPermission(PermissionManagerImpl.WRITE_SETTINGS)) {
                return CommandResult(
                    success = false,
                    response = permissionManager.getPermissionRequestMessage(PermissionManagerImpl.WRITE_SETTINGS),
                    shouldSpeak = true,
                    nextAction = NextAction.ExecuteFunction("requestPermission", mapOf("permission" to PermissionManagerImpl.WRITE_SETTINGS))
                )
            }
            
            Settings.System.putInt(
                this.context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                newBrightness
            )
            
            val percentage = (newBrightness * 100 / 255)
            val response = if (isImmediate) {
                "屏幕亮度已立即调低至 $percentage%"
            } else {
                "屏幕亮度已调低至 $percentage%"
            }
            
            CommandResult(
                success = true,
                response = response,
                shouldSpeak = true,
                additionalData = mapOf("brightness" to newBrightness, "decreaseAmount" to decreaseAmount)
            )
        } catch (e: Exception) {
            Timber.e(e, "调低亮度失败")
            CommandResult(false, "调低亮度失败: ${e.message}")
        }
    }

    /**
     * 处理设置亮度
     */
    private suspend fun handleBrightnessSet(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val matchResult = command.matches(input, context)
            val brightnessLevel = matchResult.extractedParams["brightnessLevel"] as? Int ?: 50
            
            if (!permissionManager.hasPermission(PermissionManagerImpl.WRITE_SETTINGS)) {
                return CommandResult(
                    success = false,
                    response = permissionManager.getPermissionRequestMessage(PermissionManagerImpl.WRITE_SETTINGS),
                    shouldSpeak = true,
                    nextAction = NextAction.ExecuteFunction("requestPermission", mapOf("permission" to PermissionManagerImpl.WRITE_SETTINGS))
                )
            }
            
            // 获取系统的亮度范围
            val (minBrightness, maxBrightness) = getBrightnessRange()
            
            // 将百分比转换为实际亮度值
            val newBrightness = ((brightnessLevel * (maxBrightness - minBrightness) / 100) + minBrightness)
                .coerceIn(minBrightness, maxBrightness)
            
            // 先确保亮度模式为手动模式
            ensureManualBrightnessMode()
            
            // 设置亮度
            Settings.System.putInt(
                this.context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                newBrightness
            )
            
            // 计算实际百分比（用于反馈）
            val actualPercentage = ((newBrightness - minBrightness) * 100 / (maxBrightness - minBrightness))
            
            CommandResult(
                success = true,
                response = "屏幕亮度已设置为 $actualPercentage%",
                shouldSpeak = true,
                additionalData = mapOf(
                    "brightness" to newBrightness,
                    "percentage" to actualPercentage,
                    "minBrightness" to minBrightness,
                    "maxBrightness" to maxBrightness
                )
            )
        } catch (e: Exception) {
            Timber.e(e, "设置亮度失败")
            CommandResult(false, "设置亮度失败: ${e.message}")
        }
    }
    
    /**
     * 获取系统亮度范围
     * 针对不同厂商和Android版本进行适配
     */
    private fun getBrightnessRange(): Pair<Int, Int> {
        return try {
            // 检查是否为MIUI系统
            val isMIUI = isMIUISystem()
            
            // 尝试从系统资源获取亮度范围
            val resources = context.resources
            var minBrightness = 1
            var maxBrightness = 255
            
            try {
                // 尝试获取系统定义的最小亮度
                val minResId = resources.getIdentifier("config_screenBrightnessSettingMinimum", "integer", "android")
                if (minResId != 0) {
                    minBrightness = resources.getInteger(minResId)
                }
                
                // 尝试获取系统定义的最大亮度
                val maxResId = resources.getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android")
                if (maxResId != 0) {
                    maxBrightness = resources.getInteger(maxResId)
                }
                Timber.d("最大亮度范围：$minBrightness-$maxBrightness")
            } catch (e: Exception) {
                Timber.d("无法从资源获取亮度范围，使用默认值")
            }
            
            // MIUI系统特殊处理
            if (isMIUI) {
                // MIUI系统的亮度范围可能扩展到500
                minBrightness = maxOf(minBrightness, 10) // MIUI最小亮度通常为10
                maxBrightness = 1500 // 将MIUI最大亮度调整为1500
                Timber.d("检测到MIUI系统，使用扩展亮度范围: $minBrightness-$maxBrightness")
            }
            
            // 确保范围合理
            if (minBrightness >= maxBrightness) {
                minBrightness = 1
                maxBrightness = 255
            }
            
            Timber.d("系统亮度范围: $minBrightness-$maxBrightness")
            Pair(minBrightness, maxBrightness)
        } catch (e: Exception) {
            Timber.e(e, "获取亮度范围失败，使用默认值")
            Pair(1, 255)
        }
    }
    
    /**
     * 确保亮度模式为手动模式
     */
    private fun ensureManualBrightnessMode() {
        try {
            val currentMode = Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            
            if (currentMode != Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL) {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
                Timber.d("已切换到手动亮度模式")
            }
        } catch (e: Exception) {
            Timber.e(e, "设置手动亮度模式失败")
        }
    }
    
    /**
     * 检查是否为MIUI系统
     */
    private fun isMIUISystem(): Boolean {
        return try {
            val prop = System.getProperty("ro.miui.ui.version.name")
            !prop.isNullOrEmpty()
        } catch (e: Exception) {
            false
        }
    }

    /**
     * 处理自动亮度开关
     */
    private suspend fun handleAutoBrightness(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val matchResult = command.matches(input, context)
            val enableAuto = matchResult.extractedParams["enableAuto"] as? Boolean
            
            val currentMode = Settings.System.getInt(
                this.context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            
            if (!permissionManager.hasPermission(PermissionManagerImpl.WRITE_SETTINGS)) {
                return CommandResult(
                    success = false,
                    response = permissionManager.getPermissionRequestMessage(PermissionManagerImpl.WRITE_SETTINGS),
                    shouldSpeak = true,
                    nextAction = NextAction.ExecuteFunction("requestPermission", mapOf("permission" to PermissionManagerImpl.WRITE_SETTINGS))
                )
            }
            
            val newMode = when (enableAuto) {
                true -> Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                false -> Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                null -> if (currentMode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC) {
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                } else {
                    Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                }
            }
            
            Settings.System.putInt(
                this.context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                newMode
            )
            
            val response = when (newMode) {
                Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC -> "已开启自动亮度调节"
                else -> "已关闭自动亮度调节，切换到手动模式"
            }
            
            CommandResult(
                success = true,
                response = response,
                shouldSpeak = true,
                additionalData = mapOf("autoBrightnessEnabled" to (newMode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC))
            )
        } catch (e: Exception) {
            Timber.e(e, "设置自动亮度失败")
            CommandResult(false, "设置自动亮度失败: ${e.message}")
        }
    }

    /**
     * 处理WiFi控制
     */
    private suspend fun handleWiFiControl(command: Command, input: String, context: CommandContext): CommandResult {
        return try {
            val matchResult = command.matches(input, context)
            val action = matchResult.extractedParams["action"] as? String ?: "toggle"
            
            if (!permissionManager.hasPermission(PermissionManagerImpl.CHANGE_WIFI_STATE)) {
                return CommandResult(
                    success = false,
                    response = permissionManager.getPermissionRequestMessage(PermissionManagerImpl.CHANGE_WIFI_STATE),
                    shouldSpeak = true,
                    nextAction = NextAction.ExecuteFunction("requestPermission", mapOf("permission" to PermissionManagerImpl.CHANGE_WIFI_STATE))
                )
            }
            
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
            
            if (!permissionManager.hasPermission(PermissionManagerImpl.BLUETOOTH_ADMIN)) {
                return CommandResult(
                    success = false,
                    response = permissionManager.getPermissionRequestMessage(PermissionManagerImpl.BLUETOOTH_ADMIN),
                    shouldSpeak = true,
                    nextAction = NextAction.ExecuteFunction("requestPermission", mapOf("permission" to PermissionManagerImpl.BLUETOOTH_ADMIN))
                )
            }
            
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
            
            if (!permissionManager.hasPermission(PermissionManagerImpl.ACCESS_NOTIFICATION_POLICY)) {
                return CommandResult(
                    success = false,
                    response = permissionManager.getPermissionRequestMessage(PermissionManagerImpl.ACCESS_NOTIFICATION_POLICY),
                    shouldSpeak = true,
                    nextAction = NextAction.ExecuteFunction("requestPermission", mapOf("permission" to PermissionManagerImpl.ACCESS_NOTIFICATION_POLICY))
                )
            }
            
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
            
            if (!permissionManager.hasPermission(PermissionManagerImpl.CAMERA)) {
                return CommandResult(
                    success = false,
                    response = permissionManager.getPermissionRequestMessage(PermissionManagerImpl.CAMERA),
                    shouldSpeak = true,
                    nextAction = NextAction.ExecuteFunction("requestPermission", mapOf("permission" to PermissionManagerImpl.CAMERA))
                )
            }
            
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
        return try {
            val matchResult = command.matches(input, context)
            val action = matchResult.extractedParams["action"] as? String ?: "toggle"
            
            if (!permissionManager.hasPermission(PermissionManagerImpl.CHANGE_NETWORK_STATE)) {
                return CommandResult(
                    success = false,
                    response = permissionManager.getPermissionRequestMessage(PermissionManagerImpl.CHANGE_NETWORK_STATE),
                    shouldSpeak = true,
                    nextAction = NextAction.ExecuteFunction("requestPermission", mapOf("permission" to PermissionManagerImpl.CHANGE_NETWORK_STATE))
                )
            }
            
            // 由于移动数据控制需要系统级权限，这里提供设置入口
            CommandResult(
                success = true,
                response = "移动数据开关需要在设置中手动控制",
                shouldSpeak = true,
                nextAction = NextAction.ExecuteFunction("openMobileDataSettings", emptyMap())
            )
        } catch (e: Exception) {
            Timber.e(e, "移动数据控制失败")
            CommandResult(false, "移动数据控制失败")
        }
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
        
        if (!permissionManager.hasPermission(PermissionManagerImpl.REBOOT)) {
            return CommandResult(
                success = false,
                response = permissionManager.getPermissionRequestMessage(PermissionManagerImpl.REBOOT),
                shouldSpeak = true,
                nextAction = NextAction.ExecuteFunction("requestPermission", mapOf("permission" to PermissionManagerImpl.REBOOT))
            )
        }
        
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