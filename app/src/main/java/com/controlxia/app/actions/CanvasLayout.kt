package com.controlxia.app.actions

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Dónde poner las cosas del lienzo de Beto ([ScreenCanvas]): el cartel al lado
 * de un botón, la lista de pasos, el texto partido en líneas y cuánto tarda el
 * dedo en llegar. Sin Android: recibe rectángulos y tamaños y devuelve
 * rectángulos, así se prueba en la PC.
 */
object CanvasLayout {

    /** Un rectángulo en píxeles de pantalla. */
    data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val width: Float get() = right - left
        val height: Float get() = bottom - top
        val centerX: Float get() = (left + right) / 2
        val centerY: Float get() = (top + bottom) / 2

        fun intersects(other: Box): Boolean =
            left < other.right && other.left < right && top < other.bottom && other.top < bottom

        fun inside(other: Box): Boolean =
            left >= other.left && top >= other.top && right <= other.right && bottom <= other.bottom
    }

    /** De qué lado del botón quedó el cartel; los dos últimos: lejos, en el borde de la pantalla, y con flecha. */
    enum class Side { BELOW, ABOVE, RIGHT, LEFT, SCREEN_TOP, SCREEN_BOTTOM }

    class Callout(val box: Box, val side: Side, val arrow: Boolean)

    /**
     * El cartel de [width] × [height] para el botón [target], dentro de [area]
     * (la pantalla sin las barras del sistema). Prueba abajo, arriba, a la
     * derecha y a la izquierda, y toma el primer lugar donde entra entero, sin
     * tapar el botón ni nada de [avoid] (el teclado, por ejemplo). Si no entra
     * en ninguno (un botón enorme), va en el borde de arriba o de abajo, con flecha.
     */
    fun placeCallout(
        target: Box,
        width: Float,
        height: Float,
        area: Box,
        gap: Float = 8f,
        avoid: List<Box> = emptyList(),
    ): Callout {
        val w = min(width, area.width)
        val h = min(height, area.height)
        fun box(x: Float, y: Float) = Box(x, y, x + w, y + h)
        fun clampX(x: Float) = x.coerceIn(area.left, max(area.left, area.right - w))
        fun clampY(y: Float) = y.coerceIn(area.top, max(area.top, area.bottom - h))

        val candidates = listOf(
            Side.BELOW to box(clampX(target.centerX - w / 2), target.bottom + gap),
            Side.ABOVE to box(clampX(target.centerX - w / 2), target.top - gap - h),
            Side.RIGHT to box(target.right + gap, clampY(target.centerY - h / 2)),
            Side.LEFT to box(target.left - gap - w, clampY(target.centerY - h / 2)),
        )
        candidates.firstOrNull { (_, box) ->
            box.inside(area) && !box.intersects(target) && avoid.none { box.intersects(it) }
        }?.let { (side, box) -> return Callout(box, side, arrow = false) }

        val top = target.centerY > area.centerY
        val y = if (top) area.top + gap else area.bottom - h - gap
        return Callout(
            box(clampX(target.centerX - w / 2), clampY(y)),
            if (top) Side.SCREEN_TOP else Side.SCREEN_BOTTOM,
            arrow = true,
        )
    }

    enum class Corner { TOP_END, TOP_START, BOTTOM_END, BOTTOM_START }

    class Placed(val box: Box, val corner: Corner)

    /**
     * La tarjeta con la lista de pasos: arriba a la derecha si se puede; si ahí
     * hay algo ([avoid]: la burbuja del asistente, el cartel de un botón, el
     * teclado), en la otra esquina de arriba y después abajo.
     */
    fun placeChecklist(
        area: Box,
        width: Float,
        height: Float,
        margin: Float = 12f,
        avoid: List<Box> = emptyList(),
    ): Placed {
        val w = min(width, max(0f, area.width - 2 * margin))
        val h = min(height, max(0f, area.height - 2 * margin))
        fun box(x: Float, y: Float) = Box(x, y, x + w, y + h)
        val candidates = listOf(
            Corner.TOP_END to box(area.right - margin - w, area.top + margin),
            Corner.TOP_START to box(area.left + margin, area.top + margin),
            Corner.BOTTOM_END to box(area.right - margin - w, area.bottom - margin - h),
            Corner.BOTTOM_START to box(area.left + margin, area.bottom - margin - h),
        )
        val (corner, box) = candidates.firstOrNull { (_, box) -> avoid.none { box.intersects(it) } } ?: candidates.first()
        return Placed(box, corner)
    }

    /**
     * Parte [text] en líneas de hasta [maxWidth] (según [measure], el ancho de un
     * texto), con a lo sumo [maxLines]; si sobra, la última termina en «…». Una
     * palabra más ancha que la línea se corta.
     */
    fun wrap(text: String, maxWidth: Float, maxLines: Int, measure: (String) -> Float): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty() || maxLines < 1) return emptyList()
        val lines = mutableListOf<String>()
        var line = ""
        for (original in words) {
            var word = original
            while (word.length > 1 && measure(word) > maxWidth) {
                var n = word.length - 1
                while (n > 1 && measure(word.substring(0, n)) > maxWidth) n--
                if (line.isNotEmpty()) {
                    lines += line
                    line = ""
                }
                lines += word.substring(0, n)
                word = word.substring(n)
            }
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (line.isEmpty() || measure(candidate) <= maxWidth) {
                line = candidate
            } else {
                lines += line
                line = word
            }
        }
        if (line.isNotEmpty()) lines += line
        if (lines.size <= maxLines) return lines
        val kept = lines.take(maxLines).toMutableList()
        var last = kept[maxLines - 1]
        while (last.isNotEmpty() && measure("$last…") > maxWidth) last = last.dropLast(1)
        kept[maxLines - 1] = last.trimEnd() + "…"
        return kept
    }

    /**
     * Cuánto tarda el dedo en cruzar [distance] píxeles, con [baseMs] para la
     * pantalla entera (la diagonal, [diagonal]): lo corto es más rápido, pero nunca
     * instantáneo. [baseMs] en 0 = sin animación.
     */
    fun travelMs(distance: Float, diagonal: Float, baseMs: Long): Long {
        if (baseMs <= 0 || diagonal <= 0f) return 0
        val ratio = (distance / diagonal).coerceIn(0f, 1f)
        return (baseMs * (0.45f + 0.55f * ratio)).toLong()
    }

    /** Arranca y frena suave: 0 → 0, 0,5 → 0,5, 1 → 1. */
    fun easeInOut(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f
    }

    /** Cuánto se queda escrito un subtítulo en pantalla: lo que se tarda en leerlo (~14 letras por segundo), entre 2,5 y 9 s. */
    fun captionMs(text: String): Long = (text.length * 70L).coerceIn(2_500L, 9_000L)
}
