package com.opensung.sketch

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/** Every brush the studio can put under the S Pen. */
enum class BrushTool(val title: String, val hint: String) {
    INK("Ink pen", "Smooth, opaque line with pressure width"),
    FOUNTAIN("Fountain", "Pressure-tapered nib with a crisp edge"),
    PENCIL("Pencil", "Soft, grainy graphite"),
    MARKER("Marker", "Wide translucent strokes"),
    HIGHLIGHTER("Highlighter", "Broad see-through wash"),
    CALLIGRAPHY("Calligraphy", "Direction and tilt sensitive nib"),
    AIRBRUSH("Airbrush", "Soft spray that grows with pressure"),
    NEON("Neon", "Glowing double-pass line"),
    WATERCOLOR("Watercolour", "Layered translucent pigment"),
    CRAYON("Crayon", "Rough waxy texture"),
    ERASER("Eraser", "Lift ink back to the paper"),
    ;

    val isEraser: Boolean get() = this == ERASER
}

/** Paper and template choices drawn under the ink layers. */
enum class SketchPaper(val title: String, val dark: Boolean = false) {
    WHITE("White"),
    CREAM("Cream"),
    DOT_GRID("Dot grid"),
    LINED("Lined"),
    COMIC("Comic"),
    KRAFT("Kraft"),
    CHARCOAL("Charcoal", dark = true),
    GALAXY("Galaxy", dark = true),
    ;

    companion object {
        fun from(name: String?): SketchPaper = entries.firstOrNull { it.name == name } ?: WHITE
    }
}

/** One sample of the pen. Coordinates are normalised to the canvas (0..1). */
data class SketchPoint(
    val nx: Float,
    val ny: Float,
    val pressure: Float = 0.8f,
    val tilt: Float = 0f,
)

/** A complete stroke; replaying the list reproduces any layer bitmap exactly. */
data class SketchStroke(
    val tool: BrushTool,
    val color: Int,
    /** brush diameter as a fraction of the shorter canvas side */
    val size: Float,
    val opacity: Float,
    val layer: Int,
    val pressureSensitive: Boolean,
    val points: List<SketchPoint>,
)

/** Pure geometry and brush maths, kept away from Android so the unit tests can run on the JVM. */
object SketchMath {

    fun clamp01(value: Float): Float = value.coerceIn(0f, 1f)

    fun clampPressure(value: Float): Float = value.coerceIn(0.02f, 1f)

    fun minSide(width: Float, height: Float): Float = minOf(width, height).coerceAtLeast(1f)

    fun distancePx(a: SketchPoint, b: SketchPoint, width: Float, height: Float): Float {
        val dx = (b.nx - a.nx) * width
        val dy = (b.ny - a.ny) * height
        return sqrt(dx * dx + dy * dy)
    }

    /**
     * Fill the gap between two pen samples so fast strokes stay connected and pressure
     * ramps smoothly instead of jumping from one sampled width to the next.
     */
    fun interpolate(
        last: SketchPoint,
        next: SketchPoint,
        width: Float,
        height: Float,
        stepPx: Float = 2.5f,
    ): List<SketchPoint> {
        val dist = distancePx(last, next, width, height)
        if (dist <= stepPx) return listOf(next)
        val steps = ceil(dist / stepPx).toInt().coerceIn(2, 96)
        val out = ArrayList<SketchPoint>(steps)
        for (i in 1..steps) {
            val t = i.toFloat() / steps.toFloat()
            out.add(
                SketchPoint(
                    nx = last.nx + (next.nx - last.nx) * t,
                    ny = last.ny + (next.ny - last.ny) * t,
                    pressure = last.pressure + (next.pressure - last.pressure) * t,
                    tilt = last.tilt + (next.tilt - last.tilt) * t,
                )
            )
        }
        return out
    }

    /** Width multiplier for a brush given pressure and whether pressure is enabled. */
    fun widthFactor(tool: BrushTool, pressure: Float, pressureSensitive: Boolean): Float {
        val p = if (pressureSensitive) clampPressure(pressure) else 0.82f
        return when (tool) {
            BrushTool.HIGHLIGHTER -> 1f
            BrushTool.MARKER -> 0.86f + 0.14f * p
            BrushTool.FOUNTAIN -> 0.28f + 0.88f * p
            BrushTool.PENCIL -> 0.5f + 0.6f * p
            BrushTool.AIRBRUSH -> 0.42f + 0.85f * p
            BrushTool.CALLIGRAPHY -> 0.7f + 0.35f * p
            BrushTool.ERASER -> 0.85f + 0.25f * p
            else -> 0.42f + 0.68f * p
        }
    }

    /** Calligraphic nib width from the direction of travel and the pen tilt. */
    fun calligraphyFactor(dxPx: Float, dyPx: Float, tilt: Float): Float {
        val angle = kotlin.math.atan2(dyPx, dxPx)
        return (0.22f + 0.82f * abs(sin(angle - 0.65f + tilt * 0.6f))).coerceIn(0.2f, 1.05f)
    }

    /** Cheap deterministic noise in -1..1 for graphite, crayon and watercolour jitter. */
    fun jitter(seed: Float, k: Int): Float {
        val v = sin(seed * 12.9898f + k * 78.233f) * 43758.5453f
        return (v - floor(v)) * 2f - 1f
    }

    /** Re-scale a stroke's normalised points are size-independent; only the brush follows minSide. */
    fun brushPx(sizeFraction: Float, width: Float, height: Float): Float =
        (sizeFraction * minSide(width, height)).coerceAtLeast(1f)
}
