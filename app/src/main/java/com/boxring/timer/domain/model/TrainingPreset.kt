package com.boxring.timer.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class TrainingPreset(
    val id: String,
    val name: String,
    val dotHex: String,
    val rounds: Int,
    val workSeconds: Int,
    val restSeconds: Int,
    val isInfinite: Boolean = false,
    val customPlan: List<RoundConfig>? = null,
    val isBuiltIn: Boolean = true,
) {
    fun effectivePlan(): List<RoundConfig> {
        val custom = customPlan
        if (!custom.isNullOrEmpty()) return custom
        val count = rounds.coerceIn(1, TimerOptions.MAX_ROUNDS)
        return List(count) { idx ->
            RoundConfig(
                id = "${id}_r_${idx + 1}",
                workSeconds = workSeconds,
                restSeconds = if (idx == count - 1 && !isInfinite) 0 else restSeconds,
                tag = "",
                dotHex = dotHex,
            )
        }
    }
}

object TimerOptions {
    const val MIN_ROUNDS = 1
    const val MAX_ROUNDS = 20

    val roundsOptions: List<Int> = (MIN_ROUNDS..MAX_ROUNDS).toList()

    val workDurationSecondsOptions: List<Int> = listOf(
        30, 45, 60, 75, 90, 105, 120, 135, 150, 165, 180, 195, 210, 225, 240, 270, 300, 360
    )

    val restDurationSecondsOptions: List<Int> = listOf(
        0, 15, 30, 45, 60, 75, 90, 105, 120, 150, 180
    )

    val prepBufferSecondsOptions: List<Int> = listOf(0, 3, 5, 10, 15)

    val finalWarningSecondsOptions: List<Int> = listOf(10, 30, 0)

    val quickRoundTags: List<String> = listOf(
        "Warmup",
        "Jab Only",
        "Heavy Bag",
        "Combos",
        "Defense",
        "Counter",
        "Footwork",
        "Burnout",
    )
}

object BuiltInPresets {
    val heavyBag = TrainingPreset(
        id = "heavy_bag",
        name = "Heavy Bag",
        dotHex = "#DC3A20",
        rounds = 6,
        workSeconds = 180,
        restSeconds = 60,
        customPlan = listOf(
            RoundConfig(id = "hb_1", workSeconds = 120, restSeconds = 45, tag = "Warmup", dotHex = "#0F9D68"),
            RoundConfig(id = "hb_2", workSeconds = 180, restSeconds = 60, tag = "Jab Only", dotHex = "#C7C6CB"),
            RoundConfig(id = "hb_3", workSeconds = 180, restSeconds = 60, tag = "Heavy Bag", dotHex = "#C7C6CB"),
            RoundConfig(id = "hb_4", workSeconds = 180, restSeconds = 60, tag = "Defense", dotHex = "#C7C6CB"),
            RoundConfig(id = "hb_5", workSeconds = 180, restSeconds = 60, tag = "Counter", dotHex = "#C7C6CB"),
            RoundConfig(id = "hb_6", workSeconds = 210, restSeconds = 0, tag = "Burnout", dotHex = "#DC3A20"),
        ),
    )

    val sparring = TrainingPreset(
        id = "sparring",
        name = "Sparring",
        dotHex = "#0F9D68",
        rounds = 8,
        workSeconds = 180,
        restSeconds = 60,
        customPlan = null,
    )

    val shadowbox = TrainingPreset(
        id = "shadowbox",
        name = "Shadowbox",
        dotHex = "#2563EB",
        rounds = 4,
        workSeconds = 120,
        restSeconds = 45,
        customPlan = null,
    )

    val muayThai = TrainingPreset(
        id = "muay_thai",
        name = "Muay Thai",
        dotHex = "#D97706",
        rounds = 5,
        workSeconds = 180,
        restSeconds = 120,
        customPlan = null,
    )

    val proBoxing = TrainingPreset(
        id = "pro_boxing",
        name = "Pro Boxing",
        dotHex = "#181A20",
        rounds = 12,
        workSeconds = 180,
        restSeconds = 60,
        customPlan = null,
    )

    val all: List<TrainingPreset> = listOf(
        heavyBag,
        sparring,
        shadowbox,
        muayThai,
        proBoxing,
    )

    fun byId(id: String): TrainingPreset = all.firstOrNull { it.id == id } ?: heavyBag
}
