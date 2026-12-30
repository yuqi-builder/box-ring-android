package com.boxring.timer.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class SoundStyle {
    BELL,
    BUZZER,
    CLAPPER
}

@Serializable
enum class MotionPreset {
    APPLE_CRISP,
    DAMINI_BOUNCY,
    SWISS_SNAPPY
}

@Serializable
data class AppSettings(
    val prepBufferSeconds: Int = 5,
    val alertVolume: Float = 0.85f,
    val soundStyle: SoundStyle = SoundStyle.BELL,
    val smartDucking: Boolean = true,
    val bypassSilentMode: Boolean = true,
    val finalWarningSeconds: Int = 10,
    val gloveMode: Boolean = true,
    val motionPreset: MotionPreset = MotionPreset.APPLE_CRISP,
)

@Serializable
data class PersistedAppState(
    val activePresetId: String = BuiltInPresets.heavyBag.id,
    val rounds: Int = BuiltInPresets.heavyBag.rounds,
    val workSeconds: Int = BuiltInPresets.heavyBag.workSeconds,
    val restSeconds: Int = BuiltInPresets.heavyBag.restSeconds,
    val isInfinite: Boolean = false,
    val customPlanEnabled: Boolean = true,
    val customPlan: List<RoundConfig> = BuiltInPresets.heavyBag.customPlan.orEmpty(),
    val userPresets: List<TrainingPreset> = emptyList(),
    val settings: AppSettings = AppSettings(),
) {
    fun resolvePlan(): List<RoundConfig> {
        if (customPlanEnabled && customPlan.isNotEmpty()) {
            return customPlan
        }
        val count = if (isInfinite) 1 else rounds.coerceIn(TimerOptions.MIN_ROUNDS, TimerOptions.MAX_ROUNDS)
        val dotHex = resolveActivePreset().dotHex
        return List(count) { idx ->
            RoundConfig(
                id = "uniform_${idx + 1}",
                workSeconds = workSeconds,
                restSeconds = if (!isInfinite && idx == count - 1) 0 else restSeconds,
                tag = "",
                dotHex = dotHex,
            )
        }
    }

    fun resolveActivePreset(): TrainingPreset {
        val all = BuiltInPresets.all + userPresets
        return all.firstOrNull { it.id == activePresetId } ?: BuiltInPresets.heavyBag
    }

    fun displayFirstWorkSeconds(): Int {
        return if (customPlanEnabled && customPlan.isNotEmpty()) {
            customPlan.first().workSeconds
        } else {
            workSeconds
        }
    }

    fun displayFirstRestSeconds(): Int {
        return if (customPlanEnabled && customPlan.isNotEmpty()) {
            customPlan.first().restSeconds
        } else {
            restSeconds
        }
    }

    fun displayRoundsCount(): Int {
        return if (customPlanEnabled && customPlan.isNotEmpty()) {
            customPlan.size
        } else {
            rounds
        }
    }
}
