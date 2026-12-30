package com.boxring.timer.ui.components

import android.graphics.BlurMaskFilter
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.boxring.timer.ui.theme.RingTokens

/**
 * Draws a porcelain-soft diffused shadow using native Paint BlurMaskFilter so cards and
 * Glossy Obsidian CTAs never look harsh on any Android API 26–36 device.
 */
fun Modifier.softShadow(
    color: Color,
    cornerRadius: Dp,
    blurRadius: Dp,
    offsetY: Dp = 0.dp,
    spread: Dp = 0.dp,
): Modifier = this.drawBehind {
    val blurPx = blurRadius.toPx().coerceAtLeast(1f)
    val offsetYPx = offsetY.toPx()
    val spreadPx = spread.toPx()
    val radiusPx = cornerRadius.toPx()

    drawIntoCanvas { canvas ->
        val paint = Paint()
        val frameworkPaint = paint.asFrameworkPaint()
        frameworkPaint.isAntiAlias = true
        frameworkPaint.color = color.toArgb()
        frameworkPaint.maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
        canvas.drawRoundRect(
            left = -spreadPx,
            top = offsetYPx - spreadPx,
            right = size.width + spreadPx,
            bottom = size.height + offsetYPx + spreadPx,
            radiusX = radiusPx,
            radiusY = radiusPx,
            paint = paint,
        )
    }
}

/**
 * Porcelain-ceramic Frosted Surface with 1dp bright rim and subtle top inner specular highlight.
 */
@Composable
fun FrostedCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = RingTokens.Layout.HeroCardRadius,
    surfaceColor: Color = RingTokens.Colors.HeroCardSurface,
    shadowAlpha: Float = 0.08f,
    shadowOffsetY: Dp = 14.dp,
    shadowBlur: Dp = 28.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .softShadow(
                color = Color(0xFF181A20).copy(alpha = shadowAlpha),
                cornerRadius = cornerRadius,
                blurRadius = shadowBlur,
                offsetY = shadowOffsetY,
                spread = (-4).dp,
            )
            .softShadow(
                color = Color(0xFF181A20).copy(alpha = shadowAlpha * 0.4f),
                cornerRadius = cornerRadius,
                blurRadius = 8.dp,
                offsetY = 3.dp,
            )
            .clip(shape)
            .background(surfaceColor)
            .border(1.dp, RingTokens.Colors.HairlineBorder, shape)
            .drawWithContent {
                drawContent()
                // 1dp top inner ceramic specular highlight
                val radiusPx = cornerRadius.toPx()
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            RingTokens.Colors.InnerHighlight,
                            Color.Transparent,
                        )
                    ),
                    start = Offset(radiusPx * 0.65f, 1.dp.toPx()),
                    end = Offset(size.width - radiusPx * 0.65f, 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            },
        content = content,
    )
}

@Composable
fun FrostedPill(
    modifier: Modifier = Modifier,
    surfaceColor: Color = RingTokens.Colors.PillSurface,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val shape: Shape = CircleShape
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "frostedPillScale",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .softShadow(
                color = Color(0x14181A20),
                cornerRadius = 999.dp,
                blurRadius = 16.dp,
                offsetY = 6.dp,
                spread = (-2).dp,
            )
            .clip(shape)
            .background(surfaceColor)
            .border(1.dp, RingTokens.Colors.HairlineBorder, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * Signature Glossy Obsidian Pill CTA (#2E3037 -> #181A20) with top specular highlight and dual soft shadow.
 */
@Composable
fun GlossyObsidianButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 999.dp,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 480f),
        label = "obsidianPressScale",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.5f
            }
            .softShadow(
                color = RingTokens.Colors.ObsidianShadowPrimary,
                cornerRadius = cornerRadius,
                blurRadius = 24.dp,
                offsetY = 12.dp,
                spread = (-4).dp,
            )
            .softShadow(
                color = RingTokens.Colors.ObsidianShadowSecondary,
                cornerRadius = cornerRadius,
                blurRadius = 8.dp,
                offsetY = 3.dp,
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        RingTokens.Colors.ObsidianTop,
                        RingTokens.Colors.ObsidianBottom,
                    )
                )
            )
            .border(1.dp, RingTokens.Colors.ObsidianBorder, shape)
            .drawWithContent {
                drawContent()
                val inset = (size.height * 0.35f).coerceAtMost(24.dp.toPx())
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
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * Tactile Apple-crisp charcoal switch for Settings cards.
 */
@Composable
fun SoftObsidianSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) RingTokens.Colors.ObsidianBottom else Color(0xFFD5D8DF),
        label = "switchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 460f),
        label = "switchThumb",
    )

    Box(
        modifier = modifier
            .size(width = 48.dp, height = 28.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(24.dp)
                .softShadow(
                    color = Color(0x33181A20),
                    cornerRadius = 999.dp,
                    blurRadius = 4.dp,
                    offsetY = 1.dp,
                )
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

/**
 * Recessed horizontal progress groove background helper for HeroTimerCard.
 */
fun Modifier.recessedTrack(cornerRadius: Dp = 999.dp): Modifier = this
    .clip(RoundedCornerShape(cornerRadius))
    .background(RingTokens.Colors.SecondaryTrack)
    .drawWithContent {
        drawContent()
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0x1A181A20), Color.Transparent),
                startY = 0f,
                endY = 3.dp.toPx(),
            ),
            cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
        )
    }
