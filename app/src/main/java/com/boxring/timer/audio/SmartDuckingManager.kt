package com.boxring.timer.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Enforces the Smart Ducking iron-clad state machine:
 * 1. Never holds AudioFocus during idle or normal countdown.
 * 2. Requests AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK ONLY for the exact alert clip duration.
 * 3. Extends the release deadline cleanly when overlapping clips fire.
 * 4. Mandatorily abandons AudioFocus as soon as the deadline expires so Spotify / Apple Music /
 *    YouTube Music immediately return to 100% volume.
 */
class SmartDuckingManager(context: Context) {

    private val audioManager =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()

    private val focusAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                // External interruption (e.g. phone call / alarm). Release transient request cleanly;
                // subsequent alert cues will re-acquire transient focus on demand.
                synchronized(lock) {
                    hasFocus = false
                }
            }
            AudioManager.AUDIOFOCUS_GAIN,
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK -> {
                synchronized(lock) {
                    hasFocus = true
                }
            }
        }
    }

    private var activeFocusRequest: AudioFocusRequest? = null
    private var hasFocus: Boolean = false
    private var releaseDeadlineElapsedMs: Long = 0L
    private var releaseJob: Job? = null

    fun requestDuckFor(durationMs: Long) {
        if (durationMs <= 0L) return
        val now = SystemClock.elapsedRealtime()
        val desiredDeadline = now + durationMs

        synchronized(lock) {
            if (desiredDeadline > releaseDeadlineElapsedMs) {
                releaseDeadlineElapsedMs = desiredDeadline
            }

            if (!hasFocus || activeFocusRequest == null) {
                val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(focusAttributes)
                    .setAcceptsDelayedFocusGain(false)
                    .setWillPauseWhenDucked(false)
                    .setOnAudioFocusChangeListener(focusChangeListener)
                    .build()
                activeFocusRequest = request
                val result = audioManager.requestAudioFocus(request)
                hasFocus = (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
            }

            if (releaseJob?.isActive != true) {
                releaseJob = scope.launch {
                    waitAndAbandonFocus()
                }
            }
        }
    }

    private suspend fun waitAndAbandonFocus() {
        try {
            while (true) {
                val remaining = synchronized(lock) {
                    releaseDeadlineElapsedMs - SystemClock.elapsedRealtime()
                }
                if (remaining <= 0L) break
                delay(remaining)
            }
        } finally {
            abandonFocusLocked()
        }
    }

    fun releaseImmediately() {
        val jobToCancel: Job?
        synchronized(lock) {
            releaseDeadlineElapsedMs = 0L
            jobToCancel = releaseJob
            releaseJob = null
        }
        jobToCancel?.cancel()
        abandonFocusLocked()
    }

    private fun abandonFocusLocked() {
        val requestToAbandon: AudioFocusRequest?
        synchronized(lock) {
            requestToAbandon = activeFocusRequest
            activeFocusRequest = null
            hasFocus = false
            releaseDeadlineElapsedMs = 0L
            releaseJob = null
        }
        if (requestToAbandon != null) {
            runCatching {
                audioManager.abandonAudioFocusRequest(requestToAbandon)
            }
        }
    }
}
