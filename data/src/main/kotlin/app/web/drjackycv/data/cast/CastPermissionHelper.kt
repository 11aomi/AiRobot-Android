package app.web.drjackycv.data.cast

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Miracast投屏权限辅助类
 * 用于检查和管理WiFi P2P所需的各种权限和系统设置
 */
@Singleton
class CastPermissionHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    
    /**
     * 获取所有必需的权限列表
     */
    fun getRequiredPermissions(): List<String> {
        return buildList {
            // 基础WiFi权限（所有版本）
            add(Manifest.permission.ACCESS_WIFI_STATE)
            add(Manifest.permission.CHANGE_WIFI_STATE)
            
            // 位置权限（Android 6.0+）
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
            
            // 附近WiFi设备权限（Android 13+）
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
        }
    }
    
    /**
     * 检查所有必需权限是否已授予
     */
    fun hasAllPermissions(): Boolean {
        return getRequiredPermissions().all { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }
    }
    
    /**
     * 检查位置权限
     */
    fun hasLocationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return true
        }
        
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }
    
    /**
     * 检查位置服务是否开启
     */
    fun isLocationServiceEnabled(): Boolean {
        return try {
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            locationManager?.let {
                it.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                it.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            } ?: false
        } catch (e: Exception) {
            Timber.e(e, "Failed to check location service")
            false
        }
    }
    
    /**
     * 获取缺失权限列表
     */
    fun getMissingPermissions(): List<String> {
        return getRequiredPermissions().filter { permission ->
            ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
        }
    }
    
    /**
     * 获取权限说明文本
     */
    fun getPermissionRationale(permission: String): String {
        return when (permission) {
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION -> {
                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
                    "Android 10要求必须授予位置权限才能扫描WiFi设备。\n\n" +
                    "我们不会收集您的位置信息，此权限仅用于发现附近的投屏设备。"
                } else {
                    "需要位置权限才能扫描WiFi设备。\n\n" +
                    "此权限仅用于发现附近的投屏设备。"
                }
            }
            Manifest.permission.NEARBY_WIFI_DEVICES -> {
                "Android 13+需要此权限来扫描附近的WiFi设备。\n\n" +
                "此权限仅用于发现附近的投屏设备。"
            }
            else -> "应用需要此权限才能正常工作"
        }
    }
    
    /**
     * 获取位置服务设置Intent
     */
    fun getLocationSettingsIntent(): Intent {
        return Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
    }
    
    /**
     * 获取应用设置Intent
     */
    fun getAppSettingsIntent(): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
    }
    
    /**
     * 检查Miracast功能可用性
     */
    fun checkCastAvailability(): CastAvailability {
        return when {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.JELLY_BEAN_MR1 -> {
                CastAvailability.NotSupported("系统版本过低，需要Android 4.2及以上")
            }
            !hasLocationPermission() -> {
                CastAvailability.PermissionDenied(
                    getMissingPermissions(),
                    getPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
                )
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !isLocationServiceEnabled() -> {
                CastAvailability.LocationServiceDisabled(
                    "需要开启位置服务才能扫描WiFi设备。\n\n请在系统设置中开启位置服务。"
                )
            }
            else -> {
                CastAvailability.Available
            }
        }
    }
    
    /**
     * 生成用户友好的错误提示
     */
    fun getUserFriendlyMessage(availability: CastAvailability): String {
        return when (availability) {
            is CastAvailability.Available -> "设备支持投屏功能"
            is CastAvailability.NotSupported -> availability.reason
            is CastAvailability.PermissionDenied -> availability.rationale
            is CastAvailability.LocationServiceDisabled -> availability.message
        }
    }
}

/**
 * Miracast功能可用性状态
 */
sealed class CastAvailability {
    /**
     * 功能可用
     */
    object Available : CastAvailability()
    
    /**
     * 设备不支持
     */
    data class NotSupported(val reason: String) : CastAvailability()
    
    /**
     * 权限未授予
     */
    data class PermissionDenied(
        val missingPermissions: List<String>,
        val rationale: String
    ) : CastAvailability()
    
    /**
     * 位置服务未开启
     */
    data class LocationServiceDisabled(val message: String) : CastAvailability()
}

