package com.controlxia.app.brain

/**
 * Empezar mientras hablás (sin Android): en "abrí Mercado Libre y buscá
 * zapatillas", cuando ya se oyó "abrí Mercado Libre y" el primer paso está
 * completo y es seguro (abrir una app no tiene consecuencias), así que se puede
 * hacer sin esperar el final. Nunca devuelve algo que mande, compre o borre.
 */
object EarlyStart {
    private val VERBS = setOf("abri", "abrir", "abrime", "abre", "lanza")
    private val CONNECTORS = setOf("y", "despues", "luego", "entonces", "ahi", "tambien")
    private val NOT_APP = setOf("de", "del", "para", "con", "que", "a", "en", "el", "la", "app", "aplicacion")

    /** La app para abrir ya, o null si todavía no se sabe o el primer paso no es abrir una app. */
    fun appToOpen(partial: String, agentName: String = ""): String? {
        val tokens = DirectCommands.normalize(partial, agentName).split(' ').filter { it.isNotEmpty() }
        if (tokens.size < 3 || tokens.first() !in VERBS) return null
        val rest = tokens.drop(1).dropWhile { it in setOf("la", "el", "app", "aplicacion") }
        val end = rest.indexOfFirst { it in CONNECTORS }
        if (end < 1 || end > 3) return null
        val name = rest.take(end)
        if (name.any { it in NOT_APP }) return null
        return name.joinToString(" ")
    }
}
