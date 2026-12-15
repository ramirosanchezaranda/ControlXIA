package com.controlxia.app.service

import com.controlxia.app.brain.DirectCommands
import com.controlxia.app.voice.FingerSpeed

/**
 * El estado del modo en vivo (sin Android, con el reloj como parámetro para
 * probarlo): si está abierto, cuándo se cierra por no usarlo, qué comando de
 * movimiento repetir con "otra vez" y cuándo un toque tuyo pausa el pedido.
 */
class LiveSession(private val idleMs: () -> Long) {

    @Volatile
    var isOpen = false
        private set

    private var lastUseAt = 0L
    private var lastResumeAt = Long.MIN_VALUE / 2
    private var lastMove: DirectCommands.Command? = null

    fun open(now: Long) {
        isOpen = true
        lastUseAt = now
        lastMove = null
        lastResumeAt = Long.MIN_VALUE / 2
    }

    fun close() {
        isOpen = false
        lastMove = null
    }

    /** Hablaste o tocaste algo: el reloj de inactividad arranca de nuevo. */
    fun touch(now: Long) {
        lastUseAt = now
    }

    /** Cuánto falta para que se cierre sola. */
    fun remainingMs(now: Long): Long = (lastUseAt + idleMs() - now).coerceAtLeast(0)

    fun expired(now: Long): Boolean = isOpen && remainingMs(now) == 0L

    /** Recuerda un comando de movimiento para "otra vez". */
    fun remember(command: DirectCommands.Command, repeatable: Boolean) {
        if (repeatable) lastMove = command
    }

    fun again(): DirectCommands.Command? = lastMove

    /** Se retomó un pedido: unos segundos de gracia para que tu toque de "seguir" no lo pause de nuevo. */
    fun noteResume(now: Long) {
        lastResumeAt = now
    }

    /** Si un toque tuyo debe pausar el pedido en curso. */
    fun shouldPauseForTouch(now: Long, working: Boolean, alreadyPaused: Boolean): Boolean =
        isOpen && working && !alreadyPaused && now - lastResumeAt > RESUME_GRACE_MS

    companion object {
        const val RESUME_GRACE_MS = 3_000L

        /** "Más rápido": un escalón hacia sin dedo; null si ya está al máximo. */
        fun faster(current: FingerSpeed): FingerSpeed? = when (current) {
            FingerSpeed.QUIET -> FingerSpeed.NORMAL
            FingerSpeed.NORMAL -> FingerSpeed.FAST
            FingerSpeed.FAST -> null
        }

        /** "Más despacio": un escalón hacia el dedo tranquilo; null si ya está al mínimo. */
        fun slower(current: FingerSpeed): FingerSpeed? = when (current) {
            FingerSpeed.FAST -> FingerSpeed.NORMAL
            FingerSpeed.NORMAL -> FingerSpeed.QUIET
            FingerSpeed.QUIET -> null
        }
    }
}
