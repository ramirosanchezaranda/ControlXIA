package com.controlxia.app.voice

import com.controlxia.app.brain.DirectCommands
import com.controlxia.app.voice.LiveCommands.Run
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveCommandsTest {

    private fun scroll(d: DirectCommands.Direction) = Run(DirectCommands.Scroll(d), repeatable = true)

    @Test
    fun movements() {
        assertEquals(scroll(DirectCommands.Direction.DOWN), LiveCommands.parse("abajo"))
        assertEquals(scroll(DirectCommands.Direction.DOWN), LiveCommands.parse("Bajá"))
        assertEquals(scroll(DirectCommands.Direction.UP), LiveCommands.parse("para arriba"))
        assertEquals(scroll(DirectCommands.Direction.LEFT), LiveCommands.parse("a la izquierda"))
        assertEquals(scroll(DirectCommands.Direction.RIGHT), LiveCommands.parse("derecha"))
    }

    @Test
    fun taps_withWordsAndDigits() {
        assertEquals(Run(DirectCommands.TapNumber(5)), LiveCommands.parse("tocá cinco"))
        assertEquals(Run(DirectCommands.TapNumber(12)), LiveCommands.parse("toca el 12"))
        assertEquals(Run(DirectCommands.TapNumber(7)), LiveCommands.parse("apretá siete"))
    }

    @Test
    fun bareNumberOnlyWithNumbersVisible() {
        assertNull(LiveCommands.parse("cinco"))
        assertEquals(Run(DirectCommands.TapNumber(5)), LiveCommands.parse("cinco", numbersVisible = true))
    }

    @Test
    fun systemCommands() {
        assertEquals(Run(DirectCommands.Global(DirectCommands.GlobalAction.BACK)), LiveCommands.parse("atrás"))
        assertEquals(Run(DirectCommands.Global(DirectCommands.GlobalAction.HOME)), LiveCommands.parse("inicio"))
        assertEquals(Run(DirectCommands.Numbers(true)), LiveCommands.parse("mostrá los números"))
    }

    @Test
    fun scrollIsNotConfusedWithVolume() {
        assertEquals(Run(DirectCommands.Volume(DirectCommands.VolumeChange.DOWN)), LiveCommands.parse("bajá el volumen"))
        assertEquals(Run(DirectCommands.Volume(DirectCommands.VolumeChange.UP)), LiveCommands.parse("subí el volumen"))
        assertEquals(scroll(DirectCommands.Direction.DOWN), LiveCommands.parse("bajá"))
    }

    @Test
    fun sessionWords() {
        assertEquals(LiveCommands.Again, LiveCommands.parse("otra vez"))
        assertEquals(LiveCommands.Again, LiveCommands.parse("más"))
        assertEquals(LiveCommands.Pause, LiveCommands.parse("esperá"))
        assertEquals(LiveCommands.Resume, LiveCommands.parse("seguí"))
        assertEquals(LiveCommands.Stop, LiveCommands.parse("pará"))
        assertEquals(LiveCommands.Faster, LiveCommands.parse("más rápido"))
        assertEquals(LiveCommands.Slower, LiveCommands.parse("más despacio"))
        assertEquals(LiveCommands.Exit, LiveCommands.parse("salí del modo en vivo"))
    }

    @Test
    fun theNameIsIgnored() {
        assertEquals(scroll(DirectCommands.Direction.DOWN), LiveCommands.parse("Beto, abajo", "Beto"))
    }

    @Test
    fun notInTheClosedList() {
        assertNull(LiveCommands.parse("abrí el chat de Juan"))
        assertNull(LiveCommands.parse("abajo de la mesa hay un gato"))
        assertNull(LiveCommands.parse("sacá una captura"))
    }

    @Test
    fun workingOnlyControlWords() {
        assertEquals(LiveCommands.Pause, LiveCommands.parseWorking("esperá"))
        assertEquals(LiveCommands.Stop, LiveCommands.parseWorking("basta"))
        assertNull(LiveCommands.parseWorking("abajo"))
    }

    @Test
    fun requestsVersusChatter() {
        assertTrue(LiveCommands.looksLikeRequest("abrí el chat de Juan"))
        assertTrue(LiveCommands.looksLikeRequest("buscá zapatillas"))
        assertFalse(LiveCommands.looksLikeRequest("abrí"))
        assertFalse(LiveCommands.looksLikeRequest("che qué linda tarde hace"))
    }

    @Test
    fun corrections() {
        assertEquals("buscá zapatillas negras", LiveCommands.correction("no, buscá zapatillas negras"))
        assertEquals("zapatillas negras", LiveCommands.correction("no, mejor zapatillas negras"))
        assertNull(LiveCommands.correction("buscá zapatillas negras"))
        assertNull(LiveCommands.correction("no"))
    }

    @Test
    fun grammarKeepsOnlyWordsTheModelKnows() {
        val vocab = setOf("toca", "cinco", "abajo", "atras", "el")
        val usable = LiveCommands.usable(listOf("tocá cinco", "tocá el cinco", "abajo", "atrás", "esperá"), vocab::contains)
        assertEquals(listOf("toca cinco", "toca el cinco", "abajo", "atras"), usable)
    }

    @Test
    fun everyPhraseIsUnderstoodByTheParser() {
        val broken = LiveCommands.PHRASES.filter { LiveCommands.parse(it) == null }
        assertTrue("sin interpretar: $broken", broken.isEmpty())
    }
}
