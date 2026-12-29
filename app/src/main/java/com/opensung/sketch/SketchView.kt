package com.opensung.sketch

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The pressure-sensitive drawing surface.
 *
 * Ink lives in three bitmap layers. Each completed stroke is also kept as a small
 * vector description, so undo, redo, layer clearing and rotation replay the layers
 * exactly without keeping a stack of full-size screenshots in memory. The S Pen is
 * the primary input: pressure changes brush width, tilt steers the calligraphy nib,
 * the side button temporarily switches to the eraser, and finger touches are ignored
 * while palm rejection is on.
 */
class SketchView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    companion object {
        const val LAYER_COUNT = 3
        const val LAYER_TOP = 2
        const val LAYER_MIDDLE = 1
        const val LAYER_BOTTOM = 0
    }

    private val density = resources.displayMetrics.density

    // --- tool settings, written by the Compose layer -------------------------
    var tool: BrushTool = BrushTool.INK
    var color: Int = Color.BLACK
    var brushSizeDp: Float = 8f
    var opacity: Float = 1f
    var pressureSensitive: Boolean = true
    var fingerDrawing: Boolean = false
    var penButtonEraser: Boolean = true
    var paper: SketchPaper = SketchPaper.WHITE
        set(value) {
            field = value
            invalidate()
        }

    var activeLayer: Int = LAYER_TOP
        set(value) {
            field = value.coerceIn(0, LAYER_COUNT - 1)
            invalidate()
        }

    /** Called whenever undo/redo availability changes. */
    var onHistoryChanged: ((canUndo: Boolean, canRedo: Boolean) -> Unit)? = null

    // --- layers and history --------------------------------------------------
    private val layerBitmaps = arrayOfNulls<Bitmap>(LAYER_COUNT)
    private val layerCanvases = arrayOfNulls<Canvas>(LAYER_COUNT)
    private val layerVisible = booleanArrayOf(true, true, true)
    private val strokes = ArrayList<SketchStroke>()
    private val redoStack = ArrayDeque<SketchStroke>()

    private class ActiveStroke(
        val tool: BrushTool,
        val color: Int,
        val sizeFrac: Float,
        val opacity: Float,
        val layer: Int,
        val pressureSensitive: Boolean,
        val points: MutableList<SketchPoint> = ArrayList(),
    )

    private var active: ActiveStroke? = null

    // --- paints --------------------------------------------------------------
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    // --- public actions ------------------------------------------------------

    fun undo(): Boolean {
        if (active != null || strokes.isEmpty()) return false
        redoStack.addLast(strokes.removeAt(strokes.lastIndex))
        replay()
        notifyHistory()
        return true
    }

    fun redo(): Boolean {
        if (active != null || redoStack.isEmpty()) return false
        strokes.add(redoStack.removeLast())
        replay()
        notifyHistory()
        return true
    }

    fun clearAll() {
        active = null
        strokes.clear()
        redoStack.clear()
        replay()
        notifyHistory()
    }

    fun clearLayer(layer: Int) {
        active = null
        strokes.removeAll { it.layer == layer }
        redoStack.clear()
        replay()
        notifyHistory()
    }

    fun setLayerVisible(layer: Int, visible: Boolean) {
        if (layer !in 0 until LAYER_COUNT) return
        layerVisible[layer] = visible
        invalidate()
    }

    fun isLayerVisible(layer: Int): Boolean = layer in 0 until LAYER_COUNT && layerVisible[layer]

    fun layerVisibleSnapshot(): BooleanArray = layerVisible.copyOf()

    fun hasInk(): Boolean = strokes.isNotEmpty() || active != null

    /** Composite the current paper and visible layers into a shareable bitmap. */
    fun exportBitmap(): Bitmap {
        ensureBitmaps()
        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        drawBackground(canvas)
        for (i in 0 until LAYER_COUNT) {
            val bmp = layerBitmaps[i] ?: continue
            if (layerVisible[i]) canvas.drawBitmap(bmp, 0f, 0f, null)
        }
        return out
    }

    // --- lifecycle -----------------------------------------------------------

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        active = null
        allocateBitmaps(w, h)
        replay()
    }

    private fun allocateBitmaps(w: Int, h: Int) {
        for (i in 0 until LAYER_COUNT) {
            val old = layerBitmaps[i]
            if (old != null && old.width == w && old.height == h) continue
            if (old != null && !old.isRecycled) old.recycle()
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            layerBitmaps[i] = bmp
            layerCanvases[i] = Canvas(bmp)
        }
    }

    private fun ensureBitmaps(): Boolean {
        if (width <= 0 || height <= 0) return false
        val need = (0 until LAYER_COUNT).any { layerBitmaps[it] == null }
        if (need) allocateBitmaps(width, height)
        return true
    }

    private fun replay() {
        if (width <= 0 || height <= 0) return
        allocateBitmaps(width, height)
        for (i in 0 until LAYER_COUNT) {
            layerBitmaps[i]?.eraseColor(0)
            layerCanvases[i]?.let { c ->
                c.drawColor(0, PorterDuff.Mode.CLEAR)
            }
        }
        val w = width.toFloat()
        val h = height.toFloat()
        for (stroke in strokes) {
            val canvas = layerCanvases[stroke.layer] ?: continue
            drawWholeStroke(canvas, stroke, w, h)
        }
        invalidate()
    }

    private fun notifyHistory() {
        onHistoryChanged?.invoke(strokes.isNotEmpty(), redoStack.isNotEmpty())
    }

    // --- touch ---------------------------------------------------------------

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!ensureBitmaps()) return true
        val action = event.actionMasked
        val index = if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_POINTER_UP) {
            event.actionIndex
        } else {
            0
        }
        val toolType = event.getToolType(index)
        val stylus = toolType == MotionEvent.TOOL_TYPE_STYLUS || toolType == MotionEvent.TOOL_TYPE_ERASER

        // Palm rejection: a finger does nothing unless finger drawing was explicitly enabled.
        if (!stylus && !fingerDrawing) return true

        when (action) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                val eraserButton = stylus && penButtonEraser &&
                    (event.buttonState and (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY)) != 0
                val chosen = when {
                    toolType == MotionEvent.TOOL_TYPE_ERASER -> BrushTool.ERASER
                    eraserButton -> BrushTool.ERASER
                    else -> tool
                }
                val w = width.toFloat().coerceAtLeast(1f)
                val h = height.toFloat().coerceAtLeast(1f)
                val sizeFrac = (brushSizeDp * density) / SketchMath.minSide(w, h)
                val meta = ActiveStroke(
                    tool = chosen,
                    color = color,
                    sizeFrac = sizeFrac,
                    opacity = opacity.coerceIn(0.05f, 1f),
                    layer = activeLayer,
                    pressureSensitive = pressureSensitive,
                )
                active = meta
                val pt = pointAt(event, 0, stylus, w, h)
                meta.points.add(pt)
                layerCanvases[meta.layer]?.let { canvas ->
                    drawDot(
                        canvas,
                        meta.tool,
                        meta.color,
                        meta.sizeFrac,
                        meta.opacity,
                        pt,
                        w,
                        h,
                        meta.pressureSensitive,
                    )
                }
                invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                val meta = active ?: return true
                val w = width.toFloat().coerceAtLeast(1f)
                val h = height.toFloat().coerceAtLeast(1f)
                val canvas = layerCanvases[meta.layer] ?: return true
                var last = meta.points.lastOrNull() ?: return true
                if (event.historySize > 0) {
                    for (i in 0 until event.historySize) {
                        val next = pointAt(event, i, stylus, w, h)
                        last = appendSegment(canvas, meta, last, next, w, h)
                    }
                }
                val next = pointAt(event, event.historySize, stylus, w, h)
                appendSegment(canvas, meta, last, next, w, h)
                invalidate()
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val meta = active
                if (meta != null && meta.points.isNotEmpty()) {
                    strokes.add(
                        SketchStroke(
                            tool = meta.tool,
                            color = meta.color,
                            size = meta.sizeFrac,
                            opacity = meta.opacity,
                            layer = meta.layer,
                            pressureSensitive = meta.pressureSensitive,
                            points = meta.points.toList(),
                        )
                    )
                    redoStack.clear()
                    notifyHistory()
                }
                active = null
                parent?.requestDisallowInterceptTouchEvent(false)
                invalidate()
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                // A second finger while drawing is a palm/resting hand: ignore it.
            }
        }
        return true
    }

    private fun pointAt(event: MotionEvent, pos: Int, stylus: Boolean, w: Float, h: Float): SketchPoint {
        val x = if (pos < event.historySize) event.getHistoricalX(0, pos) else event.x
        val y = if (pos < event.historySize) event.getHistoricalY(0, pos) else event.y
        val pressure = if (stylus) {
            val p = if (pos < event.historySize) event.getHistoricalPressure(0, pos) else event.pressure
            p.coerceIn(0.02f, 1f)
        } else {
            0.78f
        }
        val tilt = if (stylus) {
            val axis = if (pos < event.historySize) {
                event.getHistoricalAxisValue(MotionEvent.AXIS_TILT, 0, pos)
            } else {
                event.getAxisValue(MotionEvent.AXIS_TILT)
            }
            axis
        } else {
            0f
        }
        return SketchPoint(
            nx = (x / w).coerceIn(-0.05f, 1.05f),
            ny = (y / h).coerceIn(-0.05f, 1.05f),
            pressure = pressure,
            tilt = tilt,
        )
    }

    private fun appendSegment(
        canvas: Canvas,
        meta: ActiveStroke,
        last: SketchPoint,
        next: SketchPoint,
        w: Float,
        h: Float,
    ): SketchPoint {
        val samples = SketchMath.interpolate(last, next, w, h)
        var prev = last
        for (sample in samples) {
            drawSegment(canvas, meta.tool, meta.color, meta.sizeFrac, meta.opacity, prev, sample, w, h, meta.pressureSensitive)
            prev = sample
        }
        meta.points.addAll(samples)
        return prev
    }

    // --- drawing -------------------------------------------------------------

    private fun drawWholeStroke(canvas: Canvas, stroke: SketchStroke, w: Float, h: Float) {
        val pts = stroke.points
        if (pts.isEmpty()) return
        drawDot(
            canvas,
            stroke.tool,
            stroke.color,
            stroke.size,
            stroke.opacity,
            pts[0],
            w,
            h,
            stroke.pressureSensitive,
        )
        for (i in 1 until pts.size) {
            drawSegment(canvas, stroke.tool, stroke.color, stroke.size, stroke.opacity, pts[i - 1], pts[i], w, h, stroke.pressureSensitive)
        }
    }

    private fun drawDot(
        canvas: Canvas,
        tool: BrushTool,
        color: Int,
        sizeFrac: Float,
        opacity: Float,
        p: SketchPoint,
        w: Float,
        h: Float,
        pressureSensitive: Boolean,
    ) {
        val x = p.nx * w
        val y = p.ny * h
        val base = SketchMath.brushPx(sizeFrac, w, h)
        val widthPx = (base * SketchMath.widthFactor(tool, p.pressure, pressureSensitive)).coerceAtLeast(1.2f)
        val a = opacity.coerceIn(0.05f, 1f)
        when (tool) {
            BrushTool.ERASER -> {
                prepareFill(Color.TRANSPARENT, 1f, clear = true)
                canvas.drawCircle(x, y, max(base * 0.55f, widthPx * 0.5f), fillPaint)
                fillPaint.xfermode = null
            }

            BrushTool.NEON -> {
                prepareFill(color, a * 0.18f)
                canvas.drawCircle(x, y, widthPx * 1.6f, fillPaint)
                prepareFill(color, a * 0.4f)
                canvas.drawCircle(x, y, widthPx * 0.95f, fillPaint)
                prepareFill(blend(color, Color.WHITE, 0.65f), a)
                canvas.drawCircle(x, y, widthPx * 0.32f, fillPaint)
            }

            BrushTool.AIRBRUSH -> {
                prepareFill(color, a * 0.16f, blur = max(2f, widthPx * 0.45f))
                canvas.drawCircle(x, y, widthPx * 0.8f, fillPaint)
                fillPaint.maskFilter = null
            }

            BrushTool.WATERCOLOR -> {
                prepareFill(color, a * 0.22f, blur = 1.6f)
                canvas.drawCircle(x, y, widthPx * 0.7f, fillPaint)
                prepareFill(color, a * 0.14f)
                canvas.drawCircle(x + widthPx * 0.12f, y - widthPx * 0.08f, widthPx * 0.9f, fillPaint)
                fillPaint.maskFilter = null
            }

            BrushTool.CRAYON, BrushTool.PENCIL -> {
                val alpha = if (tool == BrushTool.PENCIL) 0.5f else 0.6f
                val seed = x * 0.017f + y * 0.031f
                repeat(3) { k ->
                    prepareFill(color, a * alpha)
                    val off = SketchMath.jitter(seed, k) * widthPx * 0.22f
                    canvas.drawCircle(x + off, y - off, max(1.1f, widthPx * 0.42f), fillPaint)
                }
            }

            BrushTool.MARKER -> {
                prepareFill(color, a * 0.62f)
                canvas.drawCircle(x, y, widthPx * 0.62f, fillPaint)
            }

            BrushTool.HIGHLIGHTER -> {
                prepareFill(color, a * 0.3f)
                canvas.drawCircle(x, y, widthPx * 0.95f, fillPaint)
            }

            BrushTool.CALLIGRAPHY -> {
                prepareFill(color, a)
                canvas.drawCircle(x, y, max(1.1f, base * 0.32f), fillPaint)
            }

            else -> {
                prepareFill(color, a)
                canvas.drawCircle(x, y, widthPx * 0.5f, fillPaint)
            }
        }
    }

    private fun drawSegment(
        canvas: Canvas,
        tool: BrushTool,
        color: Int,
        sizeFrac: Float,
        opacity: Float,
        a: SketchPoint,
        b: SketchPoint,
        w: Float,
        h: Float,
        pressureSensitive: Boolean,
    ) {
        val x0 = a.nx * w
        val y0 = a.ny * h
        val x1 = b.nx * w
        val y1 = b.ny * h
        val dx = x1 - x0
        val dy = y1 - y0
        val base = SketchMath.brushPx(sizeFrac, w, h)
        val pressure = (a.pressure + b.pressure) * 0.5f
        val widthPx = (base * SketchMath.widthFactor(tool, pressure, pressureSensitive)).coerceAtLeast(1.2f)
        val alpha = opacity.coerceIn(0.05f, 1f)
        val seed = x0 * 0.017f + y0 * 0.031f
        val tilt = (a.tilt + b.tilt) * 0.5f

        when (tool) {
            BrushTool.ERASER -> {
                prepareStroke(Color.TRANSPARENT, 1f, max(base * 0.55f, widthPx * 0.5f) + 1.5f, clear = true)
                canvas.drawLine(x0, y0, x1, y1, strokePaint)
                strokePaint.xfermode = null
            }

            BrushTool.INK -> {
                prepareStroke(color, alpha, widthPx)
                canvas.drawLine(x0, y0, x1, y1, strokePaint)
            }

            BrushTool.FOUNTAIN -> {
                prepareStroke(color, alpha, widthPx)
                canvas.drawLine(x0, y0, x1, y1, strokePaint)
                prepareStroke(blend(color, Color.WHITE, 0.2f), alpha * 0.5f, max(1f, widthPx * 0.42f))
                canvas.drawLine(x0, y0, x1, y1, strokePaint)
            }

            BrushTool.PENCIL -> {
                for (k in 0..2) {
                    val ox = SketchMath.jitter(seed, k) * widthPx * 0.28f
                    val oy = SketchMath.jitter(seed, k + 7) * widthPx * 0.28f
                    prepareStroke(color, alpha * 0.36f, max(1f, widthPx * 0.46f))
                    canvas.drawLine(x0 + ox, y0 + oy, x1 + ox, y1 + oy, strokePaint)
                }
            }

            BrushTool.MARKER -> {
                prepareStroke(color, alpha * 0.58f, widthPx * 1.15f)
                canvas.drawLine(x0, y0, x1, y1, strokePaint)
            }

            BrushTool.HIGHLIGHTER -> {
                prepareStroke(color, alpha * 0.28f, widthPx * 1.9f)
                canvas.drawLine(x0, y0, x1, y1, strokePaint)
            }

            BrushTool.CALLIGRAPHY -> {
                val factor = SketchMath.calligraphyFactor(dx, dy, tilt)
                prepareStroke(color, alpha, (base * factor).coerceAtLeast(1.2f), cap = Paint.Cap.SQUARE)
                canvas.drawLine(x0, y0, x1, y1, strokePaint)
            }

            BrushTool.AIRBRUSH -> {
                val blur = max(2f, widthPx * 0.4f)
                prepareStroke(color, alpha * 0.12f, widthPx * 1.5f, blur = blur)
                canvas.drawLine(x0, y0, x1, y1, strokePaint)
                prepareStroke(blend(color, Color.WHITE, 0.08f), alpha * 0.08f, widthPx * 0.7f, blur = blur * 0.7f)
                canvas.drawLine(x0, y0, x1, y1, strokePaint)
                strokePaint.maskFilter = null
            }

            BrushTool.NEON -> {
                prepareStroke(color, alpha * 0.16f, widthPx * 3.2f)
                canvas.drawLine(x0, y0, x1, y1, strokePaint)
                prepareStroke(color, alpha * 0.36f, widthPx * 1.8f)
                canvas.drawLine(x0, y0, x1, y1, strokePaint)
                prepareStroke(blend(color, Color.WHITE, 0.68f), alpha, max(1.2f, widthPx * 0.55f))
                canvas.drawLine(x0, y0, x1, y1, strokePaint)
            }

            BrushTool.WATERCOLOR -> {
                val widths = floatArrayOf(1.2f, 0.85f, 1.45f)
                for (k in 0..2) {
                    val ox = SketchMath.jitter(seed, k) * widthPx * 0.4f
                    val oy = SketchMath.jitter(seed, k + 5) * widthPx * 0.4f
                    prepareStroke(color, alpha * 0.14f, widthPx * widths[k], blur = 1.5f)
                    canvas.drawLine(x0 + ox, y0 + oy, x1 + ox, y1 + oy, strokePaint)
                }
                strokePaint.maskFilter = null
            }

            BrushTool.CRAYON -> {
                for (k in 0..4) {
                    val ox = SketchMath.jitter(seed, k) * widthPx * 0.34f
                    val oy = SketchMath.jitter(seed, k + 11) * widthPx * 0.34f
                    prepareStroke(color, alpha * 0.3f, max(1f, widthPx * 0.42f))
                    canvas.drawLine(x0 + ox, y0 + oy, x1 + ox, y1 + oy, strokePaint)
                }
            }
        }
    }

    private fun prepareStroke(
        color: Int,
        alpha: Float,
        width: Float,
        cap: Paint.Cap = Paint.Cap.ROUND,
        blur: Float = 0f,
        clear: Boolean = false,
    ) {
        strokePaint.color = color
        strokePaint.alpha = (alpha * 255f).roundToInt().coerceIn(1, 255)
        strokePaint.strokeWidth = width
        strokePaint.strokeCap = cap
        strokePaint.strokeJoin = Paint.Join.ROUND
        strokePaint.xfermode = if (clear) PorterDuffXfermode(PorterDuff.Mode.CLEAR) else null
        strokePaint.maskFilter = if (blur > 0f) BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) else null
    }

    private fun prepareFill(
        color: Int,
        alpha: Float,
        blur: Float = 0f,
        clear: Boolean = false,
    ) {
        fillPaint.color = color
        fillPaint.alpha = (alpha * 255f).roundToInt().coerceIn(1, 255)
        fillPaint.xfermode = if (clear) PorterDuffXfermode(PorterDuff.Mode.CLEAR) else null
        fillPaint.maskFilter = if (blur > 0f) BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) else null
    }

    private fun blend(a: Int, b: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        fun ch(x: Int, y: Int) = (x + (y - x) * f).roundToInt().coerceIn(0, 255)
        return Color.argb(
            ch(Color.alpha(a), Color.alpha(b)),
            ch(Color.red(a), Color.red(b)),
            ch(Color.green(a), Color.green(b)),
            ch(Color.blue(a), Color.blue(b)),
        )
    }

    // --- background ----------------------------------------------------------

    private fun drawBackground(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        when (paper) {
            SketchPaper.WHITE -> canvas.drawColor(Color.WHITE)
            SketchPaper.CREAM -> canvas.drawColor(Color.rgb(247, 241, 227))
            SketchPaper.CHARCOAL -> canvas.drawColor(Color.rgb(23, 25, 30))
            SketchPaper.KRAFT -> {
                canvas.drawColor(Color.rgb(201, 164, 118))
                bgPaint.style = Paint.Style.STROKE
                bgPaint.strokeWidth = 1f
                bgPaint.color = Color.argb(22, 80, 50, 20)
                var y = 0f
                var i = 0
                while (y < h) {
                    val off = SketchMath.jitter(y * 0.013f, i) * 6f
                    canvas.drawLine(0f, y + off, w, y + off * 0.4f, bgPaint)
                    y += dp(7f)
                    i++
                }
            }

            SketchPaper.DOT_GRID -> {
                canvas.drawColor(Color.rgb(252, 252, 250))
                bgPaint.style = Paint.Style.FILL
                bgPaint.color = Color.rgb(198, 206, 216)
                val step = dp(26f)
                var x = step
                while (x < w) {
                    var y = step
                    while (y < h) {
                        canvas.drawCircle(x, y, dp(1.25f), bgPaint)
                        y += step
                    }
                    x += step
                }
            }

            SketchPaper.LINED -> {
                canvas.drawColor(Color.rgb(255, 253, 247))
                bgPaint.style = Paint.Style.STROKE
                bgPaint.strokeWidth = dp(1f)
                bgPaint.color = Color.rgb(210, 222, 234)
                val step = dp(34f)
                var y = step * 1.5f
                while (y < h) {
                    canvas.drawLine(0f, y, w, y, bgPaint)
                    y += step
                }
                bgPaint.color = Color.rgb(242, 184, 184)
                bgPaint.strokeWidth = dp(1.5f)
                canvas.drawLine(dp(52f), 0f, dp(52f), h, bgPaint)
            }

            SketchPaper.COMIC -> {
                canvas.drawColor(Color.rgb(255, 253, 246))
                bgPaint.style = Paint.Style.STROKE
                bgPaint.strokeWidth = dp(2.4f)
                bgPaint.color = Color.rgb(28, 28, 32)
                val gap = dp(8f)
                val left = gap
                val top = gap
                val right = w - gap
                val bottom = h - gap
                val midX = (left + right) / 2f
                val midY = (top + bottom) / 2f
                canvas.drawRect(left, top, right, bottom, bgPaint)
                canvas.drawLine(midX, top, midX, bottom, bgPaint)
                canvas.drawLine(left, midY, right, midY, bgPaint)
                // Diagonal panel cuts for a more dynamic comic page.
                bgPaint.strokeWidth = dp(1.2f)
                canvas.drawLine(left, top, midX, midY, bgPaint)
                canvas.drawLine(right, bottom, midX, midY, bgPaint)
            }

            SketchPaper.GALAXY -> {
                bgPaint.style = Paint.Style.FILL
                bgPaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(Color.rgb(7, 10, 38), Color.rgb(42, 24, 96), Color.rgb(8, 16, 46)),
                    null,
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, h, bgPaint)
                bgPaint.shader = RadialGradient(
                    w * 0.72f, h * 0.28f, max(w, h) * 0.55f,
                    intArrayOf(Color.argb(70, 120, 160, 255), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, w, h, bgPaint)
                bgPaint.shader = null
                bgPaint.style = Paint.Style.FILL
                for (i in 0 until 90) {
                    val sx = (SketchMath.jitter(1.3f, i * 1) * 0.5f + 0.5f) * w
                    val sy = (SketchMath.jitter(2.7f, i * 2) * 0.5f + 0.5f) * h
                    val r = (abs(SketchMath.jitter(4.1f, i * 3)) * 1.9f + 0.5f) * density
                    val a = (60 + abs(SketchMath.jitter(5.9f, i * 4)) * 150f).toInt()
                    bgPaint.color = Color.argb(a.coerceIn(30, 220), 255, 255, 255)
                    canvas.drawCircle(sx, sy, r, bgPaint)
                }
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawBackground(canvas)
        if (!ensureBitmaps()) return
        for (i in 0 until LAYER_COUNT) {
            val bmp = layerBitmaps[i] ?: continue
            if (layerVisible[i]) canvas.drawBitmap(bmp, 0f, 0f, null)
        }
    }

    private fun dp(value: Float): Float = value * density

    override fun onDetachedFromWindow() {
        active = null
        super.onDetachedFromWindow()
    }
}
