package com.controlxia.app.actions

import com.controlxia.app.actions.SettleDetector.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cuándo se da por quieta la pantalla después de una acción. */
class SettleDetectorTest {

    /**
     * Corre el detector con avisos en los tiempos [events] (ms desde la acción)
     * mirando cada 10 ms; devuelve cuándo terminó y cómo.
     */
    private fun run(events: List<Long>, acted: Boolean = true, detector: SettleDetector = SettleDetector()): Pair<Long, Verdict> {
        detector.start(0, acted)
        var t = 0L
        while (true) {
            events.filter { it <= t }.forEach { detector.onEvent(it) }
            val verdict = detector.verdict(t)
            if (verdict !is Verdict.Wait) return t to verdict
            t += 10
        }
    }

    @Test
    fun aSimpleTapSettlesRightAfterTheLastChange() {
        // La app reacciona a los 30 y 90 ms: quieta 250 ms después del último aviso.
        val (at, verdict) = run(listOf(30, 90))
        assertEquals(Verdict.Settled, verdict)
        assertEquals(340L, at)
    }

    @Test
    fun aLoadInBurstsKeepsWaitingWhileTheGapsAreShort() {
        // Cada 200 ms llega algo: nunca hay 250 ms de calma hasta el final.
        val (at, verdict) = run(listOf(50, 250, 450, 650, 850))
        assertEquals(Verdict.Settled, verdict)
        assertEquals(1_100L, at)
    }

    @Test
    fun aLongGapBetweenBurstsCountsAsSettled() {
        // Un silencio de 400 ms ya se toma por quieto: lo que carga después lo espera quien necesite ese contenido.
        val (at, verdict) = run(listOf(50, 100, 600))
        assertEquals(Verdict.Settled, verdict)
        assertEquals(350L, at)
    }

    @Test
    fun anEndlessAnimationStopsAtTheMaximum() {
        val (at, verdict) = run((0L..5_000L step 100).toList())
        assertEquals(Verdict.TimedOut, verdict)
        assertEquals(2_500L, at)
    }

    @Test
    fun nothingHappeningAfterAnActionWaitsTheIdleTimeOnly() {
        val (at, verdict) = run(emptyList())
        assertEquals(Verdict.Settled, verdict)
        assertEquals(400L, at)
    }

    @Test
    fun withoutARecentActionAQuietScreenDoesNotWaitAtAll() {
        val (at, verdict) = run(emptyList(), acted = false)
        assertEquals(Verdict.Settled, verdict)
        assertEquals(0L, at)
    }

    @Test
    fun withoutARecentActionItStillWaitsForWhatWasAlreadyChanging() {
        val detector = SettleDetector()
        detector.start(1_000, acted = false)
        detector.onEvent(900) // cambió hace 100 ms
        assertEquals(Verdict.Wait(150), detector.verdict(1_000))
        assertEquals(Verdict.Settled, detector.verdict(1_150))
    }

    @Test
    fun anOldChangeBeforeTheActionDoesNotCountAsAReaction() {
        val detector = SettleDetector()
        detector.start(1_000, acted = true)
        detector.onEvent(500) // de antes: no es la respuesta a esta acción
        assertFalse(detector.reacted)
        // Hasta el tiempo de espera sin avisos nuevos no se da por hecho.
        assertTrue(detector.verdict(1_200) is Verdict.Wait)
        assertEquals(Verdict.Settled, detector.verdict(1_400))
    }

    @Test
    fun aLateReactionIsStillCaughtInsideTheIdleTime() {
        // Abrir una pantalla puede tardar: el primer aviso llega a los 300 ms.
        val (at, verdict) = run(listOf(300))
        assertEquals(Verdict.Settled, verdict)
        assertEquals(550L, at)
    }

    @Test
    fun theWaitNeverGoesPastTheMaximum() {
        val detector = SettleDetector(maxMs = 1_000)
        detector.start(0)
        detector.onEvent(900)
        assertEquals(Verdict.Wait(100), detector.verdict(900))
        assertEquals(Verdict.TimedOut, detector.verdict(1_000))
    }
}
