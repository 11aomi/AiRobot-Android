package app.web.drjackycv.presentation.ble.navigation

import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import app.web.drjackycv.presentation.base.navigation.MyNavigationDestination
import app.web.drjackycv.presentation.ble.BleScreen
import coil.annotation.ExperimentalCoilApi

object BleDestination : MyNavigationDestination {
    override val route = "ble_route"
    override val destination = "ble_destination"
}

@ExperimentalCoilApi
@ExperimentalComposeUiApi
@ExperimentalAnimationGraphicsApi
fun NavGraphBuilder.bleGraph(
    themeFAB: @Composable () -> Unit,
    onBackClick: () -> Unit = {}
) {
    composable(route = BleDestination.route) {
        BleScreen()
    }
} 