package com.boxring.timer.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Tactile choreography engine using VibrationEffect.Composition primitives on API 30+
 * with graceful fallback waveforms on API 26–29 or devices without specific primitives.
 */
class HapticsEngine(context: Context) {

    private val vibrator: Vibrator? = run {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private val canVibrate: Boolean
        get() = vibrator?.hasVibrator() == true

    /** Wheel detent, switch toggle, skip action. */
    fun selectionTick() {
        if (!canVibrate) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supportsPrimitives(VibrationEffect.Composition.PRIMITIVE_TICK)) {
            val effect = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.55f)
                .compose()
            vibrateSafely(effect)
        } else {
            vibrateSafely(VibrationEffect.createOneShot(12L, 70))
        }
    }

    /** Start bout, short tap pause/resume, redo, completed 0.8s hold reset. */
    fun mechanicalConfirm() {
        if (!canVibrate) return
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                supportsPrimitives(VibrationEffect.Composition.PRIMITIVE_THUD) -> {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.85f)
                    .compose()
                vibrateSafely(effect)
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                supportsPrimitives(VibrationEffect.Composition.PRIMITIVE_CLICK) -> {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.85f)
                    .compose()
                vibrateSafely(effect)
            }
            else -> vibrateSafely(VibrationEffect.createOneShot(26L, 170))
        }
    }

    /** Round start bell: metallic strike + decaying resonance. */
    fun roundStartBell() {
        if (!canVibrate) return
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                supportsPrimitives(
                    VibrationEffect.Composition.PRIMITIVE_CLICK,
                    VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                ) -> {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.45f, 50)
                    .compose()
                vibrateSafely(effect)
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                supportsPrimitives(VibrationEffect.Composition.PRIMITIVE_CLICK) -> {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.45f, 50)
                    .compose()
                vibrateSafely(effect)
            }
            else -> {
                val timings = longArrayOf(0L, 45L, 50L, 90L)
                val amps = intArrayOf(0, 240, 0, 120)
                vibrateSafely(VibrationEffect.createWaveform(timings, amps, -1))
            }
        }
    }

    /** Final 10s / 30s clapper: triple urgent rise spaced 130ms. */
    fun finalWarningClapper() {
        if (!canVibrate) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            supportsPrimitives(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE)
        ) {
            val effect = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.85f)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.85f, 130)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.90f, 130)
                .compose()
            vibrateSafely(effect)
        } else {
            val timings = longArrayOf(0L, 30L, 100L, 30L, 100L, 35L)
            val amps = intArrayOf(0, 200, 0, 210, 0, 230)
            vibrateSafely(VibrationEffect.createWaveform(timings, amps, -1))
        }
    }

    /** Round end into rest: double heavy thud spaced 240ms. */
    fun roundEndRest() {
        if (!canVibrate) return
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                supportsPrimitives(VibrationEffect.Composition.PRIMITIVE_THUD) -> {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.95f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.95f, 240)
                    .compose()
                vibrateSafely(effect)
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                supportsPrimitives(VibrationEffect.Composition.PRIMITIVE_CLICK) -> {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.95f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.95f, 240)
                    .compose()
                vibrateSafely(effect)
            }
            else -> {
                val timings = longArrayOf(0L, 50L, 190L, 50L)
                val amps = intArrayOf(0, 230, 0, 230)
                vibrateSafely(VibrationEffect.createWaveform(timings, amps, -1))
            }
        }
    }

    /** Session complete: triple thud spaced 240ms. */
    fun sessionComplete() {
        if (!canVibrate) return
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                supportsPrimitives(VibrationEffect.Composition.PRIMITIVE_THUD) -> {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, 240)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, 240)
                    .compose()
                vibrateSafely(effect)
            }
            else -> {
                val timings = longArrayOf(0L, 55L, 185L, 55L, 185L, 65L)
                val amps = intArrayOf(0, 240, 0, 240, 0, 255)
                vibrateSafely(VibrationEffect.createWaveform(timings, amps, -1))
            }
        }
    }

    /** Escalating heartbeat micro-pulse during 135ms..800ms hold-to-end charge. */
    fun holdChargePulse(progress: Float) {
        if (!canVibrate) return
        val clamped = progress.coerceIn(0f, 1f)
        val scale = 0.35f + clamped * 0.60f
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                supportsPrimitives(VibrationEffect.Composition.PRIMITIVE_LOW_TICK) -> {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scale)
                    .compose()
                vibrateSafely(effect)
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                supportsPrimitives(VibrationEffect.Composition.PRIMITIVE_TICK) -> {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, scale)
                    .compose()
                vibrateSafely(effect)
            }
            else -> {
                val amp = (65 + (clamped * 155f)).toInt().coerceIn(40, 255)
                vibrateSafely(VibrationEffect.createOneShot(14L, amp))
            }
        }
    }

    private fun supportsPrimitives(vararg primitives: Int): Boolean {
        val vib = vibrator ?: return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return runCatching { vib.areAllPrimitivesSupported(*primitives) }.getOrDefault(false)
    }

    private fun vibrateSafely(effect: VibrationEffect) {
        runCatching { vibrator?.vibrate(effect) }
    }
}
