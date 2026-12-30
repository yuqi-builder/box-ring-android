package com.boxring.timer.domain.engine

import android.os.SystemClock

fun interface MonotonicClock {
    fun elapsedRealtimeMs(): Long
}

object ElapsedRealtimeClock : MonotonicClock {
    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()
}
