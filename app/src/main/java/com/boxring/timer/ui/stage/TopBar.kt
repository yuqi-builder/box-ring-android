package com.boxring.timer.ui.stage

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.boxring.timer.R
import com.boxring.timer.domain.engine.BoutTimerState
import com.boxring.timer.domain.engine.TimeFormatting
import com.boxring.timer.domain.model.MotionPreset
import com.boxring.timer.domain.model.TrainingPreset
import com.boxring.timer.ui.components.FrostedPill
import com.boxring.timer.ui.components.softShadow
import com.boxring.timer.ui.theme.RingTokens
import com.boxring.timer.ui.theme.RingTypography
import java.util.Locale

@Composable
fun TopBar(
    timerState: BoutTimerState,
    activePreset: TrainingPreset,
    presetMenuOpen: Boolean,
    motionPreset: MotionPreset,
    onTogglePresetMenu: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isExpanded = timerState.phase.isStageExpanded
    val springFloat = RingTokens.Motion.dockSpring<Float>(motionPreset)
    val springDp = RingTokens.Motion.dockSpring<androidx.compose.ui.unit.Dp>(motionPreset)

    val readyAlpha by animateFloatAsState(
        targetValue = if (isExpanded) 0f else 1f,
        animationSpec = tween(durationMillis = 220),
        label = "topBarReadyAlpha",
    )
    val readyOffsetY by animateDpAsState(
        targetValue = if (isExpanded) (-12).dp else 0.dp,
        animationSpec = springDp,
        label = "topBarReadyOffset",
    )

    val activeAlpha by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = springFloat,
        label = "topBarActiveAlpha",
    )
    val activeOffsetY by animateDpAsState(
        targetValue = if (isExpanded) 0.dp else (-12).dp,
        animationSpec = springDp,
        label = "topBarActiveOffset",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(RingTokens.Layout.TopBarHeight),
        contentAlignment = Alignment.Center,
    ) {
        // Ready bar: Left Preset Capsule + Right SINGLE Settings Button (44dp)
        if (readyAlpha > 0.01f) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = readyAlpha
                        translationY = readyOffsetY.toPx()
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FrostedPill(
                    onClick = if (!isExpanded) onTogglePresetMenu else null,
                    modifier = Modifier.height(RingTokens.Layout.TopBarHeight),
                    contentPadding = PaddingValues(start = 14.dp, end = 12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(RingTokens.Colors.parseHex(activePreset.dotHex, RingTokens.Colors.ReadyDot))
                        )
                        Text(
                            text = activePreset.name,
                            style = RingTypography.PillLabel.copy(fontSize = 14.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = RingTokens.Colors.InkMuted,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer {
                                    rotationZ = if (presetMenuOpen) 180f else 0f
                                },
                        )
                    }
                }

                // Single Settings circle button (44x44dp)
                FrostedPill(
                    onClick = if (!isExpanded) onOpenSettings else null,
                    modifier = Modifier.size(RingTokens.Layout.TopBarHeight),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.settings),
                        tint = RingTokens.Colors.InkPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Active bar: Centered Round Progress Pill (`● R01 / 06` or `● R01`)
        if (activeAlpha > 0.01f) {
            val roundLabel = if (timerState.isInfinite) {
                String.format(Locale.US, "R%02d", timerState.currentRoundNumber)
            } else {
                String.format(Locale.US, "R%02d / %02d", timerState.currentRoundNumber, timerState.totalRounds)
            }
            val dotColor = RingTokens.Colors.phaseAccent(timerState.phase)

            FrostedPill(
                modifier = Modifier
                    .height(38.dp)
                    .graphicsLayer {
                        alpha = activeAlpha
                        translationY = activeOffsetY.toPx()
                    },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = roundLabel,
                        style = RingTypography.MonoPill.copy(fontSize = 14.sp),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Floating frosted preset dropdown overlay anchored below top-left Preset pill.
 */
@Composable
fun PresetDropdownOverlay(
    visible: Boolean,
    presets: List<TrainingPreset>,
    activePresetId: String,
    onSelectPreset: (TrainingPreset) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!visible) return

    Box(
        modifier = modifier
            .zIndex(20f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(150)) + scaleIn(
                animationSpec = tween(180),
                initialScale = 0.94f,
                transformOrigin = TransformOrigin(0.15f, 0f),
            ),
            exit = fadeOut(tween(120)) + scaleOut(
                animationSpec = tween(120),
                targetScale = 0.96f,
                transformOrigin = TransformOrigin(0.15f, 0f),
            ),
            modifier = Modifier
                .padding(
                    start = RingTokens.Layout.ScreenHorizontalPadding,
                    top = RingTokens.Layout.TopBarTopSpacing + RingTokens.Layout.TopBarHeight + 8.dp,
                ),
        ) {
            val shape = RoundedCornerShape(22.dp)
            Column(
                modifier = Modifier
                    .widthIn(min = 248.dp, max = 286.dp)
                    .softShadow(
                        color = Color(0x26181A20),
                        cornerRadius = 22.dp,
                        blurRadius = 28.dp,
                        offsetY = 12.dp,
                        spread = (-4).dp,
                    )
                    .clip(shape)
                    .background(RingTokens.Colors.SheetSurface)
                    .border(1.dp, RingTokens.Colors.HairlineBorder, shape)
                    .padding(vertical = 8.dp, horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                presets.forEach { preset ->
                    val selected = preset.id == activePresetId
                    val itemShape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(itemShape)
                            .background(if (selected) RingTokens.Colors.SoftPillBg else Color.Transparent)
                            .clickable { onSelectPreset(preset) }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(RingTokens.Colors.parseHex(preset.dotHex))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.name,
                                style = RingTypography.PillLabel.copy(fontSize = 14.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val detail = if (!preset.customPlan.isNullOrEmpty()) {
                                "${preset.customPlan.size}R · ${stringResource(R.string.per_round_plan)}"
                            } else {
                                "${preset.rounds}R · ${TimeFormatting.formatShort(preset.workSeconds)} / ${TimeFormatting.formatShort(preset.restSeconds)}"
                            }
                            Text(
                                text = detail,
                                style = RingTypography.Subtitle.copy(fontSize = 11.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = RingTokens.Colors.InkPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
