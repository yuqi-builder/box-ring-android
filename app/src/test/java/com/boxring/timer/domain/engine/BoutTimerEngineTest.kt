package com.boxring.timer.domain.engine

import com.boxring.timer.domain.model.AppSettings
import com.boxring.timer.domain.model.BoutPhase
import com.boxring.timer.domain.model.BuiltInPresets
import com.boxring.timer.domain.model.RoundConfig
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeMonotonicClock(var nowMs: Long = 10_000L) : MonotonicClock {
    override fun elapsedRealtimeMs(): Long = nowMs
    fun advanceBy(deltaMs: Long) {
        nowMs += deltaMs
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class BoutTimerEngineTest {

    @Test
    fun `mm_ss formatting uses ceil seconds and never outputs milliseconds`() {
        assertEquals("03:00", TimeFormatting.formatPadded(TimeFormatting.ceilSeconds(180_000L)))
        assertEquals("03:00", TimeFormatting.formatPadded(TimeFormatting.ceilSeconds(179_001L)))
        assertEquals("02:59", TimeFormatting.formatPadded(TimeFormatting.ceilSeconds(179_000L)))
        assertEquals("00:01", TimeFormatting.formatPadded(TimeFormatting.ceilSeconds(1L)))
        assertEquals("00:00", TimeFormatting.formatPadded(TimeFormatting.ceilSeconds(0L)))
        assertEquals("00:00", TimeFormatting.formatPadded(TimeFormatting.ceilSeconds(-500L)))
        assertFalse(TimeFormatting.formatPadded(TimeFormatting.ceilSeconds(179_456L)).contains("."))
    }

    @Test
    fun `built-in presets match design-tokens spec and total duration excludes final round rest`() {
        val hb = BuiltInPresets.heavyBag
        assertEquals(6, hb.effectivePlan().size)
        // R1: 120+45, R2: 180+60, R3: 180+60, R4: 180+60, R5: 180+60, R6: 210 (no rest) = 1335s = 22:15
        assertEquals(1335, RoundConfig.calculateTotalSessionSeconds(hb.effectivePlan()))
        assertEquals("22:15", TimeFormatting.formatPadded(RoundConfig.calculateTotalSessionSeconds(hb.effectivePlan())))

        val sparring = BuiltInPresets.sparring
        // 8 * 180 + 7 * 60 = 1440 + 420 = 1860s
        assertEquals(1860, RoundConfig.calculateTotalSessionSeconds(sparring.effectivePlan()))

        assertEquals(5, BuiltInPresets.all.size)
    }

    @Test
    fun `prep == 0 transitions directly from READY to WORK with StartBell`() = runTest {
        val clock = FakeMonotonicClock()
        val plan = listOf(RoundConfig(workSeconds = 120, restSeconds = 30, tag = "Warmup"))
        val engine = BoutTimerEngine(
            clock = clock,
            initialPlan = plan,
            initialSettings = AppSettings(prepBufferSeconds = 0, finalWarningSeconds = 10),
        )
        val events = mutableListOf<BoutEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            engine.events.collect { events.add(it) }
        }

        assertEquals(BoutPhase.READY, engine.state.value.phase)
        assertEquals("02:00", engine.state.value.formattedTime)

        engine.startBout()

        assertEquals(BoutPhase.WORK, engine.state.value.phase)
        assertEquals(120_000L, engine.state.value.remainingMs)
        assertEquals(listOf(BoutEvent.StartBell(BoutPhase.WORK)), events)
        job.cancel()
    }

    @Test
    fun `prep buffer emits 3-2-1 countdown ticks once per second then starts WORK with bell`() = runTest {
        val clock = FakeMonotonicClock()
        val plan = listOf(RoundConfig(workSeconds = 60, restSeconds = 30))
        val engine = BoutTimerEngine(
            clock = clock,
            initialPlan = plan,
            initialSettings = AppSettings(prepBufferSeconds = 5, finalWarningSeconds = 10),
        )
        val events = mutableListOf<BoutEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            engine.events.collect { events.add(it) }
        }

        engine.startBout()
        assertEquals(BoutPhase.PREP, engine.state.value.phase)
        assertTrue(events.isEmpty())

        // Tick at 4.5s left -> no countdown tick yet
        clock.advanceBy(500L)
        engine.tick()
        assertTrue(events.isEmpty())

        // Tick at 2.8s left (displaySec = 3) -> fires 3 once
        clock.advanceBy(1_700L)
        engine.tick()
        // Duplicate frame tick within same second -> must NOT re-emit 3
        clock.advanceBy(100L)
        engine.tick()
        assertEquals(listOf(BoutEvent.CountdownTick(3, BoutPhase.PREP)), events)

        // Advance to 1.8s left (displaySec = 2) -> fires 2
        clock.advanceBy(900L)
        engine.tick()
        // Advance to 0.8s left (displaySec = 1) -> fires 1
        clock.advanceBy(1_000L)
        engine.tick()
        assertEquals(
            listOf(
                BoutEvent.CountdownTick(3, BoutPhase.PREP),
                BoutEvent.CountdownTick(2, BoutPhase.PREP),
                BoutEvent.CountdownTick(1, BoutPhase.PREP),
            ),
            events,
        )

        // Cross 5.0s -> enters WORK with StartBell
        clock.advanceBy(900L)
        engine.tick()
        assertEquals(BoutPhase.WORK, engine.state.value.phase)
        assertEquals(59_900L, engine.state.value.remainingMs)
        assertEquals("01:00", engine.state.value.formattedTime)
        assertEquals(BoutEvent.StartBell(BoutPhase.WORK), events.last())
        job.cancel()
    }

    @Test
    fun `full 2-round lifecycle traverses PREP, WORK, FINAL, REST, WORK, FINAL, COMPLETE`() = runTest {
        val clock = FakeMonotonicClock()
        val plan = listOf(
            RoundConfig(workSeconds = 30, restSeconds = 15, tag = "Warmup"),
            RoundConfig(workSeconds = 30, restSeconds = 0, tag = "Burnout"),
        )
        val engine = BoutTimerEngine(
            clock = clock,
            initialPlan = plan,
            initialSettings = AppSettings(prepBufferSeconds = 3, finalWarningSeconds = 10),
        )
        val events = mutableListOf<BoutEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            engine.events.collect { events.add(it) }
        }

        engine.startBout()
        assertEquals(BoutPhase.PREP, engine.state.value.phase)

        // Finish prep -> R1 WORK
        clock.advanceBy(3_000L)
        engine.tick()
        assertEquals(BoutPhase.WORK, engine.state.value.phase)
        assertEquals(0, engine.state.value.roundIndex)

        // Advance 20s -> 10s left -> enters FINAL with FinalWarningClapper
        clock.advanceBy(20_000L)
        engine.tick()
        assertEquals(BoutPhase.FINAL, engine.state.value.phase)
        assertEquals(BoutEvent.FinalWarningClapper, events.last())

        // Advance 10s -> R1 ends -> enters REST with RoundEndDoubleBell
        clock.advanceBy(10_000L)
        engine.tick()
        assertEquals(BoutPhase.REST, engine.state.value.phase)
        assertEquals(BoutEvent.RoundEndDoubleBell, events.last())
        assertEquals("Burnout", engine.state.value.nextRoundConfig?.tag)
        assertEquals(2, engine.state.value.nextRoundNumber)

        // Advance 15s -> REST ends -> R2 WORK with StartBell
        clock.advanceBy(15_000L)
        engine.tick()
        assertEquals(BoutPhase.WORK, engine.state.value.phase)
        assertEquals(1, engine.state.value.roundIndex)
        assertEquals(BoutEvent.StartBell(BoutPhase.WORK), events.last())

        // Advance 21s -> R2 FINAL
        clock.advanceBy(21_000L)
        engine.tick()
        assertEquals(BoutPhase.FINAL, engine.state.value.phase)

        // Advance 9s -> COMPLETE with SessionCompleteTripleBell
        clock.advanceBy(9_000L)
        engine.tick()
        assertEquals(BoutPhase.COMPLETE, engine.state.value.phase)
        assertEquals(0L, engine.state.value.remainingMs)
        assertEquals("00:00", engine.state.value.formattedTime)
        assertEquals(BoutEvent.SessionCompleteTripleBell, events.last())

        job.cancel()
    }

    @Test
    fun `short round where workDuration less than or equal to warnSeconds never falsely enters FINAL`() = runTest {
        val clock = FakeMonotonicClock()
        val plan = listOf(RoundConfig(workSeconds = 30, restSeconds = 0))
        val engine = BoutTimerEngine(
            clock = clock,
            initialPlan = plan,
            initialSettings = AppSettings(prepBufferSeconds = 0, finalWarningSeconds = 30),
        )
        val events = mutableListOf<BoutEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            engine.events.collect { events.add(it) }
        }

        engine.startBout()
        assertEquals(BoutPhase.WORK, engine.state.value.phase)

        // Tick every 5s through entire 30s round
        repeat(5) {
            clock.advanceBy(5_000L)
            engine.tick()
            assertEquals(BoutPhase.WORK, engine.state.value.phase)
        }
        assertFalse(events.any { it is BoutEvent.FinalWarningClapper })

        clock.advanceBy(5_000L)
        engine.tick()
        assertEquals(BoutPhase.COMPLETE, engine.state.value.phase)
        job.cancel()
    }

    @Test
    fun `zero rest transitions directly from WORK to next round WORK without flashing REST`() = runTest {
        val clock = FakeMonotonicClock()
        val plan = listOf(
            RoundConfig(workSeconds = 60, restSeconds = 0, tag = "R1"),
            RoundConfig(workSeconds = 45, restSeconds = 0, tag = "R2"),
        )
        val engine = BoutTimerEngine(
            clock = clock,
            initialPlan = plan,
            initialSettings = AppSettings(prepBufferSeconds = 0, finalWarningSeconds = 0),
        )
        val events = mutableListOf<BoutEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            engine.events.collect { events.add(it) }
        }

        engine.startBout()
        assertEquals(0, engine.state.value.roundIndex)

        clock.advanceBy(60_000L)
        engine.tick()

        assertEquals(BoutPhase.WORK, engine.state.value.phase)
        assertEquals(1, engine.state.value.roundIndex)
        assertEquals(45_000L, engine.state.value.remainingMs)
        assertEquals("R2", engine.state.value.currentRoundConfig.tag)
        assertEquals(BoutEvent.StartBell(BoutPhase.WORK), events.last())
        assertFalse(events.any { it is BoutEvent.RoundEndDoubleBell })
        job.cancel()
    }

    @Test
    fun `infinite mode cycles rounds endlessly and never reaches COMPLETE`() {
        val clock = FakeMonotonicClock()
        val plan = listOf(RoundConfig(workSeconds = 30, restSeconds = 10))
        val engine = BoutTimerEngine(
            clock = clock,
            initialPlan = plan,
            initialIsInfinite = true,
            initialSettings = AppSettings(prepBufferSeconds = 0, finalWarningSeconds = 0),
        )

        engine.startBout()
        assertEquals(0, engine.state.value.roundIndex)

        // Complete 3 full cycles (each 40s) -> lands at start of round 4 (index 3)
        repeat(3) { cycle ->
            clock.advanceBy(30_000L)
            engine.tick()
            assertEquals(BoutPhase.REST, engine.state.value.phase)
            assertEquals(cycle + 2, engine.state.value.nextRoundNumber)

            clock.advanceBy(10_000L)
            engine.tick()
            assertEquals(BoutPhase.WORK, engine.state.value.phase)
            assertEquals(cycle + 1, engine.state.value.roundIndex)
        }
        assertEquals(3, engine.state.value.roundIndex)
        assertTrue(engine.state.value.isInfinite)
    }

    @Test
    fun `pause freezes remainingMs across arbitrary elapsed duration and resume re-anchors without drift`() {
        val clock = FakeMonotonicClock()
        val plan = listOf(RoundConfig(workSeconds = 180, restSeconds = 60))
        val engine = BoutTimerEngine(
            clock = clock,
            initialPlan = plan,
            initialSettings = AppSettings(prepBufferSeconds = 0, finalWarningSeconds = 10),
        )

        engine.startBout()
        clock.advanceBy(12_345L)
        engine.pause()

        assertTrue(engine.state.value.isPaused)
        assertEquals(167_655L, engine.state.value.remainingMs)
        assertNull(engine.state.value.phaseEndElapsedMs)

        // 5 minutes pass while paused; tick() must do nothing
        clock.advanceBy(300_000L)
        engine.tick()
        assertEquals(167_655L, engine.state.value.remainingMs)
        assertFalse(engine.isKeepScreenOnRequired()) // > 60s pause grace releases keep-screen-on

        // Resume and advance 7_655ms -> exact 160_000ms remaining
        engine.resume()
        assertFalse(engine.state.value.isPaused)
        assertTrue(engine.isKeepScreenOnRequired())
        clock.advanceBy(7_655L)
        engine.tick()
        assertEquals(160_000L, engine.state.value.remainingMs)
        assertEquals("02:40", engine.state.value.formattedTime)
    }

    @Test
    fun `redo resets FINAL back to full WORK with bell and silently resets REST`() = runTest {
        val clock = FakeMonotonicClock()
        val plan = listOf(
            RoundConfig(workSeconds = 30, restSeconds = 20),
            RoundConfig(workSeconds = 30, restSeconds = 0),
        )
        val engine = BoutTimerEngine(
            clock = clock,
            initialPlan = plan,
            initialSettings = AppSettings(prepBufferSeconds = 0, finalWarningSeconds = 10),
        )
        val events = mutableListOf<BoutEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            engine.events.collect { events.add(it) }
        }

        engine.startBout()
        clock.advanceBy(25_000L)
        engine.tick()
        assertEquals(BoutPhase.FINAL, engine.state.value.phase)

        // Redo during FINAL -> resets to WORK 30s and fires StartBell
        engine.redoCurrentPhase()
        assertEquals(BoutPhase.WORK, engine.state.value.phase)
        assertEquals(30_000L, engine.state.value.remainingMs)
        assertFalse(engine.state.value.finalTriggeredInRound)
        assertEquals(BoutEvent.StartBell(BoutPhase.WORK), events.last())

        // Skip into REST, advance 10s, then redo REST -> silent ManualRedo(false), full 20s
        engine.skipCurrentPhase()
        assertEquals(BoutPhase.REST, engine.state.value.phase)
        assertEquals(BoutEvent.ManualSkip, events.last())

        clock.advanceBy(10_000L)
        engine.tick()
        assertEquals(10_000L, engine.state.value.remainingMs)

        engine.redoCurrentPhase()
        assertEquals(BoutPhase.REST, engine.state.value.phase)
        assertEquals(20_000L, engine.state.value.remainingMs)
        assertEquals(BoutEvent.ManualRedo(isWorkPhase = false), events.last())

        job.cancel()
    }

    @Test
    fun `skip from PREP, WORK, REST, and final round behaves according to spec`() = runTest {
        val clock = FakeMonotonicClock()
        val plan = listOf(
            RoundConfig(workSeconds = 60, restSeconds = 30),
            RoundConfig(workSeconds = 60, restSeconds = 0),
        )
        val engine = BoutTimerEngine(
            clock = clock,
            initialPlan = plan,
            initialSettings = AppSettings(prepBufferSeconds = 5, finalWarningSeconds = 10),
        )
        val events = mutableListOf<BoutEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            engine.events.collect { events.add(it) }
        }

        engine.startBout()
        assertEquals(BoutPhase.PREP, engine.state.value.phase)

        // Skip PREP -> WORK R1 + StartBell
        engine.skipCurrentPhase()
        assertEquals(BoutPhase.WORK, engine.state.value.phase)
        assertEquals(0, engine.state.value.roundIndex)
        assertEquals(BoutEvent.StartBell(BoutPhase.WORK), events.last())

        // Skip WORK R1 -> REST R1 + ManualSkip (no double bell on manual skip)
        engine.skipCurrentPhase()
        assertEquals(BoutPhase.REST, engine.state.value.phase)
        assertEquals(BoutEvent.ManualSkip, events.last())

        // Skip REST R1 -> WORK R2 + StartBell
        engine.skipCurrentPhase()
        assertEquals(BoutPhase.WORK, engine.state.value.phase)
        assertEquals(1, engine.state.value.roundIndex)
        assertEquals(BoutEvent.StartBell(BoutPhase.WORK), events.last())

        // Skip final round WORK R2 -> COMPLETE + SessionCompleteTripleBell
        engine.skipCurrentPhase()
        assertEquals(BoutPhase.COMPLETE, engine.state.value.phase)
        assertEquals(BoutEvent.SessionCompleteTripleBell, events.last())

        job.cancel()
    }

    @Test
    fun `multi-phase background catchup jumps accurately across rounds without stacking historical bells`() = runTest {
        val clock = FakeMonotonicClock()
        val plan = listOf(
            RoundConfig(workSeconds = 60, restSeconds = 30), // 0..90s
            RoundConfig(workSeconds = 60, restSeconds = 30), // 90..180s
            RoundConfig(workSeconds = 60, restSeconds = 0),  // 180..240s
        )
        val engine = BoutTimerEngine(
            clock = clock,
            initialPlan = plan,
            initialSettings = AppSettings(prepBufferSeconds = 0, finalWarningSeconds = 10),
        )
        val events = mutableListOf<BoutEvent>()
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            engine.events.collect { events.add(it) }
        }

        engine.startBout()
        events.clear()

        // Simulate deep sleep of 195s -> should land inside Round 3 (index 2) WORK with 45s remaining,
        // and emit ZERO stacked historical bells!
        clock.advanceBy(195_000L)
        engine.tick()

        assertEquals(BoutPhase.WORK, engine.state.value.phase)
        assertEquals(2, engine.state.value.roundIndex)
        assertEquals(45_000L, engine.state.value.remainingMs)
        assertEquals("00:45", engine.state.value.formattedTime)
        assertTrue("Expected no stacked historical bells, got $events", events.isEmpty())

        // Now jump +100s past the end -> lands cleanly on COMPLETE with single completion cue
        clock.advanceBy(100_000L)
        engine.tick()
        assertEquals(BoutPhase.COMPLETE, engine.state.value.phase)
        assertEquals(listOf(BoutEvent.SessionCompleteTripleBell), events)

        job.cancel()
    }

    @Test
    fun `resetToHome returns cleanly to READY at Round 1 duration`() = runTest {
        val clock = FakeMonotonicClock()
        val plan = BuiltInPresets.heavyBag.effectivePlan()
        val engine = BoutTimerEngine(
            clock = clock,
            initialPlan = plan,
            initialSettings = AppSettings(prepBufferSeconds = 0, finalWarningSeconds = 10),
        )

        engine.startBout()
        engine.skipCurrentPhase()
        engine.skipCurrentPhase()
        assertEquals(1, engine.state.value.roundIndex)

        engine.resetToHome()
        assertEquals(BoutPhase.READY, engine.state.value.phase)
        assertEquals(0, engine.state.value.roundIndex)
        assertFalse(engine.state.value.isPaused)
        assertEquals("02:00", engine.state.value.formattedTime)
        assertNull(engine.state.value.phaseEndElapsedMs)
    }
}
