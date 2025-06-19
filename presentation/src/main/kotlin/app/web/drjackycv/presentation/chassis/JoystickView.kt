package app.web.drjackycv.presentation.chassis

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.*

@Composable
fun AdvancedJoystickView(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = Color(0xFF333333),
    knobColor: Color = Color(0xFF61E6F9),
    backgroundDiameter: Float = 171f,
    knobDiameter: Float = 35f
) {
    val density = LocalDensity.current
    var center by remember { mutableStateOf(Offset.Zero) }
    var knobPosition by remember { mutableStateOf(Offset.Zero) }
    
    val backgroundRadiusPx = with(density) { (backgroundDiameter / 2).dp.toPx() }
    val knobRadiusPx = with(density) { (knobDiameter / 2).dp.toPx() }
    val maxDistance = backgroundRadiusPx - knobRadiusPx
    
    Box(
        modifier = modifier
            .size(backgroundDiameter.dp)
            .clip(CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            center = Offset(size.width / 2f, size.height / 2f)
                        },
                        onDragEnd = {
                            // 回弹到中心
                            knobPosition = Offset.Zero
                            onMove(0f, 0f)
                        },
                        onDrag = { change, _ ->
                            val newPosition = knobPosition + Offset(change.position.x - center.x, change.position.y - center.y)
                            val distance = sqrt(newPosition.x * newPosition.x + newPosition.y * newPosition.y)
                            
                            knobPosition = if (distance <= maxDistance) {
                                newPosition
                            } else {
                                val angle = atan2(newPosition.y, newPosition.x)
                                Offset(
                                    maxDistance * cos(angle),
                                    maxDistance * sin(angle)
                                )
                            }
                            
                            // 计算归一化的位置 (-1 到 1)
                            val normalizedX = if (maxDistance > 0) knobPosition.x / maxDistance else 0f
                            val normalizedY = if (maxDistance > 0) -knobPosition.y / maxDistance else 0f // Y轴反转
                            
                            onMove(normalizedX, normalizedY)
                        }
                    )
                }
        ) {
            drawJoystick(
                center = Offset(size.width / 2f, size.height / 2f),
                knobOffset = knobPosition,
                backgroundColor = backgroundColor,
                knobColor = knobColor,
                backgroundRadius = backgroundRadiusPx,
                knobRadius = knobRadiusPx
            )
        }
    }
}

private fun DrawScope.drawJoystick(
    center: Offset,
    knobOffset: Offset,
    backgroundColor: Color,
    knobColor: Color,
    backgroundRadius: Float,
    knobRadius: Float
) {
    // 绘制背景圆圈
    drawCircle(
        color = backgroundColor,
        radius = backgroundRadius,
        center = center
    )
    
    // 绘制边框
    drawCircle(
        color = Color(0xFF555555),
        radius = backgroundRadius,
        center = center,
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
    )
    
    // 绘制摇杆旋钮
    drawCircle(
        color = knobColor,
        radius = knobRadius,
        center = center + knobOffset
    )
    
    // 绘制旋钮边框
    drawCircle(
        color = Color.White.copy(alpha = 0.3f),
        radius = knobRadius,
        center = center + knobOffset,
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
    )
} 