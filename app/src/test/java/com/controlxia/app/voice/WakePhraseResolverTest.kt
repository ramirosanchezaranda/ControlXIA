package com.controlxia.app.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WakePhraseResolverTest {

    @Test fun knownWordIsKept() {
        assertEquals(listOf("beto"), WakePhraseResolver.resolve("Beto") { it == "beto" })
    }

    @Test fun phoneticVariantIsFound() {
        // Vosk conoce "kevin" como "quevin"; el usuario escribe "Kevin".
        assertEquals(listOf("quevin"), WakePhraseResolver.resolve("kevin") { it == "quevin" })
        assertEquals(listOf("sabier"), WakePhraseResolver.resolve("xabier") { it == "sabier" })
    }

    @Test fun splitsIntoTwoKnownWords() {
        assertEquals(listOf("sio", "mara"), WakePhraseResolver.resolve("siomara") { it == "sio" || it == "mara" })
    }

    @Test fun unknownReturnsNull() {
        assertNull(WakePhraseResolver.resolve("zzqx") { false })
        assertNull(WakePhraseResolver.resolve("   ") { true })
    }

    @Test fun oneUnknownWordMakesPhraseNull() {
        assertNull(WakePhraseResolver.resolve("hola beto") { it == "hola" })
    }

    @Test fun multiWordPhrase() {
        assertEquals(listOf("hola", "beto"), WakePhraseResolver.resolve("Hola Beto") { true })
    }

    @Test fun spellingsStartWithOriginalAndAreBounded() {
        val s = WakePhraseResolver.spellings("xavier")
        assertEquals("xavier", s.first())
        assertTrue(s.contains("savier"))
        assertTrue(s.all { it.length <= 40 })
        assertEquals(s.size, s.toSet().size)
    }
}
