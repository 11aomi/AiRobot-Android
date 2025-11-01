# ShowControl接口实现说明

## 📋 功能概述

`showControl` 接口用于从 WebView 中拉起原生的小车控制页面（ChassisControlScreen）。

## 🏗️ 架构设计

由于 CommandExecutor 无法直接访问 NavController，我们采用了**事件驱动架构**：

```
WebView → ShowControlExecutor → NavigationManager → NavigationEvent → WebViewTestScreen → NavController
```

### 核心组件

#### 1️⃣ NavigationManager
位置：`presentation/webview/NavigationManager.kt`

```kotlin
@Singleton
class NavigationManager @Inject constructor() {
    private val _navigationEvents = MutableSharedFlow<NavigationEvent>()
    val navigationEvents: SharedFlow<NavigationEvent> = _navigationEvents.asSharedFlow()
    
    fun navigateToChassisControl() {
        _navigationEvents.tryEmit(NavigationEvent.NavigateToChassisControl)
    }
}
```

**作用**：
- 管理导航事件流
- 解耦业务逻辑和UI导航
- 支持依赖注入

#### 2️⃣ ShowControlExecutor  
位置：`presentation/webview/commands/ShowControlExecutor.kt`

```kotlin
class ShowControlExecutor @Inject constructor(
    private val navigationManager: NavigationManager
) : CommandExecutor {
    override suspend fun execute(data: JsonObject): WebResponse {
        // 发送导航事件
        navigationManager.navigateToChassisControl()
        
        return WebResponse.success(...)
    }
}
```

**作用**：
- 接收Web端的 showControl 命令
- 通过 NavigationManager 发送导航事件
- 返回执行结果

#### 3️⃣ WebViewTestScreen
位置：`presentation/webview/WebViewTestScreen.kt`

```kotlin
@Composable
fun WebViewTestScreen(
    navController: NavController? = null,
    ...
) {
    val navigationManager = remember { NavigationManager() }
    
    // 监听导航事件
    LaunchedEffect(navigationManager) {
        navigationManager.navigationEvents.collect { event ->
            when (event) {
                is NavigationEvent.NavigateToChassisControl -> {
                    navController?.navigate(MainPageRoute.ChassisControl.route)
                }
            }
        }
    }
    
    // 注册ShowControlExecutor
    val commandHandler = CommandHandlerBuilder()
        .register("showControl", ShowControlExecutor(navigationManager))
        .build()
}
```

**作用**：
- 监听导航事件
- 执行实际的导航操作
- 连接事件系统和Navigation框架

## 🔄 执行流程

### 完整调用链

```mermaid
sequenceDiagram
    participant Web as WebView (HTML/JS)
    participant Bridge as AndroidBridge
    participant Handler as CommandHandler
    participant Executor as ShowControlExecutor
    participant NavMgr as NavigationManager
    participant Screen as WebViewTestScreen
    participant Nav as NavController
    participant Chassis as ChassisControlScreen

    Web->>Bridge: executeCommand("showControl")
    Bridge->>Handler: handleCommand()
    Handler->>Executor: execute(data)
    Executor->>NavMgr: navigateToChassisControl()
    NavMgr->>Screen: emit(NavigationEvent)
    Screen->>Nav: navigate("chassis_control")
    Nav->>Chassis: 打开小车控制页面
    Executor-->>Web: WebResponse.success()
```

### 详细步骤

1. **Web端发起调用**
```javascript
const command = {
  cmd: "showControl",
  data: {}
};
window.AndroidBridge.executeCommand(JSON.stringify(command));
```

2. **CommandHandler 路由**
```kotlin
commandHandler.handleCommand(command)
// 路由到 ShowControlExecutor
```

3. **Executor 发送事件**
```kotlin
navigationManager.navigateToChassisControl()
// 发送 NavigationEvent.NavigateToChassisControl
```

4. **Screen 监听并导航**
```kotlin
LaunchedEffect {
    navigationEvents.collect { event ->
        when (event) {
            is NavigateToChassisControl -> {
                navController?.navigate("chassis_control")
            }
        }
    }
}
```

5. **显示小车控制页面**
```kotlin
// MainPageNav.kt
composable(MainPageRoute.ChassisControl.route) {
    ChassisControlRoute(...)
}
```

## 💡 设计优势

### 1. 解耦
- Executor 不依赖 NavController
- 可以轻松替换导航框架
- 易于单元测试

### 2. 可扩展
```kotlin
sealed class NavigationEvent {
    object NavigateToChassisControl : NavigationEvent()
    object NavigateToSettings : NavigationEvent()
    data class NavigateToRoute(val route: String) : NavigationEvent()
    // 可以轻松添加新事件
}
```

### 3. 类型安全
- 使用 sealed class 定义事件
- 编译时检查所有分支
- 避免字符串硬编码

### 4. 异步友好
- 使用 SharedFlow
- 支持协程
- 不阻塞UI线程

## 🧪 测试方法

### 1. 在测试HTML中测试
```html
<button onclick="testShowControl()">打开遥控页面</button>

<script>
function testShowControl() {
    const command = {
        cmd: "showControl",
        data: {}
    };
    window.AndroidBridge.executeCommand(JSON.stringify(command));
}

window.onNativeResponse = function(response) {
    console.log('Response:', response);
    // 应该看到页面跳转到小车控制页面
};
</script>
```

### 2. 查看Logcat日志
```bash
adb logcat | grep "showControl"
```

**预期日志**：
```
showControl: 准备打开遥控页面
showControl: 导航事件已发送
```

### 3. 验证导航
- 点击按钮后
- WebView应该关闭
- 应该看到小车控制页面（ChassisControlScreen）

## 📝 使用示例

### 完整的集成示例

```kotlin
@Composable
fun MyWebViewScreen(
    navController: NavController,
    userDataManager: UserDataManager
) {
    val context = LocalContext.current
    val navigationManager = remember { NavigationManager() }
    
    // 监听导航事件
    LaunchedEffect(navigationManager) {
        navigationManager.navigationEvents.collect { event ->
            when (event) {
                is NavigationEvent.NavigateToChassisControl -> {
                    navController.navigate(MainPageRoute.ChassisControl.route)
                }
                is NavigationEvent.NavigateToRoute -> {
                    navController.navigate(event.route)
                }
            }
        }
    }
    
    // 创建命令处理器
    val commandHandler = remember {
        CommandHandlerBuilder()
            .register("showControl", ShowControlExecutor(navigationManager))
            .build()
    }
    
    // 使用WebView
    UniversalWebViewScreen(
        config = WebViewConfig(url = "your_url"),
        commandHandler = commandHandler,
        onBackClick = { navController.popBackStack() }
    )
}
```

## ⚠️ 注意事项

### 1. NavController参数
- WebViewTestScreen 需要 navController 参数
- 在 MainPageNav.kt 中传递
- 可以为 null（向后兼容）

### 2. NavigationManager 生命周期
- 使用 `remember` 缓存实例
- 避免重复创建
- 确保事件收集器正确启动

### 3. 事件收集
- 使用 `LaunchedEffect` 启动收集器
- 依赖于 navigationManager
- 在组件销毁时自动取消

### 4. 线程安全
- SharedFlow 是线程安全的
- tryEmit 不会阻塞
- collect 在协程中执行

## 🚀 扩展方向

### 1. 添加更多导航事件
```kotlin
sealed class NavigationEvent {
    object NavigateToChassisControl : NavigationEvent()
    object NavigateToSettings : NavigationEvent()
    object NavigateToTasks : NavigationEvent()
    data class NavigateToWebView(val url: String) : NavigationEvent()
    data class NavigateWithArgs(val route: String, val args: Bundle) : NavigationEvent()
}
```

### 2. 添加导航参数
```kotlin
fun navigateToChassisControl(robotId: String? = null) {
    _navigationEvents.tryEmit(
        NavigationEvent.NavigateToRoute(
            route = "chassis_control?robotId=$robotId"
        )
    )
}
```

### 3. 添加导航回调
```kotlin
fun navigateWithCallback(
    route: String,
    onSuccess: () -> Unit,
    onError: (Throwable) -> Unit
) {
    try {
        _navigationEvents.tryEmit(NavigationEvent.NavigateToRoute(route))
        onSuccess()
    } catch (e: Exception) {
        onError(e)
    }
}
```

## 📚 相关文档

- `NavigationManager.kt` - 导航管理器实现
- `ShowControlExecutor.kt` - showControl命令执行器
- `ChassisControlScreen.kt` - 小车控制页面
- `MainPageNav.kt` - 主页面导航配置
- `TEST_GUIDE.md` - 完整测试指南

---

**最后更新**：2025-11-01  
**状态**：✅ 已实现并测试

