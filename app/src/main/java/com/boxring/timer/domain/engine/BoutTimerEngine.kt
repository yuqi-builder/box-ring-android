package com.boxring.timer.domain.engine

import com.boxring.timer.domain.model.AppSettings
import com.boxring.timer.domain.model.BoutPhase
import com.boxring.timer.domain.model.BuiltInPresets
import com.boxring.timer.domain.model.RoundConfig
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.ceil

sealed interface BoutEvent {
    data class StartBell(val phase: BoutPhase) : BoutEvent
    data object FinalWarningClapper : BoutEvent
    data object RoundEndDoubleBell : BoutEvent
    data object SessionCompleteTripleBell : BoutEvent
    data class CountdownTick(val secondsLeft: Int, val phase: BoutPhase) : BoutEvent
    data class ManualRedo(val isWorkPhase: Boolean) : BoutEvent
    data object ManualSkip : BoutEvent
    data class PausedToggled(val isPaused: Boolean) : BoutEvent
    data object ResetToHome : BoutEvent
}

data class BoutTimerState(
    val phase: BoutPhase = BoutPhase.READY,
    val roundIndex: Int = 0,
    val totalRounds: Int = 6,
    val isInfinite: Boolean = false,
    val isPaused: Boolean = false,
    val remainingMs: Long = 120_000L,
    val phaseDurationMs: Long = 120_000L,
    val phaseEndElapsedMs: Long? = null,
    val plan: List<RoundConfig> = BuiltInPresets.heavyBag.effectivePlan(),
    val warnSeconds: Int = 10,
    val prepSeconds: Int = 5,
    val finalTriggeredInRound: Boolean = false,
    val pausedAtElapsedMs: Long? = null,
) {
    val currentRoundNumber: Int
        get() = roundIndex + 1

    val currentRoundConfig: RoundConfig
        get() {
            if (plan.isEmpty()) return RoundConfig(workSeconds = 180, restSeconds = 60)
            val safeIdx = if (isInfinite) roundIndex % plan.size else roundIndex.coerceIn(0, plan.lastIndex)
            return plan[safeIdx]
        }

    val nextRoundConfig: RoundConfig?
        get() {
            if (plan.isEmpty()) return null
            return if (isInfinite) {
                plan[(roundIndex + 1) % plan.size]
            } else {
                plan.getOrNull(roundIndex + 1)
            }
        }

    val nextRoundNumber: Int
        get() = roundIndex + 2

    val remainingDisplaySeconds: Int
        get() = TimeFormatting.ceilSeconds(remainingMs)

    val formattedTime: String
        get() = TimeFormatting.formatPadded(remainingDisplaySeconds)

    val progress: Float
        get() {
            if (phaseDurationMs <= 0L) return 0f
            return (1f - (remainingMs.toFloat() / phaseDurationMs.toFloat())).coerceIn(0f, 1f)
        }

    val totalSessionDurationSeconds: Int
        get() = RoundConfig.calculateTotalSessionSeconds(plan)
}

object TimeFormatting {
    fun ceilSeconds(remainingMs: Long): Int {
        if (remainingMs <= 0L) return 0
        return ceil(remainingMs / 1000.0).toInt().coerceAtLeast(0)
    }

    /** Strict MM:SS format (never milliseconds). */
    fun formatPadded(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    /** Compact M:SS format for pills and round cards (e.g. 3:00, 0:45). */
    fun formatShort(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }
}

class BoutTimerEngine(
    private val clock: MonotonicClock = ElapsedRealtimeClock,
    initialPlan: List<RoundConfig> = BuiltInPresets.heavyBag.effectivePlan(),
    initialIsInfinite: Boolean = false,
    initialSettings: AppSettings = AppSettings(),
) {
    private val lock = Any()

    private var configuredPlan: List<RoundConfig> = sanitizePlan(initialPlan)
    private var configuredIsInfinite: Boolean = initialIsInfinite
    private var configuredSettings: AppSettings = initialSettings
    private var lastCountdownTickSec: Int? = null

    private val _state = MutableStateFlow(buildReadyState())
    val state: StateFlow<BoutTimerState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<BoutEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<BoutEvent> = _events.asSharedFlow()

    fun updateConfiguration(
        plan: List<RoundConfig>,
        isInfinite: Boolean,
        settings: AppSettings,
    ) = synchronized(lock) {
        configuredPlan = sanitizePlan(plan)
        configuredIsInfinite = isInfinite
        configuredSettings = settings

        val current = _state.value
        if (current.phase == BoutPhase.READY || current.phase == BoutPhase.COMPLETE) {
            if (current.phase == BoutPhase.READY) {
                _state.value = buildReadyState()
            } else {
                _state.value = current.copy(
                    warnSeconds = settings.finalWarningSeconds,
                    prepSeconds = settings.prepBufferSeconds,
                )
            }
        } else {
            _state.value = current.copy(
                warnSeconds = settings.finalWarningSeconds,
                prepSeconds = settings.prepBufferSeconds,
            )
        }
    }

    fun startBout() = synchronized(lock) {
        val now = clock.elapsedRealtimeMs()
        val plan = configuredPlan
        val isInfinite = configuredIsInfinite
        val prepSec = configuredSettings.prepBufferSeconds.coerceAtLeast(0)
        val warnSec = configuredSettings.finalWarningSeconds.coerceAtLeast(0)
        val firstRound = plan.first()
        lastCountdownTickSec = null

        if (prepSec > 0) {
            val prepMs = prepSec * 1000L
            _state.value = BoutTimerState(
                phase = BoutPhase.PREP,
                roundIndex = 0,
                totalRounds = plan.size,
                isInfinite = isInfinite,
                isPaused = false,
                remainingMs = prepMs,
                phaseDurationMs = prepMs,
                phaseEndElapsedMs = now + prepMs,
                plan = plan,
                warnSeconds = warnSec,
                prepSeconds = prepSec,
                finalTriggeredInRound = false,
                pausedAtElapsedMs = null,
            )
            // No bell when entering prep buffer; if prepSec <= 3, allow immediate tick on first tick() or now
            if (prepSec <= 3) {
                lastCountdownTickSec = prepSec
                emitEvent(BoutEvent.CountdownTick(prepSec, BoutPhase.PREP))
            }
        } else {
            val workMs = firstRound.workSeconds.coerceAtLeast(1) * 1000L
            _state.value = BoutTimerState(
                phase = BoutPhase.WORK,
                roundIndex = 0,
                totalRounds = plan.size,
                isInfinite = isInfinite,
                isPaused = false,
                remainingMs = workMs,
                phaseDurationMs = workMs,
                phaseEndElapsedMs = now + workMs,
                plan = plan,
                warnSeconds = warnSec,
                prepSeconds = prepSec,
                finalTriggeredInRound = false,
                pausedAtElapsedMs = null,
            )
            emitEvent(BoutEvent.StartBell(BoutPhase.WORK))
        }
    }

    fun tick() = synchronized(lock) {
        var cur = _state.value
        if (!cur.phase.isActive || cur.isPaused) return
        val endAnchor = cur.phaseEndElapsedMs ?: return

        val now = clock.elapsedRealtimeMs()
        var currentEnd = endAnchor
        var transitions = 0
        var latestTransitionEvent: BoutEvent? = null

        while (cur.phase.isActive) {
            val rem = currentEnd - now
            if (rem > 0L) {
                // Still inside current phase.
                var nextPhase = cur.phase
                var nextFinalTriggered = cur.finalTriggeredInRound

                // Check WORK -> FINAL transition (only if workDuration > warnSeconds).
                val workSec = cur.currentRoundConfig.workSeconds
                if (
                    cur.phase == BoutPhase.WORK &&
                    cur.warnSeconds > 0 &&
                    !cur.finalTriggeredInRound &&
                    workSec > cur.warnSeconds &&
                    rem <= cur.warnSeconds * 1000L
                ) {
                    nextPhase = BoutPhase.FINAL
                    nextFinalTriggered = true
                    if (transitions == 0) {
                        emitEvent(BoutEvent.FinalWarningClapper)
                    }
                }

                // Check 3-2-1 countdown ticks in PREP / REST (only when not skipping multiple phases).
                if (transitions == 0 && (nextPhase == BoutPhase.PREP || nextPhase == BoutPhase.REST)) {
                    val displaySec = TimeFormatting.ceilSeconds(rem)
                    if (displaySec in 1..3 && displaySec != lastCountdownTickSec) {
                        lastCountdownTickSec = displaySec
                        emitEvent(BoutEvent.CountdownTick(displaySec, nextPhase))
                    }
                }

                cur = cur.copy(
                    phase = nextPhase,
                    remainingMs = rem,
                    phaseEndElapsedMs = currentEnd,
                    finalTriggeredInRound = nextFinalTriggered,
                )
                break
            } else {
                // Phase completed at exact monotonic anchor `currentEnd`.
                val completedAnchor = currentEnd
                lastCountdownTickSec = null
                transitions++

                when (cur.phase) {
                    BoutPhase.PREP -> {
                        val firstWorkMs = cur.currentRoundConfig.workSeconds.coerceAtLeast(1) * 1000L
                        currentEnd = completedAnchor + firstWorkMs
                        cur = cur.copy(
                            phase = BoutPhase.WORK,
                            roundIndex = 0,
                            remainingMs = firstWorkMs,
                            phaseDurationMs = firstWorkMs,
                            phaseEndElapsedMs = currentEnd,
                            finalTriggeredInRound = false,
                        )
                        latestTransitionEvent = BoutEvent.StartBell(BoutPhase.WORK)
                    }

                    BoutPhase.WORK, BoutPhase.FINAL -> {
                        val isLastRound = !cur.isInfinite && cur.roundIndex >= cur.plan.lastIndex
                        if (isLastRound) {
                            cur = cur.copy(
                                phase = BoutPhase.COMPLETE,
                                isPaused = false,
                                remainingMs = 0L,
                                phaseEndElapsedMs = null,
                                pausedAtElapsedMs = null,
                            )
                            latestTransitionEvent = BoutEvent.SessionCompleteTripleBell
                            break
                        } else {
                            val restSec = cur.currentRoundConfig.restSeconds.coerceAtLeast(0)
                            if (restSec > 0) {
                                val restMs = restSec * 1000L
                                currentEnd = completedAnchor + restMs
                                cur = cur.copy(
                                    phase = BoutPhase.REST,
                                    remainingMs = restMs,
                                    phaseDurationMs = restMs,
                                    phaseEndElapsedMs = currentEnd,
                                    finalTriggeredInRound = false,
                                )
                                latestTransitionEvent = BoutEvent.RoundEndDoubleBell
                            } else {
                                // Zero rest: seamlessly jump to next round WORK without flashing REST.
                                val nextIdx = cur.roundIndex + 1
                                val nextRound = resolveRound(cur.plan, nextIdx, cur.isInfinite)
                                val nextWorkMs = nextRound.workSeconds.coerceAtLeast(1) * 1000L
                                currentEnd = completedAnchor + nextWorkMs
                                cur = cur.copy(
                                    phase = BoutPhase.WORK,
                                    roundIndex = nextIdx,
                                    remainingMs = nextWorkMs,
                                    phaseDurationMs = nextWorkMs,
                                    phaseEndElapsedMs = currentEnd,
                                    finalTriggeredInRound = false,
                                )
                                latestTransitionEvent = BoutEvent.StartBell(BoutPhase.WORK)
                            }
                        }
                    }

                    BoutPhase.REST -> {
                        val nextIdx = cur.roundIndex + 1
                        val nextRound = resolveRound(cur.plan, nextIdx, cur.isInfinite)
                        val nextWorkMs = nextRound.workSeconds.coerceAtLeast(1) * 1000L
                        currentEnd = completedAnchor + nextWorkMs
                        cur = cur.copy(
                            phase = BoutPhase.WORK,
                            roundIndex = nextIdx,
                            remainingMs = nextWorkMs,
                            phaseDurationMs = nextWorkMs,
                            phaseEndElapsedMs = currentEnd,
                            finalTriggeredInRound = false,
                        )
                        latestTransitionEvent = BoutEvent.StartBell(BoutPhase.WORK)
                    }

                    BoutPhase.READY, BoutPhase.COMPLETE -> break
                }
            }
        }

        _state.value = cur

        // Emit transition audio/haptic ONLY if 1 normal transition occurred, or if background catch-up landed on COMPLETE.
        // Never stack historical bells when catching up across multiple phases in background sleep.
        if (transitions == 1 && latestTransitionEvent != null) {
            emitEvent(latestTransitionEvent)
        } else if (transitions > 1 && cur.phase == BoutPhase.COMPLETE) {
            emitEvent(BoutEvent.SessionCompleteTripleBell)
        }
    }

    fun pause() = synchronized(lock) {
        val cur = _state.value
        if (!cur.phase.isActive || cur.isPaused) return
        tick()
        val updated = _state.value
        if (!updated.phase.isActive) return
        val now = clock.elapsedRealtimeMs()
        _state.value = updated.copy(
            isPaused = true,
            phaseEndElapsedMs = null,
            pausedAtElapsedMs = now,
        )
        emitEvent(BoutEvent.PausedToggled(isPaused = true))
    }

    fun resume() = synchronized(lock) {
        val cur = _state.value
        if (!cur.phase.isActive || !cur.isPaused) return
        val now = clock.elapsedRealtimeMs()
        _state.value = cur.copy(
            isPaused = false,
            phaseEndElapsedMs = now + cur.remainingMs,
            pausedAtElapsedMs = null,
        )
        emitEvent(BoutEvent.PausedToggled(isPaused = false))
    }

    fun togglePause() = synchronized(lock) {
        val cur = _state.value
        if (!cur.phase.isActive) return
        if (cur.isPaused) resume() else pause()
    }

    fun redoCurrentPhase() = synchronized(lock) {
        val cur = _state.value
        if (!cur.phase.isActive) return
        val now = clock.elapsedRealtimeMs()
        lastCountdownTickSec = null

        val targetPhase = if (cur.phase == BoutPhase.FINAL) BoutPhase.WORK else cur.phase
        val durationMs = when (targetPhase) {
            BoutPhase.PREP -> cur.prepSeconds.coerceAtLeast(1) * 1000L
            BoutPhase.REST -> cur.currentRoundConfig.restSeconds.coerceAtLeast(1) * 1000L
            else -> cur.currentRoundConfig.workSeconds.coerceAtLeast(1) * 1000L
        }

        _state.value = cur.copy(
            phase = targetPhase,
            isPaused = false,
            remainingMs = durationMs,
            phaseDurationMs = durationMs,
            phaseEndElapsedMs = now + durationMs,
            finalTriggeredInRound = false,
            pausedAtElapsedMs = null,
        )

        if (targetPhase == BoutPhase.WORK) {
            emitEvent(BoutEvent.StartBell(BoutPhase.WORK))
        } else {
            emitEvent(BoutEvent.ManualRedo(isWorkPhase = false))
        }
    }

    fun skipCurrentPhase() = synchronized(lock) {
        val cur = _state.value
        if (!cur.phase.isActive) return
        val now = clock.elapsedRealtimeMs()
        lastCountdownTickSec = null

        when (cur.phase) {
            BoutPhase.PREP -> {
                val workMs = cur.currentRoundConfig.workSeconds.coerceAtLeast(1) * 1000L
                _state.value = cur.copy(
                    phase = BoutPhase.WORK,
                    roundIndex = 0,
                    isPaused = false,
                    remainingMs = workMs,
                    phaseDurationMs = workMs,
                    phaseEndElapsedMs = now + workMs,
                    finalTriggeredInRound = false,
                    pausedAtElapsedMs = null,
                )
                emitEvent(BoutEvent.StartBell(BoutPhase.WORK))
            }

            BoutPhase.WORK, BoutPhase.FINAL -> {
                val isLastRound = !cur.isInfinite && cur.roundIndex >= cur.plan.lastIndex
                if (isLastRound) {
                    _state.value = cur.copy(
                        phase = BoutPhase.COMPLETE,
                        isPaused = false,
                        remainingMs = 0L,
                        phaseEndElapsedMs = null,
                        pausedAtElapsedMs = null,
                    )
                    emitEvent(BoutEvent.SessionCompleteTripleBell)
                } else {
                    val restSec = cur.currentRoundConfig.restSeconds.coerceAtLeast(0)
                    if (restSec > 0) {
                        val restMs = restSec * 1000L
                        _state.value = cur.copy(
                            phase = BoutPhase.REST,
                            isPaused = false,
                            remainingMs = restMs,
                            phaseDurationMs = restMs,
                            phaseEndElapsedMs = now + restMs,
                            finalTriggeredInRound = false,
                            pausedAtElapsedMs = null,
                        )
                        emitEvent(BoutEvent.ManualSkip)
                    } else {
                        val nextIdx = cur.roundIndex + 1
                        val nextRound = resolveRound(cur.plan, nextIdx, cur.isInfinite)
                        val nextWorkMs = nextRound.workSeconds.coerceAtLeast(1) * 1000L
                        _state.value = cur.copy(
                            phase = BoutPhase.WORK,
                            roundIndex = nextIdx,
                            isPaused = false,
                            remainingMs = nextWorkMs,
                            phaseDurationMs = nextWorkMs,
                            phaseEndElapsedMs = now + nextWorkMs,
                            finalTriggeredInRound = false,
                            pausedAtElapsedMs = null,
                        )
                        emitEvent(BoutEvent.StartBell(BoutPhase.WORK))
                    }
                }
            }

            BoutPhase.REST -> {
                val nextIdx = cur.roundIndex + 1
                val nextRound = resolveRound(cur.plan, nextIdx, cur.isInfinite)
                val nextWorkMs = nextRound.workSeconds.coerceAtLeast(1) * 1000L
                _state.value = cur.copy(
                    phase = BoutPhase.WORK,
                    roundIndex = nextIdx,
                    isPaused = false,
                    remainingMs = nextWorkMs,
                    phaseDurationMs = nextWorkMs,
                    phaseEndElapsedMs = now + nextWorkMs,
                    finalTriggeredInRound = false,
                    pausedAtElapsedMs = null,
                )
                emitEvent(BoutEvent.StartBell(BoutPhase.WORK))
            }

            BoutPhase.READY, BoutPhase.COMPLETE -> Unit
        }
    }

    fun resetToHome() = synchronized(lock) {
        lastCountdownTickSec = null
        _state.value = buildReadyState()
        emitEvent(BoutEvent.ResetToHome)
    }

    fun isKeepScreenOnRequired(): Boolean = synchronized(lock) {
        val cur = _state.value
        if (!cur.phase.isActive) return false
        if (!cur.isPaused) return true
        val pausedAt = cur.pausedAtElapsedMs ?: return false
        return (clock.elapsedRealtimeMs() - pausedAt) < KEEP_SCREEN_ON_PAUSE_GRACE_MS
    }

    private fun buildReadyState(): BoutTimerState {
        val firstWorkMs = configuredPlan.first().workSeconds.coerceAtLeast(1) * 1000L
        return BoutTimerState(
            phase = BoutPhase.READY,
            roundIndex = 0,
            totalRounds = configuredPlan.size,
            isInfinite = configuredIsInfinite,
            isPaused = false,
            remainingMs = firstWorkMs,
            phaseDurationMs = firstWorkMs,
            phaseEndElapsedMs = null,
            plan = configuredPlan,
            warnSeconds = configuredSettings.finalWarningSeconds,
            prepSeconds = configuredSettings.prepBufferSeconds,
            finalTriggeredInRound = false,
            pausedAtElapsedMs = null,
        )
    }

    private fun resolveRound(plan: List<RoundConfig>, index: Int, isInfinite: Boolean): RoundConfig {
        if (plan.isEmpty()) return RoundConfig()
        return if (isInfinite) {
            plan[index % plan.size]
        } else {
            plan[index.coerceIn(0, plan.lastIndex)]
        }
    }

    private fun sanitizePlan(plan: List<RoundConfig>): List<RoundConfig> {
        return if (plan.isEmpty()) listOf(RoundConfig()) else plan
    }

    private fun emitEvent(event: BoutEvent) {
        _events.tryEmit(event)
    }

    companion object {
        const val KEEP_SCREEN_ON_PAUSE_GRACE_MS = 60_000L
    }
}
