package app.web.drjackycv.presentation.auth

/**
 * 认证相关的导航路由
 */
object AuthRoute {
    const val LOGIN = "auth/login"
    const val REGISTER = "auth/register"
    const val WEBVIEW_LOGIN = "auth/webview_login"
}

/**
 * 认证导航目的地
 */
sealed class AuthDestination(val route: String) {
    object Login : AuthDestination(AuthRoute.LOGIN)
    object Register : AuthDestination(AuthRoute.REGISTER)
    object WebViewLogin : AuthDestination(AuthRoute.WEBVIEW_LOGIN)
}
