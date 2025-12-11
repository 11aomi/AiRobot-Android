package app.web.drjackycv.presentation.auth

import android.annotation.SuppressLint
import android.webkit.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.web.drjackycv.presentation.mainpage.MainPageEntryPoint
import app.web.drjackycv.presentation.webview.CommandHandlerBuilder
import app.web.drjackycv.presentation.webview.UniversalJSInterface
import app.web.drjackycv.presentation.webview.commands.GetDeviceInfoExecutor
import app.web.drjackycv.presentation.webview.commands.GetTokenExecutor
import app.web.drjackycv.presentation.webview.commands.SaveTokenExecutor
import app.web.drjackycv.presentation.webview.commands.ValidateTokenExecutor
import dagger.hilt.android.EntryPointAccessors
import timber.log.Timber
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * 用户数据模型
 */
@Serializable
data class User(
    val id: String,
    val username: String,
    val email: String,
    val avatar: String? = null,
    val token: String? = null,
    val refreshToken: String? = null,
    val loginTime: Long = System.currentTimeMillis(),
    val tokenExpireTime: Long? = null  // JWT token 的过期时间（Unix 时间戳，秒），如果 token 不是 JWT 或没有 exp 字段则为 null
)

/**
 * 认证状态
 */
sealed class AuthState {
    object Loading : AuthState()
    data class Authenticated(val user: User) : AuthState()
    object Unauthenticated : AuthState()
    data class Error(val message: String) : AuthState()
}

/**
 * WebView登录屏幕
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebViewLoginScreen(
    onLoginSuccess: (User) -> Unit,
    onLoginError: (String) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // 通过 Hilt EntryPoint 获取 UserDataManager，用于 AndroidBridge 命令执行器
    val entryPoint = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            MainPageEntryPoint::class.java
        )
    }
    val userDataManager = remember { entryPoint.userDataManager() }
    val getDeviceInfoExecutor = remember { GetDeviceInfoExecutor(context) }

    // 为登录页构建精简版命令处理器：主要负责 saveToken / getToken / validateToken 等
    val commandHandler = remember(userDataManager) {
        CommandHandlerBuilder()
            .register("saveToken", SaveTokenExecutor(userDataManager))
            .register("getToken", GetTokenExecutor(userDataManager))
            .register("validateToken", ValidateTokenExecutor(userDataManager))
            .register("getDeviceInfo", getDeviceInfoExecutor)
            .build()
    }

    // 监听登录状态变化：当通过 AndroidBridge.saveToken 保存成功后，自动触发 onLoginSuccess
    var previousLoginState by remember { mutableStateOf<Boolean?>(null) }
    var hasTriggeredLoginSuccess by remember { mutableStateOf(false) } // 防止重复触发
    
    LaunchedEffect(userDataManager) {
        userDataManager.observeLoginState()
            .onEach { isLoggedIn ->
                Timber.d("🔵 WebViewLoginScreen: 登录状态变化: $isLoggedIn (之前: $previousLoginState, 已触发: $hasTriggeredLoginSuccess)")
                
                // 当状态从 false/null 变为 true 时，说明刚登录成功（通过 AndroidBridge）
                if (isLoggedIn && previousLoginState != true && !hasTriggeredLoginSuccess) {
                    Timber.d("🔵 WebViewLoginScreen: 检测到登录成功（通过 AndroidBridge），准备触发 onLoginSuccess")
                    try {
                        // 等待一小段时间，确保数据已完全保存
                        kotlinx.coroutines.delay(100)
                        
                        // 获取保存的用户数据
                        val user = userDataManager.getUserData()
                        if (user != null) {
                            Timber.d("🔵 WebViewLoginScreen: 获取到用户数据，触发 onLoginSuccess: ${user.username}")
                            hasTriggeredLoginSuccess = true // 标记已触发，防止重复
                            onLoginSuccess(user)
                        } else {
                            Timber.w("🔵 WebViewLoginScreen: 登录状态为 true，但无法获取用户数据，等待重试...")
                            // 如果获取失败，等待一段时间后重试
                            kotlinx.coroutines.delay(500)
                            val retryUser = userDataManager.getUserData()
                            if (retryUser != null) {
                                Timber.d("🔵 WebViewLoginScreen: 重试成功，获取到用户数据，触发 onLoginSuccess: ${retryUser.username}")
                                hasTriggeredLoginSuccess = true
                                onLoginSuccess(retryUser)
                            } else {
                                Timber.e("🔵 WebViewLoginScreen: 重试后仍无法获取用户数据")
                                onLoginError("获取用户数据失败，请重试登录")
                            }
                        }
                    } catch (e: Exception) {
                        Timber.e(e, "🔵 WebViewLoginScreen: 获取用户数据失败")
                        onLoginError("获取用户数据失败: ${e.message}")
                    }
                }
                previousLoginState = isLoggedIn
            }
            .launchIn(this)
    }

    Column(modifier = modifier.fillMaxSize()) {
        // 顶部工具栏
        TopAppBar(
            title = { Text("用户登录") },
            navigationIcon = {
                IconButton(onClick = onBackClick) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                }
            }
        )

        // 错误信息显示
        errorMessage?.let { message ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        // WebView容器
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { context ->
                    WebView(context).apply {
                        setupWebView()
                        webViewClient = AuthWebViewClient(
                            onPageFinished = { finishedWebView, _ ->
                                isLoading = false
                                finishedWebView?.let { injectLoginBridge(it) }
                            },
                            onError = { error ->
                                errorMessage = "页面加载失败: $error"
                                isLoading = false
                            }
                        )

                        // 登录相关回调接口，既暴露为 AndroidAuth，也暴露为 Android（兼容常见示例）
                        val authJsInterface = AuthJSInterface(
                                onLoginSuccess = { userJson ->
                                    try {
                                        // 解析用户数据
                                        val user = Json.decodeFromString<User>(userJson)
                                        // 确保记录当前登录时间（每次登录都更新）
                                        val userWithLoginTime = user.copy(
                                            loginTime = System.currentTimeMillis()
                                        )
                                        Timber.d("登录成功，记录登录时间: ${userWithLoginTime.loginTime}")
                                        onLoginSuccess(userWithLoginTime)
                                    } catch (e: Exception) {
                                        Timber.e(e, "解析用户数据失败")
                                        onLoginError("用户数据解析失败")
                                    }
                                },
                                onLoginError = onLoginError
                            )

                        // 1) 原有接口：供自动桥接脚本与部分页面直接调用
                        addJavascriptInterface(
                            authJsInterface,
                            "AndroidAuth"
                        )

                        // 2) window.Android.onLoginSuccess(...)
                        addJavascriptInterface(
                            authJsInterface,
                            "Android"
                        )

                        // 3) 通用命令式桥接(默认)：window.AndroidBridge.executeCommand(JSON.stringify({ cmd, data }))
                        addJavascriptInterface(
                            UniversalJSInterface(
                                commandHandler = commandHandler,
                                webView = this,
                                scope = scope
                            ),
                            "AndroidBridge"
                        )
                        
                        // 设置WebView的初始缩放
                        setInitialScale(100)
                        
                        // 加载页面
                        loadUrl("https://robottest.huakefuture.com/#/login")
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(0.dp)
            )

            // 加载指示器
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .align(Alignment.Center),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

/**
 * WebView配置
 */
@SuppressLint("SetJavaScriptEnabled")
private fun WebView.setupWebView() {
    settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        databaseEnabled = true
        cacheMode = WebSettings.LOAD_DEFAULT
        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        useWideViewPort = true
        loadWithOverviewMode = true
        setSupportZoom(true)
        builtInZoomControls = true
        displayZoomControls = false
        
        // 添加更多WebView设置以改善显示
        setGeolocationEnabled(true)
        setJavaScriptCanOpenWindowsAutomatically(true)
        setSupportMultipleWindows(false)
        setLoadsImagesAutomatically(true)
        setBlockNetworkImage(false)
        setBlockNetworkLoads(false)
        
        // 设置用户代理以确保兼容性
        userAgentString = userAgentString + " AiRobot-Android"
        
        // 启用硬件加速
        setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
    }
    
    // 设置WebView的布局参数
    layoutParams = android.view.ViewGroup.LayoutParams(
        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
        android.view.ViewGroup.LayoutParams.MATCH_PARENT
    )
    
    // 启用硬件加速
    setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
}

/**
 * 注入登录桥接脚本（简化版）
 * 
 * 由于实际登录走的是 AndroidBridge.executeCommand 路径，这里只保留必要的统一入口和调试支持
 */
private fun injectLoginBridge(webView: WebView) {
    // 注入 androidFunction(paramJson) 统一入口
    val androidFunctionScript = """
        (function() {
            if (window.__AiRobotBridgeInstalled) {
                console.log('AiRobot bridge already installed');
                return;
            }
            window.__AiRobotBridgeInstalled = true;
            
            // 统一入口：androidFunction(paramJson)
            window.androidFunction = function(paramJson) {
                try {
                    console.log('🔵 androidFunction called:', paramJson);
                    var obj = (typeof paramJson === 'string') ? JSON.parse(paramJson) : (paramJson || {});
                    
                    // 优先使用 AndroidBridge 命令式接口（当前实际使用的路径）
                    if (window.AndroidBridge && window.AndroidBridge.executeCommand) {
                        console.log('🔵 androidFunction: routing to AndroidBridge.executeCommand');
                        window.AndroidBridge.executeCommand(JSON.stringify(obj));
                    } 
                    // 兼容 AndroidAuth 回调接口
                    else if (window.AndroidAuth && window.AndroidAuth.onLoginSuccess) {
                        console.log('🔵 androidFunction: routing to AndroidAuth.onLoginSuccess');
                        AndroidAuth.onLoginSuccess(JSON.stringify(obj));
                    } 
                    // 兼容 Android 简单回调接口
                    else if (window.Android && window.Android.onLoginSuccess) {
                        console.log('🔵 androidFunction: routing to Android.onLoginSuccess');
                        Android.onLoginSuccess(JSON.stringify(obj));
                    } 
                    else {
                        console.warn('⚠️ androidFunction: no native handler available');
                    }
                } catch (e) {
                    console.error('❌ androidFunction error:', e);
                }
            };
            
            // 调试：输出可用的桥接接口
            console.log('✅ AiRobot bridge installed. Available interfaces:');
            console.log('  - androidFunction(paramJson):', typeof window.androidFunction);
            console.log('  - AndroidBridge:', typeof window.AndroidBridge);
            console.log('  - AndroidAuth:', typeof window.AndroidAuth);
            console.log('  - Android:', typeof window.Android);
        })();
    """.trimIndent()

    webView.evaluateJavascript(androidFunctionScript) {
        Timber.d("✅ 已注入登录桥接脚本（简化版）")
    }
}

/**
 * WebView客户端
 */
private class AuthWebViewClient(
    private val onPageFinished: (WebView?, String?) -> Unit,
    private val onError: (String) -> Unit
) : WebViewClient() {

    override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
        super.onPageStarted(view, url, favicon)
        Timber.d("WebView开始加载页面: $url")
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        Timber.d("WebView页面加载完成: $url")
        
        // 注入CSS来修复可能的显示问题
        view?.evaluateJavascript("""
            (function() {
                // 确保页面完全显示
                document.body.style.overflow = 'auto';
                document.body.style.height = '100%';
                document.documentElement.style.height = '100%';
                
                // 修复可能的视口问题
                var viewport = document.querySelector('meta[name="viewport"]');
                if (!viewport) {
                    viewport = document.createElement('meta');
                    viewport.name = 'viewport';
                    document.head.appendChild(viewport);
                }
                viewport.content = 'width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no';
                
                // 确保所有元素可见
                var allElements = document.querySelectorAll('*');
                for (var i = 0; i < allElements.length; i++) {
                    var element = allElements[i];
                    if (element.style.display === 'none' && element.offsetHeight === 0) {
                        element.style.display = 'block';
                    }
                }
                
                console.log('WebView CSS injection completed');
            })();
        """.trimIndent(), null)
        
        // 等待页面完全渲染
        view?.postDelayed({
            onPageFinished(view, url)
        }, 1000)
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?
    ) {
        super.onReceivedError(view, request, error)
        val errorMsg = error?.description?.toString() ?: "未知错误"
        onError(errorMsg)
        Timber.e("WebView加载错误: $errorMsg")
    }

    override fun onReceivedHttpError(
        view: WebView?,
        request: WebResourceRequest?,
        errorResponse: android.webkit.WebResourceResponse?
    ) {
        super.onReceivedHttpError(view, request, errorResponse)
        Timber.e("WebView HTTP错误: ${errorResponse?.statusCode} - ${errorResponse?.reasonPhrase}")
    }

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        // 允许在WebView内导航
        return false
    }

    override fun onScaleChanged(view: WebView?, oldScale: Float, newScale: Float) {
        super.onScaleChanged(view, oldScale, newScale)
        Timber.d("WebView缩放变化: $oldScale -> $newScale")
    }
}

/**
 * JavaScript接口
 */
private class AuthJSInterface(
    private val onLoginSuccess: (String) -> Unit,
    private val onLoginError: (String) -> Unit
) {

    @JavascriptInterface
    fun onLoginSuccess(userJson: String) {
        Timber.d("收到登录成功回调: $userJson")
        onLoginSuccess(userJson)
    }

    @JavascriptInterface
    fun onRegisterSuccess(userJson: String) {
        Timber.d("收到注册成功回调: $userJson")
        onLoginSuccess(userJson)
    }

    @JavascriptInterface
    fun onLoginError(errorMessage: String) {
        Timber.e("收到登录错误回调: $errorMessage")
        onLoginError(errorMessage)
    }

    @JavascriptInterface
    fun onRegisterError(errorMessage: String) {
        Timber.e("收到注册错误回调: $errorMessage")
        onLoginError(errorMessage)
    }
}

/**
 * 预览组件
 */
@androidx.compose.ui.tooling.preview.Preview
@Composable
private fun WebViewLoginScreenPreview() {
    MaterialTheme {
        WebViewLoginScreen(
            onLoginSuccess = { user ->
                Timber.d("登录成功: ${user.username}")
            },
            onLoginError = { error ->
                Timber.e("登录失败: $error")
            },
            onBackClick = {
                Timber.d("返回")
            }
        )
    }
}
