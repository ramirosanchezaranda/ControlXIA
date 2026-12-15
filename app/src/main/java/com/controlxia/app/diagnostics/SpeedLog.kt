package com.controlxia.app.diagnostics

/**
 * Cuánto tarda cada pedido y cada paso, y cuánto de ese tiempo es esperar a
 * que la pantalla se quede quieta. Sin Android y con el reloj en cada llamada,
 * así se prueba en la PC; lo usa [SpeedStats], que le pone el reloj del teléfono.
 *
 * Un pedido tiene pasos (el planificador de varios pasos), y cada paso, esperas.
 * El resumen sale en "Copiar diagnóstico":
 * «último pedido «abrí WhatsApp y…»: 3 pasos en 3,1 s (primera acción a los
 * 0,2 s; espera promedio por paso 0,4 s; lo más lento: «buscar zapatillas», 1,8 s)».
 */
class SpeedLog {

    class Step(val label: String, val ms: Long, val waitedMs: Long)

    private class Request(val command: String, val startedAt: Long) {
        var firstActionAt = -1L
        var endedAt = -1L
        var stepWaited = 0L
        val steps = mutableListOf<Step>()
    }

    private var current: Request? = null
    private var last: Request? = null

    // Esperas de pantalla de todo el tiempo desde que arrancó la app.
    private var waits = 0
    private var waitedTotal = 0L
    private var waitsAtMax = 0
    private var waitsFixed = 0

    /** Llega un pedido nuevo en [now]. */
    @Synchronized
    fun begin(command: String, now: Long) {
        current = Request(command.trim(), now)
    }

    /** Primera vez que se toca la pantalla en este pedido. */
    @Synchronized
    fun firstAction(now: Long) {
        current?.let { if (it.firstActionAt < 0) it.firstActionAt = now }
    }

    /**
     * Una espera de pantalla de [ms]: [reachedMax] si cortó por el tope sin
     * quedarse quieta, [fixed] si fue una pausa fija (no llegaron avisos).
     */
    @Synchronized
    fun waited(ms: Long, reachedMax: Boolean, fixed: Boolean) {
        waits++
        waitedTotal += ms
        if (reachedMax) waitsAtMax++
        if (fixed) waitsFixed++
        current?.let { it.stepWaited += ms }
    }

    /** Terminó un paso que empezó en [startedAt] y terminó en [now]. Devuelve la línea para el registro. */
    @Synchronized
    fun step(label: String, startedAt: Long, now: Long): String? {
        val request = current ?: return null
        val step = Step(label, now - startedAt, request.stepWaited)
        request.stepWaited = 0
        if (request.steps.size < MAX_STEPS) request.steps += step
        return "VELOCIDAD paso ${request.steps.size} «${label.take(40)}» ${seconds(step.ms)} (espera ${seconds(step.waitedMs)})"
    }

    /** Terminó el pedido en [now]. Devuelve la línea para el registro, o null si no había pedido. */
    @Synchronized
    fun end(now: Long): String? {
        val request = current ?: return null
        current = null
        request.endedAt = now
        last = request
        return "VELOCIDAD pedido: " + describe(request)
    }

    /** El resumen para "Copiar diagnóstico". */
    @Synchronized
    fun summary(): String {
        val request = last
        val head = if (request == null) "todavía no hubo pedidos" else "último pedido " + describe(request)
        val waitsText = if (waits == 0) {
            "sin esperas de pantalla todavía"
        } else {
            "$waits esperas de pantalla, promedio ${seconds(waitedTotal / waits)}" +
                (if (waitsAtMax > 0) ", $waitsAtMax llegaron al tope" else "") +
                (if (waitsFixed > 0) ", $waitsFixed fueron pausas fijas (sin avisos de la pantalla)" else "")
        }
        return "Velocidad: $head · $waitsText"
    }

    private fun describe(request: Request): String {
        val total = request.endedAt - request.startedAt
        val command = request.command.take(40) + if (request.command.length > 40) "…" else ""
        val steps = request.steps
        val parts = buildList {
            if (request.firstActionAt >= 0) add("primera acción a los ${seconds(request.firstActionAt - request.startedAt)}")
            if (steps.isNotEmpty()) {
                add("espera promedio por paso ${seconds(steps.sumOf { it.waitedMs } / steps.size)}")
                steps.maxByOrNull { it.ms }?.takeIf { steps.size > 1 }?.let { add("lo más lento: «${it.label.take(40)}», ${seconds(it.ms)}") }
            }
        }
        val count = when (steps.size) {
            0 -> "sin pasos"
            1 -> "1 paso"
            else -> "${steps.size} pasos"
        }
        return "«$command»: $count en ${seconds(total)}" + if (parts.isEmpty()) "" else " (${parts.joinToString("; ")})"
    }

    private companion object {
        const val MAX_STEPS = 20

        /** 3140 ms → "3,1 s". */
        fun seconds(ms: Long): String {
            val tenths = (ms.coerceAtLeast(0) + 50) / 100
            return "${tenths / 10},${tenths % 10} s"
        }
    }
}
