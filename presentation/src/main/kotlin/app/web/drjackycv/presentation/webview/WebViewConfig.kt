package app.web.drjackycv.presentation.webview

/**
 * WebView配置类
 * 
 * 用于配置通用WebView组件的行为和显示
 * 
 * @property url 初始加载的URL
 * @property title 页面标题（显示在工具栏）
 * @property allowedDomains 允许访问的域名列表（安全控制），为空表示不限制
 * @property enableJavaScript 是否启用JavaScript，默认true
 * @property showToolbar 是否显示顶部工具栏，默认true
 * @property showBackButton 是否显示返回按钮，默认true
 * @property customUserAgent 自定义User-Agent，null表示使用默认
 * @property enableDomStorage 是否启用DOM存储，默认true
 * @property enableZoom 是否允许缩放，默认true
 * @property mixedContentMode 混合内容模式，默认允许
 */
data class WebViewConfig(
    val url: String,
    val title: String = "WebView",
    val allowedDomains: List<String> = emptyList(),
    val enableJavaScript: Boolean = true,
    val showToolbar: Boolean = true,
    val showBackButton: Boolean = true,
    val customUserAgent: String? = null,
    val enableDomStorage: Boolean = true,
    val enableZoom: Boolean = true,
    val mixedContentMode: Int = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
) {
    /**
     * 检查URL是否在允许的域名列表中
     */
    fun isUrlAllowed(url: String): Boolean {
        if (allowedDomains.isEmpty()) return true
        return allowedDomains.any { domain ->
            url.contains(domain, ignoreCase = true)
        }
    }
}

