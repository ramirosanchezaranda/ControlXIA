package com.controlxia.app.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveHearingTest {

    private fun json(text: String, conf: Double = 1.0) =
        """{"result":[{"conf":$conf,"end":1.0,"start":0.0,"word":"${text.substringBefore(' ')}"}],"text":"$text"}"""

    private fun decide(json: String, working: Boolean = false) =
        LiveHearing.decide(json, nameWords = listOf("beto"), minConfidence = 0.7, working = working)

    @Test
    fun commandWithConfidence() {
        val verdict = decide(json("abajo"))
        assertTrue(verdict is LiveHearing.Verdict.Command)
        assertEquals("abajo", (verdict as LiveHearing.Verdict.Command).text)
    }

    @Test
    fun lowConfidenceIsOther() {
        assertEquals(LiveHearing.Verdict.Other, decide(json("abajo", 0.4)))
    }

    @Test
    fun unknownWordsAreOther() {
        assertEquals(LiveHearing.Verdict.Other, decide(json("[unk]")))
        assertEquals(LiveHearing.Verdict.Other, decide(json("abajo [unk]")))
    }

    @Test
    fun theNameWins() {
        assertEquals(LiveHearing.Verdict.Name, decide(json("beto")))
    }

    @Test
    fun emptyIsNothing() {
        assertEquals(LiveHearing.Verdict.Nothing, decide("""{"text":""}"""))
        assertEquals(LiveHearing.Verdict.Nothing, decide("no es json"))
    }

    @Test
    fun whileWorkingOnlyControlWords() {
        assertEquals(LiveHearing.Verdict.Other, decide(json("abajo"), working = true))
        assertTrue(decide(json("esperá"), working = true) is LiveHearing.Verdict.Command)
    }

    @Test
    fun freeText() {
        assertEquals("abrí whatsapp", LiveHearing.freeText("""{"text":"abrí whatsapp"}"""))
    }
}
