package com.boxring.timer.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.boxring.timer.BoxRingApplication
import com.boxring.timer.domain.engine.BoutTimerState
import com.boxring.timer.domain.model.BoutPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service keeping the monotonic bout timer alive while locked or backgrounded,
 * maintaining the public lock-screen Chronometer notification and handling quick actions.
 */
class BoutForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var stateObserverJob: Job? = null
    private var tickerJob: Job? = null
    private var isStartedForeground = false

    private val app: BoxRingApplication
        get() = application as BoxRingApplication

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        BoutNotificationBuilder.ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PAUSE -> {
                app.timerEngine.togglePause()
            }
            ACTION_SKIP -> {
                app.timerEngine.skipCurrentPhase()
            }
            ACTION_STOP -> {
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            else -> {
                // Start or refresh foreground observation
            }
        }

        val currentState = app.timerEngine.state.value
        if (!currentState.phase.isActive) {
            stopForegroundAndSelf()
            return START_NOT_STICKY
        }

        promoteToForeground(currentState)
        ensureObserversRunning()

        return START_STICKY
    }

    private fun promoteToForeground(state: BoutTimerState) {
        val notification = BoutNotificationBuilder.build(this, state)
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            BoutNotificationBuilder.NOTIFICATION_ID,
            notification,
            serviceType,
        )
        isStartedForeground = true
    }

    private fun ensureObserversRunning() {
        if (stateObserverJob?.isActive != true) {
            stateObserverJob = serviceScope.launch {
                var lastNotifiedPhase: BoutPhase? = null
                var lastNotifiedRound: Int = -1
                var lastNotifiedPaused: Boolean? = null
                var lastNotifiedSec: Int = -1

                app.timerEngine.state.collectLatest { state ->
                    if (!state.phase.isActive) {
                        stopForegroundAndSelf()
                        return@collectLatest
                    }

                    val sec = state.remainingDisplaySeconds
                    val shouldRefreshNotification =
                        lastNotifiedPhase != state.phase ||
                            lastNotifiedRound != state.roundIndex ||
                            lastNotifiedPaused != state.isPaused ||
                            (state.isPaused && lastNotifiedSec != sec)

                    if (shouldRefreshNotification) {
                        lastNotifiedPhase = state.phase
                        lastNotifiedRound = state.roundIndex
                        lastNotifiedPaused = state.isPaused
                        lastNotifiedSec = sec
                        updateNotification(state)
                    }
                }
            }
        }

        if (tickerJob?.isActive != true) {
            tickerJob = serviceScope.launch {
                while (isActive) {
                    val state = app.timerEngine.state.value
                    if (!state.phase.isActive) break
                    if (!state.isPaused) {
                        app.timerEngine.tick()
                        // Wake cleanly near second transitions without spinning CPU
                        delay(150L)
                    } else {
                        delay(400L)
                    }
                }
            }
        }
    }

    private fun updateNotification(state: BoutTimerState) {
        if (!isStartedForeground) {
            promoteToForeground(state)
            return
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(
            BoutNotificationBuilder.NOTIFICATION_ID,
            BoutNotificationBuilder.build(this, state),
        )
    }

    private fun stopForegroundAndSelf() {
        tickerJob?.cancel()
        tickerJob = null
        stateObserverJob?.cancel()
        stateObserverJob = null
        isStartedForeground = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.boxring.timer.action.START"
        const val ACTION_TOGGLE_PAUSE = "com.boxring.timer.action.TOGGLE_PAUSE"
        const val ACTION_SKIP = "com.boxring.timer.action.SKIP"
        const val ACTION_STOP = "com.boxring.timer.action.STOP"

        fun start(context: Context) {
            val intent = Intent(context, BoutForegroundService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, BoutForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                context.startService(intent)
            }
        }
    }
}
