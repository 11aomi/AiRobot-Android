package app.web.drjackycv.presentation.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

@Composable
fun ChatDialog(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(width = 600.dp, height = 50.dp)
            .background(
                color = Color.White.copy(alpha = 0.4f),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
            )
            .graphicsLayer {
                shadowElevation = 1.dp.toPx()
                shape = androidx.compose.foundation.shape.RoundedCornerShape(2.dp)
                clip = true
            },
        contentAlignment = Alignment.Center
    ) {
        Text("Hi，我是通宝，你可以问我任何问题哦！",
            modifier = Modifier.fillMaxWidth(),
            color = Color.Black,
            style = androidx.compose.material3.MaterialTheme.typography.bodyLarge
        )
    }
} 