package com.nexa.assistant.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import com.nexa.assistant.ui.theme.NexaBlue
import com.nexa.assistant.ui.theme.NexaCyan
import com.nexa.assistant.ui.theme.NexaViolet

/** The Nexa logo: a glowing ring with an "N". Pass animated = true for a slowly rotating ring. */
@Composable
fun NexaLogo(logoSize: Dp, modifier: Modifier = Modifier, animated: Boolean = false) {
    val transition = rememberInfiniteTransition(label = "logo")
    val spin = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "spin"
    )
    val angle = if (animated) spin.value else 0f

    Canvas(modifier.size(logoSize)) {
        val w = this.size.minDimension
        val c = Offset(w / 2f, w / 2f)
        val ringWidth = w * 0.06f

        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0xFF1B2347), Color(0xFF0B1020)), center = c, radius = w / 2f),
            radius = w / 2f
        )
        rotate(angle, pivot = c) {
            drawCircle(
                brush = Brush.sweepGradient(listOf(NexaCyan, NexaBlue, NexaViolet, NexaCyan), center = c),
                radius = w / 2f - ringWidth,
                style = Stroke(ringWidth)
            )
        }

        val l = w * 0.34f
        val r = w * 0.66f
        val t = w * 0.31f
        val b = w * 0.69f
        val n = Path().apply {
            moveTo(l, b)
            lineTo(l, t)
            lineTo(r, b)
            lineTo(r, t)
        }
        drawPath(
            n,
            color = Color.White,
            style = Stroke(w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawCircle(NexaViolet, radius = w * 0.04f, center = Offset(w * 0.74f, w * 0.27f))
    }
}
