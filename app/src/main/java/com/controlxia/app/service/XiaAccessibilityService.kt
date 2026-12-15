package com.controlxia.app.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.controlxia.app.actions.ScreenCanvas
import com.controlxia.app.actions.ScreenNumbers
import com.controlxia.app.actions.ScreenSettle
import com.controlxia.app.diagnostics.AgentLog
import com.controlxia.app.diagnostics.LiveStats
import com.controlxia.app.permissions.A11yHealth

/**
 * Servicio de accesibilidad: le da al asistente "ojos y manos" dentro de las
 * otras apps (leer la pantalla, tocar, escribir, desplazar). No hace nada por
 * su cuenta: solo lo usan las herramientas de pantalla cuando el usuario pide
 * algo por voz (ver actions/ScreenControl).
 *
 * El usuario lo activa en Ajustes → Accesibilidad. En Android 13+, para apps
 * instaladas desde un archivo, antes hay que permitir los "ajustes
 * restringidos" desde la info de la app.
 */
class XiaAccessibilityService : AccessibilityService() {

    /** Ventanas que no son "la app de adelante": el teclado, la barra del sistema, la burbuja propia. */
    private var notApps: Set<String> = emptySet()

    private val handler = Handler(Looper.getMainLooper())

    /** Si los avisos de "cambió el contenido" están prendidos ahora (ver [watchContent]). */
    @Volatile
    private var contentOn = false

    /** La configuración del servicio antes de prender los avisos de contenido, para devolverla. */
    private var baseTimeoutMs = 200L

    /** Si el sistema no dejó prenderlos, no se vuelve a intentar antes de este momento (elapsedRealtime). */
    private var contentRetryAt = 0L

    private val contentOff = Runnable { setContent(false) }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        // Al conectar, el sistema aplica la configuración del XML: los avisos de contenido arrancan apagados.
        handler.removeCallbacks(contentOff)
        contentOn = false
        val keyboards = runCatching {
            getSystemService(InputMethodManager::class.java)?.enabledInputMethodList.orEmpty().map { it.packageName }
        }.getOrDefault(emptyList())
        notApps = setOf(packageName, "com.android.systemui") + keyboards
        A11yHealth.onConnected(this)
        AgentLog.add("ACCESIBILIDAD conectada")
    }

    /**
     * Con los números a la vista, se actualizan cuando cambia la pantalla.
     * Nada de acá puede tirar el servicio: si se cae, Android lo deja
     * "activado" pero sin andar hasta que se apague y se prenda a mano.
     */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        runCatching {
            noteUserActivity(event)
            // Qué app está adelante, sin tener que leer la pantalla (lo usa la cámara de los gestos).
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                val pkg = event.packageName?.toString()
                if (pkg != null && pkg != foregroundPackage && pkg !in notApps) {
                    foregroundPackage = pkg
                    foregroundListeners.forEach { listener -> runCatching { listener(pkg) } }
                }
            }
            if (event.packageName == packageName) return
            // La espera de pantalla (ScreenSettle) se entera de que algo cambió en otra app.
            ScreenSettle.onEvent()
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
                ScreenNumbers.onScreenChanged()
            }
        }.onFailure { AgentLog.add("ACCESIBILIDAD error con un evento: ${it.message}") }
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        runCatching { ScreenNumbers.hide() }
        runCatching { ScreenCanvas.clear() }
        handler.removeCallbacks(contentOff)
        disconnected()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        handler.removeCallbacks(contentOff)
        disconnected()
        super.onDestroy()
    }

    /**
     * Prende (o mantiene prendidos) los avisos de "cambió el contenido de la
     * ventana" y los pide más seguido (cada ~60 ms en vez de 200), por unos
     * segundos desde la última acción: es lo que usa [ScreenSettle] para saber
     * cuándo la pantalla se quedó quieta. Siempre prendidos gastarían batería
     * (las apps cambian su contenido todo el tiempo), por eso se apagan solos.
     * false si el sistema no deja cambiar la configuración: se esperan pausas fijas.
     */
    @Synchronized
    fun watchContent(): Boolean {
        handler.removeCallbacks(contentOff)
        handler.postDelayed(contentOff, CONTENT_WATCH_MS)
        if (!contentOn && android.os.SystemClock.elapsedRealtime() >= contentRetryAt) setContent(true)
        return contentOn
    }

    @Synchronized
    private fun setContent(on: Boolean) {
        if (on == contentOn) return
        runCatching {
            val info = serviceInfo ?: error("sin configuración")
            if (on) {
                baseTimeoutMs = info.notificationTimeout
                info.eventTypes = info.eventTypes or AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                info.notificationTimeout = WATCH_TIMEOUT_MS
            } else {
                info.eventTypes = info.eventTypes and AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED.inv()
                info.notificationTimeout = baseTimeoutMs
            }
            serviceInfo = info
            contentOn = on
        }.onFailure {
            contentOn = false
            if (on) contentRetryAt = android.os.SystemClock.elapsedRealtime() + RETRY_MS
            AgentLog.add("ACCESIBILIDAD no pude ${if (on) "prender" else "apagar"} los avisos de contenido: ${it.message}")
        }
    }

    /**
     * Tocaste, escribiste o deslizaste en otra app: estás usando el teléfono
     * (y tu mano puede estar frente a la cámara). Los deslizamientos que manda
     * el asistente no cuentan.
     */
    private fun noteUserActivity(event: AccessibilityEvent) {
        if (event.packageName == packageName) return
        val now = android.os.SystemClock.elapsedRealtime()
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED,
            AccessibilityEvent.TYPE_VIEW_LONG_CLICKED -> {
                lastUserActivityAt = now
                lastTouchAt = now
                // ¿Fuiste vos o fue Beto? (modo en vivo: tu toque pausa el pedido)
                if (touches.isUser(now)) {
                    LiveStats.userTouches = touches.userTouches
                    onUserTouch?.invoke()
                } else {
                    LiveStats.ownIgnored = touches.ownIgnored
                }
            }
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> lastUserActivityAt = now
            AccessibilityEvent.TYPE_VIEW_SCROLLED ->
                if (now - com.controlxia.app.actions.Gestures.lastDispatchAt > OWN_GESTURE_MS) lastUserActivityAt = now
        }
    }

    /** Con [on], las pulsaciones de volumen pasan por [onKeyEvent] (solo mientras dura el modo en vivo). */
    @Synchronized
    fun setKeyFilter(on: Boolean) {
        runCatching {
            val info = serviceInfo ?: return
            val flag = android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
            val wanted = if (on) info.flags or flag else info.flags and flag.inv()
            if (wanted != info.flags) {
                info.flags = wanted
                serviceInfo = info
            }
        }.onFailure { AgentLog.add("ACCESIBILIDAD no pude ${if (on) "prender" else "apagar"} el filtro de teclas: ${it.message}") }
    }

    /** Bajar el volumen dos veces seguidas (si el modo en vivo lo pidió). La tecla siempre sigue su camino. */
    override fun onKeyEvent(event: android.view.KeyEvent?): Boolean {
        val stop = onVolumeDoublePress
        if (stop != null && event != null && event.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN &&
            event.action == android.view.KeyEvent.ACTION_DOWN && event.repeatCount == 0
        ) {
            if (volumePress.press(android.os.SystemClock.elapsedRealtime())) runCatching { stop() }
        }
        return false
    }

    private val volumePress = DoublePress()

    private fun disconnected() {
        if (instance !== this) return
        instance = null
        A11yHealth.onDisconnected()
        AgentLog.add("ACCESIBILIDAD desconectada")
    }

    companion object {
        /** El servicio conectado, o null si el usuario no lo activó. */
        @Volatile
        var instance: XiaAccessibilityService? = null
            private set

        /** La app que está adelante (según el último cambio de ventana). */
        @Volatile
        var foregroundPackage: String? = null
            private set

        /** Cuándo tocaste, escribiste o deslizaste por última vez en otra app. */
        @Volatile
        var lastUserActivityAt = 0L
            private set

        /** Si estuviste usando el teléfono en los últimos [ms]. */
        fun userActiveWithin(ms: Long): Boolean = android.os.SystemClock.elapsedRealtime() - lastUserActivityAt < ms

        /** Cuándo tocaste un botón por última vez (en la pantalla de bloqueo, el PIN o una notificación). */
        @Volatile
        private var lastTouchAt = 0L

        /**
         * Si tocaste algo en los últimos [ms]. Con el teléfono bloqueado se usa
         * esto y no [userActiveWithin]: la pantalla de bloqueo cambia textos y se
         * desplaza sola (reloj, música, notificaciones) sin que la toques.
         */
        fun userTouchedWithin(ms: Long): Boolean = android.os.SystemClock.elapsedRealtime() - lastTouchAt < ms

        private const val OWN_GESTURE_MS = 1_500L

        /** Tus toques contra los de Beto (el modo en vivo se pausa con los tuyos). */
        val touches = TouchJudge()

        /** Beto está por tocar algo: el aviso de toque que llegue enseguida no es tuyo. */
        fun noteOwnAction() = touches.own(android.os.SystemClock.elapsedRealtime())

        /** Tocaste algo (no Beto). Lo conecta el modo en vivo; null = nadie escucha. */
        @Volatile
        var onUserTouch: (() -> Unit)? = null

        /** Bajaste el volumen dos veces seguidas. Lo conecta el modo en vivo. */
        @Volatile
        var onVolumeDoublePress: (() -> Unit)? = null

        /** Cuánto quedan prendidos los avisos de contenido desde la última acción. */
        private const val CONTENT_WATCH_MS = 8_000L

        /** Cada cuánto llegan esos avisos mientras están prendidos (el valor normal es 200 ms). */
        private const val WATCH_TIMEOUT_MS = 60L

        /** Después de un fallo al prenderlos, se espera esto antes de intentar de nuevo. */
        private const val RETRY_MS = 60_000L

        /** Quiénes quieren saber cuando cambia la app de adelante. */
        val foregroundListeners = java.util.concurrent.CopyOnWriteArraySet<(String) -> Unit>()

        /** true si está activado en los ajustes del sistema (aunque aún no conectó). */
        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            val me = ComponentName(context, XiaAccessibilityService::class.java)
            return enabled.split(':').any {
                ComponentName.unflattenFromString(it) == me
            }
        }
    }
}
