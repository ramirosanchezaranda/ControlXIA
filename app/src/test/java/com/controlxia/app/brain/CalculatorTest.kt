package com.controlxia.app.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalculatorTest {

    private fun a(text: String, name: String = "") = Calculator.answer(text, name)

    @Test fun basicOperations() {
        assertEquals("Da 100.", a("cuánto es 25 por 4"))
        assertEquals("Da 500.", a("1500 dividido 3"))
        assertEquals("Da 4.", a("2 más 2"))
        assertEquals("Da 7.", a("10 menos 3"))
        assertEquals("Da 6.", a("2 x 3"))
    }

    @Test fun percentAndPowers() {
        assertEquals("Da 300.", a("el 15 por ciento de 2000"))
        assertEquals("Da 300.", a("15% de 2000"))
        assertEquals("Da 49.", a("7 al cuadrado"))
        assertEquals("Da 27.", a("3 al cubo"))
        assertEquals("Da 1.024.", a("2 elevado a la 10"))
        assertEquals("Da 9.", a("raíz de 81"))
        assertEquals("Da 9.", a("raíz cuadrada de 81"))
    }

    @Test fun precedenceAndParentheses() {
        assertEquals("Da 14.", a("cuánto es 2 más 3 por 4"))
        assertEquals("Da 20.", a("cuánto es (2 + 3) * 4"))
        assertEquals("Da 512.", a("2 ^ 3 ^ 2"))
    }

    @Test fun numberFormats() {
        assertEquals("Da 3.000.", a("1.500 por 2"))
        assertEquals("Da 5.", a("2,5 por 2"))
        assertEquals("Da 1,5.", a("3 dividido 2"))
        assertEquals("Da 1,41.", a("raíz de 2"))
    }

    @Test fun spokenNumbers() {
        assertEquals("Da 8.", a("cuatro por dos"))
        assertEquals("Da 5.000.", a("cinco por mil"))
    }

    @Test fun compoundSpokenNumbers() {
        assertEquals("Da 70.", a("treinta y cinco por dos"))
        assertEquals("Da 120.", a("sesenta por dos"))
        assertEquals("Da 32.", a("dieciséis por dos"))
        assertEquals("Da 44.", a("veintidós por dos"))
    }

    @Test fun negativeNumbers() {
        assertEquals("Da -2.", a("menos 5 más 3"))
        assertEquals("Da -6.", a("cuánto es 2 por -3"))
    }

    @Test fun divisionByZero() {
        assertEquals("Esa cuenta no tiene resultado (¿dividiste por cero?).", a("cuánto es 5 dividido 0"))
    }

    @Test fun agentNamePrefixIsIgnored() {
        assertEquals("Da 100.", a("Beto, cuánto es 25 por 4", "Beto"))
    }

    @Test fun ordinarySentencesAreNotMath() {
        assertNull(a("dame más pan"))
        assertNull(a("abrí WhatsApp"))
        assertNull(a("llamá a mamá por favor"))
        assertNull(a("2"))
        assertNull(a("más"))
        assertNull(a(""))
        assertNull(a("cuánto es"))
    }

    @Test fun unbalancedExpressionsAreNull() {
        assertNull(a("cuánto es (2 + 3"))
        assertNull(a("cuánto es 2 +"))
    }
}
