package com.controlxia.app.actions

import com.controlxia.app.actions.CanvasLayout.Box
import com.controlxia.app.actions.CanvasLayout.Corner
import com.controlxia.app.actions.CanvasLayout.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Dónde queda cada cosa del lienzo de Beto. */
class CanvasLayoutTest {

    /** Un teléfono de 1080 × 2400 con barra de arriba (80) y de abajo (120). */
    private val area = Box(0f, 80f, 1080f, 2280f)

    @Test
    fun calloutGoesBelowAButtonAtTheTopLeft() {
        val button = Box(20f, 100f, 220f, 180f)
        val callout = CanvasLayout.placeCallout(button, 400f, 120f, area)
        assertEquals(Side.BELOW, callout.side)
        assertFalse(callout.arrow)
        assertTrue(callout.box.inside(area))
        assertFalse(callout.box.intersects(button))
        // Pegado al borde izquierdo: no se sale de la pantalla.
        assertEquals(0f, callout.box.left, 0.01f)
    }

    @Test
    fun calloutGoesAboveAButtonAtTheBottom() {
        val button = Box(400f, 2150f, 680f, 2270f)
        val callout = CanvasLayout.placeCallout(button, 400f, 120f, area)
        assertEquals(Side.ABOVE, callout.side)
        assertTrue(callout.box.inside(area))
        assertFalse(callout.box.intersects(button))
    }

    @Test
    fun calloutDoesNotCoverTheKeyboard() {
        // El botón está pegado al teclado: abajo del botón es teclado, el cartel va arriba.
        val keyboard = Box(0f, 1500f, 1080f, 2280f)
        val button = Box(800f, 1380f, 1040f, 1490f)
        val callout = CanvasLayout.placeCallout(button, 400f, 120f, area, avoid = listOf(keyboard))
        assertEquals(Side.ABOVE, callout.side)
        assertFalse(callout.box.intersects(keyboard))
    }

    @Test
    fun calloutGoesToTheSideOfATallButtonInLandscape() {
        // Horizontal: 2400 × 1080, el botón ocupa casi todo el alto.
        val landscape = Box(0f, 60f, 2400f, 1020f)
        val tall = Box(200f, 70f, 500f, 1010f)
        val callout = CanvasLayout.placeCallout(tall, 500f, 120f, landscape)
        assertEquals(Side.RIGHT, callout.side)
        assertTrue(callout.box.inside(landscape))
        assertFalse(callout.box.intersects(tall))
    }

    @Test
    fun calloutOnAHugeButtonGoesToTheScreenEdgeWithAnArrow() {
        val huge = Box(0f, 90f, 1080f, 2270f)
        val callout = CanvasLayout.placeCallout(huge, 400f, 120f, area)
        assertTrue(callout.arrow)
        assertTrue(callout.side == Side.SCREEN_TOP || callout.side == Side.SCREEN_BOTTOM)
        assertTrue(callout.box.inside(area))
    }

    @Test
    fun calloutWiderThanTheScreenIsShrunk() {
        val callout = CanvasLayout.placeCallout(Box(100f, 500f, 300f, 600f), 5000f, 100f, area)
        assertTrue(callout.box.width <= area.width)
        assertTrue(callout.box.inside(area))
    }

    @Test
    fun checklistGoesTopEndByDefault() {
        val placed = CanvasLayout.placeChecklist(area, 600f, 400f)
        assertEquals(Corner.TOP_END, placed.corner)
        assertEquals(area.right - 12f, placed.box.right, 0.01f)
        assertEquals(area.top + 12f, placed.box.top, 0.01f)
    }

    @Test
    fun checklistDoesNotCoverTheBubble() {
        // La burbuja del asistente está arriba a la derecha.
        val bubble = Box(700f, 100f, 1060f, 260f)
        val placed = CanvasLayout.placeChecklist(area, 600f, 400f, avoid = listOf(bubble))
        assertEquals(Corner.TOP_START, placed.corner)
        assertFalse(placed.box.intersects(bubble))
    }

    @Test
    fun checklistGoesToTheBottomWhenTheTopIsBusy() {
        val busyTop = Box(0f, 80f, 1080f, 600f)
        val placed = CanvasLayout.placeChecklist(area, 600f, 400f, avoid = listOf(busyTop))
        assertEquals(Corner.BOTTOM_END, placed.corner)
    }

    @Test
    fun checklistDoesNotCoverTheKeyboardAtTheBottom() {
        val keyboard = Box(0f, 1500f, 1080f, 2280f)
        val busyTop = Box(0f, 80f, 1080f, 600f)
        // Arriba hay algo y abajo el teclado: se queda en la primera opción en vez de tapar el teclado.
        val placed = CanvasLayout.placeChecklist(area, 600f, 400f, avoid = listOf(busyTop, keyboard))
        assertEquals(Corner.TOP_END, placed.corner)
    }

    @Test
    fun wrapSplitsAtWords() {
        // Cada letra mide 10: 100 de ancho son 10 letras por línea.
        val lines = CanvasLayout.wrap("tocá acá para cambiar el tono", 100f, 5) { it.length * 10f }
        assertEquals(listOf("tocá acá", "para", "cambiar el", "tono"), lines)
    }

    @Test
    fun wrapCutsALongWord() {
        val lines = CanvasLayout.wrap("electroencefalograma", 100f, 5) { it.length * 10f }
        assertEquals(listOf("electroenc", "efalograma"), lines)
    }

    @Test
    fun wrapEndsWithEllipsisWhenThereIsTooMuchText() {
        val lines = CanvasLayout.wrap("uno dos tres cuatro cinco seis siete ocho", 100f, 2) { it.length * 10f }
        assertEquals(2, lines.size)
        assertTrue(lines.last().endsWith("…"))
        assertTrue(lines.all { it.length * 10f <= 100f })
    }

    @Test
    fun wrapOfBlankTextIsEmpty() {
        assertTrue(CanvasLayout.wrap("   ", 100f, 3) { it.length * 10f }.isEmpty())
    }

    @Test
    fun fingerTravelScalesWithDistanceAndNeverIsInstant() {
        val diagonal = 2400f
        assertEquals(0L, CanvasLayout.travelMs(1000f, diagonal, 0))
        val near = CanvasLayout.travelMs(10f, diagonal, 250)
        val far = CanvasLayout.travelMs(2400f, diagonal, 250)
        assertTrue(near in 100..140)
        assertTrue(far in 249L..250L)
        assertTrue(CanvasLayout.travelMs(9999f, diagonal, 250) <= 250)
    }

    @Test
    fun easeStartsAndEndsGentlyAndNeverGoesBack() {
        assertEquals(0f, CanvasLayout.easeInOut(0f), 0.0001f)
        assertEquals(0.5f, CanvasLayout.easeInOut(0.5f), 0.0001f)
        assertEquals(1f, CanvasLayout.easeInOut(1f), 0.0001f)
        assertTrue(CanvasLayout.easeInOut(0.1f) < 0.1f)
        assertTrue(CanvasLayout.easeInOut(0.9f) > 0.9f)
        var last = 0f
        for (i in 0..20) {
            val value = CanvasLayout.easeInOut(i / 20f)
            assertTrue(value >= last)
            last = value
        }
    }

    @Test
    fun captionStaysAsLongAsItTakesToReadIt() {
        assertEquals(2_500L, CanvasLayout.captionMs("Listo."))
        assertEquals(9_000L, CanvasLayout.captionMs("a".repeat(500)))
        assertEquals(4_200L, CanvasLayout.captionMs("a".repeat(60)))
    }
}
