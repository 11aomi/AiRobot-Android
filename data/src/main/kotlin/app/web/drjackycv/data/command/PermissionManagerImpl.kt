package app.web.drjackycv.data.command

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import app.web.drjackycv.domain.command.PermissionManager
import app.web.drjackycv.domain.command.Command
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 权限管理器实现
 * 统一管理所有系统命令的权限请求和检查
 */
@Singleton
class PermissionManagerImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : PermissionManager {
    
    // 权限状态流
    private val _permissionStates = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    override val permissionStates: StateFlow<Map<String, Boolean>> = _permissionStates.asStateFlow()
    
    /**
     * 系统权限列表
     */
    companion object {
        // 基础权限
        const val WRITE_SETTINGS = "android.permission.WRITE_SETTINGS"
        const val WRITE_SECURE_SETTINGS = "android.permission.WRITE_SECURE_SETTINGS"
        const val CAMERA = "android.permission.CAMERA"
        const val FLASHLIGHT = "android.permission.FLASHLIGHT"
        const val CHANGE_WIFI_STATE = "android.permission.CHANGE_WIFI_STATE"
        const val BLUETOOTH_ADMIN = "android.permission.BLUETOOTH_ADMIN"
        const val ACCESS_NOTIFICATION_POLICY = "android.permission.ACCESS_NOTIFICATION_POLICY"
        const val CHANGE_NETWORK_STATE = "android.permission.CHANGE_NETWORK_STATE"
        const val SYSTEM_ALERT_WINDOW = "android.permission.SYSTEM_ALERT_WINDOW"
        const val MODIFY_PHONE_STATE = "android.permission.MODIFY_PHONE_STATE"
        const val REBOOT = "android.permission.REBOOT"
        
        // 运行时权限
        val RUNTIME_PERMISSIONS = listOf(
            CAMERA,
            FLASHLIGHT,
            CHANGE_WIFI_STATE,
            BLUETOOTH_ADMIN,
            ACCESS_NOTIFICATION_POLICY,
            CHANGE_NETWORK_STATE,
            SYSTEM_ALERT_WINDOW
        )
        
        // 特殊权限（需要系统设置）
        val SYSTEM_PERMISSIONS = listOf(
            WRITE_SETTINGS,
            WRITE_SECURE_SETTINGS,
            MODIFY_PHONE_STATE,
            REBOOT
        )
    }
    
    /**
     * 检查权限是否已授予
     */
    override fun hasPermission(permission: String): Boolean {
        return when {
            permission in SYSTEM_PERMISSIONS -> checkSystemPermission(permission)
            permission in RUNTIME_PERMISSIONS -> checkRuntimePermission(permission)
            else -> false
        }
    }
    
    /**
     * 检查运行时权限
     */
    private fun checkRuntimePermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }
    
    /**
     * 检查系统权限
     */
    private fun checkSystemPermission(permission: String): Boolean {
        return when (permission) {
            WRITE_SETTINGS -> Settings.System.canWrite(context)
            WRITE_SECURE_SETTINGS -> checkSecureSettingsPermission()
            SYSTEM_ALERT_WINDOW -> Settings.canDrawOverlays(context)
            MODIFY_PHONE_STATE -> checkModifyPhoneStatePermission()
            REBOOT -> false // 重启权限通常需要root
            else -> false
        }
    }
    
    /**
     * 检查安全设置权限（MIUI特殊处理）
     */
    private fun checkSecureSettingsPermission(): Boolean {
        return try {
            // 尝试读取一个安全设置值来检查权限
            Settings.Secure.getInt(context.contentResolver, "screen_off_timeout")
            true
        } catch (e: SecurityException) {
            Timber.d("安全设置权限检查失败: ${e.message}")
            false
        }
    }
    
    /**
     * 检查修改手机状态权限（MIUI特殊处理）
     */
    private fun checkModifyPhoneStatePermission(): Boolean {
        return try {
            // 检查是否有修改手机状态的权限
            context.checkSelfPermission(MODIFY_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        } catch (e: Exception) {
            Timber.d("修改手机状态权限检查失败: ${e.message}")
            false
        }
    }
    
    /**
     * 检查是否为MIUI系统
     */
    private fun isMIUI(): Boolean {
        return try {
            val prop = System.getProperty("ro.miui.ui.version.name")
            !prop.isNullOrEmpty()
        } catch (e: Exception) {
            false
        }
    }
    
    /**
     * 请求权限
     */
    override suspend fun requestPermission(permission: String): Boolean {
        return when {
            permission in SYSTEM_PERMISSIONS -> requestSystemPermission(permission)
            permission in RUNTIME_PERMISSIONS -> requestRuntimePermission(permission)
            else -> false
        }
    }
    
    /**
     * 请求运行时权限
     */
    private suspend fun requestRuntimePermission(permission: String): Boolean {
        // 这里需要与Activity的权限请求机制集成
        // 暂时返回false，实际实现需要与Activity通信
        return false
    }
    
    /**
     * 请求系统权限
     */
    private suspend fun requestSystemPermission(permission: String): Boolean {
        return when (permission) {
            WRITE_SETTINGS -> {
                // 引导用户到系统设置页面
                val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
                intent.data = Uri.parse("package:${context.packageName}")
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            }
            WRITE_SECURE_SETTINGS -> {
                // MIUI系统特殊处理
                if (isMIUI()) {
                    requestMIUISecureSettingsPermission()
                } else {
                    requestStandardSecureSettingsPermission()
                }
                true
            }
            SYSTEM_ALERT_WINDOW -> {
                // 悬浮窗权限
                val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                intent.data = Uri.parse("package:${context.packageName}")
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            }
            MODIFY_PHONE_STATE -> {
                // MIUI系统特殊处理
                if (isMIUI()) {
                    requestMIUIModifyPhoneStatePermission()
                } else {
                    requestStandardModifyPhoneStatePermission()
                }
                true
            }
            REBOOT -> {
                // 重启权限需要root，引导用户手动操作
                false
            }
            else -> false
        }
    }
    
    /**
     * 请求MIUI系统安全设置权限
     */
    private fun requestMIUISecureSettingsPermission() {
        try {
            // MIUI系统可能需要特殊设置页面
            val intent = Intent("miui.intent.action.APP_PERM_EDITOR")
            intent.putExtra("extra_pkgname", context.packageName)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            Timber.d("MIUI权限设置页面启动失败，使用标准设置页面")
            // 如果MIUI特殊页面失败，使用标准设置页面
            requestStandardSecureSettingsPermission()
        }
    }
    
    /**
     * 请求标准安全设置权限
     */
    private fun requestStandardSecureSettingsPermission() {
        try {
            // 尝试打开应用权限设置页面
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            intent.data = Uri.parse("package:${context.packageName}")
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            Timber.e(e, "打开应用设置页面失败")
        }
    }
    
    /**
     * 请求MIUI系统修改手机状态权限
     */
    private fun requestMIUIModifyPhoneStatePermission() {
        try {
            // MIUI系统可能需要特殊设置页面
            val intent = Intent("miui.intent.action.APP_PERM_EDITOR")
            intent.putExtra("extra_pkgname", context.packageName)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            Timber.d("MIUI权限设置页面启动失败，使用标准设置页面")
            // 如果MIUI特殊页面失败，使用标准设置页面
            requestStandardModifyPhoneStatePermission()
        }
    }
    
    /**
     * 请求标准修改手机状态权限
     */
    private fun requestStandardModifyPhoneStatePermission() {
        try {
            // 尝试打开应用权限设置页面
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            intent.data = Uri.parse("package:${context.packageName}")
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            Timber.e(e, "打开应用设置页面失败")
        }
    }
    
    /**
     * 批量检查权限
     */
    override fun checkPermissions(permissions: List<String>): Map<String, Boolean> {
        val results = permissions.associateWith { hasPermission(it) }
        _permissionStates.value = results
        return results
    }
    
    /**
     * 批量请求权限
     */
    override suspend fun requestPermissions(permissions: List<String>): Map<String, Boolean> {
        val results = mutableMapOf<String, Boolean>()
        
        for (permission in permissions) {
            results[permission] = requestPermission(permission)
        }
        
        _permissionStates.value = results
        return results
    }
    
    /**
     * 获取权限描述
     */
    override fun getPermissionDescription(permission: String): String {
        return when (permission) {
            WRITE_SETTINGS -> "系统设置权限 - 用于调节屏幕亮度、自动亮度等"
            WRITE_SECURE_SETTINGS -> "安全设置权限 - 用于修改系统安全设置（MIUI系统需要）"
            CAMERA -> "相机权限 - 用于拍照和视觉识别"
            FLASHLIGHT -> "闪光灯权限 - 用于手电筒功能"
            CHANGE_WIFI_STATE -> "WiFi控制权限 - 用于开启/关闭WiFi"
            BLUETOOTH_ADMIN -> "蓝牙管理权限 - 用于开启/关闭蓝牙"
            ACCESS_NOTIFICATION_POLICY -> "通知策略权限 - 用于静音模式控制"
            CHANGE_NETWORK_STATE -> "网络状态权限 - 用于移动数据控制"
            SYSTEM_ALERT_WINDOW -> "悬浮窗权限 - 用于显示系统级悬浮窗"
            MODIFY_PHONE_STATE -> "修改手机状态权限 - 用于修改系统状态（MIUI系统需要）"
            REBOOT -> "重启权限 - 用于系统重启（需要root）"
            else -> "未知权限"
        }
    }
    
    /**
     * 获取权限请求提示
     */
    override fun getPermissionRequestMessage(permission: String): String {
        val miuiHint = if (isMIUI()) "（MIUI系统需要特殊授权）" else ""
        return when (permission) {
            WRITE_SETTINGS -> "需要系统设置权限才能调节屏幕亮度，请在设置中授权$miuiHint"
            WRITE_SECURE_SETTINGS -> "需要安全设置权限才能修改系统设置，请在设置中授权$miuiHint"
            CAMERA -> "需要相机权限才能使用拍照和视觉识别功能"
            FLASHLIGHT -> "需要闪光灯权限才能使用手电筒功能"
            CHANGE_WIFI_STATE -> "需要WiFi控制权限才能开启/关闭WiFi"
            BLUETOOTH_ADMIN -> "需要蓝牙管理权限才能开启/关闭蓝牙"
            ACCESS_NOTIFICATION_POLICY -> "需要通知策略权限才能控制静音模式"
            CHANGE_NETWORK_STATE -> "需要网络状态权限才能控制移动数据"
            SYSTEM_ALERT_WINDOW -> "需要悬浮窗权限才能显示系统级悬浮窗"
            MODIFY_PHONE_STATE -> "需要修改手机状态权限才能修改系统状态$miuiHint"
            REBOOT -> "系统重启需要管理员权限，请在设置中手动重启"
            else -> "需要相应权限才能执行此操作"
        }
    }
    
    /**
     * 检查命令所需的所有权限
     */
    override fun checkCommandPermissions(command: Command): Map<String, Boolean> {
        return checkPermissions(command.requiredPermissions)
    }
    
    /**
     * 检查命令是否有所有必需权限
     */
    override fun hasCommandPermissions(command: Command): Boolean {
        return command.requiredPermissions.all { hasPermission(it) }
    }
    
    /**
     * 获取命令缺失的权限
     */
    override fun getMissingPermissions(command: Command): List<String> {
        return command.requiredPermissions.filterNot { hasPermission(it) }
    }
} 