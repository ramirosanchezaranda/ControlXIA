package com.controlxia.app.diagnostics

import android.os.SystemClock

/**
 * Cuánto trabajó lo que más batería gasta desde que arrancó la app: el
 * reconocedor del nombre (de todo el rato con el micrófono abierto, cuánto
 * tuvo que escuchar de verdad) y la cámara de las señas. Para el diagnóstico:
 * así se ve si la compuerta del micrófono y la cámara en reposo están ahorrando.
 */
object PowerStats {

    private val startedAt = SystemClock.elapsedRealtime()

    // Cada contador lo escribe un solo hilo (el del micrófono, el de la cámara o el principal).
    @Volatile
    private var micChunks = 0L

    @Volatile
    private var micWorking = 0L

    @Volatile
    private var micCrowded = 0L

    @Volatile
    private var cameraOnAt = 0L

    @Volatile
    private var cameraMs = 0L

    @Volatile
    private var frames = 0L

    /** Un bloque de 100 ms del micrófono; [working]: el reconocedor lo escuchó; [crowded]: con ruido de fondo constante. */
    fun micChunk(working: Boolean, crowded: Boolean) {
        micChunks++
        if (working) micWorking++
        if (crowded) micCrowded++
    }

    /** La cámara de las señas se prendió o se apagó. */
    fun camera(on: Boolean, now: Long = SystemClock.elapsedRealtime()) {
        if (on && cameraOnAt == 0L) {
            cameraOnAt = now
        } else if (!on && cameraOnAt != 0L) {
            cameraMs += now - cameraOnAt
            cameraOnAt = 0L
        }
    }

    /** Se analizó un cuadro de la cámara. */
    fun frame() {
        frames++
    }

    fun summary(now: Long = SystemClock.elapsedRealtime()): String {
        val micMs = micChunks * 100
        val working = if (micChunks > 0) micWorking * 100 / micChunks else 0
        val crowded = if (micChunks > 0) micCrowded * 100 / micChunks else 0
        val camera = cameraMs + if (cameraOnAt != 0L) now - cameraOnAt else 0L
        return "Consumo en ${duration(now - startedAt)}: micrófono abierto ${duration(micMs)}, " +
            "el reconocedor trabajó el $working % (con ruido de fondo constante el $crowded %) · " +
            "cámara prendida ${duration(camera)}, $frames cuadros analizados"
    }

    private fun duration(ms: Long): String {
        val minutes = ms / 60_000
        return if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min"
    }
}
