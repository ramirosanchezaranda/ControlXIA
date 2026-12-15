package com.controlxia.app.actions

import android.accessibilityservice.AccessibilityService
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.controlxia.app.diagnostics.AgentLog
import com.controlxia.app.service.XiaAccessibilityService
import com.controlxia.app.ui.theme.ThemeSettings
import com.controlxia.app.ui.theme.auraColors
import com.controlxia.app.voice.FingerSpeed
import com.controlxia.app.voice.WakeWordSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.hypot
import kotlin.math.sin

/**
 * El lienzo de Beto: una capa encima de todo donde se ve qué está haciendo.
 *
 * - **El dedo** (un puntero de mouse con el nombre de Beto): antes de tocar
 *   algo se desliza hasta el botón, un anillo se achica y recién ahí toca.
 *   Así se ve qué hace y se puede frenar ("pará").
 * - **Resaltar** lo que va a tocar, con un cartelito.
 * - **La lista de pasos** de un pedido largo, que se va tildando.
 * - **Subtítulos**: lo que Beto dice, escrito abajo.
 *
 * Es una sola ventana del servicio de accesibilidad (como [ScreenNumbers]),
 * que no se puede tocar ni toma el foco: nada de acá intercepta toques. Se
 * agrega cuando hay algo para mostrar y se saca sola cuando no queda nada.
 * Dónde va cada cosa lo decide [CanvasLayout] (sin Android, con pruebas).
 */
object ScreenCanvas {

    private val main = Handler(Looper.getMainLooper())

    /** Solo se toca desde el hilo principal. */
    private var view: CanvasView? = null

    @Volatile
    private var hiddenForShot = false

    private class Config(val speed: FingerSpeed, val steps: Boolean, val captions: Boolean, val name: String)

    @Volatile
    private var config: Config? = null

    @Volatile
    private var configAt = 0L

    /** Los ajustes, leídos como mucho cada 2 s (se cambian desde la pantalla de ajustes). */
    private fun config(context: Context): Config {
        val now = SystemClock.elapsedRealtime()
        config?.takeIf { now - configAt < CONFIG_TTL_MS }?.let { return it }
        val settings = WakeWordSettings(context)
        return Config(settings.fingerSpeed, settings.showSteps, settings.writtenReplies, settings.agentName)
            .also {
                config = it
                configAt = now
            }
    }

    /** Que la próxima lectura vea los ajustes nuevos. */
    fun reloadSettings() {
        configAt = 0L
    }

    // ---- El dedo ----

    /**
     * Muestra el dedo yendo hasta [node] y "apretando", y vuelve cuando llegó:
     * recién ahí se toca de verdad. No hace nada con la velocidad «sin dedo».
     */
    suspend fun pointAt(service: AccessibilityService, node: AccessibilityNodeInfo) {
        val bounds = Rect().also { node.getBoundsInScreen(it) }
        if (!bounds.isEmpty) pointAt(service, bounds)
    }

    suspend fun pointAt(
        service: AccessibilityService,
        target: Rect,
        click: Boolean = true,
        label: String? = null,
        force: Boolean = false,
    ) {
        val settings = config(service)
        val speed = if (force && !settings.speed.animated) FingerSpeed.NORMAL else settings.speed
        if (!speed.animated || hiddenForShot) return
        // Con tope: pase lo que pase con la animación, el toque no se queda esperando.
        withTimeoutOrNull(speed.travelMs + speed.ringMs + 700L) {
            withContext(Dispatchers.Main) {
                val canvas = ensure(service) ?: return@withContext
                suspendCancellableCoroutine<Unit> { cont ->
                    canvas.point(target, speed, click, settings.name, label) { if (cont.isActive) cont.resume(Unit) }
                    cont.invokeOnCancellation { main.post { canvas.stopMotion(callArrive = false) } }
                }
                scheduleCleanup()
            }
        }
    }

    // ---- Lista de pasos ----

    /**
     * Muestra la lista de pasos con el paso [current] en marcha (los anteriores,
     * tildados). Se queda [holdMs] sin cambios y se va sola. [failed]: ese paso
     * no salió. Con [current] igual a la cantidad de pasos, todos están listos.
     */
    fun checklist(titles: List<String>, current: Int, failed: Boolean = false, holdMs: Long = CHECKLIST_HOLD_MS) {
        if (titles.isEmpty()) return
        main.post {
            val service = XiaAccessibilityService.instance ?: return@post
            if (!config(service).steps || hiddenForShot) return@post
            val canvas = ensure(service) ?: return@post
            canvas.setChecklist(titles.take(MAX_STEPS_SHOWN), current, failed, SystemClock.uptimeMillis() + holdMs)
            scheduleCleanup()
        }
    }

    /** Terminó el pedido: la lista queda un momento (todo tildado, o con el paso que falló) y se va. */
    fun checklistEnd(titles: List<String>, failedAt: Int? = null) {
        if (failedAt != null) checklist(titles, failedAt, failed = true, holdMs = 4_000L)
        else checklist(titles, titles.size, holdMs = 2_200L)
    }

    // ---- Subtítulos ----

    /** Escribe [text] abajo, lo que se tarda en leer. Solo con "Respuestas escritas en pantalla" (o [force]). */
    fun caption(text: String, force: Boolean = false) {
        if (text.isBlank()) return
        main.post {
            val service = XiaAccessibilityService.instance ?: return@post
            if ((!force && !config(service).captions) || hiddenForShot) return@post
            val canvas = ensure(service) ?: return@post
            canvas.setCaption(text, SystemClock.uptimeMillis() + CanvasLayout.captionMs(text))
            scheduleCleanup()
        }
    }

    // ---- Capturas y limpieza ----

    /** Esconde (o vuelve a mostrar) todo el lienzo, para que no salga en una captura. */
    fun hideForShot(hide: Boolean) {
        hiddenForShot = hide
        main.post { view?.visibility = if (hide) View.INVISIBLE else View.VISIBLE }
    }

    /** Hace [block] con el lienzo escondido. */
    suspend fun <T> withoutCanvas(block: suspend () -> T): T {
        hideForShot(true)
        try {
            delay(HIDE_SETTLE_MS)
            return block()
        } finally {
            hideForShot(false)
        }
    }

    /** Vuelve a mostrar el lienzo dentro de [ms] (después de una captura del sistema, que se saca sola). */
    fun showAgainAfter(ms: Long) {
        main.postDelayed({ hideForShot(false) }, ms)
    }

    /** Saca todo lo que haya en pantalla. */
    fun clear() {
        main.post { removeView() }
    }

    /** Una muestra de cómo se ve: el dedo yendo a tres lugares con la lista de pasos. false si no hay control de apps. */
    suspend fun demo(): Boolean {
        val service = XiaAccessibilityService.instance ?: return false
        val metrics = service.resources.displayMetrics
        val w = metrics.widthPixels
        val h = metrics.heightPixels
        val dp = metrics.density
        val steps = listOf("Abrir Mercado Libre", "Buscar «zapatillas»", "Ordenar por precio")
        val spots = listOf(0.28f to 0.30f, 0.66f to 0.48f, 0.40f to 0.68f)
        spots.forEachIndexed { index, (x, y) ->
            checklist(steps, index, holdMs = 6_000L)
            val half = Rect((w * x - 70 * dp).toInt(), (h * y - 26 * dp).toInt(), (w * x + 70 * dp).toInt(), (h * y + 26 * dp).toInt())
            pointAt(service, half, click = true, label = "Acá toco", force = true)
            delay(380)
        }
        checklistEnd(steps)
        return true
    }

    // ---- La ventana ----

    private fun ensure(service: AccessibilityService): CanvasView? {
        view?.let { existing ->
            existing.imeBox = imeBounds(service)
            return existing
        }
        val canvas = CanvasView(service)
        @Suppress("DEPRECATION")
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
        return runCatching {
            (service.getSystemService(Context.WINDOW_SERVICE) as WindowManager).addView(canvas, params)
            canvas.imeBox = imeBounds(service)
            view = canvas
            canvas
        }.onFailure { AgentLog.add("LIENZO no pude dibujarlo: ${it.message}") }.getOrNull()
    }

    /** Dónde está el teclado (para no taparlo con carteles), o null. */
    private fun imeBounds(service: AccessibilityService): CanvasLayout.Box? = runCatching {
        service.windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }?.let { window ->
            val r = Rect().also { window.getBoundsInScreen(it) }
            if (r.isEmpty) null else CanvasLayout.Box(r.left.toFloat(), r.top.toFloat(), r.right.toFloat(), r.bottom.toFloat())
        }
    }.getOrNull()

    private val cleanup = Runnable { cleanupNow() }

    /** Vuelve a mirar cuándo se vence lo que está a la vista. */
    private fun scheduleCleanup() {
        main.removeCallbacks(cleanup)
        val canvas = view ?: return
        main.postDelayed(cleanup, canvas.nextExpiryIn(SystemClock.uptimeMillis()))
    }

    private fun cleanupNow() {
        val canvas = view ?: return
        canvas.expire(SystemClock.uptimeMillis())
        if (canvas.isEmpty()) removeView() else scheduleCleanup()
    }

    private fun removeView() {
        main.removeCallbacks(cleanup)
        val canvas = view ?: return
        view = null
        canvas.stopMotion(callArrive = true)
        runCatching { (canvas.context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.removeView(canvas) }
    }

    private const val CONFIG_TTL_MS = 2_000L
    private const val CHECKLIST_HOLD_MS = 45_000L
    private const val MAX_STEPS_SHOWN = 8
    private const val HIDE_SETTLE_MS = 80L

    /** Todo lo que se dibuja. Se usa desde el hilo principal. */
    @SuppressLint("ViewConstructor")
    private class CanvasView(context: Context) : View(context) {

        private val density = context.resources.displayMetrics.density
        private val screenW = context.resources.displayMetrics.widthPixels.toFloat()
        private val screenH = context.resources.displayMetrics.heightPixels.toFloat()
        private val diagonal = hypot(screenW, screenH)
        private val origin = IntArray(2)

        private val accent = runCatching { auraColors(ThemeSettings.state.value.palette, dark = true).blue.toArgb() }
            .getOrDefault(Color.parseColor("#4A8BC8"))

        // El dedo
        private var cursor: PointF? = null
        private var cursorBornAt = 0L
        var cursorUntil = 0L
        private var tag = "Beto"
        private var ringRadius = 0f
        private var ringAlpha = 0f
        private var rippleRadius = 0f
        private var rippleAlpha = 0f
        private var motion: Animator? = null
        private var pendingArrive: (() -> Unit)? = null

        // Resaltado
        private var highlight: CanvasLayout.Box? = null
        private var highlightLabel: String? = null
        private var highlightUntil = 0L

        // Lista de pasos
        private var steps: List<String> = emptyList()
        private var current = 0
        private var failed = false
        private var stepsUntil = 0L

        // Subtítulo
        private var caption: String? = null
        private var captionUntil = 0L

        var imeBox: CanvasLayout.Box? = null

        init {
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }

        private fun dp(value: Float) = value * density

        private val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F21C1D26") }
        private val cardEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#33FFFFFF")
            style = Paint.Style.STROKE
            strokeWidth = dp(1f)
        }
        private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = dp(14f)
        }
        private val whiteBold = Paint(white).apply {
            isFakeBoldText = true
            textSize = dp(12f)
        }
        private val strong = Paint(white).apply { isFakeBoldText = true }
        private val muted = Paint(white).apply { color = Color.parseColor("#B8B8C4") }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val arrowPath = Path()
        private val rect = RectF()

        // ---- Qué se muestra ----

        fun point(target: Rect, speed: FingerSpeed, click: Boolean, name: String, label: String?, onArrive: () -> Unit) {
            stopMotion(callArrive = true)
            tag = name
            val now = SystemClock.uptimeMillis()
            val to = PointF(target.exactCenterX(), target.exactCenterY())
            val from = cursor ?: PointF(screenW * 0.82f, screenH * 0.9f).also {
                cursor = it
                cursorBornAt = now
            }
            val start = PointF(from.x, from.y)
            val ms = CanvasLayout.travelMs(hypot(to.x - start.x, to.y - start.y), diagonal, speed.travelMs).coerceAtLeast(1L)
            highlight = CanvasLayout.Box(target.left.toFloat(), target.top.toFloat(), target.right.toFloat(), target.bottom.toFloat())
            highlightLabel = label
            highlightUntil = now + ms + speed.ringMs + HIGHLIGHT_AFTER_MS
            cursorUntil = now + ms + speed.ringMs + CURSOR_AFTER_MS
            pendingArrive = onArrive
            ringAlpha = 0f
            rippleAlpha = 0f

            motion = animate(ms, onUpdate = { fraction ->
                val e = CanvasLayout.easeInOut(fraction)
                cursor = PointF(start.x + (to.x - start.x) * e, start.y + (to.y - start.y) * e)
            }) {
                cursor = to
                if (click) pressRing(speed) else arrived()
            }
        }

        /** El anillo que se achica sobre el botón: ahí se aprieta. */
        private fun pressRing(speed: FingerSpeed) {
            motion = animate(speed.ringMs, onUpdate = { fraction ->
                ringRadius = dp(RING_FROM_DP) + (dp(RING_TO_DP) - dp(RING_FROM_DP)) * fraction
                ringAlpha = 0.25f + 0.75f * fraction
            }) {
                ringAlpha = 0f
                arrived()
                // La onda que sale al tocar sigue sola, sin hacer esperar a nadie.
                motion = animate(RIPPLE_MS, onUpdate = { fraction ->
                    rippleRadius = dp(RING_TO_DP) + dp(RIPPLE_GROW_DP) * fraction
                    rippleAlpha = 0.7f * (1f - fraction)
                }) { rippleAlpha = 0f }
            }
        }

        private fun arrived() {
            val callback = pendingArrive
            pendingArrive = null
            callback?.invoke()
        }

        /** Frena lo que se esté moviendo. [callArrive]: avisar igual a quien esperaba que llegue. */
        fun stopMotion(callArrive: Boolean) {
            motion?.cancel()
            motion = null
            ringAlpha = 0f
            rippleAlpha = 0f
            if (callArrive) arrived() else pendingArrive = null
        }

        fun setChecklist(titles: List<String>, current: Int, failed: Boolean, until: Long) {
            steps = titles
            this.current = current
            this.failed = failed
            stepsUntil = until
            invalidate()
        }

        fun setCaption(text: String, until: Long) {
            caption = text
            captionUntil = until
            invalidate()
        }

        // ---- Vencimientos ----

        fun expire(now: Long) {
            if (cursorUntil in 1..now) {
                cursor = null
                cursorUntil = 0
            }
            if (highlightUntil in 1..now) {
                highlight = null
                highlightLabel = null
                highlightUntil = 0
            }
            if (stepsUntil in 1..now) {
                steps = emptyList()
                stepsUntil = 0
            }
            if (captionUntil in 1..now) {
                caption = null
                captionUntil = 0
            }
            invalidate()
        }

        fun isEmpty() = cursor == null && highlight == null && steps.isEmpty() && caption == null

        /** En cuántos ms se vence lo próximo (con un mínimo, para no girar en vacío). */
        fun nextExpiryIn(now: Long): Long {
            val next = listOf(cursorUntil, highlightUntil, stepsUntil, captionUntil).filter { it > 0 }.minOrNull() ?: return 100L
            return (next - now).coerceAtLeast(60L)
        }

        private fun animate(durationMs: Long, onUpdate: (Float) -> Unit, onDone: () -> Unit): Animator =
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = durationMs.coerceAtLeast(1L)
                interpolator = null
                addUpdateListener {
                    onUpdate(it.animatedFraction)
                    invalidate()
                }
                addListener(object : AnimatorListenerAdapter() {
                    private var cancelled = false
                    override fun onAnimationCancel(animation: Animator) {
                        cancelled = true
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        if (!cancelled) {
                            onDone()
                            invalidate()
                        }
                    }
                })
                start()
            }

        // ---- Dibujo ----

        override fun onDraw(canvas: Canvas) {
            // Las coordenadas son de pantalla; la ventana puede no empezar en 0,0.
            getLocationOnScreen(origin)
            canvas.translate(-origin[0].toFloat(), -origin[1].toFloat())
            val area = usableArea()
            val now = SystemClock.uptimeMillis()

            highlight?.let { drawHighlight(canvas, it, area) }
            if (steps.isNotEmpty()) drawChecklist(canvas, area, now)
            caption?.let { drawCaption(canvas, it, area) }
            drawRing(canvas)
            cursor?.let { drawCursor(canvas, it, now) }
        }

        /** La pantalla sin las barras del sistema. */
        private fun usableArea(): CanvasLayout.Box {
            val insets = ViewCompat.getRootWindowInsets(this)?.getInsets(WindowInsetsCompat.Type.systemBars())
            val top = insets?.top?.takeIf { it > 0 }?.toFloat() ?: systemDimen("status_bar_height")
            // Sin datos de la ventana: la barra de gestos es más fina que la de tres botones, se toma la mitad.
            val bottom = insets?.bottom?.takeIf { it > 0 }?.toFloat() ?: systemDimen("navigation_bar_height") / 2f
            return CanvasLayout.Box(origin[0].toFloat(), origin[1].toFloat() + top, origin[0] + width.toFloat(), origin[1] + height - bottom)
        }

        private fun systemDimen(name: String): Float {
            val id = resources.getIdentifier(name, "dimen", "android")
            return if (id > 0) resources.getDimensionPixelSize(id).toFloat() else 0f
        }

        private fun drawHighlight(canvas: Canvas, box: CanvasLayout.Box, area: CanvasLayout.Box) {
            val pad = dp(4f)
            rect.set(box.left - pad, box.top - pad, box.right + pad, box.bottom + pad)
            fill.color = withAlpha(accent, 0x22)
            canvas.drawRoundRect(rect, dp(10f), dp(10f), fill)
            line.color = accent
            line.strokeWidth = dp(3f)
            canvas.drawRoundRect(rect, dp(10f), dp(10f), line)
            val label = highlightLabel ?: return
            val maxText = minOf(area.width * 0.6f, dp(260f)) - dp(20f)
            val lines = CanvasLayout.wrap(label, maxText, 3) { white.measureText(it) }
            if (lines.isEmpty()) return
            val textW = lines.maxOf { white.measureText(it) }
            val rowH = white.fontSpacing
            val w = textW + dp(20f)
            val h = rowH * lines.size + dp(16f)
            val callout = CanvasLayout.placeCallout(box, w, h, area, gap = dp(14f), avoid = listOfNotNull(imeBox))
            if (callout.arrow) {
                val from = PointF(callout.box.centerX, callout.box.centerY)
                drawArrow(canvas, from, PointF(box.centerX, box.centerY))
            }
            rect.set(callout.box.left, callout.box.top, callout.box.right, callout.box.bottom)
            canvas.drawRoundRect(rect, dp(10f), dp(10f), card)
            line.color = accent
            line.strokeWidth = dp(1.5f)
            canvas.drawRoundRect(rect, dp(10f), dp(10f), line)
            lines.forEachIndexed { i, text ->
                canvas.drawText(text, rect.left + dp(10f), rect.top + dp(8f) + rowH * i - white.ascent(), white)
            }
        }

        /** Una flecha de [from] hacia [to], que termina antes de llegar para no tapar el botón. */
        private fun drawArrow(canvas: Canvas, from: PointF, to: PointF) {
            val dx = to.x - from.x
            val dy = to.y - from.y
            val length = hypot(dx, dy)
            if (length < dp(30f)) return
            val ux = dx / length
            val uy = dy / length
            val tipX = to.x - ux * dp(20f)
            val tipY = to.y - uy * dp(20f)
            line.color = accent
            line.strokeWidth = dp(2.5f)
            canvas.drawLine(from.x, from.y, tipX, tipY, line)
            val head = dp(9f)
            arrowPath.reset()
            arrowPath.moveTo(tipX, tipY)
            arrowPath.lineTo(tipX - ux * head - uy * head * 0.6f, tipY - uy * head + ux * head * 0.6f)
            arrowPath.lineTo(tipX - ux * head + uy * head * 0.6f, tipY - uy * head - ux * head * 0.6f)
            arrowPath.close()
            fill.color = accent
            canvas.drawPath(arrowPath, fill)
        }

        private fun drawChecklist(canvas: Canvas, area: CanvasLayout.Box, now: Long) {
            val pad = dp(12f)
            val rowH = dp(28f)
            val icon = dp(16f)
            val gap = dp(10f)
            val maxText = area.width * 0.62f - pad * 2 - icon - gap
            val titles = steps.map { CanvasLayout.wrap(it, maxText, 1) { s -> white.measureText(s) }.firstOrNull().orEmpty() }
            val textW = titles.maxOf { white.measureText(it) }
            val w = pad * 2 + icon + gap + textW
            val h = pad * 2 + rowH * titles.size
            val avoid = listOfNotNull(imeBox, highlight?.let { CanvasLayout.Box(it.left - dp(8f), it.top - dp(8f), it.right + dp(8f), it.bottom + dp(8f)) })
            val placed = CanvasLayout.placeChecklist(area, w, h, margin = dp(12f), avoid = avoid)
            rect.set(placed.box.left, placed.box.top, placed.box.right, placed.box.bottom)
            canvas.drawRoundRect(rect, dp(16f), dp(16f), card)
            canvas.drawRoundRect(rect, dp(16f), dp(16f), cardEdge)
            var pulsing = false
            titles.forEachIndexed { i, title ->
                val cy = rect.top + pad + rowH * i + rowH / 2
                val cx = rect.left + pad + icon / 2
                val state = when {
                    i < current -> Step.DONE
                    i == current && failed -> Step.FAILED
                    i == current -> Step.NOW
                    else -> Step.LATER
                }
                if (state == Step.NOW) pulsing = true
                drawStepIcon(canvas, cx, cy, icon / 2, state, now)
                val paint = if (state == Step.NOW) strong else muted
                canvas.drawText(title, rect.left + pad + icon + gap, cy - (paint.ascent() + paint.descent()) / 2, paint)
            }
            // El paso en marcha late: se redibuja unas 12 veces por segundo, solo mientras está a la vista.
            if (pulsing) postInvalidateDelayed(80)
        }

        private enum class Step { DONE, NOW, LATER, FAILED }

        private fun drawStepIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, state: Step, now: Long) {
            when (state) {
                Step.DONE -> {
                    fill.color = accent
                    canvas.drawCircle(cx, cy, r, fill)
                    line.color = Color.WHITE
                    line.strokeWidth = dp(2f)
                    arrowPath.reset()
                    arrowPath.moveTo(cx - r * 0.45f, cy)
                    arrowPath.lineTo(cx - r * 0.1f, cy + r * 0.38f)
                    arrowPath.lineTo(cx + r * 0.5f, cy - r * 0.35f)
                    canvas.drawPath(arrowPath, line)
                }
                Step.NOW -> {
                    line.color = accent
                    line.strokeWidth = dp(2f)
                    canvas.drawCircle(cx, cy, r - dp(1f), line)
                    val beat = 0.55f + 0.2f * sin(now / 220.0).toFloat()
                    fill.color = accent
                    canvas.drawCircle(cx, cy, r * beat, fill)
                }
                Step.LATER -> {
                    line.color = Color.parseColor("#66FFFFFF")
                    line.strokeWidth = dp(1.5f)
                    canvas.drawCircle(cx, cy, r - dp(1f), line)
                }
                Step.FAILED -> {
                    fill.color = Color.parseColor("#E5484D")
                    canvas.drawCircle(cx, cy, r, fill)
                    line.color = Color.WHITE
                    line.strokeWidth = dp(2f)
                    canvas.drawLine(cx - r * 0.4f, cy - r * 0.4f, cx + r * 0.4f, cy + r * 0.4f, line)
                    canvas.drawLine(cx - r * 0.4f, cy + r * 0.4f, cx + r * 0.4f, cy - r * 0.4f, line)
                }
            }
        }

        private fun drawCaption(canvas: Canvas, text: String, area: CanvasLayout.Box) {
            val pad = dp(14f)
            val textPaint = white
            val maxText = area.width * 0.86f - pad * 2
            val lines = CanvasLayout.wrap(text, maxText, 5) { textPaint.measureText(it) }
            if (lines.isEmpty()) return
            val textW = lines.maxOf { textPaint.measureText(it) }
            val rowH = textPaint.fontSpacing
            val w = textW + pad * 2
            val h = rowH * lines.size + pad * 2
            val left = area.centerX - w / 2
            val bottom = area.bottom - dp(20f) - (imeBox?.let { maxOf(0f, area.bottom - it.top) } ?: 0f)
            rect.set(left, bottom - h, left + w, bottom)
            canvas.drawRoundRect(rect, dp(16f), dp(16f), card)
            canvas.drawRoundRect(rect, dp(16f), dp(16f), cardEdge)
            lines.forEachIndexed { i, line ->
                canvas.drawText(line, rect.left + pad, rect.top + pad + rowH * i - textPaint.ascent(), textPaint)
            }
        }

        private fun drawRing(canvas: Canvas) {
            val at = cursor ?: return
            if (ringAlpha > 0f) {
                line.color = withAlpha(accent, (ringAlpha * 255).toInt())
                line.strokeWidth = dp(3f)
                canvas.drawCircle(at.x, at.y, ringRadius, line)
            }
            if (rippleAlpha > 0f) {
                fill.color = withAlpha(accent, (rippleAlpha * 90).toInt())
                canvas.drawCircle(at.x, at.y, rippleRadius, fill)
                line.color = withAlpha(accent, (rippleAlpha * 255).toInt())
                line.strokeWidth = dp(2f)
                canvas.drawCircle(at.x, at.y, rippleRadius, line)
            }
        }

        /** El puntero de mouse con el nombre al lado. Se va achicando en el último cuarto de segundo antes de desaparecer. */
        private fun drawCursor(canvas: Canvas, at: PointF, now: Long) {
            val fadeIn = ((now - cursorBornAt) / 150f).coerceIn(0f, 1f)
            val fadeOut = if (cursorUntil > 0) ((cursorUntil - now) / 250f).coerceIn(0f, 1f) else 1f
            val alpha = minOf(fadeIn, fadeOut)
            if (alpha < 1f) postInvalidateDelayed(33)
            if (alpha <= 0f) return
            val scale = dp(1.6f)
            canvas.save()
            canvas.translate(at.x, at.y)
            canvas.scale(scale, scale)
            arrowPath.reset()
            arrowPath.moveTo(0f, 0f)
            arrowPath.lineTo(0f, 17f)
            arrowPath.lineTo(4.2f, 13.3f)
            arrowPath.lineTo(7.2f, 20f)
            arrowPath.lineTo(9.8f, 18.9f)
            arrowPath.lineTo(6.9f, 12.4f)
            arrowPath.lineTo(12.4f, 12.2f)
            arrowPath.close()
            // Sombra: la misma flecha corrida y oscura.
            canvas.save()
            canvas.translate(0.9f, 1.4f)
            fill.color = withAlpha(Color.BLACK, (alpha * 80).toInt())
            canvas.drawPath(arrowPath, fill)
            canvas.restore()
            fill.color = withAlpha(accent, (alpha * 255).toInt())
            canvas.drawPath(arrowPath, fill)
            line.color = withAlpha(Color.WHITE, (alpha * 255).toInt())
            line.strokeWidth = 1.3f
            line.strokeJoin = Paint.Join.ROUND
            canvas.drawPath(arrowPath, line)
            canvas.restore()

            // El nombre, como el de un cursor compartido.
            val padX = dp(8f)
            val tagW = whiteBold.measureText(tag) + padX * 2
            val tagH = dp(22f)
            val flip = at.x + dp(14f) + tagW > origin[0] + width
            val left = if (flip) at.x - dp(8f) - tagW else at.x + dp(14f)
            rect.set(left, at.y + dp(22f), left + tagW, at.y + dp(22f) + tagH)
            fill.color = withAlpha(accent, (alpha * 255).toInt())
            canvas.drawRoundRect(rect, dp(11f), dp(11f), fill)
            whiteBold.alpha = (alpha * 255).toInt()
            canvas.drawText(tag, rect.left + padX, rect.centerY() - (whiteBold.ascent() + whiteBold.descent()) / 2, whiteBold)
            whiteBold.alpha = 255
        }

        private fun withAlpha(color: Int, alpha: Int): Int =
            Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

        companion object {
            private const val RING_FROM_DP = 46f
            private const val RING_TO_DP = 12f
            private const val RIPPLE_GROW_DP = 26f
            private const val RIPPLE_MS = 260L
            private const val HIGHLIGHT_AFTER_MS = 500L
            private const val CURSOR_AFTER_MS = 2_200L
        }
    }
}
