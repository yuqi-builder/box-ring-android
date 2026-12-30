package com.boxring.timer.ui.components

import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.boxring.timer.domain.model.BoutPhase
import com.boxring.timer.ui.theme.RingTokens

/**
 * 4-state breathing ambient mist layer over #ECEEF2 pearl canvas.
 * Crossfades smoothly over 560ms between Ready/Prep, Work, Final, and Rest.
 * Uses GPU Modifier.blur(64.dp) on API 31+ and zero-overhead radial gradients on API 26–30.
 */
@Composable
fun AmbientMistBackground(
    phase: BoutPhase,
    modifier: Modifier = Modifier,
) {
    val mistSpec = tween<Float>(durationMillis = RingTokens.Motion.MIST_CROSSFADE_MS)

    val readyAlpha by animateFloatAsState(
        targetValue = if (phase == BoutPhase.READY || phase == BoutPhase.PREP) 1f else 0f,
        animationSpec = mistSpec,
        label = "mistReadyAlpha",
    )
    val workAlpha by animateFloatAsState(
        targetValue = if (phase == BoutPhase.WORK || phase == BoutPhase.COMPLETE) 1f else 0f,
        animationSpec = mistSpec,
        label = "mistWorkAlpha",
    )
    val finalAlpha by animateFloatAsState(
        targetValue = if (phase == BoutPhase.FINAL) 1f else 0f,
        animationSpec = mistSpec,
        label = "mistFinalAlpha",
    )
    val restAlpha by animateFloatAsState(
        targetValue = if (phase == BoutPhase.REST) 1f else 0f,
        animationSpec = mistSpec,
        label = "mistRestAlpha",
    )

    val drift = rememberInfiniteTransition(label = "ambientMistDrift")
    val topDrift by drift.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7_500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "topOrbDrift",
    )
    val centerDrift by drift.animateFloat(
        initialValue = 1f,
        targetValue = -1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9_000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "centerOrbDrift",
    )

    val useNativeBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(RingTokens.Colors.CanvasLight)
    ) {
        val blurModifier = if (useNativeBlur) {
            Modifier.fillMaxSize().blur(64.dp)
        } else {
            Modifier.fillMaxSize()
        }

        Canvas(modifier = blurModifier) {
            val w = size.width
            val h = size.height
            val driftPx = 14.dp.toPx()

            fun drawOrbLayer(
                layerAlpha: Float,
                topColor: Color,
                centerColor: Color,
                bottomColor: Color,
            ) {
                if (layerAlpha <= 0.005f) return

                val topCenter = Offset(
                    x = w * 0.50f + topDrift * driftPx,
                    y = h * 0.14f + topDrift * driftPx * 0.6f,
                )
                val topRadius = w * (0.64f + 0.04f * (topDrift + 1f) * 0.5f)
                drawSoftOrb(topCenter, topRadius, topColor.copy(alpha = topColor.alpha * layerAlpha), useNativeBlur)

                val midCenter = Offset(
                    x = w * 0.18f + centerDrift * driftPx,
                    y = h * 0.52f - centerDrift * driftPx * 0.7f,
                )
                val midRadius = w * (0.56f + 0.04f * (centerDrift + 1f) * 0.5f)
                drawSoftOrb(midCenter, midRadius, centerColor.copy(alpha = centerColor.alpha * layerAlpha), useNativeBlur)

                val botCenter = Offset(
                    x = w * 0.82f - topDrift * driftPx * 0.8f,
                    y = h * 0.84f + centerDrift * driftPx * 0.5f,
                )
                val botRadius = w * 0.58f
                drawSoftOrb(botCenter, botRadius, bottomColor.copy(alpha = bottomColor.alpha * layerAlpha), useNativeBlur)
            }

            drawOrbLayer(
                layerAlpha = readyAlpha,
                topColor = RingTokens.Colors.ReadyMistTop,
                centerColor = RingTokens.Colors.ReadyMistTop.copy(alpha = 0.50f),
                bottomColor = RingTokens.Colors.ReadyMistBottom,
            )
            drawOrbLayer(
                layerAlpha = workAlpha,
                topColor = RingTokens.Colors.WorkMistTop,
                centerColor = RingTokens.Colors.WorkMistCenter,
                bottomColor = RingTokens.Colors.WorkMistBottom,
            )
            drawOrbLayer(
                layerAlpha = finalAlpha,
                topColor = RingTokens.Colors.FinalMistTop,
                centerColor = RingTokens.Colors.FinalMistCenter,
                bottomColor = RingTokens.Colors.FinalMistBottom,
            )
            drawOrbLayer(
                layerAlpha = restAlpha,
                topColor = RingTokens.Colors.RestMistTop,
                centerColor = RingTokens.Colors.RestMistCenter,
                bottomColor = RingTokens.Colors.RestMistBottom,
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSoftOrb(
    center: Offset,
    radius: Float,
    color: Color,
    useNativeBlur: Boolean,
) {
    if (useNativeBlur) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color, color.copy(alpha = color.alpha * 0.45f), Color.Transparent),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    } else {
        // Extra-wide radial falloff for API 26–30 without GPU blur
        val expanded = radius * 1.35f
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to color,
                    0.35f to color.copy(alpha = color.alpha * 0.72f),
                    0.70f to color.copy(alpha = color.alpha * 0.24f),
                    1.0f to Color.Transparent,
                ),
                center = center,
                radius = expanded,
            ),
            radius = expanded,
            center = center,
        )
    }
}
