package com.boxring.timer.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.boxring.timer.R
import com.boxring.timer.domain.model.AppSettings
import com.boxring.timer.domain.model.SoundStyle
import com.boxring.timer.domain.model.TimerOptions
import com.boxring.timer.ui.components.FrostedCard
import com.boxring.timer.ui.components.FrostedPill
import com.boxring.timer.ui.components.GlossyObsidianButton
import com.boxring.timer.ui.components.SoftObsidianSwitch
import com.boxring.timer.ui.theme.RingTokens
import com.boxring.timer.ui.theme.RingTypography
import kotlin.math.roundToInt

/**
 * Full-screen Settings Drawer sliding up from bottom on #ECEEF2 canvas.
 * Strictly contains the 5 locked specification cards:
 * 1. Glossy Obsidian Custom Rounds entry card
 * 2. Prep Buffer 5-segment selector
 * 3. Independent Alert Volume + Test Bell + 3-way Sound Style
 * 4. Acoustic Mixing (Smart Ducking + Bypass Silent Mode)
 * 5. Combat Controls (Final Warning cycling pill + Glove Mode)
 */
@Composable
fun SettingsDrawer(
    visible: Boolean,
    settings: AppSettings,
    customPlanEnabled: Boolean,
    customRoundCount: Int,
    onClose: () -> Unit,
    onOpenPerRoundPlan: () -> Unit,
    onPrepBufferSelected: (Int) -> Unit,
    onAlertVolumeChanged: (Float) -> Unit,
    onTestBell: () -> Unit,
    onSoundStyleSelected: (SoundStyle) -> Unit,
    onSmartDuckingChanged: (Boolean) -> Unit,
    onBypassSilentChanged: (Boolean) -> Unit,
    onCycleFinalWarning: () -> Unit,
    onGloveModeChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = tween(320),
            initialOffsetY = { it },
        ) + fadeIn(tween(220)),
        exit = slideOutVertically(
            animationSpec = tween(260),
            targetOffsetY = { it },
        ) + fadeOut(tween(180)),
        modifier = modifier
            .fillMaxSize()
            .zIndex(30f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(RingTokens.Colors.CanvasLight)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = RingTokens.Layout.ScreenHorizontalPadding),
        ) {
            Spacer(Modifier.height(RingTokens.Layout.TopBarTopSpacing))

            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(RingTokens.Layout.TopBarHeight),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings),
                    style = RingTypography.ScreenTitle,
                )

                FrostedPill(
                    onClick = onClose,
                    modifier = Modifier.size(RingTokens.Layout.TopBarHeight),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.done),
                        tint = RingTokens.Colors.InkPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // ---- CARD 1: Glossy Obsidian Featured Per-Round Plan Entry ----
                GlossyObsidianButton(
                    onClick = onOpenPerRoundPlan,
                    cornerRadius = RingTokens.Layout.FeaturedCardRadius,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (customPlanEnabled) {
                                                RingTokens.Colors.WorkHoldRing
                                            } else {
                                                RingTokens.Colors.ReadyDot
                                            }
                                        )
                                )
                                Text(
                                    text = stringResource(R.string.per_round_plan),
                                    style = RingTypography.SectionTitle.copy(
                                        color = RingTokens.Colors.OnDark,
                                    ),
                                )
                            }
                            Text(
                                text = if (customPlanEnabled) {
                                    stringResource(R.string.per_round_enabled_subtitle, customRoundCount)
                                } else {
                                    stringResource(R.string.per_round_uniform_subtitle)
                                },
                                style = RingTypography.Subtitle.copy(
                                    color = RingTokens.Colors.OnDarkMuted,
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = RingTokens.Colors.OnDarkMuted,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // ---- CARD 2: Prep Buffer (Off / 3s / 5s / 10s / 15s) ----
                SettingsCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = stringResource(R.string.prep_buffer_title),
                            style = RingTypography.SectionTitle,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(RingTokens.Colors.SoftPillBg)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            TimerOptions.prepBufferSecondsOptions.forEach { sec ->
                                val selected = settings.prepBufferSeconds == sec
                                val label = if (sec == 0) stringResource(R.string.off) else "${sec}s"
                                SegmentedChoiceChip(
                                    label = label,
                                    selected = selected,
                                    onClick = { onPrepBufferSelected(sec) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // ---- CARD 3: Independent Alert Volume + Test Bell + Sound Style ----
                SettingsCard {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.alert_volume_title),
                                    style = RingTypography.SectionTitle,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.alert_volume_subtitle),
                                    style = RingTypography.Subtitle,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(RingTokens.Colors.SoftPillBg)
                                    .clickable(onClick = onTestBell)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = RingTokens.Colors.InkPrimary,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = stringResource(R.string.test_bell),
                                    style = RingTypography.PillLabel.copy(fontSize = 12.sp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Slider(
                                value = settings.alertVolume,
                                onValueChange = onAlertVolumeChanged,
                                valueRange = 0.1f..1.0f,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = RingTokens.Colors.ObsidianBottom,
                                    activeTrackColor = RingTokens.Colors.ObsidianBottom,
                                    inactiveTrackColor = RingTokens.Colors.SecondaryTrackSolid,
                                ),
                            )
                            Text(
                                text = "${(settings.alertVolume * 100f).roundToInt()}%",
                                style = RingTypography.MonoPill.copy(fontSize = 14.sp),
                            )
                        }

                        // 3-way Sound Style selector
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(RingTokens.Colors.SoftPillBg)
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val styles = listOf(
                                SoundStyle.BELL to stringResource(R.string.sound_style_bell),
                                SoundStyle.BUZZER to stringResource(R.string.sound_style_buzzer),
                                SoundStyle.CLAPPER to stringResource(R.string.sound_style_clapper),
                            )
                            styles.forEach { (style, label) ->
                                SegmentedChoiceChip(
                                    label = label,
                                    selected = settings.soundStyle == style,
                                    onClick = { onSoundStyleSelected(style) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // ---- CARD 4: Acoustic Mixing (Smart Ducking + Bypass Silent) ----
                SettingsCard {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        SettingsToggleRow(
                            title = stringResource(R.string.smart_ducking_title),
                            subtitle = stringResource(R.string.smart_ducking_subtitle),
                            checked = settings.smartDucking,
                            onCheckedChange = onSmartDuckingChanged,
                        )
                        HorizontalDivider(color = RingTokens.Colors.Divider, thickness = 1.dp)
                        SettingsToggleRow(
                            title = stringResource(R.string.bypass_silent_title),
                            subtitle = stringResource(R.string.bypass_silent_subtitle),
                            checked = settings.bypassSilentMode,
                            onCheckedChange = onBypassSilentChanged,
                        )
                    }
                }

                // ---- CARD 5: Combat Controls (Final Warning + Glove Mode) ----
                SettingsCard {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onCycleFinalWarning,
                                ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.final_warning_title),
                                    style = RingTypography.SectionTitle,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.final_warning_subtitle),
                                    style = RingTypography.Subtitle,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(RingTokens.Colors.SoftPillBg)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (settings.finalWarningSeconds == 0) {
                                        stringResource(R.string.off)
                                    } else {
                                        "${settings.finalWarningSeconds}s"
                                    },
                                    style = RingTypography.MonoPill.copy(fontSize = 13.sp),
                                )
                            }
                        }

                        HorizontalDivider(color = RingTokens.Colors.Divider, thickness = 1.dp)

                        SettingsToggleRow(
                            title = stringResource(R.string.glove_mode_title),
                            subtitle = stringResource(R.string.glove_mode_subtitle),
                            checked = settings.gloveMode,
                            onCheckedChange = onGloveModeChanged,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    content: @Composable () -> Unit,
) {
    FrostedCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = RingTokens.Layout.SettingsCardRadius,
        surfaceColor = RingTokens.Colors.PillSurface,
        shadowAlpha = 0.06f,
        shadowOffsetY = 8.dp,
        shadowBlur = 18.dp,
    ) {
        Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = RingTypography.SectionTitle,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = RingTypography.Subtitle,
            )
        }
        Spacer(Modifier.width(12.dp))
        SoftObsidianSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun SegmentedChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (selected) RingTokens.Colors.ObsidianBottom else Color.Transparent
    val textColor = if (selected) RingTokens.Colors.OnDark else RingTokens.Colors.InkSecondary

    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = RingTypography.PillLabel.copy(
                fontSize = 12.sp,
                color = textColor,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
