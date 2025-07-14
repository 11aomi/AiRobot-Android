package app.web.drjackycv.data.command

import android.content.Context
import app.web.drjackycv.domain.command.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 权限管理服务
 * 在app启动时检查和请求所有系统命令的权限
 */
@Singleton
class PermissionService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissionManager: PermissionManager,
    private val permissionRequestHandler: PermissionRequestHandler,
    private val commandRegistry: CommandRegistry
) {
    
    // 权限检查状态
    private val _permissionCheckState = MutableStateFlow<PermissionCheckState>(PermissionCheckState.Idle)
    val permissionCheckState: StateFlow<PermissionCheckState> = _permissionCheckState.asStateFlow()
    
    // 缺失权限列表
    private val _missingPermissions = MutableStateFlow<List<String>>(emptyList())
    val missingPermissions: StateFlow<List<String>> = _missingPermissions.asStateFlow()
    
    /**
     * 权限检查状态
     */
    sealed class PermissionCheckState {
        object Idle : PermissionCheckState()
        object Checking : PermissionCheckState()
        data class Completed(val allGranted: Boolean, val missingPermissions: List<String>) : PermissionCheckState()
        data class Error(val message: String) : PermissionCheckState()
    }
    
    /**
     * 初始化权限服务
     */
    fun initialize() {
        Timber.d("初始化权限服务")
        checkAllPermissions()
    }
    
    /**
     * 检查所有系统命令的权限
     */
    fun checkAllPermissions() {
        _permissionCheckState.value = PermissionCheckState.Checking
        
        try {
            // 获取所有系统命令 - 使用反射获取commands列表
            val systemCommands = (commandRegistry as? DefaultCommandRegistry)?.let { registry ->
                val commandsField = registry::class.java.getDeclaredField("commands")
                commandsField.isAccessible = true
                val commands = commandsField.get(registry) as? List<Command> ?: emptyList()
                commands.filter { command ->
                    command.code.category == CommandCategory.FUNCTION && 
                    command.code.id.startsWith("03") // F03xx系列为系统控制指令
                }
            } ?: emptyList()
            
            // 收集所有需要的权限
            val allRequiredPermissions = systemCommands.flatMap { it.requiredPermissions }.distinct()
            
            // 检查权限状态
            val permissionStatus = permissionManager.checkPermissions(allRequiredPermissions)
            
            // 找出缺失的权限
            val missing = permissionStatus.filter { !it.value }.keys.toList()
            _missingPermissions.value = missing
            
            val allGranted = missing.isEmpty()
            
            Timber.d("权限检查完成: 总共${allRequiredPermissions.size}个权限，缺失${missing.size}个")
            missing.forEach { permission ->
                Timber.d("缺失权限: $permission - ${permissionManager.getPermissionDescription(permission)}")
            }
            
            _permissionCheckState.value = PermissionCheckState.Completed(allGranted, missing)
            
        } catch (e: Exception) {
            Timber.e(e, "权限检查失败")
            _permissionCheckState.value = PermissionCheckState.Error("权限检查失败: ${e.message}")
        }
    }
    
    /**
     * 请求所有缺失的权限
     */
    fun requestMissingPermissions(callback: ((Map<String, Boolean>) -> Unit)? = null) {
        val missing = _missingPermissions.value
        if (missing.isEmpty()) {
            callback?.invoke(emptyMap())
            return
        }
        
        Timber.d("请求缺失权限: $missing")
        permissionRequestHandler.requestPermissions(missing) { results ->
            Timber.d("权限请求结果: $results")
            
            // 更新缺失权限列表
            val stillMissing = results.filter { !it.value }.keys.toList()
            _missingPermissions.value = stillMissing
            
            // 更新权限检查状态
            val allGranted = stillMissing.isEmpty()
            _permissionCheckState.value = PermissionCheckState.Completed(allGranted, stillMissing)
            
            callback?.invoke(results)
        }
    }
    
    /**
     * 请求单个权限
     */
    fun requestPermission(permission: String, callback: ((String, Boolean) -> Unit)? = null) {
        permissionRequestHandler.requestPermission(permission) { perm, granted ->
            Timber.d("权限 $perm 请求结果: $granted")
            
            if (granted) {
                // 从缺失权限列表中移除
                val currentMissing = _missingPermissions.value.toMutableList()
                currentMissing.remove(permission)
                _missingPermissions.value = currentMissing
                
                // 更新权限检查状态
                val allGranted = currentMissing.isEmpty()
                _permissionCheckState.value = PermissionCheckState.Completed(allGranted, currentMissing)
            }
            
            callback?.invoke(perm, granted)
        }
    }
    
    /**
     * 检查特定命令的权限
     */
    fun checkCommandPermissions(commandCode: String): Map<String, Boolean> {
        val command = findCommandByCode(commandCode)
        return if (command != null) {
            permissionManager.checkCommandPermissions(command)
        } else {
            emptyMap()
        }
    }
    
    /**
     * 检查特定命令是否有所有必需权限
     */
    fun hasCommandPermissions(commandCode: String): Boolean {
        val command = findCommandByCode(commandCode)
        return command?.let { permissionManager.hasCommandPermissions(it) } ?: false
    }
    
    /**
     * 获取命令缺失的权限
     */
    fun getCommandMissingPermissions(commandCode: String): List<String> {
        val command = findCommandByCode(commandCode)
        return command?.let { permissionManager.getMissingPermissions(it) } ?: emptyList()
    }
    
    /**
     * 根据命令代码查找命令
     */
    private fun findCommandByCode(commandCode: String): Command? {
        return (commandRegistry as? DefaultCommandRegistry)?.let { registry ->
            val commandsField = registry::class.java.getDeclaredField("commands")
            commandsField.isAccessible = true
            val commands = commandsField.get(registry) as? List<Command> ?: emptyList()
            commands.find { it.code.fullCode == commandCode }
        }
    }
    
    /**
     * 刷新权限状态
     */
    fun refreshPermissionStates() {
        // 刷新权限状态 - 接口中没有此方法，跳过
        checkAllPermissions()
    }
    
    /**
     * 获取权限统计信息
     */
    fun getPermissionStatistics(): PermissionStatistics {
        val systemCommands = (commandRegistry as? DefaultCommandRegistry)?.let { registry ->
            val commandsField = registry::class.java.getDeclaredField("commands")
            commandsField.isAccessible = true
            val commands = commandsField.get(registry) as? List<Command> ?: emptyList()
            commands.filter { command ->
                command.code.category == CommandCategory.FUNCTION && 
                command.code.id.startsWith("03")
            }
        } ?: emptyList()
        
        val allRequiredPermissions = systemCommands.flatMap { it.requiredPermissions }.distinct()
        val permissionStatus = permissionManager.checkPermissions(allRequiredPermissions)
        
        val granted = permissionStatus.count { it.value }
        val missing = permissionStatus.count { !it.value }
        
        return PermissionStatistics(
            totalPermissions = allRequiredPermissions.size,
            grantedPermissions = granted,
            missingPermissions = missing,
            systemCommands = systemCommands.size
        )
    }
    
    /**
     * 权限统计信息
     */
    data class PermissionStatistics(
        val totalPermissions: Int,
        val grantedPermissions: Int,
        val missingPermissions: Int,
        val systemCommands: Int
    ) {
        val grantRate: Float
            get() = if (totalPermissions > 0) grantedPermissions.toFloat() / totalPermissions else 0f
    }
} 