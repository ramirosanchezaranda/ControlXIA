package com.controlxia.app.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** El resumen de velocidad del diagnóstico. */
class SpeedLogTest {

    @Test
    fun withoutRequestsItSaysSo() {
        assertEquals("Velocidad: todavía no hubo pedidos · sin esperas de pantalla todavía", SpeedLog().summary())
    }

    @Test
    fun aRequestWithStepsAndWaits() {
        val log = SpeedLog()
        log.begin("abrí WhatsApp y abrí el chat de Juan", 10_000)
        log.firstAction(10_200)
        log.waited(400, reachedMax = false, fixed = false)
        assertEquals(
            "VELOCIDAD paso 1 «abrir WhatsApp» 0,9 s (espera 0,4 s)",
            log.step("abrir WhatsApp", 10_000, 10_900),
        )
        log.waited(1_800, reachedMax = true, fixed = false)
        assertEquals(
            "VELOCIDAD paso 2 «buscar zapatillas» 2,2 s (espera 1,8 s)",
            log.step("buscar zapatillas", 10_900, 13_100),
        )
        val line = log.end(13_100)!!
        assertEquals(
            "VELOCIDAD pedido: «abrí WhatsApp y abrí el chat de Juan»: 2 pasos en 3,1 s " +
                "(primera acción a los 0,2 s; espera promedio por paso 1,1 s; lo más lento: «buscar zapatillas», 2,2 s)",
            line,
        )
        assertEquals(
            "Velocidad: último pedido «abrí WhatsApp y abrí el chat de Juan»: 2 pasos en 3,1 s " +
                "(primera acción a los 0,2 s; espera promedio por paso 1,1 s; lo más lento: «buscar zapatillas», 2,2 s)" +
                " · 2 esperas de pantalla, promedio 1,1 s, 1 llegaron al tope",
            log.summary(),
        )
    }

    @Test
    fun aRequestWithoutStepsSaysSo() {
        val log = SpeedLog()
        log.begin("subí el brillo", 0)
        assertEquals("VELOCIDAD pedido: «subí el brillo»: sin pasos en 0,6 s", log.end(600))
    }

    @Test
    fun waitsOutsideARequestStillCount() {
        val log = SpeedLog()
        log.waited(300, reachedMax = false, fixed = true)
        assertTrue(log.summary().endsWith("1 esperas de pantalla, promedio 0,3 s, 1 fueron pausas fijas (sin avisos de la pantalla)"))
    }

    @Test
    fun stepsAndEndWithoutABeginAreIgnored() {
        val log = SpeedLog()
        assertNull(log.step("algo", 0, 100))
        assertNull(log.end(100))
    }

    @Test
    fun longCommandsAreShortened() {
        val log = SpeedLog()
        log.begin("a".repeat(60), 0)
        assertTrue(log.end(1_000)!!.contains("«" + "a".repeat(40) + "…»"))
    }
}
