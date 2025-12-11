package app.web.drjackycv.presentation.mainpage

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import app.web.drjackycv.presentation.sidebar.SidebarDestination
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import app.web.drjackycv.presentation.sidebar.SidebarScreen
import app.web.drjackycv.presentation.chassis.ChassisDataView
import app.web.drjackycv.presentation.chassis.ChassisControlRoute
import app.web.drjackycv.presentation.chat.ChatDialog
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import app.web.drjackycv.presentation.sidebar.SettingsScreen
import app.web.drjackycv.presentation.sidebar.TaskStatusScreen
import com.devbrackets.rive.sample.ImprovedDebouncedTest
import com.devbrackets.rive.ui.theme.RiveSampleTheme
import app.web.drjackycv.presentation.interaction.InteractionTestScreen
import app.web.drjackycv.presentation.animation.AdaptedRiveAnimation
import androidx.hilt.navigation.compose.hiltViewModel
import app.web.drjackycv.presentation.animation.RiveAnimationController
import app.web.drjackycv.presentation.auth.WebViewLoginScreen
import app.web.drjackycv.presentation.auth.AuthViewModel
import app.web.drjackycv.presentation.auth.AuthRoute
import app.web.drjackycv.presentation.auth.UserDataManager
import app.web.drjackycv.presentation.webview.WebViewTestScreen
import app.web.drjackycv.presentation.webview.TokenValidationScreen
import app.web.drjackycv.presentation.webview.commands.GetDeviceInfoExecutor
import androidx.compose.ui.platform.LocalContext
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import timber.log.Timber

/**
 * Hilt EntryPoint for accessing dependencies in Composables
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface MainPageEntryPoint {
    fun userDataManager(): UserDataManager
}

sealed class MainPageRoute(val route: String) {
    object TokenValidation : MainPageRoute("token_validation")
    object Home : MainPageRoute("home")
    object Settings : MainPageRoute("settings")
    object Tasks : MainPageRoute("tasks")
    object SettingsPage : MainPageRoute("settings_page")
    object TaskStatusPage : MainPageRoute("task_status_page")
    object ChassisControl : MainPageRoute("chassis_control")
    object InteractionTest : MainPageRoute("interaction_test")
    object WebViewTest : MainPageRoute("webview_test")
    object CastTest : MainPageRoute("cast_test")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainPageNavHost(navController: NavHostController) {
    // 在 NavHost 级别获取 RiveAnimationController，确保所有页面使用同一个实例
    val animationController: RiveAnimationController = hiltViewModel()
    
    val riveContent = remember(animationController) {
        @Composable {
            AdaptedRiveAnimation(
                modifier = Modifier.fillMaxSize(),
                animationController = animationController,
                onStateChanged = { animationState ->
                    android.util.Log.d("MainPageNav", "主页动画状态变化: $animationState")
                }
            )
        }
    }
    
    NavHost(navController = navController, startDestination = MainPageRoute.TokenValidation.route) {
        // Token验证页面 - 应用启动时的入口
        composable(MainPageRoute.TokenValidation.route) {
            val context = LocalContext.current
            
            // 使用 EntryPoint 获取 UserDataManager
            val entryPoint = remember(context) {
                EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    MainPageEntryPoint::class.java
                )
            }
            val userDataManager = remember { entryPoint.userDataManager() }
            val getDeviceInfoExecutor = remember { GetDeviceInfoExecutor(context) }
            
            TokenValidationScreen(
                navController = navController,
                userDataManager = userDataManager,
                getDeviceInfoExecutor = getDeviceInfoExecutor
            )
        }
        
        composable(MainPageRoute.Home.route) {
            EnhancedMainPageScreen(
                sidebarContent = {
                    SidebarScreen(
                        onNavigate = { dest ->
                            when (dest) {
                                SidebarDestination.Home -> {
                                    navController.navigate(MainPageRoute.Home.route) {
                                        popUpTo(MainPageRoute.Home.route) { inclusive = true }
                                    }
                                }
                                SidebarDestination.Settings -> navController.navigate(MainPageRoute.Settings.route)
                                SidebarDestination.Tasks -> navController.navigate(MainPageRoute.Tasks.route)
                                SidebarDestination.ChassisControl -> navController.navigate(MainPageRoute.ChassisControl.route)
                                SidebarDestination.InteractionTest -> navController.navigate(MainPageRoute.InteractionTest.route)
                                SidebarDestination.CastTest -> navController.navigate(MainPageRoute.CastTest.route)
                            }
                        }
                    )
                },
                chassisContent = { ChassisDataView() },
                chatContent = { ChatDialog() },
                riveContent = riveContent,
                animationController = animationController  // 传递 animationController
            )
        }
        composable(MainPageRoute.Settings.route) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("设置") },
                        navigationIcon = {
                            IconButton(onClick = { 
                                // 🔧 修复：使用 popBackStack() 替代复杂的导航逻辑
                                navController.popBackStack()
                            }) {
                                Icon(
                                    painter = painterResource(id = android.R.drawable.ic_menu_revert),
                                    contentDescription = "返回",
                                    tint = Color.White
                                )
                            }
                        }
                    )
                }
            ) { paddingValues ->
                SettingsScreen(
                    navController = navController,
                    modifier = Modifier.padding(paddingValues)
                )
            }
        }
        composable(MainPageRoute.Tasks.route) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("模式") },
                        navigationIcon = {
                            IconButton(onClick = { 
                                // 🔧 修复：使用 popBackStack() 替代复杂的导航逻辑
                                navController.popBackStack()
                            }) {
                                Icon(
                                    painter = painterResource(id = android.R.drawable.ic_menu_revert),
                                    contentDescription = "返回",
                                    tint = Color.White
                                )
                            }
                        }
                    )
                }
            ) { paddingValues ->
                TaskStatusScreen(modifier = Modifier.padding(paddingValues))
            }
        }

        composable(MainPageRoute.ChassisControl.route) {
            ChassisControlRoute(
                onBackClick = { 
                    // 🔧 修复：使用 popBackStack() 替代复杂的导航逻辑
                    navController.popBackStack()
                }
            )
        }
        
        // WebView登录页面路由
        composable(AuthRoute.WEBVIEW_LOGIN) {
            val authViewModel: AuthViewModel = hiltViewModel()
            
            WebViewLoginScreen(
                onLoginSuccess = { user ->
                    Timber.d("🔵 MainPageNav: onLoginSuccess 被调用, user: ${user.username}")
//                    authViewModel.handleLoginSuccess(user)
//                    Timber.d("🔵 MainPageNav: handleLoginSuccess 已调用")
                    // 登录成功后直接跳转到首页，并清空导航栈
                    navController.navigate(MainPageRoute.Home.route) {
                        popUpTo(0) { inclusive = true }
                    }
                    Timber.d("🔵 MainPageNav: 已导航到 Home，并清空导航栈")
                },
                onLoginError = { error ->
                    Timber.e("🔵 MainPageNav: 登录错误: $error")
                    authViewModel.handleLoginError(error)
                },
                onBackClick = {
                    Timber.d("🔵 MainPageNav: 返回按钮被点击")
                    navController.popBackStack()
                }
            )
        }
        
        composable(MainPageRoute.InteractionTest.route) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("交互测试", color = Color.White) },
                        navigationIcon = {
                            IconButton(onClick = { 
                                // 🔧 修复：使用简单的 popBackStack() 替代复杂的导航逻辑
                                // 原来的逻辑可能导致导航栈混乱和 Rive 状态错乱
                                android.util.Log.d("🔵 NavFix", "===== 点击返回按钮 =====")
                                try {
                                    val result = navController.popBackStack()
                                    android.util.Log.d("🔵 NavFix", "===== popBackStack 返回: $result =====")
                                } catch (e: Exception) {
                                    android.util.Log.e("🔵 NavFix", "===== popBackStack 异常 =====", e)
                                }
                            }) {
                                Icon(
                                    painter = painterResource(id = android.R.drawable.ic_menu_revert),
                                    contentDescription = "返回",
                                    tint = Color.White
                                )
                            }
                        }
                    )
                }
            ) { paddingValues ->
                InteractionTestScreen(
                    modifier = Modifier.padding(paddingValues)
                )
            }
        }
        
        composable(MainPageRoute.WebViewTest.route) {
            val context = LocalContext.current
            
            // 使用 EntryPoint 获取 UserDataManager
            val entryPoint = remember(context) {
                EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    MainPageEntryPoint::class.java
                )
            }
            val userDataManager = remember { entryPoint.userDataManager() }
            val getDeviceInfoExecutor = remember { GetDeviceInfoExecutor(context) }
            
            WebViewTestScreen(
                userDataManager = userDataManager,
                getDeviceInfoExecutor = getDeviceInfoExecutor,
                navController = navController,
                onBackClick = { navController.popBackStack() }
            )
        }
        
        composable(MainPageRoute.CastTest.route) {
            app.web.drjackycv.presentation.cast.CastTestScreen(
                onBackClick = { navController.popBackStack() }
            )
        }
    }
} 