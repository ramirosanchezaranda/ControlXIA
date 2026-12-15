package com.controlxia.app.brain

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanControlTest {

    @Test
    fun checkpointPassesWhenNotPaused() = runBlocking {
        withTimeout(1_000) { PlanControl().checkpoint() }
    }

    @Test
    fun waitsWhilePausedAndContinuesOnResume() = runBlocking {
        val control = PlanControl()
        assertTrue(control.pause())
        assertFalse(control.pause())
        var told = 0
        val waiting = async { control.checkpoint { told++ } }
        delay(100)
        assertFalse(waiting.isCompleted)
        assertTrue(control.resume())
        withTimeout(1_000) { waiting.await() }
        assertEquals(1, told)
    }

    @Test
    fun resetUnpauses() = runBlocking {
        val control = PlanControl()
        control.pause()
        control.reset()
        assertFalse(control.isPaused)
        withTimeout(1_000) { control.checkpoint() }
    }
}
