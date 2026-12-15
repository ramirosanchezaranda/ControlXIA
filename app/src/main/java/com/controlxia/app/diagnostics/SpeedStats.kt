package com.controlxia.app.diagnostics

/**
 * El [SpeedLog] del teléfono, con su reloj y el registro. Lo llaman el
 * procesador de pedidos (principio y fin), el planificador de pasos (cada
 * paso) y la espera de pantalla ([com.controlxia.app.actions.ScreenSettle]).
 */
object SpeedStats {

    private val log = SpeedLog()

    fun nowMs(): Long = System.nanoTime() / 1_000_000

    fun begin(command: String) = log.begin(command, nowMs())

    fun firstAction() = log.firstAction(nowMs())

    fun waited(ms: Long, reachedMax: Boolean = false, fixed: Boolean = false) = log.waited(ms, reachedMax, fixed)

    /** Termina un paso que empezó en [startedAt] (de [nowMs]). */
    fun step(label: String, startedAt: Long) {
        log.step(label, startedAt, nowMs())?.let { AgentLog.add(it) }
    }

    fun end() {
        log.end(nowMs())?.let { AgentLog.add(it) }
    }

    fun summary(): String = log.summary()
}
