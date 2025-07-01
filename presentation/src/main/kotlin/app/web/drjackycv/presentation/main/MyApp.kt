package app.web.drjackycv.presentation.main

import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.web.drjackycv.presentation.base.navigation.MyAppState
import app.web.drjackycv.presentation.base.navigation.MyNavigationDestination
import app.web.drjackycv.presentation.base.navigation.MyNavHost
import app.web.drjackycv.presentation.base.navigation.rememberMyAppState
import app.web.drjackycv.presentation.base.theme.BaseTheme
import coil.annotation.ExperimentalCoilApi
import timber.log.Timber

// 将实验性API注解移到顶层对象
@OptIn(
    ExperimentalCoilApi::class,
    ExperimentalComposeUiApi::class,
    ExperimentalAnimationGraphicsApi::class
)
object MyAppUI {
    @Composable
    fun MyApp(
        darkMode: Boolean,
        themeFAB: @Composable () -> Unit,
        appState: MyAppState = rememberMyAppState()
    ) {
        // 添加生命周期观察
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_CREATE -> Timber.d("MyApp: onCreate")
                    Lifecycle.Event.ON_START -> Timber.d("MyApp: onStart")
                    Lifecycle.Event.ON_RESUME -> Timber.d("MyApp: onResume")
                    else -> { /* 其他生命周期事件 */ }
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        // 使用rememberSaveable保存状态
        val currentDarkMode = rememberSaveable { darkMode }
        
        BaseTheme(currentDarkMode) {
            MainLayout(
                themeFAB = themeFAB,
                appState = appState
            )
        }
    }

    @Composable
    private fun MainLayout(
        themeFAB: @Composable () -> Unit,
        appState: MyAppState,
    ) {
        // 使用remember缓存导航回调
        val navigationCallback = remember(appState) {
            { destination: MyNavigationDestination, route: String? ->
                appState.navigate(destination = destination, route = route)
            }
        }

        MyNavHost(
            navController = appState.navController,
            themeFAB = themeFAB,
            onBackClick = appState::onBackClick,
            onNavigateToDestination = navigationCallback
        )
    }

    @Preview
    @Composable
    private fun MainLayoutPreview() {
        val appState: MyAppState = rememberMyAppState()
        MainLayout(themeFAB = {}, appState = appState)
    }
}