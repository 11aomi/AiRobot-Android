package app.web.drjackycv.presentation.chassis

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun ChassisDataView(
    modifier: Modifier = Modifier,
    viewModel: ChassisViewModel = hiltViewModel()
) {
    val controlState by viewModel.controlState.collectAsStateWithLifecycle()
    
    Text(
        "底盘：速度: ${String.format("%.1f", controlState.speed)} cm/s  角度: ${controlState.angle}°  状态: ${if (controlState.isConnected) "已连接" else "断开"}",
        style = MaterialTheme.typography.bodySmall.copy(
            color = Color(0x8F888888),
            fontSize = 12.sp
        ),
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
    )
} 