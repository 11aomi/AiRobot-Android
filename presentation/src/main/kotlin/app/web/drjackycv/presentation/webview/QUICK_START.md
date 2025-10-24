# 🚀 5分钟快速测试

想立即测试新框架？按照以下步骤操作。

---

## 📦 方法1：最简单（在MainActivity中测试）

### 1. 打开 `MainActivity.kt`

找到 `setContent` 部分，临时替换为：

```kotlin
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                // 临时测试入口
                val userDataManager: UserDataManager = hiltViewModel()
                
                WebViewTestScreen(
                    userDataManager = userDataManager,
                    onBackClick = { finish() }
                )
            }
        }
    }
}
```

### 2. 运行应用

```bash
./gradlew :app:installDebug
```

### 3. 测试

应用启动后直接进入测试页面，点击"本地测试页面"即可开始测试。

### 4. 恢复代码

测试完成后记得恢复 `MainActivity.kt` 的原始代码。

---

## 📦 方法2：添加到Navigation

### 1. 修改 `MainPageNav.kt`

在文件中添加：

```kotlin
// 1. 添加路由定义
sealed class MainPageRoute(val route: String) {
    // ... 现有路由 ...
    object WebViewTest : MainPageRoute("webview_test")  // 新增
}

// 2. 在NavHost中添加composable
composable(MainPageRoute.WebViewTest.route) {
    val userDataManager: UserDataManager = hiltViewModel()
    
    WebViewTestScreen(
        userDataManager = userDataManager,
        onBackClick = { navController.popBackStack() }
    )
}
```

### 2. 添加导航入口

在 `SidebarScreen.kt` 或任意页面添加按钮：

```kotlin
Button(
    onClick = { navController.navigate(MainPageRoute.WebViewTest.route) }
) {
    Text("测试WebView")
}
```

### 3. 运行并导航到测试页面

---

## 📦 方法3：独立测试Activity（最干净）

### 1. 创建测试Activity

创建文件 `WebViewTestActivity.kt`：

```kotlin
package app.web.drjackycv.presentation.webview

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.hilt.navigation.compose.hiltViewModel
import app.web.drjackycv.presentation.auth.UserDataManager
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class WebViewTestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val userDataManager: UserDataManager = hiltViewModel()
                
                WebViewTestScreen(
                    userDataManager = userDataManager,
                    onBackClick = { finish() }
                )
            }
        }
    }
}
```

### 2. 在 `AndroidManifest.xml` 中注册

```xml
<activity
    android:name=".presentation.webview.WebViewTestActivity"
    android:exported="false" />
```

### 3. 通过ADB启动

```bash
adb shell am start -n com.yourpackage/.presentation.webview.WebViewTestActivity
```

或在代码中启动：

```kotlin
val intent = Intent(context, WebViewTestActivity::class.java)
context.startActivity(intent)
```

---

## 🎯 快速测试清单

启动测试页面后：

1. ✅ 查看页面顶部状态 → 应显示"AndroidBridge已就绪"
2. ✅ 点击"本地测试页面" → 加载测试HTML
3. ✅ 点击"保存Token" → 查看返回结果
4. ✅ 点击"获取设备信息" → 查看设备数据
5. ✅ 查看调用日志 → 确认命令执行

**全部通过 = 框架工作正常！** 🎉

---

## 🔍 查看日志

测试时打开Logcat查看详细日志：

```bash
# Android Studio Logcat
搜索: "WebView" 或 "收到Web命令"

# 或命令行
adb logcat | grep -i "webview\|收到Web命令"
```

---

## ❓ 常见问题

### Q: 页面显示"AndroidBridge不可用"？
**A**: 可能在浏览器中打开了，确保在Android应用中运行。

### Q: 点击按钮无反应？
**A**: 查看Logcat日志，检查是否有错误信息。

### Q: 找不到UserDataManager？
**A**: 确保项目正确配置了Hilt依赖注入。

---

## 🎓 下一步

测试通过后，查看：

- `TESTING_GUIDE.md` - 完整测试指南
- `README.md` - 框架使用文档
- `WEB_INTEGRATION_GUIDE.md` - Web端集成

---

**开始测试吧！** 🚀

