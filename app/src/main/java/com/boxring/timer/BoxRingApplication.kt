package com.boxring.timer

import android.app.Application
import com.boxring.timer.audio.AcousticEngine
import com.boxring.timer.data.LocalConfigRepository
import com.boxring.timer.domain.engine.BoutEvent
import com.boxring.timer.domain.engine.BoutTimerEngine
import com.boxring.timer.domain.engine.ElapsedRealtimeClock
import com.boxring.timer.domain.model.PersistedAppState
import com.boxring.timer.haptics.HapticsEngine
import com.boxring.timer.service.BoutForegroundService
import com.boxring.timer.service.BoutNotificationBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BoxRingApplication : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var configRepository: LocalConfigRepository
        private set

    lateinit var acousticEngine: AcousticEngine
        private set

    lateinit var hapticsEngine: HapticsEngine
        private set

    lateinit var timerEngine: BoutTimerEngine
        private set

    private val _appConfig = MutableStateFlow(PersistedAppState())
    val appConfig: StateFlow<PersistedAppState> = _appConfig.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        BoutNotificationBuilder.ensureChannel(this)

        configRepository = LocalConfigRepository(this)
        acousticEngine = AcousticEngine(this)
        hapticsEngine = HapticsEngine(this)
        timerEngine = BoutTimerEngine(clock = ElapsedRealtimeClock)

        // Hydrate persisted config rapidly off-main then push to engine
        appScope.launch(Dispatchers.IO) {
            val loaded = configRepository.stateFlow.first()
            _appConfig.value = loaded
            timerEngine.updateConfiguration(
                plan = loaded.resolvePlan(),
                isInfinite = loaded.isInfinite,
                settings = loaded.settings,
            )
        }

        // Single centralized listener translating engine events into Acoustic + Haptic + Service actions
        appScope.launch {
            timerEngine.events.collect { event ->
                val settings = _appConfig.value.settings
                when (event) {
                    is BoutEvent.StartBell -> {
                        acousticEngine.playRoundStart(settings)
                        hapticsEngine.roundStartBell()
                    }
                    BoutEvent.FinalWarningClapper -> {
                        acousticEngine.playFinalWarning(settings)
                        hapticsEngine.finalWarningClapper()
                    }
                    BoutEvent.RoundEndDoubleBell -> {
                        acousticEngine.playRoundEnd(settings)
                        hapticsEngine.roundEndRest()
                    }
                    BoutEvent.SessionCompleteTripleBell -> {
                        acousticEngine.playSessionComplete(settings)
                        hapticsEngine.sessionComplete()
                        BoutForegroundService.stop(this@BoxRingApplication)
                    }
                    is BoutEvent.CountdownTick -> {
                        acousticEngine.playTick(
                            settings = settings,
                            volumeMultiplier = 0.65f,
                            playbackRate = if (event.secondsLeft == 1) 1.12f else 1.0f,
                        )
                        hapticsEngine.selectionTick()
                    }
                    is BoutEvent.ManualRedo -> {
                        hapticsEngine.mechanicalConfirm()
                    }
                    BoutEvent.ManualSkip -> {
                        hapticsEngine.selectionTick()
                    }
                    is BoutEvent.PausedToggled -> {
                        hapticsEngine.mechanicalConfirm()
                    }
                    BoutEvent.ResetToHome -> {
                        acousticEngine.stopSequencesAndReleaseDuck()
                        BoutForegroundService.stop(this@BoxRingApplication)
                    }
                }
            }
        }
    }

    fun updateAppConfig(transform: (PersistedAppState) -> PersistedAppState) {
        val updated = transform(_appConfig.value)
        _appConfig.value = updated
        timerEngine.updateConfiguration(
            plan = updated.resolvePlan(),
            isInfinite = updated.isInfinite,
            settings = updated.settings,
        )
        appScope.launch(Dispatchers.IO) {
            configRepository.save(updated)
        }
    }

    fun startBoutSession() {
        hapticsEngine.mechanicalConfirm()
        timerEngine.startBout()
        BoutForegroundService.start(this)
    }

    override fun onTerminate() {
        acousticEngine.release()
        super.onTerminate()
    }
}
