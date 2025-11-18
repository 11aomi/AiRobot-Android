package app.web.drjackycv.presentation.sidebar

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import app.web.drjackycv.presentation.R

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
        IconButton(
            onClick = { onNavigate(SidebarDestination.Settings) }
        ) {
            Image(
                painter = painterResource(id = R.mipmap.ic_panel_setting),
                contentDescription = "设置",
                modifier = Modifier.size(32.dp)
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        IconButton(
            onClick = { onNavigate(SidebarDestination.Tasks) }
        ) {
            Image(
                painter = painterResource(id = R.mipmap.ic_panel_open_anim1),
                contentDescription = "模式",
                modifier = Modifier.size(32.dp)
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        IconButton(
            onClick = { onNavigate(SidebarDestination.ChassisControl) }
        ) {
            Image(
                painter = painterResource(id = R.mipmap.ic_panel_control),
                contentDescription = "小车控制",
                modifier = Modifier.size(32.dp)
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        IconButton(
            onClick = { onNavigate(SidebarDestination.InteractionTest) }
        ) {
            Image(
                painter = painterResource(id = android.R.drawable.ic_menu_manage),
                contentDescription = "交互测试",
                modifier = Modifier.size(32.dp)
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        IconButton(
            onClick = { onNavigate(SidebarDestination.CastTest) }
        ) {
            Image(
                painter = painterResource(id = android.R.drawable.stat_sys_data_bluetooth),
                contentDescription = "投屏测试",
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

enum class SidebarDestination {
    Home, Settings, Tasks, ChassisControl, InteractionTest, CastTest
} 