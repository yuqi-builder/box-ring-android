package com.boxring.timer.domain.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class RoundConfig(
    val id: String = UUID.randomUUID().toString(),
    val workSeconds: Int = 180,
    val restSeconds: Int = 60,
    val tag: String = "",
    val dotHex: String = "#C7C6CB",
) {
    companion object {
        fun calculateTotalSessionSeconds(plan: List<RoundConfig>): Int {
            if (plan.isEmpty()) return 0
            var total = 0
            plan.forEachIndexed { index, round ->
                total += round.workSeconds.coerceAtLeast(0)
                if (index < plan.lastIndex) {
                    total += round.restSeconds.coerceAtLeast(0)
                }
            }
            return total
        }
    }
}
