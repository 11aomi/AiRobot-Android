# 权限管理集成指南

## 概述

本指南说明如何在AiRobot-Android应用中集成权限管理功能，实现系统命令的权限检查和请求。

## 功能特性

- **统一权限管理**: 所有系统命令的权限统一管理
- **运行时权限请求**: 支持Android 6.0+的运行时权限请求
- **系统权限处理**: 处理需要系统设置的权限（如WRITE_SETTINGS）
- **权限状态监控**: 实时监控权限状态变化
- **批量权限请求**: 支持批量请求多个权限
- **权限统计**: 提供权限授予率统计

## 架构组件

### 1. PermissionManager (domain层)
- 权限检查和验证
- 权限状态管理
- 权限描述和提示信息

### 2. PermissionRequestHandler (data层)
- 运行时权限请求处理
- 系统权限请求处理
- Activity结果处理

### 3. PermissionService (data层)
- 权限服务管理
- 批量权限检查
- 权限统计信息

### 4. SystemCommandHandler (data层)
- 系统命令执行时的权限检查
- 权限不足时的错误处理

## 集成步骤

### 1. 在Application中初始化

```kotlin
@HiltAndroidApp
class AiRobotApplication : Application() {
    
    @Inject
    lateinit var permissionService: PermissionService
    
    override fun onCreate() {
        super.onCreate()
        
        // 初始化权限服务
        permissionService.initialize()
    }
}
```

### 2. 在MainActivity中初始化权限请求处理器

```kotlin
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    
    @Inject
    lateinit var permissionRequestHandler: PermissionRequestHandler
    
    @Inject
    lateinit var permissionService: PermissionService
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // 初始化权限请求处理器
        permissionRequestHandler.initialize(this)
        
        // 观察权限检查状态
        lifecycleScope.launch {
            permissionService.permissionCheckState.collect { state ->
                when (state) {
                    is PermissionService.PermissionCheckState.Completed -> {
                        if (!state.allGranted) {
                            showPermissionRequestDialog(state.missingPermissions)
                        }
                    }
                    is PermissionService.PermissionCheckState.Error -> {
                        showErrorDialog(state.message)
                    }
                    else -> { /* 其他状态处理 */ }
                }
            }
        }
    }
    
    private fun showPermissionRequestDialog(missingPermissions: List<String>) {
        // 显示权限请求对话框
        val message = missingPermissions.joinToString("\n") { permission ->
            permissionService.getPermissionDescription(permission)
        }
        
        AlertDialog.Builder(this)
            .setTitle("需要权限")
            .setMessage("以下功能需要相应权限：\n$message")
            .setPositiveButton("授权") { _, _ ->
                permissionService.requestMissingPermissions { results ->
                    // 处理权限请求结果
                    handlePermissionResults(results)
                }
            }
            .setNegativeButton("稍后") { _, _ ->
                // 用户选择稍后处理
            }
            .show()
    }
    
    private fun handlePermissionResults(results: Map<String, Boolean>) {
        val granted = results.filter { it.value }.keys
        val denied = results.filter { !it.value }.keys
        
        if (granted.isNotEmpty()) {
            showToast("已授权: ${granted.joinToString(", ")}")
        }
        
        if (denied.isNotEmpty()) {
            showToast("权限被拒绝: ${denied.joinToString(", ")}")
        }
    }
}
```

### 3. 在ViewModel中观察权限状态

```kotlin
@HiltViewModel
class MainViewModel @Inject constructor(
    private val permissionService: PermissionService
) : ViewModel() {
    
    val permissionCheckState = permissionService.permissionCheckState.asStateFlow()
    val missingPermissions = permissionService.missingPermissions.asStateFlow()
    
    fun requestPermissions() {
        permissionService.requestMissingPermissions { results ->
            // 处理权限请求结果
        }
    }
    
    fun checkCommandPermissions(commandCode: String): Map<String, Boolean> {
        return permissionService.checkCommandPermissions(commandCode)
    }
    
    fun hasCommandPermissions(commandCode: String): Boolean {
        return permissionService.hasCommandPermissions(commandCode)
    }
}
```

### 4. 在UI中显示权限状态

```kotlin
@Composable
fun PermissionStatusCard(
    permissionService: PermissionService,
    modifier: Modifier = Modifier
) {
    val permissionState by permissionService.permissionCheckState.collectAsState()
    val missingPermissions by permissionService.missingPermissions.collectAsState()
    
    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "权限状态",
                style = MaterialTheme.typography.titleMedium
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            when (permissionState) {
                is PermissionService.PermissionCheckState.Completed -> {
                    val stats = permissionService.getPermissionStatistics()
                    Text("系统命令: ${stats.systemCommands}")
                    Text("总权限: ${stats.totalPermissions}")
                    Text("已授权: ${stats.grantedPermissions}")
                    Text("缺失: ${stats.missingPermissions}")
                    Text("授权率: ${(stats.grantRate * 100).toInt()}%")
                    
                    if (missingPermissions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { permissionService.requestMissingPermissions() }
                        ) {
                            Text("请求权限")
                        }
                    }
                }
                is PermissionService.PermissionCheckState.Checking -> {
                    CircularProgressIndicator()
                    Text("检查权限中...")
                }
                is PermissionService.PermissionCheckState.Error -> {
                    Text(
                        text = permissionState.message,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                else -> {
                    Text("未初始化")
                }
            }
        }
    }
}
```

## 权限列表

### 运行时权限
- `android.permission.CAMERA` - 相机权限
- `android.permission.FLASHLIGHT` - 闪光灯权限
- `android.permission.CHANGE_WIFI_STATE` - WiFi控制权限
- `android.permission.BLUETOOTH_ADMIN` - 蓝牙管理权限
- `android.permission.ACCESS_NOTIFICATION_POLICY` - 通知策略权限
- `android.permission.CHANGE_NETWORK_STATE` - 网络状态权限

### 系统权限
- `android.permission.WRITE_SETTINGS` - 系统设置权限
- `android.permission.REBOOT` - 重启权限（需要root）

## 命令权限映射

| 命令代码 | 命令名称 | 所需权限 |
|---------|---------|---------|
| F0301 | 屏幕亮度调高 | WRITE_SETTINGS |
| F0302 | 屏幕亮度调低 | WRITE_SETTINGS |
| F0303 | 设置屏幕亮度 | WRITE_SETTINGS |
| F0304 | 自动亮度开关 | WRITE_SETTINGS |
| F0305 | WiFi控制 | CHANGE_WIFI_STATE |
| F0306 | 蓝牙控制 | BLUETOOTH_ADMIN |
| F0307 | 静音模式 | ACCESS_NOTIFICATION_POLICY |
| F0308 | 飞行模式 | WRITE_SETTINGS |
| F0309 | 手电筒控制 | CAMERA, FLASHLIGHT |
| F0310 | 自动旋转 | WRITE_SETTINGS |
| F0311 | 移动数据 | CHANGE_NETWORK_STATE |
| F0312 | 热点控制 | CHANGE_WIFI_STATE |
| F0313 | 系统重启 | REBOOT |

## 最佳实践

### 1. 权限请求时机
- 在app启动时检查所有权限
- 在执行命令前检查特定权限
- 在用户主动触发功能时请求权限

### 2. 用户体验
- 提供清晰的权限说明
- 支持批量权限请求
- 提供权限设置入口
- 显示权限状态和统计

### 3. 错误处理
- 权限被拒绝时的友好提示
- 权限不足时的功能降级
- 系统权限的特殊处理

### 4. 性能优化
- 缓存权限检查结果
- 避免重复权限请求
- 异步处理权限操作

## 测试

### 单元测试
```kotlin
@Test
fun testPermissionManager() {
    val permissionManager = PermissionManager(context)
    
    // 测试权限检查
    val hasPermission = permissionManager.hasPermission(PermissionManager.WRITE_SETTINGS)
    assertFalse(hasPermission) // 默认应该没有权限
    
    // 测试权限描述
    val description = permissionManager.getPermissionDescription(PermissionManager.WRITE_SETTINGS)
    assertTrue(description.isNotEmpty())
}
```

### 集成测试
```kotlin
@Test
fun testPermissionService() {
    val permissionService = PermissionService(context, permissionManager, permissionRequestHandler, commandRegistry)
    
    // 测试权限检查
    permissionService.checkAllPermissions()
    
    // 验证状态更新
    assertEquals(PermissionCheckState.Completed::class, permissionService.permissionCheckState.value::class)
}
```

## 故障排除

### 常见问题

1. **权限请求不弹出**
   - 检查Activity是否正确初始化了PermissionRequestHandler
   - 确认权限不在已授权列表中

2. **系统权限无法获取**
   - WRITE_SETTINGS权限需要用户手动在设置中授权
   - REBOOT权限通常需要root权限

3. **权限状态不更新**
   - 检查PermissionManager是否正确刷新状态
   - 确认Activity生命周期管理

### 调试技巧

1. 启用详细日志
```kotlin
Timber.plant(Timber.DebugTree())
```

2. 监控权限状态变化
```kotlin
permissionService.permissionCheckState.collect { state ->
    Timber.d("权限状态变化: $state")
}
```

3. 检查权限统计
```kotlin
val stats = permissionService.getPermissionStatistics()
Timber.d("权限统计: $stats")
```

## 总结

通过集成权限管理功能，AiRobot-Android应用可以：

1. **统一管理**所有系统命令的权限
2. **自动检查**权限状态并在需要时请求
3. **提供友好**的用户体验和错误处理
4. **支持统计**和监控权限使用情况

这个权限管理系统确保了应用在运行时能够正确处理各种权限需求，为用户提供完整的功能体验。 