package com.controlxia.app.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskCheckTest {

    @Test fun countsRequestedActions() {
        assertEquals(2, TaskCheck.requestedActions("Abrí WhatsApp y mandale hola a Juan"))
        assertEquals(1, TaskCheck.requestedActions("buscá recetas de pizza"))
        assertEquals(0, TaskCheck.requestedActions("qué hora es"))
    }

    @Test fun multiActionDetection() {
        assertTrue(TaskCheck.isMultiAction("mandale hola a Juan y después a Pedro"))
        assertTrue(TaskCheck.isMultiAction("abrí YouTube y buscá música"))
        assertFalse(TaskCheck.isMultiAction("buscá música"))
    }

    @Test fun openingToolCoversOpenVerb() {
        // "entrá en X y buscá Y" con una sola herramienta que hace las dos cosas.
        assertEquals(2, TaskCheck.actionsDone("entrá en YouTube y buscá música", listOf("search_in_app")))
        // Sin verbo de abrir, esa herramienta cuenta una sola vez.
        assertEquals(1, TaskCheck.actionsDone("buscá música", listOf("search_in_app")))
    }

    @Test fun navigationToolsDoNotCount() {
        assertEquals(1, TaskCheck.actionsDone("buscá algo", listOf("screen_read", "screen_scroll", "send_message")))
    }

    @Test fun claimWithoutToolsIsSuspicious() {
        assertNotNull(TaskCheck.reviewReason("mandale hola a Juan", "Listo, ya le mandé el mensaje", emptyList()))
        assertNull(TaskCheck.reviewReason("mandale hola a Juan", "Listo, ya le mandé el mensaje", listOf("send_message")))
    }

    @Test fun questionsAreNotClaims() {
        assertNull(TaskCheck.reviewReason("mandale hola", "¿Querés que le mande hola?", emptyList()))
    }

    @Test fun cutShortPlanIsFlagged() {
        val reason = TaskCheck.reviewReason("abrí WhatsApp y mandale hola a Juan", "Abrí WhatsApp", listOf("open_app"))
        assertNotNull(reason)
    }

    @Test fun okRecognizedOnlyAsWholePhrase() {
        assertTrue(TaskCheck.isOk("OK"))
        assertTrue(TaskCheck.isOk("Listo, está todo."))
        assertTrue(TaskCheck.isOk("ya está todo"))
        assertFalse(TaskCheck.isOk("Listo, también puse la alarma"))
        assertFalse(TaskCheck.isOk("ok pero falta mandar el mensaje"))
    }

    @Test fun describeTruncates() {
        val line = TaskCheck.describe("t", "x".repeat(200), "primera\nsegunda")
        assertTrue(line.startsWith("t(" + "x".repeat(80) + ")"))
        assertTrue(line.endsWith("→ primera"))
    }

    @Test fun reviewRequestMentionsDone() {
        val none = TaskCheck.reviewRequest("hacé algo", emptyList(), "listo")
        assertTrue(none.contains("ninguna"))
        val some = TaskCheck.reviewRequest("hacé algo", listOf("a", "b"), "listo")
        assertTrue(some.contains("a; b"))
    }
}
