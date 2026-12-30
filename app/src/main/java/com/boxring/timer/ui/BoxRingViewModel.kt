package com.boxring.timer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.boxring.timer.BoxRingApplication
import com.boxring.timer.domain.engine.BoutEvent
import com.boxring.timer.domain.engine.BoutTimerState
import com.boxring.timer.domain.model.AppSettings
import com.boxring.timer.domain.model.BoutPhase
import com.boxring.timer.domain.model.PersistedAppState
import com.boxring.timer.domain.model.RoundConfig
import com.boxring.timer.domain.model.SoundStyle
import com.boxring.timer.domain.model.TimerOptions
import com.boxring.timer.domain.model.TrainingPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface WheelTarget {
    data object HomeRounds : WheelTarget
    data object HomeWork : WheelTarget
    data object HomeRest : WheelTarget
    data class PerRoundWork(val index: Int) : WheelTarget
    data class PerRoundRest(val index: Int) : WheelTarget
}

data class ShockwavePulse(
    val id: Long = 0L,
    val phase: BoutPhase = BoutPhase.WORK,
)

data class BoxRingUiOverlayState(
    val presetMenuOpen: Boolean = false,
    val activeWheel: WheelTarget? = null,
    val settingsOpen: Boolean = false,
    val perRoundPlanOpen: Boolean = false,
    val draftPlan: List<RoundConfig> = emptyList(),
    val shockwavePulse: ShockwavePulse? = null,
)

class BoxRingViewModel(application: Application) : AndroidViewModel(application) {

    private val app: BoxRingApplication = application as BoxRingApplication

    val timerState: StateFlow<BoutTimerState> = app.timerEngine.state
    val appConfig: StateFlow<PersistedAppState> = app.appConfig

    private val _overlay = MutableStateFlow(BoxRingUiOverlayState())
    val overlay: StateFlow<BoxRingUiOverlayState> = _overlay.asStateFlow()

    private var pulseCounter = 0L

    init {
        viewModelScope.launch {
            app.timerEngine.events.collect { event ->
                when (event) {
                    is BoutEvent.StartBell -> triggerShockwave(BoutPhase.WORK)
                    BoutEvent.FinalWarningClapper -> triggerShockwave(BoutPhase.FINAL)
                    BoutEvent.RoundEndDoubleBell -> triggerShockwave(BoutPhase.REST)
                    BoutEvent.SessionCompleteTripleBell -> triggerShockwave(BoutPhase.WORK)
                    else -> Unit
                }
            }
        }
    }

    private fun triggerShockwave(phase: BoutPhase) {
        pulseCounter++
        _overlay.update { it.copy(shockwavePulse = ShockwavePulse(pulseCounter, phase)) }
    }

    fun onFrameTick() {
        app.timerEngine.tick()
    }

    fun startBout() {
        _overlay.update { it.copy(presetMenuOpen = false, activeWheel = null) }
        app.startBoutSession()
    }

    fun togglePause() {
        app.timerEngine.togglePause()
    }

    fun redoCurrentPhase() {
        app.timerEngine.redoCurrentPhase()
    }

    fun skipCurrentPhase() {
        app.timerEngine.skipCurrentPhase()
    }

    fun resetToHome() {
        app.hapticsEngine.mechanicalConfirm()
        app.acousticEngine.playTick(appConfig.value.settings, volumeMultiplier = 0.85f, playbackRate = 1.25f)
        app.timerEngine.resetToHome()
    }

    fun goAgainFromComplete() {
        app.startBoutSession()
    }

    fun playHoldChargeFeedback(progress: Float) {
        app.hapticsEngine.holdChargePulse(progress)
        app.acousticEngine.playTick(
            settings = appConfig.value.settings,
            volumeMultiplier = 0.35f + progress * 0.40f,
            playbackRate = 0.90f + progress * 0.55f,
        )
    }

    fun playWheelDetentFeedback() {
        app.hapticsEngine.selectionTick()
        app.acousticEngine.playTick(
            settings = appConfig.value.settings,
            volumeMultiplier = 0.32f,
            playbackRate = 1.05f,
        )
    }

    fun playSwitchTick() {
        app.hapticsEngine.selectionTick()
    }

    fun previewAlertSound() {
        app.hapticsEngine.roundStartBell()
        app.acousticEngine.playPreview(appConfig.value.settings)
    }

    // ---- Preset & Home Quick Controls ----

    fun setPresetMenuOpen(open: Boolean) {
        if (open) app.hapticsEngine.selectionTick()
        _overlay.update { it.copy(presetMenuOpen = open) }
    }

    fun selectPreset(preset: TrainingPreset) {
        app.hapticsEngine.selectionTick()
        _overlay.update { it.copy(presetMenuOpen = false) }
        app.updateAppConfig { current ->
            val hasCustom = !preset.customPlan.isNullOrEmpty()
            current.copy(
                activePresetId = preset.id,
                rounds = preset.rounds,
                workSeconds = preset.workSeconds,
                restSeconds = preset.restSeconds,
                isInfinite = preset.isInfinite,
                customPlanEnabled = hasCustom,
                customPlan = preset.customPlan ?: current.customPlan,
            )
        }
    }

    fun openWheel(target: WheelTarget) {
        app.hapticsEngine.selectionTick()
        _overlay.update { it.copy(presetMenuOpen = false, activeWheel = target) }
    }

    fun closeWheel() {
        _overlay.update { it.copy(activeWheel = null) }
    }

    /** Home uniform parameter edits switch back to uniform mode per PRD §3.2. */
    fun updateHomeRounds(rounds: Int?, isInfinite: Boolean) {
        app.updateAppConfig { current ->
            current.copy(
                rounds = rounds ?: current.rounds,
                isInfinite = isInfinite,
                customPlanEnabled = false,
            )
        }
    }

    fun updateHomeWorkSeconds(seconds: Int) {
        app.updateAppConfig { current ->
            current.copy(
                workSeconds = seconds,
                customPlanEnabled = false,
            )
        }
    }

    fun updateHomeRestSeconds(seconds: Int) {
        app.updateAppConfig { current ->
            current.copy(
                restSeconds = seconds,
                customPlanEnabled = false,
            )
        }
    }

    // ---- Settings Drawer ----

    fun openSettings() {
        app.hapticsEngine.selectionTick()
        _overlay.update { it.copy(presetMenuOpen = false, settingsOpen = true) }
    }

    fun closeSettings() {
        _overlay.update { it.copy(settingsOpen = false, perRoundPlanOpen = false, activeWheel = null) }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        app.updateAppConfig { current ->
            current.copy(settings = transform(current.settings))
        }
    }

    fun setPrepBufferSeconds(seconds: Int) {
        playSwitchTick()
        updateSettings { it.copy(prepBufferSeconds = seconds) }
    }

    fun setAlertVolume(volume: Float) {
        updateSettings { it.copy(alertVolume = volume.coerceIn(0.1f, 1.0f)) }
    }

    fun setSoundStyle(style: SoundStyle) {
        playSwitchTick()
        updateSettings { it.copy(soundStyle = style) }
    }

    fun setSmartDucking(enabled: Boolean) {
        playSwitchTick()
        updateSettings { it.copy(smartDucking = enabled) }
    }

    fun setBypassSilentMode(enabled: Boolean) {
        playSwitchTick()
        updateSettings { it.copy(bypassSilentMode = enabled) }
    }

    fun cycleFinalWarning() {
        playSwitchTick()
        val options = TimerOptions.finalWarningSecondsOptions
        updateSettings { cur ->
            val nextIdx = (options.indexOf(cur.finalWarningSeconds) + 1) % options.size
            cur.copy(finalWarningSeconds = options[nextIdx])
        }
    }

    fun setGloveMode(enabled: Boolean) {
        playSwitchTick()
        updateSettings { it.copy(gloveMode = enabled) }
    }

    // ---- Per-Round Plan Editor ----

    fun openPerRoundPlan() {
        app.hapticsEngine.selectionTick()
        val config = appConfig.value
        val seedPlan = if (config.customPlanEnabled && config.customPlan.isNotEmpty()) {
            config.customPlan
        } else {
            val count = config.rounds.coerceIn(TimerOptions.MIN_ROUNDS, TimerOptions.MAX_ROUNDS)
            val dotHex = config.resolveActivePreset().dotHex
            List(count) { idx ->
                RoundConfig(
                    workSeconds = config.workSeconds,
                    restSeconds = if (idx == count - 1) 0 else config.restSeconds,
                    tag = "",
                    dotHex = dotHex,
                )
            }
        }
        _overlay.update { it.copy(perRoundPlanOpen = true, draftPlan = seedPlan) }
    }

    fun closePerRoundPlanWithoutSaving() {
        _overlay.update { it.copy(perRoundPlanOpen = false, activeWheel = null) }
    }

    fun savePerRoundPlan() {
        app.hapticsEngine.mechanicalConfirm()
        val finalPlan = _overlay.value.draftPlan
        if (finalPlan.isNotEmpty()) {
            val normalized = finalPlan.mapIndexed { idx, round ->
                if (idx == finalPlan.lastIndex) round.copy(restSeconds = 0) else round
            }
            app.updateAppConfig { current ->
                current.copy(
                    rounds = normalized.size,
                    isInfinite = false,
                    customPlanEnabled = true,
                    customPlan = normalized,
                )
            }
        }
        _overlay.update { it.copy(perRoundPlanOpen = false, activeWheel = null) }
    }

    fun updateDraftRoundWork(index: Int, seconds: Int) {
        _overlay.update { state ->
            val list = state.draftPlan.toMutableList()
            if (index in list.indices) {
                list[index] = list[index].copy(workSeconds = seconds)
            }
            state.copy(draftPlan = list)
        }
    }

    fun updateDraftRoundRest(index: Int, seconds: Int) {
        _overlay.update { state ->
            val list = state.draftPlan.toMutableList()
            if (index in list.indices) {
                list[index] = list[index].copy(restSeconds = seconds)
            }
            state.copy(draftPlan = list)
        }
    }

    fun cycleDraftRoundTag(index: Int) {
        playSwitchTick()
        val quick = TimerOptions.quickRoundTags
        _overlay.update { state ->
            val list = state.draftPlan.toMutableList()
            if (index in list.indices) {
                val curTag = list[index].tag
                val curIdx = quick.indexOfFirst { it.equals(curTag, ignoreCase = true) }
                val nextTag = quick[(curIdx + 1) % quick.size]
                list[index] = list[index].copy(tag = nextTag)
            }
            state.copy(draftPlan = list)
        }
    }

    fun setDraftRoundTag(index: Int, newTag: String) {
        _overlay.update { state ->
            val list = state.draftPlan.toMutableList()
            if (index in list.indices) {
                list[index] = list[index].copy(tag = newTag.trim().take(24))
            }
            state.copy(draftPlan = list)
        }
    }

    fun addDraftRound() {
        val current = _overlay.value.draftPlan
        if (current.size >= TimerOptions.MAX_ROUNDS) return
        playSwitchTick()
        val last = current.lastOrNull() ?: RoundConfig()
        val updated = current.toMutableList()
        // If previous last round had 0 rest because it was last, restore a sensible default (60s)
        if (updated.isNotEmpty() && updated.last().restSeconds == 0) {
            val prevRest = if (updated.size >= 2) updated[updated.lastIndex - 1].restSeconds else 60
            updated[updated.lastIndex] = updated.last().copy(restSeconds = prevRest.coerceAtLeast(30))
        }
        updated.add(
            RoundConfig(
                workSeconds = last.workSeconds,
                restSeconds = 0,
                tag = last.tag,
                dotHex = last.dotHex,
            )
        )
        _overlay.update { it.copy(draftPlan = updated) }
    }

    fun deleteDraftRound(index: Int) {
        val current = _overlay.value.draftPlan
        if (current.size <= 1 || index !in current.indices) return
        playSwitchTick()
        val updated = current.toMutableList().apply { removeAt(index) }
        _overlay.update { it.copy(draftPlan = updated) }
    }

    fun moveDraftRound(fromIndex: Int, toIndex: Int) {
        val current = _overlay.value.draftPlan
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return
        playSwitchTick()
        val updated = current.toMutableList()
        val moved = updated.removeAt(fromIndex)
        updated.add(toIndex, moved)
        _overlay.update { it.copy(draftPlan = updated) }
    }
}
