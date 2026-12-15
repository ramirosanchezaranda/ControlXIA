package com.controlxia.app.voice

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * Qué hacer con lo que oyó el reconocedor del modo en vivo (sin Android): un
 * resultado de Vosk con la gramática de comandos → comando, su nombre u otra
 * cosa (que se vuelve a decodificar libre). La decisión es pura para probarla.
 */
object LiveHearing {

    sealed interface Verdict {
        data object Nothing : Verdict
        data object Name : Verdict
        data class Command(val live: LiveCommands.Live, val text: String) : Verdict

        /** Habló pero no es un comando de la lista: hay que mirar qué dijo con el vocabulario completo. */
        data object Other : Verdict
    }

    class Heard(val text: String, val minConfidence: Double)

    /** El texto y la confianza más baja de las palabras de un resultado de Vosk; null si no se entiende el JSON. */
    fun parse(json: String): Heard? {
        val obj = runCatching { Json.parseToJsonElement(json) }.getOrNull() as? JsonObject ?: return null
        val text = (obj["text"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        val conf = (obj["result"] as? JsonArray)
            ?.mapNotNull { ((it as? JsonObject)?.get("conf") as? JsonPrimitive)?.doubleOrNull }
            ?.minOrNull() ?: 1.0
        return Heard(text, conf)
    }

    /** El texto de una decodificación libre (sin gramática). */
    fun freeText(json: String): String = parse(json)?.text.orEmpty()

    /**
     * [nameWords]: las palabras del nombre del asistente, tal como las oye el
     * modelo. [minConfidence]: confianza mínima para hacer un comando sin pensarlo.
     */
    fun decide(
        json: String,
        nameWords: List<String>,
        minConfidence: Double,
        working: Boolean,
        agentName: String = "",
        numbersVisible: Boolean = false,
    ): Verdict {
        val heard = parse(json) ?: return Verdict.Nothing
        val words = heard.text.split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return Verdict.Nothing
        if (nameWords.isNotEmpty() && words.windowed(nameWords.size).any { it == nameWords }) return Verdict.Name
        if (words.all { it == UNKNOWN }) return Verdict.Other
        if (UNKNOWN in words || heard.minConfidence < minConfidence) return Verdict.Other
        val live = if (working) LiveCommands.parseWorking(heard.text, agentName) else LiveCommands.parse(heard.text, agentName, numbersVisible)
        return live?.let { Verdict.Command(it, heard.text) } ?: Verdict.Other
    }

    const val UNKNOWN = "[unk]"
}
