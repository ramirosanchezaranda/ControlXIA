package com.controlxia.app.service

/**
 * Distingue tus toques de los que hace Beto (sin Android). Cuando Beto toca,
 * la accesibilidad avisa "se tocó algo" igual que con tu dedo: durante
 * [windowMs] después de cada acción propia, los avisos no son tuyos.
 */
class TouchJudge(private val windowMs: Long = 1_500L) {
    private var ownUntil = Long.MIN_VALUE / 2

    @Volatile
    var userTouches = 0
        private set

    @Volatile
    var ownIgnored = 0
        private set

    /** Beto está por tocar o acaba de tocar. */
    fun own(now: Long) {
        ownUntil = maxOf(ownUntil, now + windowMs)
    }

    /** true si el aviso de toque de [now] es tuyo (y lo cuenta). */
    fun isUser(now: Long): Boolean {
        val user = now > ownUntil
        if (user) userTouches++ else ownIgnored++
        return user
    }
}

/** Dos pulsaciones seguidas en menos de [windowMs] (bajar el volumen dos veces para frenar). */
class DoublePress(private val windowMs: Long = 600L) {
    private var last = Long.MIN_VALUE / 2

    fun press(now: Long): Boolean {
        val hit = now - last < windowMs
        last = if (hit) Long.MIN_VALUE / 2 else now
        return hit
    }
}
