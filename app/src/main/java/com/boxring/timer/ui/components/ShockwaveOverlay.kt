package com.boxring.timer.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.boxring.timer.ui.ShockwavePulse
import com.boxring.timer.ui.theme.RingTokens

private val ShockwaveEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/**
 * Full-stage non-interactive acoustic shockwave glass ring expanding from center on bell/clapper cues.
 * Start: diameter 210dp, scale 0.45, alpha 0.85, strokeWidth 3dp.
 * End (720ms): scale 1.95, alpha 0, strokeWidth 0.5dp.
 */
@Composable
fun ShockwaveOverlay(
    pulse: ShockwavePulse?,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(1f) }
    val activePhase = pulse?.phase

    LaunchedEffect(pulse?.id) {
        if (pulse != null) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = RingTokens.Motion.SHOCKWAVE_DURATION_MS,
                    easing = ShockwaveEasing,
                ),
            )
        }
    }

    val p = progress.value
    if (pulse == null || activePhase == null || p >= 0.999f) return

    val ringColor = RingTokens.Colors.phaseAccent(activePhase)

    Canvas(modifier = modifier.fillMaxSize()) {
        val baseRadius = 105.dp.toPx() // diameter 210dp
        val scale = 0.45f + (1.95f - 0.45f) * p
        val alpha = (0.85f * (1f - p)).coerceIn(0f, 1f)
        val strokePx = (3.dp.toPx() + (0.5.dp.toPx() - 3.dp.toPx()) * p).coerceAtLeast(0.5f)

        drawCircle(
            color = ringColor.copy(alpha = alpha),
            radius = baseRadius * scale,
            center = center,
            style = Stroke(width = strokePx),
        )
        // Subtle inner glass refraction halo
        drawCircle(
            color = ringColor.copy(alpha = alpha * 0.25f),
            radius = baseRadius * scale * 0.92f,
            center = center,
            style = Stroke(width = strokePx * 2.2f),
        )
    }
}

/**
 * Remembers the Hero Card spring recoil scale (1.0 -> 1.018 -> 1.0 over ~380ms) triggered by bell/clapper cues.
 */
@Composable
fun rememberCardRecoilScale(pulse: ShockwavePulse?): Float {
    val recoil = remember { Animatable(1f) }
    LaunchedEffect(pulse?.id) {
        if (pulse != null) {
            recoil.snapTo(1f)
            recoil.animateTo(
                targetValue = RingTokens.Motion.CARD_RECOIL_PEAK_SCALE,
                animationSpec = tween(durationMillis = 100),
            )
            recoil.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.62f, stiffness = 380f),
            )
        }
    }
    return recoil.value
}
