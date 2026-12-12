package com.example.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.example.ui.theme.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object AnimationController {
    fun <T> bouncySpring(reduceMotion: Boolean) = if (reduceMotion) {
        tween<T>(durationMillis = 80)
    } else {
        spring<T>(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }

    fun <T> crispTween(reduceMotion: Boolean, durationMs: Int = 260) =
        tween<T>(
            durationMillis = if (reduceMotion) 40 else durationMs,
            easing = FastOutSlowInEasing
        )
}

@Composable
fun AnimatedTurnPulse(
    active: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val reduce = LocalReduceMotion.current
    val pulse = if (active && !reduce) {
        val inf = rememberInfiniteTransition(label = "turn_pulse")
        val v by inf.animateFloat(
            initialValue = 1f,
            targetValue = 1.035f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "turn_scale"
        )
        v
    } else 1f

    Box(
        modifier = modifier.graphicsLayer {
            scaleX = pulse
            scaleY = pulse
        },
        content = content
    )
}

@Composable
fun AnimatedPopIn(
    triggerKey: Any?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val reduce = LocalReduceMotion.current
    val scale = remember(triggerKey) { Animatable(if (reduce) 1f else 0.74f) }
    LaunchedEffect(triggerKey, reduce) {
        if (reduce) {
            scale.snapTo(1f)
        } else {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }
    Box(
        modifier = modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        },
        content = content
    )
}

@Composable
fun CelebrationConfettiOverlay(
    visible: Boolean,
    colors: List<Color>,
    modifier: Modifier = Modifier
) {
    val reduce = LocalReduceMotion.current
    if (!visible || reduce) return
    val progress = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(1800, easing = FastOutSlowInEasing))
    }
    Canvas(modifier = modifier.fillMaxSize()) {
        val t = progress.value
        if (t >= 0.99f) return@Canvas
        val count = 28
        for (i in 0 until count) {
            val angle = (i * 137.5f) * (PI.toFloat() / 180f)
            val dist = (0.12f + 0.72f * t) * minOf(size.width, size.height) * (0.45f + (i % 5) * 0.1f)
            val cx = size.width * 0.5f + cos(angle) * dist
            val cy = size.height * 0.36f + sin(angle) * dist * 0.75f + t * t * 140f
            val alpha = (1f - t).coerceIn(0f, 1f)
            drawCircle(
                color = colors[i % colors.size].copy(alpha = alpha),
                radius = 6f + (i % 3) * 2.5f,
                center = Offset(cx, cy)
            )
        }
    }
}
