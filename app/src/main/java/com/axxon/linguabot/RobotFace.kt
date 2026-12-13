package com.axxon.linguabot

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import kotlin.math.min
import kotlin.random.Random


/** A round robot face with two oval eyes. It blinks, listens, thinks and bounces while talking. */
@Composable
fun RobotFace(mode: Mode, level: Float, dark: Boolean, onTap: () -> Unit, modifier: Modifier = Modifier) {
    val ink = if (dark) Color(0xFFF2F0F7) else Color(0xFF2B2B33)
    // Blinking now and then.
    val blink = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(Random.nextLong(2200, 5500))
            blink.animateTo(0.08f, tween(70))
            blink.animateTo(1f, tween(120))
        }
    }

    val loop = rememberInfiniteTransition(label = "loop")
    val wave by loop.animateFloat(
        initialValue = -1f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "wave",
    )
    val pulse by loop.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )

    val fill by animateColorAsState(
        if (dark) when (mode) {
            Mode.Idle -> Color(0xFF2C2C36)
            Mode.Listening -> Color(0xFF1F3B52)
            Mode.Thinking -> Color(0xFF4A4020)
            Mode.Speaking -> Color(0xFF4D2838)
        } else when (mode) {
            Mode.Idle -> Color(0xFFFFFFFF)
            Mode.Listening -> Color(0xFFDDF1FF)
            Mode.Thinking -> Color(0xFFFFF4D6)
            Mode.Speaking -> Color(0xFFFFE6EE)
        },
        label = "fill",
    )
    // Eyes get a bit bigger the louder you speak.
    val eyeGrow by animateFloatAsState(if (mode == Mode.Listening) 1f + level * 0.35f else 1f, label = "grow")

    Canvas(
        modifier
            .semantics { contentDescription = "Robot. Tap to start or stop talking." }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onTap)
    ) {
        val r = min(size.width, size.height) / 2f * 0.86f
        val bounce = if (mode == Mode.Speaking) wave * r * 0.035f else 0f
        val c = Offset(size.width / 2f, size.height / 2f + bounce)

        // Soft rings while listening.
        if (mode == Mode.Listening) {
            drawCircle(
                color = Color(0xFF7CC4F0).copy(alpha = (1f - pulse) * 0.5f),
                radius = r * (1f + pulse * 0.16f),
                center = c,
                style = Stroke(width = r * 0.025f),
            )
        }

        drawCircle(fill, radius = r, center = c)
        drawCircle(ink, radius = r, center = c, style = Stroke(width = r * 0.035f))

        // Eyes look around while thinking.
        val look = if (mode == Mode.Thinking) Offset(wave * r * 0.10f, -r * 0.06f) else Offset.Zero
        val eyeW = r * 0.13f
        val eyeH = r * 0.40f * blink.value * eyeGrow
        for (side in listOf(-1f, 1f)) {
            val ex = c.x + side * r * 0.30f + look.x
            val ey = c.y - r * 0.10f + look.y
            drawRoundRect(
                color = ink,
                topLeft = Offset(ex - eyeW / 2f, ey - eyeH / 2f),
                size = Size(eyeW, eyeH),
                cornerRadius = CornerRadius(eyeW / 2f, eyeW / 2f),
            )
        }
    }
}
