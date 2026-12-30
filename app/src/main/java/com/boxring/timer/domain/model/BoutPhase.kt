package com.boxring.timer.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class BoutPhase {
    READY,
    PREP,
    WORK,
    FINAL,
    REST,
    COMPLETE;

    val isActive: Boolean
        get() = this == PREP || this == WORK || this == FINAL || this == REST

    val isStageExpanded: Boolean
        get() = isActive || this == COMPLETE
}
