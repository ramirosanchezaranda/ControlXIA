package com.controlxia.app.voice

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** La compuerta que deja dormir al reconocedor mientras no hay sonido. */
class SpeechGateTest {

    private val random = Random(7)

    /** Un bloque de 100 ms: ruido de fondo de [noise] más un tono de [tone] (RMS aproximado). */
    private fun chunk(noise: Double, tone: Double = 0.0, start: Int = 0): ShortArray = ShortArray(CHUNK) { i ->
        val n = random.nextDouble(-1.0, 1.0) * noise * 1.73
        val t = sin(2 * PI * 220 * (start + i) / 16_000.0) * tone * 1.41
        (n + t).coerceIn(-32768.0, 32767.0).toInt().toShort()
    }

    private fun SpeechGate.feed(block: ShortArray) = update(block, block.size)

    @Test
    fun staysClosedInSilenceAndSteadyNoise() {
        val gate = SpeechGate()
        repeat(100) { assertFalse("silencio", gate.feed(chunk(5.0))) }
        val noisy = SpeechGate()
        repeat(100) { assertFalse("ruido constante", noisy.feed(chunk(400.0))) }
    }

    @Test
    fun opensWithVoiceAndClosesAfterHang() {
        val gate = SpeechGate(hangChunks = 12)
        repeat(30) { gate.feed(chunk(20.0)) }
        assertTrue("se abre con voz", gate.feed(chunk(20.0, tone = 2000.0)))
        repeat(11) { assertTrue("sigue abierta un rato", gate.feed(chunk(20.0))) }
        assertFalse("se cierra después de la pausa", gate.feed(chunk(20.0)))
    }

    @Test
    fun opensOverLoudBackground() {
        val gate = SpeechGate()
        repeat(50) { gate.feed(chunk(400.0)) }
        assertTrue(gate.feed(chunk(400.0, tone = 2500.0)))
    }

    @Test
    fun ignoresQuietSoundsBelowMinimum() {
        val gate = SpeechGate(minLevel = 60.0)
        repeat(30) { gate.feed(chunk(2.0)) }
        assertFalse(gate.feed(chunk(2.0, tone = 30.0)))
    }

    /** La tele de fondo: medio segundo de voz y unas décimas de pausa, una y otra vez. */
    private fun tv(seconds: Int): List<ShortArray> = List(seconds * 10) { i ->
        if (i % 9 < 6) chunk(100.0, tone = 1500.0, start = i * CHUNK) else chunk(100.0)
    }

    @Test
    fun aTvInTheBackgroundStopsKeepingItOpen() {
        val gate = SpeechGate()
        repeat(30) { gate.feed(chunk(100.0)) }
        val opened = tv(60).map { gate.feed(it) }
        assertTrue("al principio la tele la abre", opened.take(100).count { it } > 80)
        assertTrue("después se da cuenta de que es ruido de fondo", gate.crowded)
        assertTrue("y casi no la abre", opened.takeLast(200).count { it } < 20)
    }

    @Test
    fun aVoiceLouderThanTheTvStillOpensIt() {
        val gate = SpeechGate()
        tv(60).forEach { gate.feed(it) }
        assertTrue(gate.feed(chunk(100.0, tone = 4000.0)))
    }

    @Test
    fun whenTheTvGoesQuietItIsNormalAgain() {
        val gate = SpeechGate()
        tv(60).forEach { gate.feed(it) }
        repeat(30) { gate.feed(chunk(20.0)) }
        assertTrue("voz normal a los 3 s de calma", gate.feed(chunk(20.0, tone = 1500.0)))
        repeat(300) { gate.feed(chunk(20.0)) }
        assertFalse("ya se olvidó de la tele", gate.crowded)
    }

    @Test
    fun aShortChatIsNotBackgroundNoise() {
        // Unos segundos hablando (un pedido largo) no la ponen exigente.
        val gate = SpeechGate()
        repeat(30) { gate.feed(chunk(20.0)) }
        repeat(80) { i -> gate.feed(if (i % 9 < 6) chunk(20.0, tone = 1500.0, start = i * CHUNK) else chunk(20.0)) }
        assertFalse(gate.crowded)
    }

    private companion object {
        const val CHUNK = 1_600
    }
}
