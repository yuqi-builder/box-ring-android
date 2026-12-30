package com.boxring.timer.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.boxring.timer.MainActivity
import com.boxring.timer.R
import com.boxring.timer.domain.engine.BoutTimerState
import com.boxring.timer.domain.model.BoutPhase
import java.util.Locale

object BoutNotificationBuilder {

    const val CHANNEL_ID = "box_ring_bout_channel"
    const val NOTIFICATION_ID = 1001

    fun ensureChannel(context: Context) {
        val manager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.notification_channel_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun build(context: Context, state: BoutTimerState): Notification {
        ensureChannel(context)

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val togglePauseIntent = PendingIntent.getService(
            context,
            1,
            Intent(context, BoutForegroundService::class.java).apply {
                action = BoutForegroundService.ACTION_TOGGLE_PAUSE
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val skipIntent = PendingIntent.getService(
            context,
            2,
            Intent(context, BoutForegroundService::class.java).apply {
                action = BoutForegroundService.ACTION_SKIP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val roundBadge = if (state.isInfinite) {
            String.format(Locale.US, "R%02d", state.currentRoundNumber)
        } else {
            String.format(Locale.US, "R%02d / %02d", state.currentRoundNumber, state.totalRounds)
        }

        val phaseLabel = when (state.phase) {
            BoutPhase.PREP -> context.getString(R.string.phase_prep)
            BoutPhase.WORK -> context.getString(R.string.phase_work)
            BoutPhase.FINAL -> context.getString(R.string.final_warning, state.warnSeconds)
            BoutPhase.REST -> context.getString(R.string.phase_rest)
            BoutPhase.COMPLETE -> context.getString(R.string.all_complete)
            BoutPhase.READY -> context.getString(R.string.app_name)
        }

        val tag = state.currentRoundConfig.tag.trim()
        val title = if (tag.isNotEmpty() && state.phase != BoutPhase.REST) {
            "$roundBadge · $phaseLabel · $tag"
        } else {
            "$roundBadge · $phaseLabel"
        }

        val subtitle = if (state.isPaused) {
            "${state.formattedTime} · ${context.getString(R.string.phase_paused)}"
        } else {
            state.formattedTime
        }

        val pauseActionLabel = if (state.isPaused) {
            context.getString(R.string.resume)
        } else {
            context.getString(R.string.pause)
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_bell)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, pauseActionLabel, togglePauseIntent)
            .addAction(0, context.getString(R.string.skip), skipIntent)

        if (state.phase.isActive && !state.isPaused && state.remainingMs > 0L) {
            builder
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setWhen(System.currentTimeMillis() + state.remainingMs)
        } else {
            builder
                .setShowWhen(false)
                .setUsesChronometer(false)
        }

        // Android 16 (API 36) Live Updates capsule promotion support via NotificationCompat 1.16+
        if (Build.VERSION.SDK_INT >= 36) {
            builder.setRequestPromotedOngoing(true)
            builder.setShortCriticalText("$roundBadge ${state.formattedTime}")
        }

        return builder.build()
    }
}
