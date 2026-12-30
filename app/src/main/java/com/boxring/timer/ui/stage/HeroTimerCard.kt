package com.boxring.timer.ui.stage

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boxring.timer.R
import com.boxring.timer.domain.engine.BoutTimerState
import com.boxring.timer.domain.engine.TimeFormatting
import com.boxring.timer.domain.model.BoutPhase
import com.boxring.timer.domain.model.MotionPreset
import com.boxring.timer.ui.components.FrostedCard
import com.boxring.timer.ui.components.FrostedPill
import com.boxring.timer.ui.components.GlossyObsidianButton
import com.boxring.timer.ui.components.recessedTrack
import com.boxring.timer.ui.theme.RingTokens
import com.boxring.timer.ui.theme.RingTypography
import java.util.Locale

@Composable
fun HeroTimerCard(
    timerState: BoutTimerState,
    customPlanEnabled: Boolean,
    gloveMode: Boolean,
    recoilScale: Float,
    motionPreset: MotionPreset,
    onCardTapPause: () -> Unit,
    onBackHome: () -> Unit,
    onGoAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isActive = timerState.phase.isActive
    val isComplete = timerState.phase == BoutPhase.COMPLETE
    val isExpanded = timerState.phase.isStageExpanded

    val springFloat = RingTokens.Motion.dockSpring<Float>(motionPreset)
    val springDp = RingTokens.Motion.dockSpring<androidx.compose.ui.unit.Dp>(motionPreset)

    // Smooth digit expansion 1.0x -> 1.10x (NO mechanical digit roll!)
    val activeDigitScale by animateFloatAsState(
        targetValue = if (isExpanded) RingTokens.Motion.ACTIVE_DIGITS_SCALE else RingTokens.Motion.READY_DIGITS_SCALE,
        animationSpec = springFloat,
        label = "activeDigitScale",
    )

    // Final 10s subtle 1Hz heartbeat (1.0 -> 1.028 -> 1.0)
    val heartbeatTransition = rememberInfiniteTransition(label = "finalHeartbeat")
    val heartbeatScaleRaw by heartbeatTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = RingTokens.Motion.FINAL_HEARTBEAT_SCALE,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "heartbeatScale",
    )
    val heartbeatScale = if (timerState.phase == BoutPhase.FINAL && !timerState.isPaused) {
        heartbeatScaleRaw
    } else {
        1f
    }

    // Paused breathing opacity (0.42 <-> 0.62 over 1.8s cycle)
    val pausedTransition = rememberInfiniteTransition(label = "pausedBreath")
    val pausedAlphaRaw by pausedTransition.animateFloat(
        initialValue = RingTokens.Motion.PAUSED_DIGITS_OPACITY_MIN,
        targetValue = RingTokens.Motion.PAUSED_DIGITS_OPACITY_MAX,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pausedAlpha",
    )
    val digitsAlpha = if (timerState.isPaused && isActive) pausedAlphaRaw else 1f

    // Ready vs Active internal element offsets
    val activeBadgeAlpha by animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = tween(260),
        label = "activeBadgeAlpha",
    )
    val activeBadgeOffsetX by animateDpAsState(
        targetValue = if (isActive) 0.dp else (-12).dp,
        animationSpec = springDp,
        label = "activeBadgeOffsetX",
    )
    val progressAlpha by animateFloatAsState(
        targetValue = if (isActive) 1f else 0f,
        animationSpec = tween(260),
        label = "progressAlpha",
    )
    val progressOffsetY by animateDpAsState(
        targetValue = if (isActive) 0.dp else 16.dp,
        animationSpec = springDp,
        label = "progressOffsetY",
    )
    val readyElementsAlpha by animateFloatAsState(
        targetValue = if (!isExpanded) 1f else 0f,
        animationSpec = tween(200),
        label = "readyElementsAlpha",
    )

    FrostedCard(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = recoilScale
                scaleY = recoilScale
            }
            .then(
                if (gloveMode && isActive) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCardTapPause,
                    )
                } else {
                    Modifier
                }
            ),
        cornerRadius = RingTokens.Layout.HeroCardRadius,
        surfaceColor = RingTokens.Colors.HeroCardSurface,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 22.dp),
        ) {
            // ---- TOP BAR INSIDE HERO CARD ----
            // Ready centered status badge
            if (readyElementsAlpha > 0.01f) {
                val firstTag = timerState.plan.firstOrNull()?.tag.orEmpty().trim()
                val readyText = if (customPlanEnabled && firstTag.isNotEmpty()) {
                    stringResource(R.string.round_tag_badge, 1, firstTag)
                } else {
                    stringResource(R.string.round_ready_badge, 1)
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer { alpha = readyElementsAlpha }
                        .clip(CircleShape)
                        .background(RingTokens.Colors.PillSurface)
                        .border(1.dp, RingTokens.Colors.HairlineBorder, CircleShape)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(RingTokens.Colors.ReadyDot)
                    )
                    Text(
                        text = readyText,
                        style = RingTypography.PillLabel.copy(
                            fontSize = 12.sp,
                            color = RingTokens.Colors.InkSecondary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Active top-left phase + topic tag badge & top-right PAUSED badge
            if (activeBadgeAlpha > 0.01f) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .graphicsLayer { alpha = activeBadgeAlpha },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val phaseBaseLabel = when (timerState.phase) {
                        BoutPhase.PREP -> stringResource(R.string.phase_prep)
                        BoutPhase.WORK -> stringResource(R.string.phase_work)
                        BoutPhase.FINAL -> stringResource(R.string.final_warning, timerState.warnSeconds)
                        BoutPhase.REST -> stringResource(R.string.phase_rest)
                        else -> ""
                    }
                    val currentTag = timerState.currentRoundConfig.tag.trim()
                    val fullBadgeLabel = if (
                        currentTag.isNotEmpty() &&
                        timerState.phase != BoutPhase.REST
                    ) {
                        "$phaseBaseLabel · $currentTag".uppercase(Locale.getDefault())
                    } else {
                        phaseBaseLabel.uppercase(Locale.getDefault())
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .graphicsLayer { translationX = activeBadgeOffsetX.toPx() }
                            .clip(CircleShape)
                            .background(RingTokens.Colors.PillSurface)
                            .border(1.dp, RingTokens.Colors.HairlineBorder, CircleShape)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(RingTokens.Colors.phaseAccent(timerState.phase))
                        )
                        Text(
                            text = fullBadgeLabel,
                            style = RingTypography.PhaseBadge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.width(8.dp))

                    AnimatedVisibility(
                        visible = timerState.isPaused,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(120)),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(RingTokens.Colors.PausedBadgeBg)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.phase_paused).uppercase(Locale.getDefault()),
                                style = RingTypography.PhaseBadge.copy(
                                    color = RingTokens.Colors.PausedBadgeText,
                                    fontSize = 11.sp,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // ---- CENTER PURE STATIC MM:SS DIGITS (ZERO DIGIT ROLL) ----
            BoxWithConstraints(
                modifier = Modifier.align(Alignment.Center),
                contentAlignment = Alignment.Center,
            ) {
                // Keep 5 tabular glyphs (`03:00`) cleanly inside narrow phones even at 1.10x active scale
                val baseFontSp = if (maxWidth < 310.dp) 74.sp else 84.sp
                Text(
                    text = timerState.formattedTime,
                    style = RingTypography.HeroDigits.copy(
                        fontSize = baseFontSp,
                        lineHeight = baseFontSp,
                    ),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.graphicsLayer {
                        val combinedScale = activeDigitScale * heartbeatScale
                        scaleX = combinedScale
                        scaleY = combinedScale
                        alpha = if (isComplete) 0.12f else digitsAlpha
                    },
                )
            }

            // ---- BOTTOM AREA INSIDE HERO CARD ----
            // Ready: 6 or up-to-12 segmented round bar
            if (readyElementsAlpha > 0.01f) {
                val segmentCount = if (timerState.isInfinite) {
                    6
                } else {
                    timerState.totalRounds.coerceIn(1, 12)
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                        .width(216.dp)
                        .graphicsLayer { alpha = readyElementsAlpha },
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(segmentCount) { index ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (index == 0) {
                                        RingTokens.Colors.ObsidianBottom
                                    } else {
                                        RingTokens.Colors.InactiveSegment
                                    }
                                )
                        )
                    }
                }
            }

            // Active: Progress bar (animated -45deg stripes in WORK/FINAL; solid glacier blue in REST) + NEXT pill in REST
            if (progressAlpha > 0.01f) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = progressAlpha
                            translationY = progressOffsetY.toPx()
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PhaseProgressBar(
                        progress = timerState.progress,
                        phase = timerState.phase,
                        isPaused = timerState.isPaused,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp),
                    )

                    if (timerState.phase == BoutPhase.REST) {
                        val nextCfg = timerState.nextRoundConfig
                        if (nextCfg != null) {
                            val nextNum = String.format(Locale.US, "R%02d", timerState.nextRoundNumber)
                            val nextTag = nextCfg.tag.trim()
                            val nextDur = TimeFormatting.formatShort(nextCfg.workSeconds)
                            val nextPrefix = stringResource(R.string.next_round).uppercase(Locale.getDefault())
                            val nextLabel = if (nextTag.isNotEmpty()) {
                                "$nextPrefix · $nextNum ${nextTag.uppercase(Locale.getDefault())} · $nextDur"
                            } else {
                                "$nextPrefix · $nextNum · $nextDur"
                            }

                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(RingTokens.Colors.PillSurface)
                                    .border(1.dp, RingTokens.Colors.HairlineBorder, CircleShape)
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = nextLabel,
                                    style = RingTypography.MonoCaption.copy(
                                        fontSize = 12.sp,
                                        color = RingTokens.Colors.InkSecondary,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // ---- COMPLETE OVERLAY INSIDE HERO CARD ----
        AnimatedVisibility(
            visible = isComplete,
            enter = fadeIn(tween(260)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize(),
        ) {
            CompleteCardOverlay(
                totalRounds = timerState.totalRounds,
                totalDurationFormatted = TimeFormatting.formatPadded(timerState.totalSessionDurationSeconds),
                onBackHome = onBackHome,
                onGoAgain = onGoAgain,
            )
        }
    }
}

@Composable
private fun PhaseProgressBar(
    progress: Float,
    phase: BoutPhase,
    isPaused: Boolean,
    modifier: Modifier = Modifier,
) {
    val fillColor = RingTokens.Colors.phaseAccent(phase)
    val showStripes = (phase == BoutPhase.WORK || phase == BoutPhase.FINAL)

    // Smooth -45deg diagonal stripe drift (20dp/s), frozen when paused
    val infiniteTransition = rememberInfiniteTransition(label = "progressStripes")
    val stripePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "stripeShift",
    )

    val visibleFraction = progress.coerceIn(0.04f, 1.0f)

    Box(modifier = modifier.recessedTrack(999.dp)) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(visibleFraction)
                .clip(CircleShape)
                .background(fillColor)
        ) {
            if (showStripes) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stripePeriod = 20.dp.toPx()
                    val stripeWidth = 7.dp.toPx()
                    val offsetPx = if (isPaused) 0f else stripePhase * stripePeriod
                    val h = size.height
                    val w = size.width

                    clipRect {
                        var x = -h - stripePeriod + offsetPx
                        while (x < w + h + stripePeriod) {
                            val path = Path().apply {
                                moveTo(x, h)
                                lineTo(x + stripeWidth, h)
                                lineTo(x + stripeWidth + h, 0f)
                                lineTo(x + h, 0f)
                                close()
                            }
                            drawPath(
                                path = path,
                                color = Color.White.copy(alpha = 0.24f),
                            )
                            x += stripePeriod
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompleteCardOverlay(
    totalRounds: Int,
    totalDurationFormatted: String,
    onBackHome: () -> Unit,
    onGoAgain: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RingTokens.Colors.SheetSurface.copy(alpha = 0.90f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(RingTokens.Colors.WorkAccent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = RingTokens.Colors.WorkAccent,
                    modifier = Modifier.size(32.dp),
                )
            }

            Text(
                text = stringResource(R.string.all_complete),
                style = RingTypography.ScreenTitle,
            )

            Text(
                text = stringResource(R.string.complete_summary, totalRounds, totalDurationFormatted),
                style = RingTypography.MonoCaption.copy(
                    fontSize = 14.sp,
                    color = RingTokens.Colors.InkMuted,
                ),
            )

            Spacer(Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FrostedPill(
                    onClick = onBackHome,
                    modifier = Modifier.height(48.dp),
                    contentPadding = PaddingValues(horizontal = 22.dp),
                ) {
                    Text(
                        text = stringResource(R.string.back_home),
                        style = RingTypography.PillLabel.copy(fontSize = 15.sp),
                    )
                }

                GlossyObsidianButton(
                    onClick = onGoAgain,
                    modifier = Modifier.height(48.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp),
                ) {
                    Text(
                        text = stringResource(R.string.go_again),
                        style = RingTypography.PrimaryCta.copy(fontSize = 15.sp),
                    )
                }
            }
        }
    }
}
