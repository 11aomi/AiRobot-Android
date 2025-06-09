package app.web.drjackycv.presentation.sidebar

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.web.drjackycv.presentation.base.theme.PrimaryButtonColor
import androidx.compose.material3.ButtonDefaults

@Composable
fun SidebarScreen(
    onNavigate: (SidebarDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .padding(start = 24.dp, top = 0.dp, bottom = 0.dp, end = 0.dp)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Button(
            onClick = { onNavigate(SidebarDestination.Home) },
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryButtonColor)
        ) {
            Text("主页")
        }
        Button(
            onClick = { onNavigate(SidebarDestination.Settings) },
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryButtonColor)
        ) {
            Text("设置")
        }
        Button(
            onClick = { onNavigate(SidebarDestination.Tasks) },
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryButtonColor)
        ) {
            Text("模式")
        }
    }
}

enum class SidebarDestination {
    Home, Settings, Tasks
} 