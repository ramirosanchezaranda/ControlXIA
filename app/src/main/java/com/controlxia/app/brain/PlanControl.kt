package com.controlxia.app.brain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first

/**
 * Pausar y seguir un pedido de varios pasos (modo en vivo): [PlanRunner] pasa
 * por [checkpoint] antes de cada paso y se queda esperando mientras está en pausa.
 */
class PlanControl {
    private val paused = MutableStateFlow(false)

    /** Hay un pedido de varios pasos en marcha. */
    @Volatile
    var active = false

    val isPaused: Boolean get() = paused.value

    /** Pide pausar (se frena antes del próximo paso). false si ya estaba en pausa. */
    fun pause(): Boolean = paused.compareAndSet(false, true)

    /** Sigue. false si no estaba en pausa. */
    fun resume(): Boolean = paused.compareAndSet(true, false)

    fun reset() {
        paused.value = false
    }

    /** Llamar entre pasos: vuelve enseguida, o cuando se retome si está en pausa. [onPaused] avisa que se frenó. */
    suspend fun checkpoint(onPaused: () -> Unit = {}) {
        if (!paused.value) return
        onPaused()
        paused.first { !it }
    }
}
