# 用户认证模块 (User Authentication Module)

## 概述
基于WebView实现的用户认证模块，集成现有Web登录页面，支持登录、注册和用户信息管理。

## 架构组件

### 1. 核心组件

#### WebViewLoginScreen
- WebView登录界面
- JavaScript接口交互
- 登录/注册回调处理

#### AuthViewModel
- 认证状态管理
- 用户数据处理
- 错误处理

#### UserDataManager
- 本地数据存储
- DataStore集成
- 用户信息CRUD操作

### 2. 数据模型

#### User
```kotlin
data class User(
    val id: String,
    val username: String,
    val email: String,
    val avatar: String? = null,
    val token: String? = null,
    val refreshToken: String? = null,
    val loginTime: Long = System.currentTimeMillis()
)
```

#### AuthState
```kotlin
sealed class AuthState {
    object Loading : AuthState()
    data class Authenticated(val user: User) : AuthState()
    object Unauthenticated : AuthState()
    data class Error(val message: String) : AuthState()
}
```

## 使用方式

### 1. 在设置页面集成登录卡片

```kotlin
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    
    Column {
        // 用户认证卡片
        UserAuthCard(
            authViewModel = authViewModel,
            onLoginClick = {
                navController.navigate(AuthRoute.WEBVIEW_LOGIN)
            }
        )
        
        // 其他设置项...
    }
}
```

### 2. 添加WebView登录页面到导航

```kotlin
// 在MainPageNav.kt中添加
composable(AuthRoute.WEBVIEW_LOGIN) {
    WebViewLoginScreen(
        onLoginSuccess = { user ->
            authViewModel.handleLoginSuccess(user)
            navController.popBackStack()
        },
        onLoginError = { error ->
            authViewModel.handleLoginError(error)
        },
        onBackClick = {
            navController.popBackStack()
        }
    )
}
```

### 3. 观察登录状态

```kotlin
@Composable
fun MyScreen(authViewModel: AuthViewModel = hiltViewModel()) {
    val authState by authViewModel.authState.collectAsStateWithLifecycle()
    
    when (authState) {
        is AuthState.Authenticated -> {
            val user = (authState as AuthState.Authenticated).user
            Text("欢迎, ${user.username}!")
        }
        is AuthState.Unauthenticated -> {
            Text("请登录")
        }
        // ...
    }
}
```

## JavaScript接口

### Web端调用示例

```javascript
// 登录成功时调用
function onLoginSuccess(userData) {
    const userJson = JSON.stringify({
        id: userData.id,
        username: userData.username,
        email: userData.email,
        avatar: userData.avatar,
        token: userData.token,
        refreshToken: userData.refreshToken
    });
    
    // 调用Android接口
    AndroidAuth.onLoginSuccess(userJson);
}

// 注册成功时调用
function onRegisterSuccess(userData) {
    const userJson = JSON.stringify(userData);
    AndroidAuth.onRegisterSuccess(userJson);
}

// 错误处理
function onLoginError(errorMessage) {
    AndroidAuth.onLoginError(errorMessage);
}
```

### Android端接口

```kotlin
class AuthJSInterface {
    @JavascriptInterface
    fun onLoginSuccess(userJson: String) {
        // 处理登录成功
    }
    
    @JavascriptInterface
    fun onRegisterSuccess(userJson: String) {
        // 处理注册成功
    }
    
    @JavascriptInterface
    fun onLoginError(errorMessage: String) {
        // 处理错误
    }
}
```

## 本地存储

### 存储字段
- `USER_ID`: 用户ID
- `USER_NAME`: 用户名
- `USER_EMAIL`: 邮箱
- `USER_AVATAR_URL`: 头像URL
- `USER_TOKEN`: 访问token
- `USER_REFRESH_TOKEN`: 刷新token
- `USER_LOGIN_TIME`: 登录时间
- `IS_USER_LOGGED_IN`: 登录状态

### 数据访问
```kotlin
// 保存用户数据
userDataManager.saveUserData(user)

// 获取用户数据
val user = userDataManager.getUserData()

// 清除用户数据
userDataManager.clearUserData()

// 检查登录状态
val isLoggedIn = userDataManager.isUserLoggedIn()
```

## WebView配置

### 必需设置
```kotlin
settings.apply {
    javaScriptEnabled = true          // 启用JavaScript
    domStorageEnabled = true           // 启用DOM存储
    databaseEnabled = true             // 启用数据库
    mixedContentMode = MIXED_CONTENT_ALWAYS_ALLOW
}
```

### 安全考虑
- 仅信任指定域名的网页
- 使用HTTPS加载页面
- Token加密存储（可扩展）
- 定期刷新token

## ProGuard配置

```proguard
# WebView JavaScript接口
-keepclassmembers class app.web.drjackycv.presentation.auth.AuthJSInterface {
    public *;
}

# 用户数据模型
-keep class app.web.drjackycv.presentation.auth.User { *; }
```

## 扩展功能

### 1. Token刷新机制
```kotlin
suspend fun refreshTokenIfNeeded() {
    val token = userDataManager.getUserToken()
    val refreshToken = userDataManager.getUserRefreshToken()
    
    if (isTokenExpired(token)) {
        val newToken = refreshTokenFromServer(refreshToken)
        userDataManager.updateUserToken(newToken)
    }
}
```

### 2. 自动登录
```kotlin
init {
    viewModelScope.launch {
        val savedUser = userDataManager.getUserData()
        if (savedUser != null && isTokenValid(savedUser.token)) {
            _authState.value = AuthState.Authenticated(savedUser)
        }
    }
}
```

### 3. 多账户支持
可扩展支持多账户切换和管理。

## 测试

### 单元测试示例
```kotlin
@Test
fun testLoginSuccess() = runTest {
    val user = User(
        id = "123",
        username = "testuser",
        email = "test@example.com"
    )
    
    viewModel.handleLoginSuccess(user)
    
    assertEquals(AuthState.Authenticated(user), viewModel.authState.value)
}
```

## 故障排查

### 常见问题

1. **WebView页面加载失败**
   - 检查网络连接
   - 验证URL是否正确
   - 查看WebView控制台日志

2. **JavaScript接口调用失败**
   - 确认JavaScriptEnabled已启用
   - 检查接口方法签名
   - 验证@JavascriptInterface注解

3. **数据存储失败**
   - 检查DataStore权限
   - 验证数据格式
   - 查看日志错误信息

## 依赖项

```kotlin
// 必需依赖
implementation("androidx.datastore:datastore-preferences:1.0.0")
implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.5.0")
implementation("io.coil-kt:coil-compose:2.4.0") // 头像加载

// Hilt依赖注入
implementation("com.google.dagger:hilt-android:2.48")
kapt("com.google.dagger:hilt-compiler:2.48")
```

## 未来规划

- [ ] 支持生物识别登录
- [ ] 添加第三方登录（微信、QQ等）
- [ ] 实现账户同步功能
- [ ] 添加登录历史记录
- [ ] 支持离线模式
