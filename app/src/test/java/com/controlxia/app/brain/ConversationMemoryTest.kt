package com.controlxia.app.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationMemoryTest {

    @Test fun keepsOnlyTheLastExchanges() {
        val m = ConversationMemory(maxExchanges = 2)
        m.addExchange("uno", "1")
        m.addExchange("dos", "2")
        m.addExchange("tres", "3")
        val texts = m.history().map { it.content }
        assertEquals(listOf("dos", "2", "tres", "3"), texts)
    }

    @Test fun clearEmpties() {
        val m = ConversationMemory()
        m.addExchange("hola", "chau")
        m.clear()
        assertTrue(m.history().isEmpty())
    }

    @Test fun forgetsAfterTtl() {
        var now = 0L
        val m = ConversationMemory(ttlMs = 1_000, clock = { now })
        m.addExchange("hola", "chau")
        now = 999
        assertEquals(2, m.history().size)
        now = 1_001
        assertTrue(m.history().isEmpty())
    }

    @Test fun staleHistoryDoesNotLeakIntoNewExchange() {
        var now = 0L
        val m = ConversationMemory(ttlMs = 1_000, clock = { now })
        m.addExchange("viejo", "viejo")
        now = 5_000
        m.addExchange("nuevo", "nuevo")
        assertEquals(listOf("nuevo", "nuevo"), m.history().map { it.content })
    }

    @Test fun alternatesRolesStartingWithUser() {
        val m = ConversationMemory(maxExchanges = 1)
        m.addExchange("a", "b")
        m.addExchange("c", "d")
        assertEquals(listOf(ChatRole.USER, ChatRole.ASSISTANT), m.history().map { it.role })
    }
}
