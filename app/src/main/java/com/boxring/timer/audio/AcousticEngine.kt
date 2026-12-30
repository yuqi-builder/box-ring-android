package com.boxring.timer.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import com.boxring.timer.R
import com.boxring.timer.domain.model.AppSettings
import com.boxring.timer.domain.model.SoundStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Low-latency SoundPool engine preloading local lossless WAV cues (`bell`, `buzzer`, `clapper`, `tick`).
 * Applies independent `alertVolume` gain without modifying system music volume, and coordinates
 * with [SmartDuckingManager] so background music is briefly ducked only during alerts.
 */
class AcousticEngine(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager =
        appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val duckingManager = SmartDuckingManager(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val bellId: Int
    private val buzzerId: Int
    private val clapperId: Int
    private val tickId: Int

    @Volatile
    private var loadedCount = 0

    private var activeSequenceJob: Job? = null

    init {
        soundPool.setOnLoadCompleteListener { _, _, status ->
            if (status == 0) {
                loadedCount++
            }
        }
        bellId = soundPool.load(appContext, R.raw.bell, 1)
        buzzerId = soundPool.load(appContext, R.raw.buzzer, 1)
        clapperId = soundPool.load(appContext, R.raw.clapper, 1)
        tickId = soundPool.load(appContext, R.raw.tick, 1)
    }

    fun playRoundStart(settings: AppSettings) {
        if (!shouldEmitAlert(settings)) return
        val soundId = soundIdFor(settings.soundStyle)
        val vol = settings.alertVolume.coerceIn(0.1f, 1.0f)
        if (settings.smartDucking) {
            duckingManager.requestDuckFor(DURATION_SINGLE_BELL_MS)
        }
        activeSequenceJob?.cancel()
        activeSequenceJob = scope.launch {
            playSample(soundId, vol)
        }
    }

    fun playFinalWarning(settings: AppSettings) {
        if (!shouldEmitAlert(settings)) return
        val vol = settings.alertVolume.coerceIn(0.1f, 1.0f)
        if (settings.smartDucking) {
            duckingManager.requestDuckFor(DURATION_CLAPPER_TRIPLE_MS)
        }
        activeSequenceJob?.cancel()
        activeSequenceJob = scope.launch {
            playSample(clapperId, vol)
            delay(130L)
            playSample(clapperId, vol)
            delay(130L)
            playSample(clapperId, vol)
        }
    }

    fun playRoundEnd(settings: AppSettings) {
        if (!shouldEmitAlert(settings)) return
        val soundId = soundIdFor(settings.soundStyle)
        val vol = settings.alertVolume.coerceIn(0.1f, 1.0f)
        if (settings.smartDucking) {
            duckingManager.requestDuckFor(DURATION_DOUBLE_BELL_MS)
        }
        activeSequenceJob?.cancel()
        activeSequenceJob = scope.launch {
            playSample(soundId, vol)
            delay(240L)
            playSample(soundId, vol)
        }
    }

    fun playSessionComplete(settings: AppSettings) {
        if (!shouldEmitAlert(settings)) return
        val soundId = soundIdFor(settings.soundStyle)
        val vol = settings.alertVolume.coerceIn(0.1f, 1.0f)
        if (settings.smartDucking) {
            duckingManager.requestDuckFor(DURATION_TRIPLE_BELL_MS)
        }
        activeSequenceJob?.cancel()
        activeSequenceJob = scope.launch {
            playSample(soundId, vol)
            delay(240L)
            playSample(soundId, vol)
            delay(240L)
            playSample(soundId, vol)
        }
    }

    fun playPreview(settings: AppSettings) {
        playRoundStart(settings)
    }

    /**
     * Lightweight transient tick for wheel detents, 3-2-1 prep countdown, and hold-charge ramp.
     * Deliberately skips audio focus ducking so music playback stays completely untouched.
     */
    fun playTick(
        settings: AppSettings,
        volumeMultiplier: Float = 0.55f,
        playbackRate: Float = 1.0f,
    ) {
        if (!shouldEmitAlert(settings)) return
        val vol = (settings.alertVolume * volumeMultiplier).coerceIn(0.08f, 1.0f)
        soundPool.play(tickId, vol, vol, 1, 0, playbackRate.coerceIn(0.5f, 2.0f))
    }

    fun stopSequencesAndReleaseDuck() {
        activeSequenceJob?.cancel()
        activeSequenceJob = null
        duckingManager.releaseImmediately()
    }

    fun release() {
        stopSequencesAndReleaseDuck()
        soundPool.release()
    }

    private fun soundIdFor(style: SoundStyle): Int = when (style) {
        SoundStyle.BELL -> bellId
        SoundStyle.BUZZER -> buzzerId
        SoundStyle.CLAPPER -> clapperId
    }

    private fun shouldEmitAlert(settings: AppSettings): Boolean {
        if (settings.bypassSilentMode) return true
        return audioManager.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    private fun playSample(soundId: Int, volume: Float) {
        soundPool.play(soundId, volume, volume, 1, 0, 1.0f)
    }

    companion object {
        const val DURATION_SINGLE_BELL_MS = 1_200L
        const val DURATION_DOUBLE_BELL_MS = 1_450L
        const val DURATION_TRIPLE_BELL_MS = 1_700L
        const val DURATION_CLAPPER_TRIPLE_MS = 700L
    }
}
