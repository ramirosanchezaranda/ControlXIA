package com.controlxia.app.brain

import com.controlxia.app.brain.TaskPlanner.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Los nombres de los pasos en la lista que Beto muestra en pantalla. */
class StepTitlesTest {

    @Test
    fun openAppIsCapitalizedByWord() {
        assertEquals("Abrir Mercado Libre", StepTitles.of(Step.Direct(DirectCommands.OpenApp("mercado libre"))))
    }

    @Test
    fun searchAndSort() {
        assertEquals("Buscar «zapatillas»", StepTitles.of(Step.Search("mercadolibre", "zapatillas", null)))
        assertEquals("Ordenar de menor a mayor precio", StepTitles.of(Step.Sort("price_low")))
        assertEquals("Ordenar de mayor a menor precio", StepTitles.of(Step.Sort("price_high")))
    }

    @Test
    fun captureWithAndWithoutItems() {
        assertEquals("Sacar captura de los primeros 4", StepTitles.of(Step.Capture(4)))
        assertEquals("Sacar captura", StepTitles.of(Step.Capture(null)))
    }

    @Test
    fun chatsAndMessages() {
        assertEquals("Abrir el chat de Juan", StepTitles.of(Step.OpenChat("Juan")))
        assertEquals("Escribir «hola»", StepTitles.of(Step.Write("hola")))
        assertEquals("Mandar el mensaje", StepTitles.of(Step.SendWritten))
        assertEquals("Mandar un audio", StepTitles.of(Step.AudioHere(null)))
        assertEquals("Guardar en una nota", StepTitles.of(Step.SaveNote(null)))
    }

    @Test
    fun directCommands() {
        assertEquals("Volver", StepTitles.of(Step.Direct(DirectCommands.Global(DirectCommands.GlobalAction.BACK))))
        assertEquals("Bajar", StepTitles.of(Step.Direct(DirectCommands.Scroll(DirectCommands.Direction.DOWN))))
        assertEquals("Tocar el 5", StepTitles.of(Step.Direct(DirectCommands.TapNumber(5))))
    }

    @Test
    fun skills() {
        assertEquals("Leer los mensajes", StepTitles.of(Step.Skill(LocalSkills.ReadMessages())))
        assertEquals("Buscar «pizza»", StepTitles.of(Step.Skill(LocalSkills.Tool("app_search", mapOf("query" to "pizza")))))
        assertEquals("Hacer lo que pediste", StepTitles.of(Step.Skill(LocalSkills.Tool("algo_raro", emptyMap()))))
    }

    @Test
    fun longTitlesAreShortened() {
        val title = StepTitles.of(Step.Write("a".repeat(200)))
        assertTrue(title.length <= 42)
        assertTrue(title.endsWith("…"))
    }
}
