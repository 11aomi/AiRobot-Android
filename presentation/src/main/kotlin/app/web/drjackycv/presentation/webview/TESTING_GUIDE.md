# WebView框架测试指南

**目标**：测试通用WebView框架的所有功能  
**时间**：约15-30分钟

---

## 📋 测试准备

### 1. 确认文件已创建

检查以下文件是否存在：

```
✅ presentation/src/main/kotlin/.../webview/
   ├── UniversalWebViewScreen.kt
   ├── UniversalJSInterface.kt
   ├── WebViewCommandHandler.kt
   ├── WebViewTestScreen.kt          ← 测试页面
   ├── WebViewUsageExample.kt
   └── commands/
       ├── SaveTokenExecutor.kt
       └── GetDeviceInfoExecutor.kt

✅ app/src/main/assets/
   └── test_webview.html              ← 本地测试HTML
```

### 2. 添加到Navigation（可选）

如果想通过Navigation访问测试页面，可以添加到 `MainPageNav.kt`：

```kotlin
// 在MainPageRoute中添加
object WebViewTest : MainPageRoute("webview_test")

// 在NavHost中添加
composable(MainPageRoute.WebViewTest.route) {
    val userDataManager: UserDataManager = hiltViewModel()
    
    WebViewTestScreen(
        userDataManager = userDataManager,
        onBackClick = { navController.popBackStack() }
    )
}

// 在SidebarScreen中添加导航按钮
SidebarDestination.WebViewTest -> navController.navigate(MainPageRoute.WebViewTest.route)
```

---

## 🧪 测试方法

### 方法1：使用测试页面（推荐）

这是最简单的方法，提供可视化界面。

#### 步骤：

1. **运行应用**
   ```bash
   ./gradlew :app:installDebug
   ```

2. **在代码中临时添加测试入口**
   
   在 `MainActivity.kt` 或任意Composable中添加：
   
   ```kotlin
   @Composable
   fun TestEntry() {
       val userDataManager: UserDataManager = hiltViewModel()
       
       WebViewTestScreen(
           userDataManager = userDataManager,
           onBackClick = { /* 返回逻辑 */ }
       )
   }
   ```

3. **进入测试页面**，你会看到：
   - ✅ 预定义页面（登录、注册、个人资料等）
   - ✅ 本地测试HTML
   - ✅ 自定义URL输入

4. **选择"本地测试页面"**
   
   这会加载 `test_webview.html`，提供完整的测试界面。

---

### 方法2：直接使用示例代码

在任意Composable中使用：

```kotlin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import app.web.drjackycv.presentation.auth.UserDataManager
import app.web.drjackycv.presentation.webview.*
import app.web.drjackycv.presentation.webview.commands.*
import androidx.compose.ui.platform.LocalContext

@Composable
fun QuickTest() {
    val userDataManager: UserDataManager = hiltViewModel()
    val context = LocalContext.current
    
    val commandHandler = remember {
        CommandHandlerBuilder()
            .register("saveToken", SaveTokenExecutor(userDataManager))
            .register("getDeviceInfo", GetDeviceInfoExecutor(context))
            .build()
    }
    
    // 测试本地HTML
    UniversalWebViewScreen(
        config = WebViewConfig(
            url = "file:///android_asset/test_webview.html",
            title = "测试",
            allowedDomains = emptyList()
        ),
        commandHandler = commandHandler,
        onBackClick = { }
    )
}
```

---

### 方法3：测试真实Web页面

```kotlin
@Composable
fun TestRealWebPage() {
    val userDataManager: UserDataManager = hiltViewModel()
    val context = LocalContext.current
    
    val commandHandler = remember {
        CommandHandlerBuilder()
            .register("saveToken", SaveTokenExecutor(userDataManager))
            .register("getDeviceInfo", GetDeviceInfoExecutor(context))
            .build()
    }
    
    // 加载真实的登录页面
    UniversalWebViewScreen(
        config = WebViewConfigs.login(),
        commandHandler = commandHandler,
        onBackClick = { }
    )
}
```

---

## 🔍 测试场景

### 场景1：测试本地HTML页面

**目的**：验证框架基本功能

1. 选择"本地测试页面"
2. 查看页面顶部状态：
   - ✅ 应显示"AndroidBridge已就绪"
   - ✅ 显示接口版本（如 1.0.0）

3. **测试saveToken命令**：
   - 输入Token（如：`test_token_12345`）
   - 输入用户名（如：`测试用户`）
   - 点击"保存Token"按钮
   - 查看结果：
     - ✅ 日志显示"命令执行成功"
     - ✅ 返回数据包含 `saved: true`
     - ✅ 显示 userId 和 username

4. **测试getDeviceInfo命令**：
   - 点击"获取设备信息"按钮
   - 查看结果：
     - ✅ 返回设备型号、Android版本
     - ✅ 返回电量百分比
     - ✅ 返回充电状态

5. **查看日志**：
   - 所有命令调用都有详细日志
   - 可以清空日志

**预期结果**：
```json
// saveToken响应
{
  "code": 1,
  "data": {
    "saved": true,
    "userId": "user_1234567890",
    "username": "测试用户"
  }
}

// getDeviceInfo响应
{
  "code": 1,
  "data": {
    "androidId": "xxx",
    "model": "Pixel 6",
    "androidVersion": "13",
    "batteryLevel": 85,
    "isCharging": true,
    ...
  }
}
```

---

### 场景2：测试真实Web页面

**目的**：验证与实际Web页面的集成

1. 选择"登录页面"
2. 确保网页能正常加载
3. 确保网页中集成了AndroidBridge调用代码
4. 执行登录流程
5. 验证Token是否正确保存

**前提条件**：
- Web端已按照 `WEB_INTEGRATION_GUIDE.md` 集成接口
- Web端登录成功后调用 `saveToken` 命令

---

### 场景3：测试自定义URL

**目的**：验证框架的通用性

1. 在"自定义URL"输入框输入任意URL
2. 点击"加载自定义URL"
3. 验证页面能否正常加载
4. 验证域名白名单是否生效

**测试用例**：
- ✅ `https://www.baidu.com` - 应该被拦截（不在白名单）
- ✅ `https://robottest.huakefuture.com/#/any` - 应该正常加载

---

### 场景4：测试二级页面跳转

**目的**：验证WebView内的页面导航

1. 加载任意Web页面
2. 在页面内点击链接跳转到二级页面
3. 验证：
   - ✅ 二级页面能正常加载
   - ✅ 返回按钮能返回上一页
   - ✅ 多次返回后能关闭WebView

---

### 场景5：测试错误处理

**目的**：验证框架的健壮性

1. **测试无效命令**：
   ```javascript
   window.AndroidBridge.executeCommand(JSON.stringify({
       cmd: "nonexistentCommand",
       data: {}
   }));
   ```
   预期响应：
   ```json
   {
       "code": 0,
       "message": "Unknown command: nonexistentCommand"
   }
   ```

2. **测试无效JSON**：
   ```javascript
   window.AndroidBridge.executeCommand("invalid json");
   ```
   预期：返回错误响应

3. **测试缺少参数**：
   ```javascript
   window.AndroidBridge.executeCommand(JSON.stringify({
       cmd: "saveToken",
       data: {}  // 缺少token参数
   }));
   ```
   预期响应：
   ```json
   {
       "code": 0,
       "message": "Token is required"
   }
   ```

---

## 📊 验证清单

### 基础功能
- [ ] WebView能正常加载本地HTML
- [ ] WebView能正常加载远程URL
- [ ] 工具栏显示正确
- [ ] 返回按钮工作正常
- [ ] 加载指示器显示正常

### JavaScript接口
- [ ] `window.AndroidBridge` 存在
- [ ] `AndroidBridge.isReady()` 返回true
- [ ] `AndroidBridge.getInterfaceVersion()` 返回版本号
- [ ] `AndroidBridge.executeCommand()` 可以调用

### 命令功能
- [ ] saveToken命令成功执行
- [ ] Token正确保存到DataStore
- [ ] getDeviceInfo命令成功执行
- [ ] 返回的设备信息正确

### 错误处理
- [ ] 无效命令返回错误
- [ ] 缺少参数返回错误
- [ ] 错误信息清晰明了

### 日志
- [ ] Logcat中有详细日志
- [ ] Web控制台有日志输出
- [ ] 日志信息完整准确

---

## 🔧 调试技巧

### 1. 查看Android日志

```bash
# 过滤WebView相关日志
adb logcat | grep -i "webview"

# 过滤命令相关日志
adb logcat | grep -i "收到Web命令\|解析命令成功\|命令执行完成"
```

### 2. Chrome远程调试

1. 在PC端Chrome浏览器打开：`chrome://inspect`
2. 找到你的设备和WebView页面
3. 点击"inspect"打开DevTools
4. 可以查看Console、Network等信息

### 3. Web端调试代码

在HTML中添加：

```javascript
// 输出详细信息
console.log("AndroidBridge:", window.AndroidBridge);
console.log("isReady:", window.AndroidBridge?.isReady());
console.log("version:", window.AndroidBridge?.getInterfaceVersion());

// 测试命令
function testCommand() {
    const command = {
        cmd: "getDeviceInfo",
        data: {}
    };
    console.log("发送命令:", command);
    window.AndroidBridge.executeCommand(JSON.stringify(command));
}

// 监听响应
window.onNativeResponse = function(response) {
    console.log("收到响应:", response);
    console.table(response.data);
};
```

### 4. 使用测试HTML的日志功能

`test_webview.html` 提供了完整的日志系统：
- 所有命令调用都有时间戳
- 成功/失败用不同颜色标识
- 可以查看完整的JSON响应
- 支持清空日志

---

## ⚠️ 常见问题

### 1. AndroidBridge不可用

**现象**：页面显示"AndroidBridge不可用"

**原因**：
- WebView配置错误
- JavaScript未启用
- 接口未正确添加

**解决**：
- 检查 `WebViewConfig` 的 `enableJavaScript` 是否为true
- 确认 `UniversalWebViewScreen` 正确初始化

### 2. 命令无响应

**现象**：调用命令后没有任何反应

**原因**：
- 命令名称错误
- CommandHandler未注册该命令
- 命令执行异常

**解决**：
- 检查 Logcat 日志
- 确认命令名称正确（区分大小写）
- 确认 CommandHandler 已注册该命令

### 3. Token保存失败

**现象**：saveToken返回失败

**原因**：
- UserDataManager未正确注入
- DataStore初始化失败
- 参数格式错误

**解决**：
- 检查 Hilt 依赖注入配置
- 查看详细错误信息
- 验证传递的参数格式

---

## 📈 性能测试

### 测试命令执行速度

在Web端添加：

```javascript
function testPerformance() {
    const start = performance.now();
    
    window.AndroidBridge.executeCommand(JSON.stringify({
        cmd: "getDeviceInfo",
        data: {}
    }));
    
    window.onNativeResponse = function(response) {
        const end = performance.now();
        console.log(`命令执行时间: ${end - start}ms`);
    };
}
```

**预期性能**：
- 命令执行时间 < 100ms
- 页面加载时间 < 2s

---

## ✅ 测试完成标准

完成以下所有测试即可认为框架工作正常：

1. ✅ 本地HTML测试页面正常显示
2. ✅ AndroidBridge接口检测通过
3. ✅ saveToken命令成功执行并保存
4. ✅ getDeviceInfo命令返回正确数据
5. ✅ 真实Web页面能正常加载
6. ✅ 二级页面导航正常
7. ✅ 错误处理正确
8. ✅ 日志输出完整

---

## 🎓 下一步

测试通过后，可以：

1. **集成到实际页面** - 在设置或登录页面使用框架
2. **添加新命令** - 实现更多业务功能
3. **与Web团队对接** - 同步测试结果
4. **性能优化** - 根据测试结果优化

---

## 📞 帮助

遇到问题？

1. 查看 `README.md` - 框架使用文档
2. 查看 `WEB_INTEGRATION_GUIDE.md` - Web端集成指南
3. 检查 Logcat 日志
4. 使用Chrome远程调试

---

**测试愉快！** 🎉

