package com.controlxia.app.service

/**
 * Lo que pausó un gesto (✊ frente a la cámara o tapar y soltar el sensor),
 * para que otro gesto lo pueda seguir sin que un gesto arranque música sola.
 * Lo comparten la cámara y el sensor: se puede pausar con uno y seguir con el
 * otro.
 */
object GesturePause {

    /** Un gesto sigue lo pausado solo dentro de estos minutos. */
    const val RESUME_WINDOW_MS = 10 * 60_000L

    @Volatile
    private var pausedAt = 0L

    /** Un gesto pausó lo que sonaba en [now] (ms desde el arranque). */
    fun paused(now: Long) {
        pausedAt = now
    }

    /** Si un gesto pausó algo en los últimos [within] ms. */
    fun resumable(now: Long, within: Long = RESUME_WINDOW_MS): Boolean = pausedAt > 0 && now - pausedAt < within

    /** Ya se siguió (o empezó otra cosa): el próximo gesto no "sigue" nada. */
    fun resumed() {
        pausedAt = 0L
    }
}
