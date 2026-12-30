package com.boxring.timer.ui.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.boxring.timer.R

@OptIn(ExperimentalTextApi::class)
object RingTypography {

    val MonoFontFamily: FontFamily = FontFamily(
        Font(
            resId = R.font.red_hat_mono,
            weight = FontWeight.Medium,
            variationSettings = FontVariation.Settings(FontVariation.weight(500)),
        ),
        Font(
            resId = R.font.red_hat_mono,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(FontVariation.weight(600)),
        ),
        Font(
            resId = R.font.red_hat_mono,
            weight = FontWeight.Bold,
            variationSettings = FontVariation.Settings(FontVariation.weight(700)),
        ),
    )

    val SansFontFamily: FontFamily = FontFamily(
        Font(
            resId = R.font.instrument_sans,
            weight = FontWeight.Normal,
            variationSettings = FontVariation.Settings(FontVariation.weight(400)),
        ),
        Font(
            resId = R.font.instrument_sans,
            weight = FontWeight.Medium,
            variationSettings = FontVariation.Settings(FontVariation.weight(500)),
        ),
        Font(
            resId = R.font.instrument_sans,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(FontVariation.weight(600)),
        ),
        Font(
            resId = R.font.instrument_sans,
            weight = FontWeight.Bold,
            variationSettings = FontVariation.Settings(FontVariation.weight(700)),
        ),
    )

    /** Hero MM:SS display digits — strictly tabular-nums + slashed-zero, zero digit roll. */
    val HeroDigits = TextStyle(
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 84.sp,
        lineHeight = 86.sp,
        letterSpacing = (-0.04).em,
        fontFeatureSettings = "tnum, zero",
        color = RingTokens.Colors.InkPrimary,
    )

    /** Compact tabular mono for R01 / 06 pill, parameter values, NEXT preview, totals. */
    val MonoPill = TextStyle(
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum, zero",
        color = RingTokens.Colors.InkPrimary,
    )

    val MonoCaption = TextStyle(
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum, zero",
        color = RingTokens.Colors.InkSecondary,
    )

    val WheelItem = TextStyle(
        fontFamily = MonoFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        fontFeatureSettings = "tnum, zero",
        color = RingTokens.Colors.InkPrimary,
    )

    val ScreenTitle = TextStyle(
        fontFamily = SansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.02).em,
        color = RingTokens.Colors.InkPrimary,
    )

    val SectionTitle = TextStyle(
        fontFamily = SansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        color = RingTokens.Colors.InkPrimary,
    )

    val PhaseBadge = TextStyle(
        fontFamily = SansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.06.em,
        color = RingTokens.Colors.InkSecondary,
    )

    val PillLabel = TextStyle(
        fontFamily = SansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        color = RingTokens.Colors.InkPrimary,
    )

    val Subtitle = TextStyle(
        fontFamily = SansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = RingTokens.Colors.InkMuted,
    )

    val PrimaryCta = TextStyle(
        fontFamily = SansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.01.em,
        color = RingTokens.Colors.OnDark,
    )
}
