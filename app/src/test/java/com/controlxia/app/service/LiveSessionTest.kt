package com.controlxia.app.service

import com.controlxia.app.brain.DirectCommands
import com.controlxia.app.voice.FingerSpeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveSessionTest {

    private val session = LiveSession { 120_000L }

    @Test
    fun closesAfterIdleTime() {
        session.open(0)
        assertFalse(session.expired(119_999))
        assertTrue(session.expired(120_000))
    }

    @Test
    fun usingItRestartsTheClock() {
        session.open(0)
        session.touch(100_000)
        assertFalse(session.expired(150_000))
        assertTrue(session.expired(220_000))
    }

    @Test
    fun closedSessionNeverExpires() {
        assertFalse(session.expired(10_000_000))
    }

    @Test
    fun againRepeatsOnlyMovement() {
        session.open(0)
        val down = DirectCommands.Scroll(DirectCommands.Direction.DOWN)
        session.remember(down, repeatable = true)
        session.remember(DirectCommands.TapNumber(3), repeatable = false)
        assertEquals(down, session.again())
    }

    @Test
    fun touchPausesOnlyWhileWorking() {
        session.open(0)
        assertTrue(session.shouldPauseForTouch(10_000, working = true, alreadyPaused = false))
        assertFalse(session.shouldPauseForTouch(10_000, working = false, alreadyPaused = false))
        assertFalse(session.shouldPauseForTouch(10_000, working = true, alreadyPaused = true))
    }

    @Test
    fun graceAfterResume() {
        session.open(0)
        session.noteResume(10_000)
        assertFalse(session.shouldPauseForTouch(11_000, working = true, alreadyPaused = false))
        assertTrue(session.shouldPauseForTouch(14_000, working = true, alreadyPaused = false))
    }

    @Test
    fun closedSessionDoesNotPause() {
        assertFalse(session.shouldPauseForTouch(10_000, working = true, alreadyPaused = false))
    }

    @Test
    fun speedSteps() {
        assertEquals(FingerSpeed.NORMAL, LiveSession.faster(FingerSpeed.QUIET))
        assertNull(LiveSession.faster(FingerSpeed.FAST))
        assertEquals(FingerSpeed.QUIET, LiveSession.slower(FingerSpeed.NORMAL))
        assertNull(LiveSession.slower(FingerSpeed.QUIET))
    }

    @Test
    fun touchJudgeIgnoresOwnActions() {
        val judge = TouchJudge(1_500)
        judge.own(1_000)
        assertFalse(judge.isUser(2_000))
        assertTrue(judge.isUser(2_600))
        assertEquals(1, judge.userTouches)
        assertEquals(1, judge.ownIgnored)
    }

    @Test
    fun doublePress() {
        val press = DoublePress(600)
        assertFalse(press.press(1_000))
        assertTrue(press.press(1_400))
        assertFalse(press.press(1_500))
        assertFalse(press.press(3_000))
    }
}
