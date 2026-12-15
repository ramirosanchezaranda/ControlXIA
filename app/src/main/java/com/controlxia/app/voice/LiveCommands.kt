package com.controlxia.app.voice

import com.controlxia.app.brain.DirectCommands
import com.controlxia.app.brain.StopWords
import java.text.Normalizer
import java.util.Locale

/**
 * La gramática del modo en vivo (sin Android): la lista cerrada de comandos
 * cortos que se dicen sin el nombre y se hacen al instante, sin internet
 * ("abajo", "atrás", "tocá cinco", "otra vez", "esperá", "seguí", "pará"…).
 *
 * Lo que no está en la lista no es un comando: si parece un pedido
 * ([looksLikeRequest]) pasa al camino normal, y mientras Beto trabaja, un
 * "no, buscá zapatillas negras" es una corrección ([correction]).
 * [PHRASES] es lo que se le da al reconocedor (Vosk) como gramática.
 */
object LiveCommands {

    sealed interface Live

    /** Un comando directo; [repeatable]: "otra vez" lo repite (desplazar). */
    data class Run(val command: DirectCommands.Command, val repeatable: Boolean = false) : Live
    data object Pause : Live
    data object Resume : Live
    data object Again : Live
    data object Faster : Live
    data object Slower : Live
    data object Stop : Live
    data object Exit : Live

    private val MOVE_PHRASES = mapOf(
        DirectCommands.Direction.UP to listOf("arriba", "para arriba", "hacia arriba", "subí"),
        DirectCommands.Direction.DOWN to listOf("abajo", "para abajo", "hacia abajo", "bajá"),
        DirectCommands.Direction.LEFT to listOf("izquierda", "a la izquierda", "para la izquierda"),
        DirectCommands.Direction.RIGHT to listOf("derecha", "a la derecha", "para la derecha"),
    )

    private val SESSION_PHRASES = mapOf<Live, List<String>>(
        Pause to listOf("pausa", "pausá", "esperá", "espera", "aguantá"),
        Resume to listOf("seguí", "continuá", "dale", "retomá", "reanudá"),
        Again to listOf("otra vez", "de nuevo", "más", "repetí"),
        Faster to listOf("más rápido", "rápido"),
        Slower to listOf("más despacio", "despacio", "más lento"),
        Exit to listOf(
            "salí", "salir", "salí del modo en vivo", "salir del modo en vivo", "terminá el modo en vivo",
            "chau", "nada más", "eso es todo",
        ),
    )

    /** Comandos que ya entiende [DirectCommands], aceptados tal cual. */
    private val DIRECT_PHRASES = listOf(
        "atrás", "volvé", "inicio", "recientes", "notificaciones",
        "mostrá los números", "ocultá los números",
        "subí el volumen", "bajá el volumen", "más volumen", "menos volumen",
    )

    private val TAP_VERBS = listOf("toca", "tocá", "apretá", "apreta")

    private val NUMBER_WORDS = listOf(
        "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez",
        "once", "doce", "trece", "catorce", "quince", "dieciséis", "diecisiete", "dieciocho", "diecinueve", "veinte",
    )

    private val STOP_PHRASES = StopWords.SPOKEN

    private fun norm(text: String) = DirectCommands.normalize(text)

    private val MOVES: Map<String, DirectCommands.Direction> =
        MOVE_PHRASES.flatMap { (d, l) -> l.map { norm(it) to d } }.toMap()

    private val SESSION: Map<String, Live> =
        SESSION_PHRASES.flatMap { (live, l) -> l.map { norm(it) to live } }.toMap()

    private val DIRECT: Set<String> = DIRECT_PHRASES.map { norm(it) }.toSet()

    private val TAP = Regex("(?:toca|apreta)(?: el)?(?: numero)? (\\d{1,3})")

    /** Todo lo que el reconocedor tiene que poder oír con el modo en vivo desocupado. */
    val PHRASES: List<String> = buildList {
        MOVE_PHRASES.values.forEach { addAll(it) }
        SESSION_PHRASES.values.forEach { addAll(it) }
        addAll(DIRECT_PHRASES)
        addAll(STOP_PHRASES)
        for (verb in TAP_VERBS) for (n in NUMBER_WORDS) {
            add("$verb $n")
            add("$verb el $n")
        }
    }.distinct()

    /** Lo que se oye mientras Beto trabaja: frenar, pausar y seguir. */
    val WORKING_PHRASES: List<String> =
        (SESSION_PHRASES.getValue(Pause) + SESSION_PHRASES.getValue(Resume) + STOP_PHRASES).distinct()

    /** El comando en vivo que es [text], o null si no está en la lista cerrada. */
    fun parse(text: String, agentName: String = "", numbersVisible: Boolean = false): Live? {
        val n = DirectCommands.normalize(text, agentName)
        if (n.isEmpty()) return null
        if (StopWords.isStop(n, agentName)) return Stop
        SESSION[n]?.let { return it }
        MOVES[n]?.let { return Run(DirectCommands.Scroll(it), repeatable = true) }
        TAP.matchEntire(n)?.let { return Run(DirectCommands.TapNumber(it.groupValues[1].toInt())) }
        if (n in DIRECT) return DirectCommands.parse(n, agentName, numbersVisible)?.let { Run(it) }
        if (numbersVisible) Regex("\\d{1,3}").matchEntire(n)?.let { return Run(DirectCommands.TapNumber(n.toInt())) }
        return null
    }

    /** Los comandos que sirven mientras Beto trabaja. */
    fun parseWorking(text: String, agentName: String = ""): Live? =
        parse(text, agentName)?.takeIf { it === Pause || it === Resume || it === Stop }

    private val REQUEST_VERBS = setOf(
        "abri", "abrir", "abre", "entra", "busca", "buscar", "manda", "mandale", "escribi", "escribile",
        "llama", "llamame", "pone", "poneme", "saca", "sacame", "anda", "ordena", "guarda", "anota",
        "mostra", "mostrame", "decile", "contesta", "responde", "activa", "prende", "apaga", "desactiva",
        "graba", "mantene", "compra", "cerra", "lee", "leeme", "envia", "enviale",
    )

    /** Si lo que se oyó (sin nombre) parece un pedido y no una charla de fondo. */
    fun looksLikeRequest(text: String, agentName: String = ""): Boolean {
        val words = DirectCommands.normalize(text, agentName).split(' ').filter { it.isNotEmpty() }
        return words.size >= 2 && words.first() in REQUEST_VERBS
    }

    private val SOFTENERS = setOf("mejor", "perdon", "perdona", "digo", "eh", "este")

    /**
     * "No, buscá zapatillas negras" → "buscá zapatillas negras": una corrección
     * dicha mientras Beto trabaja. null si no empieza con "no" / "mejor".
     */
    fun correction(text: String): String? {
        val original = text.trim().split(Regex("\\s+"))
        val words = original.map { plain(it) }
        val first = words.firstOrNull() ?: return null
        if (first != "no" && first != "mejor") return null
        val skip = words.indexOfFirst { it.isNotEmpty() && it != "no" && it !in SOFTENERS }
        if (skip < 0) return null
        val rest = original.drop(skip).joinToString(" ").trim()
        return rest.takeIf { it.split(Regex("\\s+")).size >= 2 }
    }

    private fun plain(text: String): String =
        Normalizer.normalize(text.lowercase(Locale("es")), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^a-zñ]"), "")

    /**
     * De [phrases], las que el modelo de voz puede reconocer: cada palabra tal
     * cual o, si el modelo no la tiene, sin tilde ("tocá" → "toca").
     */
    fun usable(phrases: List<String>, hasWord: (String) -> Boolean): List<String> =
        phrases.mapNotNull { phrase ->
            val words = phrase.split(' ').filter { it.isNotEmpty() }.map { w ->
                when {
                    hasWord(w) -> w
                    hasWord(unaccent(w)) -> unaccent(w)
                    else -> return@mapNotNull null
                }
            }
            words.joinToString(" ")
        }.distinct()

    private fun unaccent(word: String): String =
        Normalizer.normalize(word, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
}
