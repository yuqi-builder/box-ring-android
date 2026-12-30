package com.boxring.timer.ui.wheel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.boxring.timer.R
import com.boxring.timer.ui.components.GlossyObsidianButton
import com.boxring.timer.ui.theme.RingTokens
import com.boxring.timer.ui.theme.RingTypography
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max

data class WheelOption(
    val id: String,
    val label: String,
)

/**
 * Strictly decoupled single-dimension wheel picker modal sheet.
 * Displays ONLY the tapped dimension (Rounds, Work, or Rest) with 5-row snap viewport,
 * distance-based scale/opacity attenuation, and live detent tick + haptic feedback.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DecoupledWheelSheet(
    visible: Boolean,
    title: String,
    options: List<WheelOption>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onDetentCrossed: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(50f),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(200)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(RingTokens.Colors.Scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                animationSpec = tween(durationMillis = 320),
                initialOffsetY = { it },
            ) + fadeIn(tween(200)),
            exit = slideOutVertically(
                animationSpec = tween(durationMillis = 240),
                targetOffsetY = { it },
            ) + fadeOut(tween(180)),
        ) {
            if (options.isNotEmpty()) {
                val safeInitial = selectedIndex.coerceIn(0, options.lastIndex)
                val listState = rememberLazyListState(initialFirstVisibleItemIndex = safeInitial)
                val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
                val scope = rememberCoroutineScope()

                var lastReportedIndex by remember(options) { mutableIntStateOf(safeInitial) }

                // Compute centered item index continuously from viewport center
                val centeredIndex by remember(options) {
                    derivedStateOf {
                        val layoutInfo = listState.layoutInfo
                        val visibleItems = layoutInfo.visibleItemsInfo
                        if (visibleItems.isEmpty()) {
                            safeInitial
                        } else {
                            val viewportCenter =
                                (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                            visibleItems.minByOrNull { item ->
                                abs((item.offset + item.size / 2) - viewportCenter)
                            }?.index ?: safeInitial
                        }
                    }
                }

                LaunchedEffect(options) {
                    snapshotFlow { centeredIndex }
                        .distinctUntilChanged()
                        .collect { idx ->
                            if (idx != lastReportedIndex && idx in options.indices) {
                                lastReportedIndex = idx
                                onDetentCrossed()
                                onSelectIndex(idx)
                            }
                        }
                }

                val sheetShape = RoundedCornerShape(
                    topStart = RingTokens.Layout.WheelSheetTopRadius,
                    topEnd = RingTokens.Layout.WheelSheetTopRadius,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(sheetShape)
                        .background(RingTokens.Colors.SheetSurface)
                        .border(1.dp, RingTokens.Colors.HairlineBorder, sheetShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Top grabber bar (40x4dp)
                    Box(
                        modifier = Modifier
                            .size(width = 40.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(Color(0x33191C1F))
                    )

                    Spacer(Modifier.height(14.dp))

                    // Header row: Single-dimension title + Glossy Obsidian Done button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = title,
                            style = RingTypography.SectionTitle.copy(fontSize = 17.sp),
                        )

                        GlossyObsidianButton(
                            onClick = onDismiss,
                            modifier = Modifier.height(38.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.done),
                                style = RingTypography.PrimaryCta.copy(fontSize = 14.sp),
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // 5-row wheel viewport (5 * 52dp = 260dp)
                    val rowHeight = RingTokens.Layout.WheelRowHeight
                    val viewportHeight = rowHeight * 5

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(viewportHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Center soft gray selection pill (16dp radius)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(rowHeight)
                                .clip(RoundedCornerShape(RingTokens.Layout.WheelSelectionRadius))
                                .background(RingTokens.Colors.SoftPillBg)
                        )

                        LazyColumn(
                            state = listState,
                            flingBehavior = flingBehavior,
                            contentPadding = PaddingValues(vertical = rowHeight * 2),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(
                                items = options,
                                key = { _, opt -> opt.id },
                            ) { index, option ->
                                val distance by remember(index) {
                                    derivedStateOf {
                                        val layoutInfo = listState.layoutInfo
                                        val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                                        if (itemInfo == null) {
                                            abs(index - centeredIndex).toFloat()
                                        } else {
                                            val viewportCenter =
                                                (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
                                            val itemCenter = itemInfo.offset + itemInfo.size / 2f
                                            abs(itemCenter - viewportCenter) / itemInfo.size.coerceAtLeast(1)
                                        }
                                    }
                                }
                                val itemScale = max(0.76f, 1.06f - distance * 0.14f)
                                val itemAlpha = max(0.25f, 1.0f - distance * 0.30f)

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(rowHeight)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                        ) {
                                            scope.launch {
                                                listState.animateScrollToItem(index)
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = option.label,
                                        style = RingTypography.WheelItem,
                                        maxLines = 1,
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = itemScale
                                            scaleY = itemScale
                                            alpha = itemAlpha
                                        },
                                    )
                                }
                            }
                        }

                        // Soft top & bottom gradient feathering
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(rowHeight * 1.15f)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(RingTokens.Colors.SheetSurface, Color.Transparent)
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(rowHeight * 1.15f)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, RingTokens.Colors.SheetSurface)
                                    )
                                )
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}
