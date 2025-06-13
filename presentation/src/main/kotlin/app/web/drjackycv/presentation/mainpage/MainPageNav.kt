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
import app.web.drjackycv.presentation.chassis.ChassisControlRoute
import app.web.drjackycv.presentation.chat.ChatDialog
import com.devbrackets.rive.sample.SimpleExample
import com.devbrackets.rive.components.ExampleAnimationType
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.devbrackets.rive.ui.theme.RiveSampleTheme
import app.web.drjackycv.presentation.sidebar.SettingsScreen
import app.web.drjackycv.presentation.sidebar.TaskStatusScreen
import com.devbrackets.rive.sample.AdvancedClickableExample
import com.devbrackets.rive.sample.ClickModeComparisonExample
import com.devbrackets.rive.sample.ClickableExample
import com.devbrackets.rive.sample.FixedComparisonExample
import com.devbrackets.rive.sample.ImprovedClickTest
import com.devbrackets.rive.sample.ImprovedComparisonTest
import com.devbrackets.rive.sample.ImprovedDebouncedTest

sealed class MainPageRoute(val route: String) {
    object Home : MainPageRoute("home")
    object Settings : MainPageRoute("settings")
    object Tasks : MainPageRoute("tasks")
    object SettingsPage : MainPageRoute("settings_page")
    object TaskStatusPage : MainPageRoute("task_status_page")
    object ChassisControl : MainPageRoute("chassis_control")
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
                                SidebarDestination.ChassisControl -> navController.navigate(MainPageRoute.ChassisControl.route)
                            }
                        }
                    )
                },
                chassisContent = { ChassisDataView() },
                chatContent = { ChatDialog() },
                riveContent = {
                    RiveSampleTheme {
//                        SimpleExample(animationType)
//                        ClickableExample()
//                        AdvancedClickableExample()
//                        ClickModeComparisonExample()
//                        FixedComparisonExample()
//                        ImprovedClickTest()
//                        ImprovedComparisonTest()
                        ImprovedDebouncedTest()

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
                                Icon(
                                    painter = painterResource(id = android.R.drawable.ic_menu_revert),
                                    contentDescription = "返回",
                                    tint = Color.White
                                )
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
                                Icon(
                                    painter = painterResource(id = android.R.drawable.ic_menu_revert),
                                    contentDescription = "返回",
                                    tint = Color.White
                                )
                            }
                        }
                    )
                }
            ) {
                TaskStatusScreen()
            }
        }

        composable(MainPageRoute.ChassisControl.route) {
            ChassisControlRoute(
                onBackClick = { navController.popBackStack(MainPageRoute.Home.route, false) }
            )
        }
    }
} 