package app.web.drjackycv.presentation.webview

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * WebView导航管理器
 * 
 * 用于处理WebView命令触发的导航事件
 * 由于CommandExecutor无法直接访问NavController，使用事件流来实现
 * 
 * 使用方式：
 * ```kotlin
 * // 在Executor中发送导航事件
 * navigationManager.navigateToChassisControl()
 * 
 * // 在UI层监听事件
 * LaunchedEffect(Unit) {
 *     navigationManager.navigationEvents.collect { event ->
 *         when (event) {
 *             is NavigationEvent.NavigateToChassisControl -> {
 *                 navController.navigate(MainPageRoute.ChassisControl.route)
 *             }
 *         }
 *     }
 * }
 * ```
 */
@Singleton
class NavigationManager @Inject constructor() {
    
    private val _navigationEvents = MutableSharedFlow<NavigationEvent>(
        extraBufferCapacity = 1
    )
    val navigationEvents: SharedFlow<NavigationEvent> = _navigationEvents.asSharedFlow()
    
    /**
     * 导航到小车控制页面
     */
    fun navigateToChassisControl() {
        _navigationEvents.tryEmit(NavigationEvent.NavigateToChassisControl)
    }
    
    /**
     * 导航到指定路由
     */
    fun navigate(route: String) {
        _navigationEvents.tryEmit(NavigationEvent.NavigateToRoute(route))
    }
}

/**
 * 导航事件
 */
sealed class NavigationEvent {
    /**
     * 导航到小车控制页面
     */
    object NavigateToChassisControl : NavigationEvent()
    
    /**
     * 导航到指定路由
     */
    data class NavigateToRoute(val route: String) : NavigationEvent()
}

