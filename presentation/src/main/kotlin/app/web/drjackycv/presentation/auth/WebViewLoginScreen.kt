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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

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
    val loginTime: Long = System.currentTimeMillis()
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
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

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
                            onPageFinished = { isLoading = false },
                            onError = { error ->
                                errorMessage = "页面加载失败: $error"
                                isLoading = false
                            }
                        )
                        addJavascriptInterface(
                            AuthJSInterface(
                                onLoginSuccess = { userJson ->
                                    try {
                                        val user = Json.decodeFromString<User>(userJson)
                                        onLoginSuccess(user)
                                    } catch (e: Exception) {
                                        Timber.e(e, "解析用户数据失败")
                                        onLoginError("用户数据解析失败")
                                    }
                                },
                                onLoginError = onLoginError
                            ),
                            "AndroidAuth"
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
 * WebView客户端
 */
private class AuthWebViewClient(
    private val onPageFinished: () -> Unit,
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
            onPageFinished()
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
