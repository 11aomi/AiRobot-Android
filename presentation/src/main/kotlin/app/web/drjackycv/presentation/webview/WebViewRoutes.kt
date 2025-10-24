package app.web.drjackycv.presentation.webview

/**
 * WebView路由配置
 * 
 * 集中管理所有WebView页面的URL
 */
object WebViewRoutes {
    
    /**
     * 基础URL
     */
    private const val BASE_URL = "https://robottest.huakefuture.com"
    
    /**
     * 认证相关页面
     */
    object Auth {
        const val LOGIN = "$BASE_URL/#/login"
        const val REGISTER = "$BASE_URL/#/register"
        const val FORGOT_PASSWORD = "$BASE_URL/#/forgot-password"
    }
    
    /**
     * 用户相关页面
     */
    object User {
        const val PROFILE = "$BASE_URL/#/profile"
        const val SETTINGS = "$BASE_URL/#/settings"
        const val ACCOUNT = "$BASE_URL/#/account"
    }
    
    /**
     * 其他页面（可扩展）
     */
    object Other {
        const val ABOUT = "$BASE_URL/#/about"
        const val HELP = "$BASE_URL/#/help"
        const val TERMS = "$BASE_URL/#/terms"
        const val PRIVACY = "$BASE_URL/#/privacy"
    }
    
    /**
     * 获取允许的域名列表
     */
    fun getAllowedDomains(): List<String> {
        return listOf("robottest.huakefuture.com")
    }
}

/**
 * 预定义的WebView配置
 * 
 * 提供常用页面的配置
 */
object WebViewConfigs {
    
    /**
     * 登录页面配置
     */
    fun login(): WebViewConfig {
        return WebViewConfig(
            url = WebViewRoutes.Auth.LOGIN,
            title = "用户登录",
            allowedDomains = WebViewRoutes.getAllowedDomains(),
            showToolbar = true,
            showBackButton = true
        )
    }
    
    /**
     * 注册页面配置
     */
    fun register(): WebViewConfig {
        return WebViewConfig(
            url = WebViewRoutes.Auth.REGISTER,
            title = "用户注册",
            allowedDomains = WebViewRoutes.getAllowedDomains(),
            showToolbar = true,
            showBackButton = true
        )
    }
    
    /**
     * 个人资料页面配置
     */
    fun profile(): WebViewConfig {
        return WebViewConfig(
            url = WebViewRoutes.User.PROFILE,
            title = "个人资料",
            allowedDomains = WebViewRoutes.getAllowedDomains(),
            showToolbar = true,
            showBackButton = true
        )
    }
    
    /**
     * 设置页面配置
     */
    fun settings(): WebViewConfig {
        return WebViewConfig(
            url = WebViewRoutes.User.SETTINGS,
            title = "设置",
            allowedDomains = WebViewRoutes.getAllowedDomains(),
            showToolbar = true,
            showBackButton = true
        )
    }
    
    /**
     * 帮助页面配置
     */
    fun help(): WebViewConfig {
        return WebViewConfig(
            url = WebViewRoutes.Other.HELP,
            title = "帮助中心",
            allowedDomains = WebViewRoutes.getAllowedDomains(),
            showToolbar = true,
            showBackButton = true
        )
    }
    
    /**
     * 自定义URL配置
     */
    fun custom(url: String, title: String = "WebView"): WebViewConfig {
        return WebViewConfig(
            url = url,
            title = title,
            allowedDomains = WebViewRoutes.getAllowedDomains(),
            showToolbar = true,
            showBackButton = true
        )
    }
}

