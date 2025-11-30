# 通用WebView框架

## 📋 简介

这是一个通用的WebView框架，用于在Android应用中集成Web页面，并提供Native与Web之间的双向通信能力。

### 核心特性

✅ **通用组件** - 一个组件支持所有WebView页面  
✅ **多页面支持** - 轻松加载不同URL，自动支持二级页面跳转  
✅ **统一协议** - 基于JSON的命令模式，易于扩展  
✅ **插件式扩展** - 新增功能无需修改框架代码  
✅ **类型安全** - 使用Kotlin Serialization确保数据正确  

---

## 🏗️ 架构概览

```
UniversalWebViewScreen          ← Compose组件
        ↓
UniversalJSInterface            ← Web调用入口（executeCommand方法）
        ↓
CommandHandler                  ← 命令路由器
        ↓
CommandExecutor(s)              ← 具体功能实现
  - SaveTokenExecutor
  - GetDeviceInfoExecutor
  - ...
```

---

## 🚀 快速开始

### 1. 最简单的使用方式

```kotlin
@Composable
fun MyLoginScreen(
    userDataManager: UserDataManager,
    getDeviceInfoExecutor: GetDeviceInfoExecutor,
    navController: NavController
) {
    // 创建命令处理器
    val commandHandler = remember {
        CommandHandlerBuilder()
            .register("saveToken", SaveTokenExecutor(userDataManager))
            .register("getDeviceInfo", getDeviceInfoExecutor)
            .build()
    }
    
    // 使用通用组件
    UniversalWebViewScreen(
        config = WebViewConfigs.login(),
        commandHandler = commandHandler,
        onBackClick = { navController.popBackStack() }
    )
}
```

### 2. 自定义配置

```kotlin
val customConfig = WebViewConfig(
    url = "https://robottest.huakefuture.com/#/custom",
    title = "自定义页面",
    allowedDomains = listOf("robottest.huakefuture.com"),
    showToolbar = true,
    showBackButton = true,
    enableZoom = true
)

UniversalWebViewScreen(
    config = customConfig,
    commandHandler = commandHandler,
    onBackClick = { }
)
```

---

## 📡 Web端集成

### 1. Web端调用Native（保存Token）

```javascript
// Web端代码
function saveTokenToNative(token) {
    const command = {
        cmd: "saveToken",
        data: {
            token: token,
            refreshToken: "optional_refresh_token",
            userId: "user123",
            username: "张三",
            email: "user@example.com"
        }
    };
    
    // 调用Android接口
    if (window.AndroidBridge && window.AndroidBridge.executeCommand) {
        window.AndroidBridge.executeCommand(JSON.stringify(command));
    }
}

// 接收Native响应
window.onNativeResponse = function(response) {
    console.log("收到Native响应:", response);
    
    if (response.code === 1) {
        console.log("操作成功");
        console.log("返回数据:", response.data);
    } else {
        console.error("操作失败:", response.message);
    }
};
```

### 2. Web端获取设备信息

```javascript
function getDeviceInfo() {
    const comma
    nd = {
        cmd: "getDeviceInfo",
        data: {}
    };
    
    window.AndroidBridge.executeCommand(JSON.stringify(command));
}

window.onNativeResponse = function(response) {
    if (response.code === 1) {
        const device = response.data;
        console.log("Android ID:", device.androidId);
        console.log("设备型号:", device.model);
        console.log("电量:", device.batteryLevel + "%");
        console.log("是否充电:", device.isCharging);
    }
};
```

### 3. Web端检查接口是否就绪

```javascript
// 页面加载完成后检查
window.addEventListener('load', function() {
    if (window.AndroidBridge && window.AndroidBridge.isReady()) {
        console.log("AndroidBridge已就绪");
        console.log("接口版本:", window.AndroidBridge.getInterfaceVersion());
    } else {
        console.warn("AndroidBridge未就绪");
    }
});
```

---

## 🔧 扩展新命令

### 1. 创建CommandExecutor

```kotlin
class MyCustomExecutor @Inject constructor(
    // 注入需要的依赖
) : CommandExecutor {
    
    override suspend fun execute(data: JsonObject): WebResponse {
        return try {
            // 1. 提取参数
            val param = data["param"]?.jsonPrimitive?.content
            
            // 2. 执行业务逻辑
            // ...
            
            // 3. 返回结果
            WebResponse.success(
                data = buildJsonObject {
                    put("result", "success")
                }
            )
        } catch (e: Exception) {
            WebResponse.error("Failed: ${e.message}")
        }
    }
}
```

### 2. 注册命令

```kotlin
val commandHandler = CommandHandlerBuilder()
    .register("saveToken", SaveTokenExecutor(userDataManager))
    .register("getDeviceInfo", getDeviceInfoExecutor)
    .register("myCustomCommand", MyCustomExecutor())  // 添加新命令
    .build()
```

### 3. Web端调用

```javascript
const command = {
    cmd: "myCustomCommand",
    data: {
        param: "value"
    }
};

window.AndroidBridge.executeCommand(JSON.stringify(command));
```

---

## 📦 现有命令列表

| 命令名称 | 说明 | 参数 | 返回值 |
|---------|------|------|--------|
| `saveToken` | 保存登录Token | `token`, `refreshToken`, `userId`, `username`, `email` | `saved`, `userId`, `username` |
| `getDeviceInfo` | 获取设备信息 | 无 | `androidId`, `model`, `batteryLevel`, `isCharging`, 等 |

---

## 🔐 数据协议

### Web → Native（命令格式）

```json
{
    "cmd": "commandName",
    "data": {
        "key": "value"
    }
}
```

### Native → Web（响应格式）

**成功响应**：
```json
{
    "code": 1,
    "message": null,
    "data": {
        "result": "value"
    }
}
```

**失败响应**：
```json
{
    "code": 0,
    "message": "Error description",
    "data": {}
}
```

---

## 📂 文件结构

```
webview/
├── UniversalWebViewScreen.kt      # 通用WebView组件
├── UniversalJSInterface.kt        # JS接口（Web调用入口）
├── WebViewCommandHandler.kt       # 命令处理器
├── WebCommand.kt                  # 命令数据模型
├── WebResponse.kt                 # 响应数据模型
├── WebViewConfig.kt               # WebView配置
├── WebViewRoutes.kt               # 路由配置
├── WebViewUsageExample.kt         # 使用示例
├── commands/                      # 命令执行器
│   ├── CommandExecutor.kt
│   ├── SaveTokenExecutor.kt
│   └── GetDeviceInfoExecutor.kt
└── README.md                      # 本文档
```

---

## 🎯 预定义配置

框架提供了一些常用页面的预定义配置：

```kotlin
// 登录页面
WebViewConfigs.login()

// 注册页面
WebViewConfigs.register()

// 个人资料
WebViewConfigs.profile()

// 设置页面
WebViewConfigs.settings()

// 帮助页面
WebViewConfigs.help()

// 自定义URL
WebViewConfigs.custom(url = "https://...", title = "标题")
```

---

## 🔍 调试技巧

### 1. 查看日志

所有操作都有Timber日志输出，搜索以下关键字：

- `收到Web命令` - Web端调用
- `解析命令成功` - 命令解析
- `命令执行完成` - 执行结果
- `返回响应给Web` - 返回响应

### 2. Web端调试

在Chrome中访问 `chrome://inspect` 可以调试WebView中的JavaScript

### 3. 检查接口版本

```javascript
console.log(window.AndroidBridge.getInterfaceVersion());
```

---

## ⚠️ 注意事项

1. **域名白名单** - 配置 `allowedDomains` 限制可访问的域名
2. **线程安全** - 所有命令在IO线程执行，UI操作需要切换到主线程
3. **错误处理** - 所有CommandExecutor都应该捕获异常并返回错误响应
4. **内存管理** - WebView会在组件销毁时自动清理

---

## 🚧 未来扩展

- [ ] 机器人控制命令（robotControl）
- [ ] 批量命令处理
- [ ] Native主动推送消息到Web
- [ ] 离线缓存支持
- [ ] 性能监控和日志

---

## 📝 更新日志

### v1.0.0 (2025-10-24)
- ✅ 初始版本
- ✅ 通用WebView组件
- ✅ 命令处理系统
- ✅ SaveToken命令
- ✅ GetDeviceInfo命令
- ✅ 路由配置

---

## 📚 相关文档

- [设计方案](../../../../craft/chat/20251024_1600_universal_webview_framework_design.md)
- [集成协议](../auth/ref_integration_webview.md)
- [使用示例](WebViewUsageExample.kt)

---

## 💡 常见问题

**Q: 如何添加新的页面？**  
A: 在 `WebViewRoutes` 中添加URL，在 `WebViewConfigs` 中添加配置即可。

**Q: 如何扩展新命令？**  
A: 实现 `CommandExecutor` 接口，然后在 `CommandHandlerBuilder` 中注册。

**Q: Web端如何知道Native接口是否可用？**  
A: 调用 `window.AndroidBridge.isReady()` 检查。

**Q: 二级页面需要额外配置吗？**  
A: 不需要，只要域名在白名单中，所有同域页面都可以自动跳转。

---

**祝使用愉快！** 🎉

