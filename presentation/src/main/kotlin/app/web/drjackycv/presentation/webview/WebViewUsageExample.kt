package app.web.drjackycv.presentation.webview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import app.web.drjackycv.presentation.auth.UserDataManager
import app.web.drjackycv.presentation.webview.commands.GetDeviceInfoExecutor
import app.web.drjackycv.presentation.webview.commands.SaveTokenExecutor

/**
 * UniversalWebView框架使用示例
 * 
 * 展示如何使用通用WebView框架加载不同的页面
 */

/**
 * 示例1：加载登录页面
 */
@Composable
fun LoginWebViewExample(
    userDataManager: UserDataManager,
    onBackClick: () -> Unit
) {
    // 1. 构建命令处理器
    val commandHandler = remember {
        CommandHandlerBuilder()
            .register("saveToken", SaveTokenExecutor(userDataManager))
            .build()
    }
    
    // 2. 使用预定义配置
    UniversalWebViewScreen(
        config = WebViewConfigs.login(),
        commandHandler = commandHandler,
        onBackClick = onBackClick
    )
}

/**
 * 示例2：加载个人资料页面
 */
@Composable
fun ProfileWebViewExample(
    userDataManager: UserDataManager,
    getDeviceInfoExecutor: GetDeviceInfoExecutor,
    onBackClick: () -> Unit
) {
    // 支持多个命令
    val commandHandler = remember {
        CommandHandlerBuilder()
            .register("saveToken", SaveTokenExecutor(userDataManager))
            .register("getDeviceInfo", getDeviceInfoExecutor)
            .build()
    }
    
    UniversalWebViewScreen(
        config = WebViewConfigs.profile(),
        commandHandler = commandHandler,
        onBackClick = onBackClick
    )
}

/**
 * 示例3：加载自定义URL
 */
@Composable
fun CustomUrlWebViewExample(
    url: String,
    title: String,
    commandHandler: WebViewCommandHandler,
    onBackClick: () -> Unit
) {
    // 自定义配置
    val config = WebViewConfig(
        url = url,
        title = title,
        allowedDomains = listOf("robottest.huakefuture.com"),
        showToolbar = true,
        showBackButton = true,
        enableZoom = true
    )
    
    UniversalWebViewScreen(
        config = config,
        commandHandler = commandHandler,
        onBackClick = onBackClick
    )
}

/**
 * 示例4：最简单的使用方式
 */
@Composable
fun SimpleWebViewExample(
    userDataManager: UserDataManager,
    getDeviceInfoExecutor: GetDeviceInfoExecutor,
    onBackClick: () -> Unit
) {
    // 创建通用命令处理器（包含所有基础命令）
    val commandHandler = remember {
        createDefaultCommandHandler(userDataManager, getDeviceInfoExecutor)
    }
    
    // 直接使用
    UniversalWebViewScreen(
        config = WebViewConfigs.login(),
        commandHandler = commandHandler,
        onBackClick = onBackClick
    )
}

/**
 * 创建默认的命令处理器（包含所有基础命令）
 * 
 * 注意：GetDeviceInfoExecutor需要通过Hilt注入，不要手动创建实例
 */
fun createDefaultCommandHandler(
    userDataManager: UserDataManager,
    getDeviceInfoExecutor: GetDeviceInfoExecutor
): WebViewCommandHandler {
    return CommandHandlerBuilder()
        .register("saveToken", SaveTokenExecutor(userDataManager))
        .register("getDeviceInfo", getDeviceInfoExecutor)
        // 未来可以继续添加更多命令
        // 查看 AllCommandsExample.kt 了解所有可用命令
        .build()
}

/**
 * 示例5：使用所有命令（完整版）
 * 
 * 查看 commands/AllCommandsExample.kt 了解如何注册所有命令
 */

