package app.web.drjackycv.presentation.base.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavDestination
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import timber.log.Timber

@Composable
fun rememberMyAppState(
    navController: NavHostController = rememberNavController(),
    startDestination: String? = null
): MyAppState {
    return remember(navController, startDestination) {
        MyAppState(navController, startDestination)
    }
}

@Stable
class MyAppState(
    val navController: NavHostController,
    private val startDestination: String? = null
) {
    var isNavigating by mutableStateOf(false)
        private set

    val currentDestination: NavDestination?
        @Composable get() = navController
            .currentBackStackEntryAsState().value?.destination

    init {
        startDestination?.let { destination ->
            try {
                navController.navigate(destination) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            } catch (e: Exception) {
                Timber.e(e, "导航到起始目的地失败: $destination")
            }
        }
    }

    fun navigate(destination: MyNavigationDestination, route: String? = null) {
        if (isNavigating) {
            Timber.d("导航正在进行中，忽略导航请求到: ${route ?: destination.route}")
            return
        }

        try {
            isNavigating = true
            val navigationRoute = route ?: destination.route
            Timber.d("正在导航到: $navigationRoute")
            
            navController.navigate(navigationRoute) {
                // 避免构建大量的目的地堆栈
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                // 避免同一目的地的多个副本
                launchSingleTop = true
                // 恢复此目的地的状态
                restoreState = true
            }
        } catch (e: Exception) {
            Timber.e(e, "导航失败: ${route ?: destination.route}")
        } finally {
            isNavigating = false
        }
    }

    fun onBackClick() {
        try {
            if (navController.previousBackStackEntry != null) {
                navController.popBackStack()
            }
        } catch (e: Exception) {
            Timber.e(e, "返回导航失败")
        }
    }

    fun navigateUp(): Boolean {
        return try {
            navController.navigateUp()
        } catch (e: Exception) {
            Timber.e(e, "向上导航失败")
            false
        }
    }

    fun clearBackStack() {
        try {
            navController.popBackStack(
                navController.graph.findStartDestination().id,
                false
            )
        } catch (e: Exception) {
            Timber.e(e, "清除返回栈失败")
        }
    }
}
