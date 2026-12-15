package com.controlxia.app.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EarlyStartTest {

    @Test
    fun opensTheAppOnceTheFirstStepIsComplete() {
        assertEquals("mercado libre", EarlyStart.appToOpen("abrí Mercado Libre y"))
        assertEquals("whatsapp", EarlyStart.appToOpen("abrí WhatsApp y después mandale hola a Juan"))
        assertEquals("mercado libre", EarlyStart.appToOpen("Beto abrí la app mercado libre y buscá", "Beto"))
    }

    @Test
    fun notYetIfTheNameMayStillGrow() {
        assertNull(EarlyStart.appToOpen("abrí Mercado"))
        assertNull(EarlyStart.appToOpen("abrí Mercado Libre"))
    }

    @Test
    fun neverAnythingWithConsequences() {
        assertNull(EarlyStart.appToOpen("mandale a Juan hola y"))
        assertNull(EarlyStart.appToOpen("llamá a mamá y"))
        assertNull(EarlyStart.appToOpen("abrí el chat de Juan y"))
    }
}
