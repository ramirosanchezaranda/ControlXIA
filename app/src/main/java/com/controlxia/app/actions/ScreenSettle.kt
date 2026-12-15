package com.controlxia.app.actions

import com.controlxia.app.diagnostics.AgentLog
import com.controlxia.app.diagnostics.SpeedStats
import com.controlxia.app.service.XiaAccessibilityService
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Espera a que la pantalla de otra app "se quede quieta" después de tocar,
 * escribir, desplazar u abrir algo, en vez de dormir una pausa fija (1,2 s
 * después de cada toque, cambie algo o no). La decisión la toma [SettleDetector]
 * (sin Android, probada en la PC); acá solo se le pasan los avisos de la
 * accesibilidad y se mide cuánto se esperó ([SpeedStats]).
 *
 * Los avisos de "cambió el contenido" no vienen siempre prendidos (gastan
 * batería): el servicio los activa solo mientras hay acciones en curso
 * ([XiaAccessibilityService.watchContent]) y los apaga solo a los pocos
 * segundos. Si el servicio no está, si ColorOS no deja cambiar la
 * configuración o si pasan muchas acciones sin ningún aviso, se vuelve a la
 * pausa fija de antes: el peor caso es igual al de antes, nunca peor.
 */
object ScreenSettle {

    /** Sin avisos nuevos por este rato = quieta. Más que el espaciado de los avisos (~50-100 ms). */
    private const val QUIET_MS = 250L

    /** Después de una acción sin ningún aviso: se espera esto y se sigue. */
    private const val IDLE_MS = 400L

    /** Para esperar que cargue una lista (resultados de una búsqueda): más calma, porque llegan de a golpes. */
    private const val LOAD_QUIET_MS = 700L

    /** Si la acción fue hace menos que esto, la espera cuenta desde la acción y no desde ahora. */
    private const val ACTION_WINDOW_MS = 1_500L

    /** Separación mínima entre dos revisiones de la pantalla cuando se espera a que aparezca algo. */
    private const val MIN_GAP_MS = 80L

    /** Cuántas esperas seguidas sin ningún aviso hacen sospechar que ColorOS no los manda. */
    private const val SILENT_LIMIT = 8

    /** Cuánto se vuelve a las pausas fijas después de esa sospecha. */
    private const val UNRELIABLE_MS = 10 * 60_000L

    @Volatile
    private var lastEventAt = Long.MIN_VALUE

    @Volatile
    private var actionAt = Long.MIN_VALUE

    @Volatile
    private var unreliableUntil = 0L

    @Volatile
    private var silentRun = 0

    private val events = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private fun nowMs() = SpeedStats.nowMs()

    /** El servicio avisa: cambió algo en otra app (no en la nuestra). */
    fun onEvent() {
        lastEventAt = nowMs()
        silentRun = 0
        events.tryEmit(Unit)
    }

    /**
     * Se va a hacer una acción sobre la pantalla de otra app: llamar ANTES de
     * hacerla, así no se pierde el primer aviso. Los gestos con el aire (que
     * pasan seguido) no la llaman: no hace falta prender los avisos para eso.
     */
    fun acted() {
        actionAt = nowMs()
        SpeedStats.firstAction()
        prime()
    }

    /** Prende los avisos de contenido por unos segundos. false si no se pudo (sin servicio, o el sistema no lo deja). */
    fun prime(): Boolean = XiaAccessibilityService.instance?.watchContent() ?: false

    /** Para "Copiar diagnóstico". */
    fun status(): String = when {
        XiaAccessibilityService.instance == null -> "Espera de pantalla: sin accesibilidad conectada (pausas fijas)"
        nowMs() < unreliableUntil -> "Espera de pantalla: pausas fijas (no llegaron avisos de la pantalla)"
        else -> "Espera de pantalla: por avisos de la accesibilidad"
    }

    /**
     * Espera a que la pantalla se quede quieta después de una acción. Nunca
     * espera más que [fallbackMs] (la pausa fija de antes). Con [acted] en false
     * (no se hizo ninguna acción) solo espera si algo se está moviendo.
     */
    suspend fun await(fallbackMs: Long, acted: Boolean = true) {
        settle(fallbackMs, SettleDetector(QUIET_MS, IDLE_MS, maxOf(fallbackMs, MIN_MAX_MS)), acted)
    }

    /**
     * Como [await] pero para esperar que cargue una lista (los resultados de
     * una búsqueda): llegan de a golpes, así que pide más calma antes de dar
     * la pantalla por lista.
     */
    suspend fun awaitLoad(fallbackMs: Long) {
        settle(fallbackMs, SettleDetector(LOAD_QUIET_MS, LOAD_QUIET_MS, maxOf(fallbackMs, MIN_MAX_MS)), acted = true)
    }

    /**
     * Pausa entre dos revisiones de la pantalla, hasta [pollMs]: corta antes si
     * llega un aviso nuevo. [since] es el momento (de [SpeedStats.nowMs]) en que
     * empezó la revisión anterior: si ya llegó un aviso desde entonces, no se
     * espera a otro. Siempre deja [MIN_GAP_MS] entre revisiones.
     */
    suspend fun pause(pollMs: Long, since: Long) {
        prime()
        val start = nowMs()
        if (lastEventAt < since) withTimeoutOrNull(pollMs) { events.first() }
        val spent = nowMs() - start
        if (spent < MIN_GAP_MS) delay(minOf(MIN_GAP_MS - spent, pollMs))
    }

    /** El reloj, para quien llama a [pause]. */
    fun clock(): Long = nowMs()

    private suspend fun settle(fallbackMs: Long, detector: SettleDetector, acted: Boolean) {
        val begin = nowMs()
        if (!eventDriven(begin)) {
            delay(fallbackMs)
            SpeedStats.waited(nowMs() - begin, reachedMax = false, fixed = true)
            return
        }
        detector.start(if (acted && begin - actionAt in 0..ACTION_WINDOW_MS) actionAt else begin, acted)
        var reachedMax = false
        while (true) {
            val seen = lastEventAt
            if (seen != Long.MIN_VALUE) detector.onEvent(seen)
            val wait = when (val verdict = detector.verdict(nowMs())) {
                SettleDetector.Verdict.Settled -> break
                SettleDetector.Verdict.TimedOut -> {
                    reachedMax = true
                    break
                }
                is SettleDetector.Verdict.Wait -> verdict.ms
            }
            withTimeoutOrNull(wait) { events.first() }
        }
        SpeedStats.waited(nowMs() - begin, reachedMax, fixed = false)
        checkSilence(acted, detector.reacted)
    }

    /** Si hay con qué esperar por avisos: servicio conectado, avisos prendidos y sin sospechas de que no lleguen. */
    private fun eventDriven(now: Long): Boolean = now >= unreliableUntil && prime()

    /** Muchas acciones seguidas sin ningún aviso: ColorOS (u otra cosa) no los manda; pausas fijas por un rato. */
    private fun checkSilence(acted: Boolean, reacted: Boolean) {
        if (!acted || reacted) return
        if (++silentRun < SILENT_LIMIT) return
        silentRun = 0
        unreliableUntil = nowMs() + UNRELIABLE_MS
        AgentLog.add("ESPERA no llegan avisos de la pantalla ($SILENT_LIMIT acciones seguidas): pausas fijas por 10 min")
    }

    /** El tope de una espera nunca baja de esto, aunque la pausa fija de antes fuera más corta. */
    private const val MIN_MAX_MS = 400L
}
