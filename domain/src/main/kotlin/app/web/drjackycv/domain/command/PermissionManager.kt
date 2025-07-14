package app.web.drjackycv.domain.command

import kotlinx.coroutines.flow.StateFlow

/**
 * 权限管理器接口
 * 统一管理所有系统命令的权限请求和检查
 */
interface PermissionManager {
    
    /**
     * 权限状态流
     */
    val permissionStates: StateFlow<Map<String, Boolean>>
    
    /**
     * 检查权限是否已授予
     */
    fun hasPermission(permission: String): Boolean
    
    /**
     * 请求权限
     */
    suspend fun requestPermission(permission: String): Boolean
    
    /**
     * 批量检查权限
     */
    fun checkPermissions(permissions: List<String>): Map<String, Boolean>
    
    /**
     * 批量请求权限
     */
    suspend fun requestPermissions(permissions: List<String>): Map<String, Boolean>
    
    /**
     * 获取权限描述
     */
    fun getPermissionDescription(permission: String): String
    
    /**
     * 获取权限请求提示
     */
    fun getPermissionRequestMessage(permission: String): String
    
    /**
     * 检查命令所需的所有权限
     */
    fun checkCommandPermissions(command: Command): Map<String, Boolean>
    
    /**
     * 检查命令是否有所有必需权限
     */
    fun hasCommandPermissions(command: Command): Boolean
    
    /**
     * 获取命令缺失的权限
     */
    fun getMissingPermissions(command: Command): List<String>
} 