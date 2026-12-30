package com.boxring.timer.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.boxring.timer.R
import com.boxring.timer.domain.model.BoutPhase
import com.boxring.timer.ui.theme.RingTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Full-size (58dp height, never shrinks!) Glossy Obsidian Dual-Action Pause Button:
 * - Short tap (<= 135ms): zero ring/wash flash, instant Pause/Resume toggle.
 * - Sustained hold (> 135ms -> 800ms): icon morphs to Stop square, phase-synced capsule perimeter
 *   stroke (PathMeasure) & left-to-right gradient wash charge to 100%, with escalating tick/haptic
 *   cadence (220ms -> 80ms). Completing 800ms ends bout & resets to Ready Home.
 * - Early release (135ms..799ms): elastic spring cancel back to 0 without toggling pause.
 */
@Composable
fun DualActionPauseButton(
    phase: BoutPhase,
    isPaused: Boolean,
    onShortTapTogglePause: () -> Unit,
    onHoldCompleteReset: () -> Unit,
    onChargePulse: (progress: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val latestToggle by rememberUpdatedState(onShortTapTogglePause)
    val latestReset by rememberUpdatedState(onHoldCompleteReset)
    val latestChargePulse by rememberUpdatedState(onChargePulse)

    var isPressed by remember { mutableStateOf(false) }
    var isCharging by remember { mutableStateOf(false) }
    val chargeProgress = remember { Animatable(0f) }

    val targetScale = when {
        isCharging -> 0.96f - (chargeProgress.value * 0.03f) // 0.96 -> 0.93 during charge
        isPressed -> 0.96f
        else -> 1.0f
    }
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f),
        label = "pauseButtonScale",
    )

    val holdRingColor = RingTokens.Colors.phaseHoldRing(phase)
    val holdWashStart = RingTokens.Colors.phaseHoldWashStart(phase)
    val holdWashEnd = RingTokens.Colors.phaseHoldWashEnd(phase)

    val contentDesc = if (isPaused) {
        stringResource(R.string.resume)
    } else {
        stringResource(R.string.pause)
    }

    Box(
        modifier = modifier
            .height(RingTokens.Layout.CenterPauseHeight)
            .widthIn(min = RingTokens.Layout.CenterPauseMinWidth)
            .semantics {
                role = Role.Button
                contentDescription = contentDesc
            }
            .graphicsLayer {
                scaleX = animatedScale
                scaleY = animatedScale
            }
            .softShadow(
                color = RingTokens.Colors.ObsidianShadowPrimary,
                cornerRadius = 999.dp,
                blurRadius = 22.dp,
                offsetY = 10.dp,
                spread = (-4).dp,
            )
            .softShadow(
                color = RingTokens.Colors.ObsidianShadowSecondary,
                cornerRadius = 999.dp,
                blurRadius = 7.dp,
                offsetY = 3.dp,
            )
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(RingTokens.Colors.ObsidianTop, RingTokens.Colors.ObsidianBottom)
                )
            )
            .border(1.dp, RingTokens.Colors.ObsidianBorder, CircleShape)
            .pointerInput(phase) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    var enteredCharging = false
                    var completedHold = false

                    val chargeJob = scope.launch {
                        // Strict 135ms tap deadzone — zero ring/wash/icon flash!
                        delay(RingTokens.Motion.PAUSE_TAP_DEADZONE_MS)
                        if (!isActive) return@launch

                        enteredCharging = true
                        isCharging = true
                        chargeProgress.snapTo(0f)

                        val chargeDurationMs =
                            (RingTokens.Motion.PAUSE_HOLD_END_TOTAL_MS - RingTokens.Motion.PAUSE_TAP_DEADZONE_MS)
                                .toFloat()
                        val startNanos = System.nanoTime()
                        var lastPulseElapsedMs = -999L

                        while (isActive) {
                            val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L
                            val p = (elapsedMs / chargeDurationMs).coerceIn(0f, 1f)
                            chargeProgress.snapTo(p)

                            // Escalating cadence: 220ms -> 80ms as progress approaches 1.0
                            val pulseIntervalMs = (220f - p * 140f).toLong().coerceAtLeast(80L)
                            if (elapsedMs - lastPulseElapsedMs >= pulseIntervalMs && p < 0.98f) {
                                lastPulseElapsedMs = elapsedMs
                                latestChargePulse(p)
                            }

                            if (p >= 1f) {
                                completedHold = true
                                isCharging = false
                                isPressed = false
                                latestReset()
                                chargeProgress.snapTo(0f)
                                break
                            }
                            delay(16L)
                        }
                    }

                    val upEvent = waitForUpOrCancellation()
                    chargeJob.cancel()
                    isPressed = false

                    if (!completedHold) {
                        if (!enteredCharging) {
                            // Released within <= 135ms deadzone: instant pause/resume!
                            if (upEvent != null) {
                                latestToggle()
                            }
                        } else {
                            // Released early during charging: elastic cancel back to 0 without toggling pause!
                            isCharging = false
                            scope.launch {
                                chargeProgress.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = 0.72f,
                                        stiffness = 420f,
                                    ),
                                )
                            }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Specular top edge + phase-synced left-to-right wash & PathMeasure capsule perimeter ring
        val p = chargeProgress.value
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle top specular highlight
            val inset = size.height * 0.45f
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        RingTokens.Colors.ObsidianTopHighlight,
                        Color.Transparent,
                    )
                ),
                start = Offset(inset, 1.dp.toPx()),
                end = Offset(size.width - inset, 1.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
            )

            if (p > 0.002f) {
                // Inner left-to-right gradient wash strictly matching current phase background color
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(holdWashStart, holdWashEnd),
                        startX = 0f,
                        endX = size.width * p.coerceAtLeast(0.05f),
                    ),
                    size = Size(width = size.width * p, height = size.height),
                )

                // Rounded-capsule perimeter progress stroke via PathMeasure
                val strokeWidth = 3.dp.toPx()
                val halfStroke = strokeWidth / 2f
                val corner = (size.height - strokeWidth) / 2f
                val capsulePath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = Rect(
                                left = halfStroke,
                                top = halfStroke,
                                right = size.width - halfStroke,
                                bottom = size.height - halfStroke,
                            ),
                            cornerRadius = CornerRadius(corner, corner),
                        )
                    )
                }
                val measure = PathMeasure()
                measure.setPath(capsulePath, false)
                val segmentPath = Path()
                measure.getSegment(
                    startDistance = 0f,
                    stopDistance = measure.length * p,
                    destination = segmentPath,
                    startWithMoveTo = true,
                )
                drawPath(
                    path = segmentPath,
                    color = holdRingColor,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }

        // Icon morph: Pause / Play <-> Stop square when charging (> 135ms)
        val iconState = when {
            isCharging || p > 0.05f -> 2 // Stop square
            isPaused -> 1                // Play arrow
            else -> 0                    // Pause bars
        }
        AnimatedContent(
            targetState = iconState,
            transitionSpec = {
                (fadeIn(tween(110)) + scaleIn(tween(110), initialScale = 0.82f)) togetherWith
                    (fadeOut(tween(90)) + scaleOut(tween(90), targetScale = 0.82f))
            },
            label = "pauseIconMorph",
        ) { mode ->
            val iconVector = when (mode) {
                2 -> Icons.Rounded.Stop
                1 -> Icons.Rounded.PlayArrow
                else -> Icons.Rounded.Pause
            }
            Icon(
                imageVector = iconVector,
                contentDescription = contentDesc,
                tint = RingTokens.Colors.OnDark,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}
