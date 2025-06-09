package app.web.drjackycv.presentation.mainpage

import androidx.compose.runtime.Composable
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
import app.web.drjackycv.presentation.mainpage.MainPageScreen
import app.web.drjackycv.presentation.sidebar.SidebarScreen
import app.web.drjackycv.presentation.chassis.ChassisDataView
import app.web.drjackycv.presentation.chat.ChatDialog
import com.devbrackets.rive.sample.SimpleExample
import com.devbrackets.rive.components.ExampleAnimationType
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.devbrackets.rive.ui.theme.RiveSampleTheme
import app.web.drjackycv.presentation.sidebar.SettingsScreen
import app.web.drjackycv.presentation.sidebar.TaskStatusScreen

sealed class MainPageRoute(val route: String) {
    object Home : MainPageRoute("home")
    object Settings : MainPageRoute("settings")
    object Tasks : MainPageRoute("tasks")
    object SettingsPage : MainPageRoute("settings_page")
    object TaskStatusPage : MainPageRoute("task_status_page")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainPageNavHost(navController: NavHostController) {
    NavHost(navController = navController, startDestination = MainPageRoute.Home.route) {
        composable(MainPageRoute.Home.route) {
            val animationType = remember { mutableStateOf<ExampleAnimationType>(ExampleAnimationType.Idle) }
            MainPageScreen(
                sidebarContent = {
                    SidebarScreen(
                        onNavigate = { dest ->
                            when (dest) {
                                SidebarDestination.Home -> navController.navigate(MainPageRoute.Home.route)
                                SidebarDestination.Settings -> navController.navigate(MainPageRoute.Settings.route)
                                SidebarDestination.Tasks -> navController.navigate(MainPageRoute.Tasks.route)
                            }
                        }
                    )
                },
                chassisContent = { ChassisDataView() },
                chatContent = { ChatDialog() },
                riveContent = {
                    RiveSampleTheme {
                        SimpleExample(animationType)
                    }
                }
            )
        }
        composable(MainPageRoute.Settings.route) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("设置") },
                        navigationIcon = {
                            IconButton(onClick = { navController.popBackStack(MainPageRoute.Home.route, false) }) {
                                Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                            }
                        }
                    )
                }
            ) {
                SettingsScreen()
            }
        }
        composable(MainPageRoute.Tasks.route) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("模式") },
                        navigationIcon = {
                            IconButton(onClick = { navController.popBackStack(MainPageRoute.Home.route, false) }) {
                                Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                            }
                        }
                    )
                }
            ) {
                TaskStatusScreen()
            }
        }
        composable(MainPageRoute.SettingsPage.route) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("设置页面") },
                        navigationIcon = {
                            IconButton(onClick = { navController.popBackStack(MainPageRoute.Home.route, false) }) {
                                Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                            }
                        }
                    )
                }
            ) {
                SettingsScreen()
            }
        }
        composable(MainPageRoute.TaskStatusPage.route) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("任务状态切换") },
                        navigationIcon = {
                            IconButton(onClick = { navController.popBackStack(MainPageRoute.Home.route, false) }) {
                                Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                            }
                        }
                    )
                }
            ) {
                TaskStatusScreen()
            }
        }
    }
} 