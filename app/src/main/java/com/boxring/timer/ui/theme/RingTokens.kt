package com.boxring.timer.ui.theme

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.boxring.timer.domain.model.BoutPhase
import com.boxring.timer.domain.model.MotionPreset

/**
 * 1:1 Kotlin mirror of `docs/tokens/design-tokens.json`.
 */
object RingTokens {

    object Colors {
        // Canvas & Surfaces
        val CanvasLight = Color(0xFFECEEF2)
        val SecondaryTrack = Color(0xFFE0E6E8EC.toInt())
        val SecondaryTrackSolid = Color(0xFFE6E8EC)
        val SoftPillBg = Color(0xE0F2F4F8)
        val SoftPillSolid = Color(0xFFF2F4F8)
        val Divider = Color(0x59C7C6CB)

        val HeroCardSurface = Color(0xADFFFFFF)      // rgba(255,255,255,0.68)
        val PillSurface = Color(0xDBFFFFFF)          // rgba(255,255,255,0.86)
        val ActiveDockSurface = Color(0xE0FFFFFF)    // rgba(255,255,255,0.88)
        val SheetSurface = Color(0xF5FFFFFF)         // rgba(255,255,255,0.96)
        val InnerHighlight = Color(0xF5FFFFFF)       // rgba(255,255,255,0.96)
        val HairlineBorder = Color(0xEBFFFFFF)       // rgba(255,255,255,0.92)
        val Scrim = Color(0x26191C1F)                // rgba(25,28,31,0.15)

        // Ink
        val InkPrimary = Color(0xFF191C1F)
        val InkSecondary = Color(0xFF46464B)
        val InkMuted = Color(0xFF585E6B)
        val InactiveSegment = Color(0x7AC7C6CB)      // rgba(199,198,203,0.48)
        val OnDark = Color(0xFFFFFFFF)
        val OnDarkMuted = Color(0xD9E2E2EA)          // rgba(226,226,234,0.85)

        // Glossy Obsidian CTA
        val ObsidianTop = Color(0xFF2E3037)
        val ObsidianBottom = Color(0xFF181A20)
        val ObsidianBorder = Color(0xEB181A20)       // rgba(24,26,32,0.92)
        val ObsidianTopHighlight = Color(0x3DFFFFFF) // rgba(255,255,255,0.24)
        val ObsidianShadowPrimary = Color(0x61181A20)
        val ObsidianShadowSecondary = Color(0x2E181A20)

        // Phase Semantic Colors
        val ReadyDot = Color(0xFFDC3A20)
        val PrepAccent = Color(0xFF585E6B)
        val WorkAccent = Color(0xFF0F9D68)
        val FinalAccent = Color(0xFFD97706)
        val RestAccent = Color(0xFF2563EB)

        // Mist Orbs
        val ReadyMistTop = Color(0xB8DCE2EC)
        val ReadyMistBottom = Color(0xE6FFFFFF)

        val WorkMistTop = Color(0xE6B7F0D8)
        val WorkMistCenter = Color(0xA6B7F0D8)
        val WorkMistBottom = Color(0x80B7F0D8)

        val FinalMistTop = Color(0xEBFDE0B6)
        val FinalMistCenter = Color(0xB8FDE0B6)
        val FinalMistBottom = Color(0x8CFDE0B6)

        val RestMistTop = Color(0xEBC7DCFE)
        val RestMistCenter = Color(0xB3C7DCFE)
        val RestMistBottom = Color(0x85C7DCFE)

        // Dual-action Pause Button Hold Charge Colors (Strictly synced to phase background)
        val PrepHoldRing = Color(0xFFCBD5E1)
        val PrepHoldWashStart = Color(0x5C94A3B8)
        val PrepHoldWashEnd = Color(0x7ACBD5E1)

        val WorkHoldRing = Color(0xFF34D399)
        val WorkHoldWashStart = Color(0x700F9D68)
        val WorkHoldWashEnd = Color(0x9434D399)

        val FinalHoldRing = Color(0xFFFBBF24)
        val FinalHoldWashStart = Color(0x75D97706)
        val FinalHoldWashEnd = Color(0x94FBBF24)

        val RestHoldRing = Color(0xFF60A5FA)
        val RestHoldWashStart = Color(0x752563EB)
        val RestHoldWashEnd = Color(0x9460A5FA)

        // Paused Badge
        val PausedBadgeBg = Color(0x24D97706)
        val PausedBadgeText = Color(0xFFB45309)

        fun phaseAccent(phase: BoutPhase): Color = when (phase) {
            BoutPhase.READY -> ReadyDot
            BoutPhase.PREP -> PrepAccent
            BoutPhase.WORK, BoutPhase.COMPLETE -> WorkAccent
            BoutPhase.FINAL -> FinalAccent
            BoutPhase.REST -> RestAccent
        }

        fun phaseHoldRing(phase: BoutPhase): Color = when (phase) {
            BoutPhase.WORK, BoutPhase.COMPLETE -> WorkHoldRing
            BoutPhase.FINAL -> FinalHoldRing
            BoutPhase.REST -> RestHoldRing
            BoutPhase.PREP, BoutPhase.READY -> PrepHoldRing
        }

        fun phaseHoldWashStart(phase: BoutPhase): Color = when (phase) {
            BoutPhase.WORK, BoutPhase.COMPLETE -> WorkHoldWashStart
            BoutPhase.FINAL -> FinalHoldWashStart
            BoutPhase.REST -> RestHoldWashStart
            BoutPhase.PREP, BoutPhase.READY -> PrepHoldWashStart
        }

        fun phaseHoldWashEnd(phase: BoutPhase): Color = when (phase) {
            BoutPhase.WORK, BoutPhase.COMPLETE -> WorkHoldWashEnd
            BoutPhase.FINAL -> FinalHoldWashEnd
            BoutPhase.REST -> RestHoldWashEnd
            BoutPhase.PREP, BoutPhase.READY -> PrepHoldWashEnd
        }

        fun parseHex(hex: String, fallback: Color = InkMuted): Color {
            return runCatching {
                val clean = hex.removePrefix("#")
                val value = clean.toLong(16)
                when (clean.length) {
                    6 -> Color(0xFF000000L or value)
                    8 -> Color(value)
                    else -> fallback
                }
            }.getOrDefault(fallback)
        }
    }

    object Layout {
        val ScreenHorizontalPadding = 20.dp
        val TopBarHeight = 44.dp
        val TopBarTopSpacing = 12.dp

        val StageBottomPaddingReady = 28.dp
        val StageBottomPaddingActive = 14.dp
        val FooterHeightReady = 132.dp
        val FooterHeightActive = 70.dp

        val HeroCardRadius = 28.dp
        val SettingsCardRadius = 24.dp
        val FeaturedCardRadius = 26.dp
        val WheelSheetTopRadius = 30.dp
        val WheelSelectionRadius = 16.dp
        val WheelRowHeight = 52.dp

        val ActiveDockMaxWidth = 304.dp
        val ActiveDockPaddingHorizontal = 8.dp
        val ActiveDockPaddingVertical = 6.dp
        val ActiveDockGap = 8.dp
        val SideButtonWidth = 76.dp
        val SideButtonHeight = 40.dp
        val CenterPauseHeight = 58.dp
        val CenterPauseMinWidth = 116.dp
    }

    object Motion {
        const val PAUSE_TAP_DEADZONE_MS = 135L
        const val PAUSE_HOLD_END_TOTAL_MS = 800L
        const val PAUSE_HOLD_ELASTIC_CANCEL_MS = 260
        const val WHEEL_BACKGROUND_SCALE = 0.955f
        val WheelBackgroundBlur: Dp = 6.dp
        const val WHEEL_BACKGROUND_OPACITY = 0.62f
        const val MIST_CROSSFADE_MS = 560
        const val SHOCKWAVE_DURATION_MS = 720
        const val CARD_RECOIL_DURATION_MS = 380
        const val CARD_RECOIL_PEAK_SCALE = 1.018f
        const val FINAL_HEARTBEAT_SCALE = 1.028f
        const val PAUSED_DIGITS_OPACITY_MIN = 0.42f
        const val PAUSED_DIGITS_OPACITY_MAX = 0.62f
        const val ROUND_CARD_STAGGER_MS = 45L
        const val READY_DIGITS_SCALE = 1.0f
        const val ACTIVE_DIGITS_SCALE = 1.10f

        fun <T> dockSpring(preset: MotionPreset = MotionPreset.APPLE_CRISP): SpringSpec<T> = when (preset) {
            MotionPreset.APPLE_CRISP -> spring(dampingRatio = 0.84f, stiffness = 360f)
            MotionPreset.DAMINI_BOUNCY -> spring(dampingRatio = 0.72f, stiffness = 300f)
            MotionPreset.SWISS_SNAPPY -> spring(dampingRatio = 0.88f, stiffness = 520f)
        }
    }
}
