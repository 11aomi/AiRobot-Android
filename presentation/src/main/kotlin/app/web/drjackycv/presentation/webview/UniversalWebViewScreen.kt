package app.web.drjackycv.presentation.webview

import android.annotation.SuppressLint
import android.webkit.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.CoroutineScope
import timber.log.Timber

/**
 * 通用WebView屏幕组件
 * 
 * 这是一个可复用的WebView组件，支持：
 * - 加载任意URL
 * - 自定义配置
 * - 统一的JavaScript接口
 * - 加载状态和错误处理
 * 
 * 使用示例：
 * ```kotlin
 * val config = WebViewConfig(
 *     url = "https://example.com",
 *     title = "示例页面",
 *     allowedDomains = listOf("example.com")
 * )
 * 
 * UniversalWebViewScreen(
 *     config = config,
 *     commandHandler = commandHandler,
 *     onBackClick = { navController.popBackStack() }
 * )
 * ```
 * 
 * @param config WebView配置
 * @param commandHandler 命令处理器
 * @param onBackClick 返回按钮点击回调
 * @param modifier Modifier
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UniversalWebViewScreen(
    config: WebViewConfig,
    commandHandler: WebViewCommandHandler,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var currentUrl by remember { mutableStateOf(config.url) }
    var canGoBack by remember { mutableStateOf(false) }
    
    // WebView实例（保持引用）
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        // 顶部工具栏
        if (config.showToolbar) {
            TopAppBar(
                title = { Text(config.title) },
                navigationIcon = {
                    if (config.showBackButton) {
                        IconButton(onClick = {
                            // 如果WebView可以返回，则返回上一页
                            if (canGoBack && webViewInstance != null) {
                                webViewInstance?.goBack()
                            } else {
                                // 否则关闭WebView
                                onBackClick()
                            }
                        }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                        }
                    }
                }
            )
        }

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
                        // 1. 基础配置
                        setupWebView(config)
                        
                        // 2. 设置WebView的初始缩放
                        setInitialScale(100)
                        
                        // 3. 设置WebViewClient
                        webViewClient = UniversalWebViewClient(
                            config = config,
                            onPageStarted = {
                                isLoading = true
                                errorMessage = null
                            },
                            onPageFinished = { url ->
                                isLoading = false
                                currentUrl = url
                                canGoBack = this.canGoBack()
                            },
                            onError = { error ->
                                errorMessage = "页面加载失败: $error"
                                isLoading = false
                            }
                        )
                        
                        // 4. 添加JavaScript接口
                        addJavascriptInterface(
                            UniversalJSInterface(
                                commandHandler = commandHandler,
                                webView = this,
                                scope = scope
                            ),
                            "AndroidBridge"  // Web端通过 window.AndroidBridge 调用
                        )
                        
                        // 5. 加载URL
                        loadUrl(config.url)
                        
                        // 保存WebView实例
                        webViewInstance = this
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
    
    // 组件销毁时清理WebView
    DisposableEffect(Unit) {
        onDispose {
            webViewInstance?.apply {
                stopLoading()
                destroy()
            }
            webViewInstance = null
        }
    }
}

/**
 * 配置WebView
 */
@SuppressLint("SetJavaScriptEnabled")
private fun WebView.setupWebView(config: WebViewConfig) {
    settings.apply {
        // JavaScript
        javaScriptEnabled = config.enableJavaScript
        javaScriptCanOpenWindowsAutomatically = true
        
        // 存储
        domStorageEnabled = config.enableDomStorage
        databaseEnabled = true
        
        // 缓存
        cacheMode = WebSettings.LOAD_DEFAULT
        
        // 内容模式
        mixedContentMode = config.mixedContentMode
        
        // 视口和缩放
        useWideViewPort = true
        loadWithOverviewMode = true
        setSupportZoom(config.enableZoom)
        builtInZoomControls = config.enableZoom
        displayZoomControls = false
        
        // 媒体和图片
        setLoadsImagesAutomatically(true)
        setBlockNetworkImage(false)
        setBlockNetworkLoads(false)
        mediaPlaybackRequiresUserGesture = false
        
        // User-Agent
        userAgentString = config.customUserAgent 
            ?: (userAgentString + " AiRobot-Android")
        
        // 其他
        setGeolocationEnabled(true)
        setSupportMultipleWindows(false)
    }
    
    // 启用硬件加速
    setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
    
    // 设置WebView的布局参数
    layoutParams = android.view.ViewGroup.LayoutParams(
        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
        android.view.ViewGroup.LayoutParams.MATCH_PARENT
    )
}

/**
 * 通用WebViewClient
 */
private class UniversalWebViewClient(
    private val config: WebViewConfig,
    private val onPageStarted: () -> Unit,
    private val onPageFinished: (String) -> Unit,
    private val onError: (String) -> Unit
) : WebViewClient() {

    override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
        super.onPageStarted(view, url, favicon)
        Timber.d("WebView开始加载: $url")
        onPageStarted()
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        Timber.d("WebView加载完成: $url")
        
        // 注入CSS来修复显示问题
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
                
                console.log('AiRobot WebView已就绪，CSS修复已完成');
                
                // 检查接口是否可用
                if (window.AndroidBridge && window.AndroidBridge.isReady()) {
                    console.log('AndroidBridge接口已就绪');
                    console.log('接口版本: ' + window.AndroidBridge.getInterfaceVersion());
                }
            })();
        """.trimIndent(), null)
        
        // 等待页面完全渲染
        view?.postDelayed({
            url?.let { onPageFinished(it) }
        }, 1000)
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?
    ) {
        super.onReceivedError(view, request, error)
        val errorMsg = error?.description?.toString() ?: "未知错误"
        Timber.e("WebView加载错误: $errorMsg, url=${request?.url}")
        onError(errorMsg)
    }

    override fun onReceivedHttpError(
        view: WebView?,
        request: WebResourceRequest?,
        errorResponse: WebResourceResponse?
    ) {
        super.onReceivedHttpError(view, request, errorResponse)
        Timber.e("WebView HTTP错误: ${errorResponse?.statusCode}, url=${request?.url}")
    }

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val url = request?.url?.toString() ?: return false
        
        // 检查域名白名单
        if (!config.isUrlAllowed(url)) {
            Timber.w("URL不在允许列表中: $url")
            return true  // 拦截
        }
        
        // 允许在WebView内导航
        return false
    }

    override fun onScaleChanged(view: WebView?, oldScale: Float, newScale: Float) {
        super.onScaleChanged(view, oldScale, newScale)
        Timber.d("WebView缩放变化: $oldScale -> $newScale")
    }
}

