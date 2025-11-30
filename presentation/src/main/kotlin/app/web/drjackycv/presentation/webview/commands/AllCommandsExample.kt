package app.web.drjackycv.presentation.webview.commands

import android.content.Context
import app.web.drjackycv.presentation.auth.UserDataManager
import app.web.drjackycv.presentation.webview.CommandHandlerBuilder
import app.web.drjackycv.presentation.webview.NavigationManager
import app.web.drjackycv.presentation.webview.WebViewCommandHandler
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

// 导入所有Executor (虽然在同一个包，但显式导入以避免IDE警告)
import app.web.drjackycv.presentation.webview.commands.SaveTokenExecutor
import app.web.drjackycv.presentation.webview.commands.GetTokenExecutor
import app.web.drjackycv.presentation.webview.commands.GetDeviceInfoExecutor
import app.web.drjackycv.presentation.webview.commands.UpdateApkExecutor
import app.web.drjackycv.presentation.webview.commands.ShowControlExecutor
import app.web.drjackycv.presentation.webview.commands.SwitchModeExecutor
import app.web.drjackycv.presentation.webview.commands.CheckBatteryExecutor
import app.web.drjackycv.presentation.webview.commands.TakePhotoExecutor
import app.web.drjackycv.presentation.webview.commands.ValidateTokenExecutor


/**
 * 所有命令执行器的注册示例
 * 
 * 这个类演示了如何注册所有的WebView命令处理器
 * 可以在实际项目中使用 Hilt 提供 WebViewCommandHandler
 * 
 * 注意：实际使用时，请参考 WebViewTestScreen.kt 中的实现方式
 * 
 * 使用方式：
 * ```kotlin
 * @Composable
 * fun MyWebViewScreen(navController: NavController) {
 *     val context = LocalContext.current
 *     val navigationManager = remember { NavigationManager() }
 *     
 *     // 监听导航事件
 *     LaunchedEffect(navigationManager) {
 *         navigationManager.navigationEvents.collect { event ->
 *             when (event) {
 *                 is NavigationEvent.NavigateToChassisControl -> {
 *                     navController.navigate(MainPageRoute.ChassisControl.route)
 *                 }
 *             }
 *         }
 *     }
 *     
 *     // 创建命令处理器
 *     val commandHandler = remember {
 *         CommandHandlerBuilder()
 *             .register("saveToken", SaveTokenExecutor(userDataManager))
 *             .register("getToken", GetTokenExecutor(userDataManager))
 *             .register("getDeviceInfo", GetDeviceInfoExecutor(context))
 *             .register("updateApk", UpdateApkExecutor(context))
 *             .register("showControl", ShowControlExecutor(navigationManager))
 *             .register("switchMode", SwitchModeExecutor(context))
 *             .register("checkBattery", CheckBatteryExecutor(context))
 *             .register("takePhoto", TakePhotoExecutor(context))
 *             .build()
 *     }
 * }
 * ```
 * 
 * 完整实现请参考：WebViewTestScreen.kt
 */
@Singleton
class AllCommandsFactory @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userDataManager: UserDataManager,
    private val navigationManager: NavigationManager
) {
    
    /**
     * 创建包含所有命令的处理器
     */
    fun createCommandHandler(): WebViewCommandHandler {
        return CommandHandlerBuilder()
            // Production Ready 命令
            .register("saveToken", SaveTokenExecutor(userDataManager))
            .register("getToken", GetTokenExecutor(userDataManager))
            .register("getDeviceInfo", GetDeviceInfoExecutor(context))
            
            // Demo命令（部分功能待完善）
            .register("updateApk", UpdateApkExecutor(context))
            .register("showControl", ShowControlExecutor(navigationManager))
            .register("switchMode", SwitchModeExecutor(context))
            .register("checkBattery", CheckBatteryExecutor(context))
            .register("takePhoto", TakePhotoExecutor(context))
            .register("validateToken", ValidateTokenExecutor(userDataManager))
            
            .build()
    }
}

/**
 * 命令列表常量
 * 
 * 用于文档和验证
 */
object WebViewCommands {
    // WebView → Android 方向的命令
    const val SAVE_TOKEN = "saveToken"
    const val GET_TOKEN = "getToken"
    const val GET_DEVICE_INFO = "getDeviceInfo"
    const val UPDATE_APK = "updateApk"
    const val SHOW_CONTROL = "showControl"
    const val SWITCH_MODE = "switchMode"
    const val CHECK_BATTERY = "checkBattery"
    const val TAKE_PHOTO = "takePhoto"
    const val VALIDATE_TOKEN = "validateToken"
    
    // Android → WebView 方向的命令
    const val PLAY_BY_PRODUCT_ID = "playByProductId"
    
    /**
     * 所有命令列表
     */
    val ALL_COMMANDS = listOf(
        SAVE_TOKEN,
        GET_TOKEN,
        GET_DEVICE_INFO,
        UPDATE_APK,
        SHOW_CONTROL,
        SWITCH_MODE,
        CHECK_BATTERY,
        TAKE_PHOTO,
        VALIDATE_TOKEN
    )
    
    /**
     * 检查命令是否已实现
     */
    fun isImplemented(cmd: String): Boolean {
        return cmd in ALL_COMMANDS
    }
}

