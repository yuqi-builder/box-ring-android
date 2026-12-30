package com.boxring.timer.ui.perround

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.boxring.timer.R
import com.boxring.timer.domain.engine.TimeFormatting
import com.boxring.timer.domain.model.RoundConfig
import com.boxring.timer.domain.model.TimerOptions
import com.boxring.timer.ui.components.FrostedCard
import com.boxring.timer.ui.components.FrostedPill
import com.boxring.timer.ui.components.GlossyObsidianButton
import com.boxring.timer.ui.theme.RingTokens
import com.boxring.timer.ui.theme.RingTypography
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Screen 7: Per-Round Orchestration with 45ms staggered card entrance cascade,
 * quick tag cycling + custom tag edit dialog, decoupled wheel triggers,
 * round add/delete, reordering, and live total duration calculation.
 */
@Composable
fun PerRoundPlanScreen(
    visible: Boolean,
    draftPlan: List<RoundConfig>,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onCycleTag: (Int) -> Unit,
    onEditTag: (Int, String) -> Unit,
    onOpenWorkWheel: (Int) -> Unit,
    onOpenRestWheel: (Int) -> Unit,
    onDeleteRound: (Int) -> Unit,
    onMoveRound: (from: Int, to: Int) -> Unit,
    onAddRound: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingTagIndex by remember { mutableStateOf<Int?>(null) }
    var editingTagText by remember { mutableStateOf("") }

    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(
            animationSpec = tween(320),
            initialOffsetX = { it },
        ) + fadeIn(tween(200)),
        exit = slideOutHorizontally(
            animationSpec = tween(260),
            targetOffsetX = { it },
        ) + fadeOut(tween(180)),
        modifier = modifier
            .fillMaxSize()
            .zIndex(40f),
    ) {
        val totalDurationSec = RoundConfig.calculateTotalSessionSeconds(draftPlan)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(RingTokens.Colors.CanvasLight)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = RingTokens.Layout.ScreenHorizontalPadding),
        ) {
            Spacer(Modifier.height(RingTokens.Layout.TopBarTopSpacing))

            // Top Bar: Back to Settings | Title | Glossy Obsidian Save
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(RingTokens.Layout.TopBarHeight),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FrostedPill(
                    onClick = onBack,
                    modifier = Modifier.height(40.dp),
                    contentPadding = PaddingValues(start = 8.dp, end = 14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = null,
                            tint = RingTokens.Colors.InkPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.settings),
                            style = RingTypography.PillLabel.copy(fontSize = 13.sp),
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.per_round_title),
                    style = RingTypography.SectionTitle.copy(fontSize = 17.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                GlossyObsidianButton(
                    onClick = onSave,
                    modifier = Modifier.height(40.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = stringResource(R.string.save),
                        style = RingTypography.PrimaryCta.copy(fontSize = 14.sp),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Summary Row: Round Count + Live Total Duration
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.per_round_summary, draftPlan.size),
                    style = RingTypography.Subtitle,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        R.string.total_duration,
                        TimeFormatting.formatPadded(totalDurationSec),
                    ),
                    style = RingTypography.MonoCaption.copy(
                        fontSize = 13.sp,
                        color = RingTokens.Colors.InkPrimary,
                    ),
                )
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                itemsIndexed(
                    items = draftPlan,
                    key = { _, item -> item.id },
                ) { index, round ->
                    val isLast = index == draftPlan.lastIndex
                    StaggeredRoundCard(
                        index = index,
                        round = round,
                        isFirst = index == 0,
                        isLast = isLast,
                        canDelete = draftPlan.size > 1,
                        onCycleTag = { onCycleTag(index) },
                        onOpenEditTag = {
                            editingTagIndex = index
                            editingTagText = round.tag
                        },
                        onOpenWorkWheel = { onOpenWorkWheel(index) },
                        onOpenRestWheel = { onOpenRestWheel(index) },
                        onMoveUp = { onMoveRound(index, index - 1) },
                        onMoveDown = { onMoveRound(index, index + 1) },
                        onDelete = { onDeleteRound(index) },
                    )
                }

                if (draftPlan.size < TimerOptions.MAX_ROUNDS) {
                    item(key = "add_round_button") {
                        AddRoundDashedButton(onClick = onAddRound)
                    }
                }
            }
        }
    }

    val tagIdx = editingTagIndex
    if (tagIdx != null) {
        AlertDialog(
            onDismissRequest = { editingTagIndex = null },
            title = {
                Text(
                    text = stringResource(R.string.edit_round_tag),
                    style = RingTypography.SectionTitle,
                )
            },
            text = {
                OutlinedTextField(
                    value = editingTagText,
                    onValueChange = { editingTagText = it.take(24) },
                    singleLine = true,
                    placeholder = { Text("Warmup / Jab Only / Burnout") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEditTag(tagIdx, editingTagText)
                        editingTagIndex = null
                    }
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTagIndex = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StaggeredRoundCard(
    index: Int,
    round: RoundConfig,
    isFirst: Boolean,
    isLast: Boolean,
    canDelete: Boolean,
    onCycleTag: () -> Unit,
    onOpenEditTag: () -> Unit,
    onOpenWorkWheel: () -> Unit,
    onOpenRestWheel: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
) {
    // 45ms staggered entrance cascade (translateY +22dp, scale 0.97 -> 1.0, alpha 0 -> 1)
    val offsetY = remember { Animatable(22f) }
    val scale = remember { Animatable(0.97f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        delay((index.coerceAtMost(10)) * RingTokens.Motion.ROUND_CARD_STAGGER_MS)
        launch {
            offsetY.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 360f))
        }
        launch {
            scale.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 360f))
        }
        launch {
            alpha.animateTo(1f, tween(220))
        }
    }

    val dotColor = when {
        index == 0 -> RingTokens.Colors.WorkAccent
        isLast -> RingTokens.Colors.ReadyDot
        else -> RingTokens.Colors.parseHex(round.dotHex, RingTokens.Colors.InkMuted)
    }

    FrostedCard(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = offsetY.value * density
                scaleX = scale.value
                scaleY = scale.value
                this.alpha = alpha.value
            },
        cornerRadius = RingTokens.Layout.SettingsCardRadius,
        surfaceColor = RingTokens.Colors.PillSurface,
        shadowAlpha = 0.06f,
        shadowOffsetY = 8.dp,
        shadowBlur = 18.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top Row: Dot + R01 + Tag Pill (tap cycle, long-press/pencil custom edit) + Reorder + Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                    text = String.format(Locale.US, "R%02d", index + 1),
                    style = RingTypography.MonoPill.copy(fontSize = 15.sp),
                )

                // Topic tag pill: short tap cycles quick tags, long-press edits custom text
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(CircleShape)
                        .background(RingTokens.Colors.SoftPillBg)
                        .combinedClickable(
                            onClick = onCycleTag,
                            onLongClick = onOpenEditTag,
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = round.tag.ifBlank { "Focus" },
                        style = RingTypography.PillLabel.copy(
                            fontSize = 12.sp,
                            color = if (round.tag.isBlank()) RingTokens.Colors.InkMuted else RingTokens.Colors.InkPrimary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.edit_round_tag),
                        tint = RingTokens.Colors.InkMuted,
                        modifier = Modifier
                            .size(12.dp)
                            .clickable(onClick = onOpenEditTag),
                    )
                }

                Spacer(Modifier.weight(1f))

                // Compact Up / Down Reorder Buttons
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = null,
                        tint = if (isFirst) RingTokens.Colors.InactiveSegment else RingTokens.Colors.InkMuted,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !isFirst, onClick = onMoveUp),
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = if (isLast) RingTokens.Colors.InactiveSegment else RingTokens.Colors.InkMuted,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !isLast, onClick = onMoveDown),
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = if (canDelete) RingTokens.Colors.InkMuted else RingTokens.Colors.InactiveSegment,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canDelete, onClick = onDelete),
                )
            }

            // Bottom Row: Work & Rest Decoupled Wheel Triggers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                RoundDurationButton(
                    label = stringResource(R.string.work),
                    value = TimeFormatting.formatShort(round.workSeconds),
                    enabled = true,
                    onClick = onOpenWorkWheel,
                    modifier = Modifier.weight(1f),
                )

                if (isLast) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(RingTokens.Colors.SoftPillBg.copy(alpha = 0.55f))
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.no_rest_final_round),
                            style = RingTypography.Subtitle.copy(
                                fontSize = 11.sp,
                                color = RingTokens.Colors.InkMuted.copy(alpha = 0.72f),
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    RoundDurationButton(
                        label = stringResource(R.string.rest),
                        value = TimeFormatting.formatShort(round.restSeconds),
                        enabled = true,
                        onClick = onOpenRestWheel,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun RoundDurationButton(
    label: String,
    value: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(RingTokens.Colors.SoftPillBg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = RingTypography.Subtitle.copy(fontSize = 12.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = RingTypography.MonoPill.copy(fontSize = 14.sp),
            maxLines = 1,
        )
    }
}

@Composable
private fun AddRoundDashedButton(
    onClick: () -> Unit,
) {
    val radius = 20.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(radius))
            .background(RingTokens.Colors.HeroCardSurface)
            .drawBehind {
                drawRoundRect(
                    color = Color(0x55585E6B),
                    cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
                    ),
                )
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.add_round),
            style = RingTypography.PillLabel.copy(
                fontSize = 14.sp,
                color = RingTokens.Colors.InkPrimary,
            ),
        )
    }
}
