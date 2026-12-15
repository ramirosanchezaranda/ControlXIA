package com.controlxia.app.diagnostics

/** Cuentas del modo en vivo para el diagnóstico (sin Android). */
object LiveStats {
    @Volatile var sessions = 0
    @Volatile var instant = 0
    @Volatile var requests = 0
    @Volatile var touchPauses = 0
    @Volatile var corrections = 0
    @Volatile var userTouches = 0
    @Volatile var ownIgnored = 0
    @Volatile var openMs = 0L

    fun summary(): String =
        "En vivo: $sessions sesiones (${openMs / 60_000} min), $instant comandos al instante, $requests pedidos, " +
            "$corrections correcciones, $touchPauses pausas por tu toque · toques tuyos $userTouches, de Beto ignorados $ownIgnored"
}
