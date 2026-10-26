package com.controlxia.app.voice

import kotlin.math.sqrt

/**
 * Decide, bloque a bloque, si en el micrófono hay algo que valga la pena
 * reconocer. La escucha de la palabra de activación pasa casi todo el día en
 * silencio: con esta compuerta el reconocedor no trabaja mientras no hay
 * sonido (es lo que más batería gasta), y el micrófono sigue abierto.
 *
 * Mide el volumen de cada bloque contra el ruido de fondo, que va aprendiendo
 * solo (baja enseguida si el lugar se calma y sube despacio si aparece un
 * ruido constante). Se abre con un bloque claramente más fuerte que el fondo y
 * se cierra después de [hangChunks] bloques sin nada.
 *
 * Con la tele, música o una charla de fondo habría sonido casi todo el tiempo
 * y el reconocedor no pararía nunca. Si eso dura (~20 s, [crowded]), además
 * de superar el fondo un bloque tiene que ser más fuerte que el promedio de
 * los últimos segundos: la voz de quien le habla al teléfono, más cerca, sí lo
 * es; la tele del otro lado del cuarto, no. Cuando el lugar se calma vuelve
 * sola a lo de siempre. Sin Android: se prueba en la PC con audio real.
 */
class SpeechGate(
    /** Cuántas veces más fuerte que el fondo tiene que ser un bloque (2 ≈ +6 dB). */
    private val ratio: Double = 2.0,
    /** Por debajo de esto (RMS sobre 32768) siempre es silencio. */
    private val minLevel: Double = 60.0,
    /** Bloques en silencio antes de cerrar (con bloques de 100 ms, 1,2 s). */
    private val hangChunks: Int = 12,
) {
    /** Ruido de fondo aprendido (RMS); negativo hasta el primer bloque. */
    var floor: Double = -1.0
        private set

    /** Si la compuerta está abierta (hay que reconocer). */
    var open: Boolean = false
        private set

    /** Hay sonido casi todo el tiempo (tele, música, una charla): se pide algo más fuerte que el promedio. */
    var crowded: Boolean = false
        private set

    /** El volumen promedio de los últimos segundos (RMS). */
    private var mean = 0.0

    /** Qué parte del tiempo hubo sonido últimamente (0 a 1, ~20 s de memoria). */
    private var busy = 0.0

    private var quiet = 0

    /** Bloques desde el último sonido, sin la regla del promedio (para medir [busy]). */
    private var rawQuiet = Int.MAX_VALUE

    /** Mira un bloque nuevo de [n] muestras. true si hay que reconocerlo. */
    fun update(chunk: ShortArray, n: Int): Boolean {
        val level = rms(chunk, n)
        if (floor < 0) {
            floor = minOf(level, START_FLOOR)
            mean = floor
            return open
        }
        val sound = level > maxOf(floor * ratio, minLevel)
        rawQuiet = if (sound) 0 else rawQuiet.coerceAtMost(Int.MAX_VALUE - 1) + 1
        busy += ((if (rawQuiet < hangChunks) 1.0 else 0.0) - busy) / BUSY_CHUNKS
        crowded = busy > if (crowded) LEAVE_CROWDED else ENTER_CROWDED
        mean += (level - mean) * MEAN_RATE
        val loud = sound && (!crowded || level > mean * CROWDED_RATIO)
        floor = when {
            level < floor -> floor * 0.7 + level * 0.3 // se calmó: aprender rápido
            sound -> floor * 0.999 + level * 0.001 // voz: casi no cuenta
            else -> floor * 0.99 + level * 0.01 // ruido que sube despacio
        }
        if (loud) {
            open = true
            quiet = 0
        } else if (open && ++quiet >= hangChunks) {
            open = false
        }
        return open
    }

    companion object {
        /** El primer bloque puede ser voz: no se toma como fondo más de esto. */
        private const val START_FLOOR = 300.0

        /** Con bloques de 100 ms: [busy] recuerda ~20 s y el promedio ~5 s. */
        private const val BUSY_CHUNKS = 200.0
        private const val MEAN_RATE = 0.02

        /** Con sonido el 60 % del tiempo se considera "lleno"; vuelve a lo normal bajo el 30 %. */
        private const val ENTER_CROWDED = 0.6
        private const val LEAVE_CROWDED = 0.3

        /** Lleno: cuánto más fuerte que el promedio tiene que ser un bloque (~+4 dB). */
        private const val CROWDED_RATIO = 1.6

        fun rms(chunk: ShortArray, n: Int): Double {
            if (n <= 0) return 0.0
            var sum = 0.0
            for (i in 0 until n) {
                val v = chunk[i].toDouble()
                sum += v * v
            }
            return sqrt(sum / n)
        }
    }
}
