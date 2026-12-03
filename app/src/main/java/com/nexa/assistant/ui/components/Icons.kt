package com.nexa.assistant.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun MicIcon(modifier: Modifier = Modifier, tint: Color = Color.White, iconSize: Dp = 24.dp) {
    Canvas(modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.08f
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.37f, h * 0.10f),
            size = Size(w * 0.26f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.13f)
        )
        drawArc(
            color = tint,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.25f, h * 0.26f),
            size = Size(w * 0.50f, h * 0.44f),
            style = Stroke(stroke, cap = StrokeCap.Round)
        )
        drawLine(tint, Offset(w * 0.5f, h * 0.70f), Offset(w * 0.5f, h * 0.86f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.36f, h * 0.88f), Offset(w * 0.64f, h * 0.88f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
fun StopIcon(modifier: Modifier = Modifier, tint: Color = Color.White, iconSize: Dp = 24.dp) {
    Canvas(modifier.size(iconSize)) {
        val w = this.size.width
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.27f, w * 0.27f),
            size = Size(w * 0.46f, w * 0.46f),
            cornerRadius = CornerRadius(w * 0.08f)
        )
    }
}

/** Little sound-wave bars, used for the "talk" button. */
@Composable
fun WaveIcon(modifier: Modifier = Modifier, tint: Color = Color.White, iconSize: Dp = 24.dp) {
    Canvas(modifier.size(iconSize)) {
        val w = this.size.width
        val h = this.size.height
        val heights = listOf(0.25f, 0.55f, 0.8f, 0.55f, 0.25f)
        heights.forEachIndexed { i, f ->
            val x = w * (0.16f + i * 0.17f)
            drawLine(
                tint,
                Offset(x, h * (0.5f - f / 2f)),
                Offset(x, h * (0.5f + f / 2f)),
                strokeWidth = w * 0.09f,
                cap = StrokeCap.Round
            )
        }
    }
}
