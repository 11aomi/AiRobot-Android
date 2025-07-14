package app.web.drjackycv.data.command

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import app.web.drjackycv.domain.command.PermissionManager
import app.web.drjackycv.data.command.PermissionManagerImpl
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 权限请求处理器
 * 处理运行时权限请求和系统权限请求
 */
@Singleton
class PermissionRequestHandler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissionManager: PermissionManager
) {
    
    // 权限请求结果流
    private val _permissionResults = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val permissionResults: StateFlow<Map<String, Boolean>> = _permissionResults.asStateFlow()
    
    // 权限请求回调
    private var permissionCallback: ((String, Boolean) -> Unit)? = null
    
    // Activity结果启动器
    private var permissionLauncher: ActivityResultLauncher<Array<String>>? = null
    private var settingsLauncher: ActivityResultLauncher<Intent>? = null
    
    // 当前Activity引用
    private var currentActivity: FragmentActivity? = null
    
    /**
     * 初始化权限请求处理器
     */
    fun initialize(activity: FragmentActivity) {
        currentActivity = activity
        // 初始化运行时权限请求启动器
        permissionLauncher = activity.registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            val results = mutableMapOf<String, Boolean>()
            permissions.forEach { (permission, granted) ->
                results[permission] = granted
                Timber.d("权限 $permission 请求结果: $granted")
            }
            
            _permissionResults.value = results
            
            // 调用回调
            results.forEach { (permission, granted) ->
                permissionCallback?.invoke(permission, granted)
            }
        }
        
        // 初始化设置页面启动器
        settingsLauncher = activity.registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            // 检查系统权限是否已授予
            val systemPermissions = PermissionManagerImpl.SYSTEM_PERMISSIONS
            val results = systemPermissions.associateWith { permission ->
                permissionManager.hasPermission(permission)
            }
            
            _permissionResults.value = results
            
            // 调用回调
            results.forEach { (permission, granted) ->
                permissionCallback?.invoke(permission, granted)
            }
        }
    }
    
    /**
     * 请求权限
     */
    fun requestPermission(permission: String, callback: ((String, Boolean) -> Unit)? = null) {
        permissionCallback = callback
        
        when {
            permission in PermissionManagerImpl.RUNTIME_PERMISSIONS -> {
                requestRuntimePermission(permission)
            }
            permission in PermissionManagerImpl.SYSTEM_PERMISSIONS -> {
                requestSystemPermission(permission)
            }
            else -> {
                Timber.w("未知权限: $permission")
                callback?.invoke(permission, false)
            }
        }
    }
    
    /**
     * 批量请求权限
     */
    fun requestPermissions(permissions: List<String>, callback: ((Map<String, Boolean>) -> Unit)? = null) {
        val runtimePermissions = permissions.filter { it in PermissionManagerImpl.RUNTIME_PERMISSIONS }
        val systemPermissions = permissions.filter { it in PermissionManagerImpl.SYSTEM_PERMISSIONS }
        
        if (runtimePermissions.isNotEmpty()) {
            permissionLauncher?.launch(runtimePermissions.toTypedArray())
        }
        
        if (systemPermissions.isNotEmpty()) {
            systemPermissions.forEach { permission ->
                requestSystemPermission(permission)
            }
        }
        
        // 设置批量回调
        if (callback != null) {
            val allResults = mutableMapOf<String, Boolean>()
            permissions.forEach { permission ->
                permissionCallback = { perm, granted ->
                    allResults[perm] = granted
                    if (allResults.size == permissions.size) {
                        callback(allResults)
                    }
                }
            }
        }
    }
    
    /**
     * 请求运行时权限
     */
    private fun requestRuntimePermission(permission: String) {
        if (ContextCompat.checkSelfPermission(context, permission) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            // 权限已授予
            permissionCallback?.invoke(permission, true)
            return
        }
        
        val activity = currentActivity
        if (activity == null) {
            Timber.w("Activity未初始化，无法请求权限: $permission")
            permissionCallback?.invoke(permission, false)
            return
        }
        
        // 检查是否需要显示权限说明
        if (ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)) {
            // 显示权限说明对话框
            showPermissionRationaleDialog(permission)
        } else {
            // 直接请求权限
            permissionLauncher?.launch(arrayOf(permission))
        }
    }
    
    /**
     * 请求系统权限
     */
    private fun requestSystemPermission(permission: String) {
        when (permission) {
            PermissionManagerImpl.WRITE_SETTINGS -> {
                // 引导用户到系统设置页面
                val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
                intent.data = Uri.parse("package:${context.packageName}")
                settingsLauncher?.launch(intent)
            }
            PermissionManagerImpl.REBOOT -> {
                // 重启权限需要root，显示说明
                showRebootPermissionDialog()
            }
            else -> {
                Timber.w("未知系统权限: $permission")
                permissionCallback?.invoke(permission, false)
            }
        }
    }
    
    /**
     * 显示权限说明对话框
     */
    private fun showPermissionRationaleDialog(permission: String) {
        val permissionName = when (permission) {
            PermissionManagerImpl.CAMERA -> "相机"
            PermissionManagerImpl.FLASHLIGHT -> "闪光灯"
            PermissionManagerImpl.CHANGE_WIFI_STATE -> "WiFi控制"
            PermissionManagerImpl.BLUETOOTH_ADMIN -> "蓝牙管理"
            PermissionManagerImpl.ACCESS_NOTIFICATION_POLICY -> "通知策略"
            PermissionManagerImpl.CHANGE_NETWORK_STATE -> "网络状态"
            else -> "未知权限"
        }
        
        // 这里可以显示一个对话框，说明为什么需要这个权限
        // 然后用户确认后再次请求权限
        Timber.d("显示权限说明对话框: $permissionName")
        
        // 简化处理，直接再次请求权限
        permissionLauncher?.launch(arrayOf(permission))
    }
    
    /**
     * 显示重启权限说明对话框
     */
    private fun showRebootPermissionDialog() {
        Timber.d("显示重启权限说明对话框")
        // 重启权限通常需要root，这里显示说明
        permissionCallback?.invoke(PermissionManagerImpl.REBOOT, false)
    }
    
    /**
     * 检查权限是否已授予
     */
    fun hasPermission(permission: String): Boolean {
        return permissionManager.hasPermission(permission)
    }
    
    /**
     * 批量检查权限
     */
    fun checkPermissions(permissions: List<String>): Map<String, Boolean> {
        return permissionManager.checkPermissions(permissions)
    }
    
    /**
     * 获取权限描述
     */
    fun getPermissionDescription(permission: String): String {
        return permissionManager.getPermissionDescription(permission)
    }
    
    /**
     * 获取权限请求提示
     */
    fun getPermissionRequestMessage(permission: String): String {
        return permissionManager.getPermissionRequestMessage(permission)
    }
    
    /**
     * 清理资源
     */
    fun cleanup() {
        permissionLauncher = null
        settingsLauncher = null
        permissionCallback = null
        currentActivity = null
    }
} 