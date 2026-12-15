package com.controlxia.app.actions

/**
 * Decide cuándo la pantalla "se quedó quieta" después de una acción (un toque,
 * escribir, abrir una app), a partir de cuándo llegaron los avisos de cambio
 * que manda la accesibilidad. Reemplaza las pausas fijas (1,2 s después de
 * cada toque, haya cambiado algo o no): se espera lo que la app tarda de
 * verdad.
 *
 * - Si la app reaccionó (llegó algún aviso desde la acción), se espera a que
 *   pasen [quietMs] sin avisos nuevos.
 * - Si no reaccionó nada, se espera [idleMs] por si tarda en empezar (abrir una
 *   pantalla nueva puede demorar unos cientos de milisegundos) y se da por
 *   hecho que la acción no cambió nada.
 * - Si no hubo acción reciente ([acted] en false), solo se espera a que
 *   termine lo que ya estaba cambiando: con la pantalla quieta, ni un instante.
 * - Una pantalla que nunca para (un video, una animación) corta en [maxMs].
 *
 * Sin Android: se prueba en la PC con secuencias de avisos inventadas.
 */
class SettleDetector(
    /** Sin avisos nuevos por este rato = quieta. Más que el espaciado de los avisos (~100 ms). */
    private val quietMs: Long = 250,
    /** Sin ningún aviso después de una acción: se espera esto y se sigue. */
    private val idleMs: Long = 400,
    /** Tope: si no se quedó quieta, se sigue igual. */
    private val maxMs: Long = 2_500,
) {
    sealed interface Verdict {
        /** Quieta (o sin nada que esperar). */
        data object Settled : Verdict

        /** No se quedó quieta en [maxMs]: se sigue igual. */
        data object TimedOut : Verdict

        /** Volver a mirar en [ms] (antes si llega un aviso). */
        data class Wait(val ms: Long) : Verdict
    }

    private var startedAt = 0L
    private var acted = true
    private var lastEventAt = Long.MIN_VALUE

    /** Empieza a esperar en [now]; [acted]: acaba de hacerse una acción y se espera que la pantalla reaccione. */
    fun start(now: Long, acted: Boolean = true) {
        startedAt = now
        this.acted = acted
        lastEventAt = Long.MIN_VALUE
    }

    /** Llegó un aviso de cambio de pantalla en [at]. */
    fun onEvent(at: Long) {
        if (at > lastEventAt) lastEventAt = at
    }

    /** Si desde [start] llegó algún aviso (la app reaccionó). */
    val reacted: Boolean get() = lastEventAt >= startedAt

    fun verdict(now: Long): Verdict {
        val elapsed = now - startedAt
        if (elapsed >= maxMs) return Verdict.TimedOut
        val untilMax = maxMs - elapsed
        val wait = when {
            lastEventAt != Long.MIN_VALUE -> {
                // Con avisos (de la acción o de algo que ya estaba cambiando): hasta que haya calma.
                val quiet = now - lastEventAt
                if (quiet >= quietMs && (reacted || !acted || elapsed >= idleMs)) return Verdict.Settled
                maxOf(quietMs - quiet, if (reacted || !acted) 0 else idleMs - elapsed)
            }
            !acted -> return Verdict.Settled
            elapsed >= idleMs -> return Verdict.Settled
            else -> idleMs - elapsed
        }
        return Verdict.Wait(minOf(maxOf(wait, 1L), untilMax))
    }
}
