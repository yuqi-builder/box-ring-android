package com.boxring.timer.ui.stage

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boxring.timer.R
import com.boxring.timer.domain.engine.TimeFormatting
import com.boxring.timer.domain.model.BoutPhase
import com.boxring.timer.domain.model.MotionPreset
import com.boxring.timer.ui.components.DualActionPauseButton
import com.boxring.timer.ui.components.FrostedPill
import com.boxring.timer.ui.components.GlossyObsidianButton
import com.boxring.timer.ui.components.softShadow
import com.boxring.timer.ui.theme.RingTokens
import com.boxring.timer.ui.theme.RingTypography

/**
 * Single unified fast-in slow-out spring downward contraction dock (132dp -> 70dp):
 * - Ready: 3 decoupled parameter pills + full-width Glossy Obsidian "Start Round" CTA.
 * - Active: centered floating frosted dock (maxWidth 304dp) with compact 76x40dp Redo & Skip side
 *   pills and FULL-SIZE 58dp DualActionPauseButton in the center.
 * - ZERO bottom hold-reset hint text.
 */
@Composable
fun ContractingBottomDock(
    phase: BoutPhase,
    isPaused: Boolean,
    displayRoundsCount: Int,
    isInfinite: Boolean,
    displayWorkSeconds: Int,
    displayRestSeconds: Int,
    motionPreset: MotionPreset,
    onOpenRoundsWheel: () -> Unit,
    onOpenWorkWheel: () -> Unit,
    onOpenRestWheel: () -> Unit,
    onStartBout: () -> Unit,
    onRedo: () -> Unit,
    onTogglePause: () -> Unit,
    onHoldResetToHome: () -> Unit,
    onChargePulse: (Float) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isExpanded = phase.isStageExpanded
    val isComplete = phase == BoutPhase.COMPLETE
    val dockSpringDp = RingTokens.Motion.dockSpring<Dp>(motionPreset)
    val dockSpringFloat = RingTokens.Motion.dockSpring<Float>(motionPreset)

    val containerHeight by animateDpAsState(
        targetValue = if (isExpanded) RingTokens.Layout.FooterHeightActive else RingTokens.Layout.FooterHeightReady,
        animationSpec = dockSpringDp,
        label = "dockHeight",
    )

    val readyOffsetY by animateDpAsState(
        targetValue = if (isExpanded) 18.dp else 0.dp,
        animationSpec = dockSpringDp,
        label = "readyOffsetY",
    )
    val readyAlpha by animateFloatAsState(
        targetValue = if (isExpanded) 0f else 1f,
        animationSpec = tween(durationMillis = 200),
        label = "readyAlpha",
    )

    val activeOffsetY by animateDpAsState(
        targetValue = if (isExpanded && !isComplete) 0.dp else (-28).dp,
        animationSpec = dockSpringDp,
        label = "activeOffsetY",
    )
    val activeAlpha by animateFloatAsState(
        targetValue = if (isExpanded && !isComplete) 1f else 0f,
        animationSpec = dockSpringFloat,
        label = "activeAlpha",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(containerHeight),
        contentAlignment = Alignment.Center,
    ) {
        // ---- READY CONTROL ZONE (132dp): 3 parameter pills + Start Round CTA ----
        if (readyAlpha > 0.01f) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = readyAlpha
                        translationY = readyOffsetY.toPx()
                    },
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ParameterPill(
                        label = stringResource(R.string.rounds),
                        value = if (isInfinite) "∞" else displayRoundsCount.toString(),
                        onClick = if (!isExpanded) onOpenRoundsWheel else null,
                        modifier = Modifier.weight(1f),
                    )
                    ParameterPill(
                        label = stringResource(R.string.work),
                        value = TimeFormatting.formatShort(displayWorkSeconds),
                        onClick = if (!isExpanded) onOpenWorkWheel else null,
                        modifier = Modifier.weight(1f),
                    )
                    ParameterPill(
                        label = stringResource(R.string.rest),
                        value = TimeFormatting.formatShort(displayRestSeconds),
                        onClick = if (!isExpanded) onOpenRestWheel else null,
                        modifier = Modifier.weight(1f),
                    )
                }

                GlossyObsidianButton(
                    onClick = { if (!isExpanded) onStartBout() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text(
                        text = stringResource(R.string.start_bout),
                        style = RingTypography.PrimaryCta,
                    )
                }
            }
        }

        // ---- ACTIVE FLOATING DOCK (70dp, maxWidth 304dp): Compact 76x40 side pills + Full 58dp Center Pause ----
        if (activeAlpha > 0.01f) {
            Row(
                modifier = Modifier
                    .widthIn(max = RingTokens.Layout.ActiveDockMaxWidth)
                    .fillMaxWidth()
                    .height(RingTokens.Layout.FooterHeightActive)
                    .graphicsLayer {
                        alpha = activeAlpha
                        translationY = activeOffsetY.toPx()
                    }
                    .softShadow(
                        color = Color(0x21181A20),
                        cornerRadius = 999.dp,
                        blurRadius = 24.dp,
                        offsetY = 12.dp,
                        spread = (-4).dp,
                    )
                    .clip(CircleShape)
                    .background(RingTokens.Colors.ActiveDockSurface)
                    .border(1.dp, RingTokens.Colors.HairlineBorder, CircleShape)
                    .padding(
                        horizontal = RingTokens.Layout.ActiveDockPaddingHorizontal,
                        vertical = RingTokens.Layout.ActiveDockPaddingVertical,
                    ),
                horizontalArrangement = Arrangement.spacedBy(RingTokens.Layout.ActiveDockGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompactSideDockButton(
                    icon = Icons.Rounded.Replay,
                    label = stringResource(R.string.redo),
                    onClick = onRedo,
                )

                DualActionPauseButton(
                    phase = phase,
                    isPaused = isPaused,
                    onShortTapTogglePause = onTogglePause,
                    onHoldCompleteReset = onHoldResetToHome,
                    onChargePulse = onChargePulse,
                    modifier = Modifier.weight(1f),
                )

                CompactSideDockButton(
                    icon = Icons.Rounded.SkipNext,
                    label = stringResource(R.string.skip),
                    onClick = onSkip,
                )
            }
        }
    }
}

@Composable
private fun ParameterPill(
    label: String,
    value: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    FrostedPill(
        onClick = onClick,
        modifier = modifier.height(64.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                style = RingTypography.Subtitle.copy(fontSize = 11.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = RingTypography.MonoPill.copy(fontSize = 17.sp),
                maxLines = 1,
            )
        }
    }
}

/**
 * Compact 76x40dp side button inside active dock (`14dp` icon + `11sp` label inline).
 */
@Composable
private fun CompactSideDockButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        label = "sideDockScale",
    )

    Row(
        modifier = Modifier
            .size(
                width = RingTokens.Layout.SideButtonWidth,
                height = RingTokens.Layout.SideButtonHeight,
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(RingTokens.Colors.SoftPillBg)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = RingTokens.Colors.InkPrimary,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            style = RingTypography.PillLabel.copy(
                fontSize = 11.sp,
                color = RingTokens.Colors.InkPrimary,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
