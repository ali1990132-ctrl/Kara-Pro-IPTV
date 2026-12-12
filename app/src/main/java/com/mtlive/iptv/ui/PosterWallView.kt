package com.mtlive.iptv.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.random.Random

/**
 * خلفية متحركة: جدار مربعات أفلام (أيقونات تشغيل) تنزلق ببطء بأعمدة،
 * كل عمود باتجاه مختلف (صاعد/نازل). مرسومة بالكامل داخل التطبيق بدون أي صور خارجية.
 */
class PosterWallView @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null)
    : View(ctx, attrs) {

    private val dp = resources.displayMetrics.density
    private val tileW = (132 * dp)
    private val tileH = tileW * 1.46f
    private val gap = (14 * dp)
    private val cell = tileH + gap

    private var tiles: List<Bitmap> = emptyList()
    private var colCount = 0
    private var colX = FloatArray(0)
    private var colSpeed = FloatArray(0)
    private var colOffset = FloatArray(0)
    private var colTileIdx = Array(0) { IntArray(0) }

    private val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 235 }
    private var lastFrame = 0L
    private var running = false

    // ألوان أفلام واضحة
    private val palette = arrayOf(
        intArrayOf(0xFF2E6BFF.toInt(), 0xFF0E255E.toInt()),
        intArrayOf(0xFF1E4FC8.toInt(), 0xFF0A1C44.toInt()),
        intArrayOf(0xFF6A3BC8.toInt(), 0xFF1E1046.toInt()),
        intArrayOf(0xFF1296C8.toInt(), 0xFF06303F.toInt()),
        intArrayOf(0xFFC84B6E.toInt(), 0xFF3A1322.toInt()),
        intArrayOf(0xFFD08A2A.toInt(), 0xFF3E260C.toInt()),
        intArrayOf(0xFF2BB0A0.toInt(), 0xFF0C3A34.toInt()),
        intArrayOf(0xFF3A63D8.toInt(), 0xFF101E4C.toInt())
    )

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w <= 0 || h <= 0) return
        buildTiles()
        colCount = (w / (tileW + gap)).toInt().coerceAtLeast(1) + 1
        val spread = (w - gap) / colCount
        colX = FloatArray(colCount) { gap / 2 + it * spread }
        val rnd = Random(11)
        // سرعات أوضح: 22–46 dp/ث، باتجاهات متبادلة
        colSpeed = FloatArray(colCount) { (22f + rnd.nextFloat() * 24f) * dp * (if (it % 2 == 0) 1f else -1f) }
        colOffset = FloatArray(colCount) { rnd.nextFloat() * cell }
        val rowsNeeded = (h / cell).toInt() + 4
        colTileIdx = Array(colCount) { IntArray(rowsNeeded) { rnd.nextInt(palette.size) } }
        if (isShown) start()
    }

    private fun buildTiles() {
        val w = tileW.toInt(); val h = tileH.toInt()
        val list = ArrayList<Bitmap>(palette.size)
        val rad = 18 * dp
        for (p in palette) {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            // تدرّج البوستر
            paint.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), p[0], p[1], Shader.TileMode.CLAMP)
            c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), rad, rad, paint)
            paint.shader = null
            // شريط سفلي غامق مثل البوستر
            paint.color = 0x66000000
            c.drawRoundRect(RectF(0f, h * 0.72f, w.toFloat(), h.toFloat()), rad, rad, paint)
            c.drawRect(0f, h * 0.72f, w.toFloat(), h * 0.86f, paint)
            // إطار
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f * dp
            paint.color = 0x55BFD8FF
            c.drawRoundRect(RectF(2f, 2f, w - 2f, h - 2f), rad, rad, paint)
            paint.style = Paint.Style.FILL
            // أيقونة تشغيل (دائرة + مثلث) = أيقونة فيلم واضحة
            val cx = w / 2f; val cy = h * 0.42f; val rr = minOf(w, h) * 0.17f
            paint.color = 0x33FFFFFF
            c.drawCircle(cx, cy, rr * 1.25f, paint)
            paint.color = 0xCCEFF5FF.toInt()
            c.drawCircle(cx, cy, rr, paint)
            val tri = Path()
            tri.moveTo(cx - rr * 0.42f, cy - rr * 0.6f)
            tri.lineTo(cx - rr * 0.42f, cy + rr * 0.6f)
            tri.lineTo(cx + rr * 0.72f, cy)
            tri.close()
            paint.color = 0xFF0A1C44.toInt()
            c.drawPath(tri, paint)
            // خطوط أسفل (مثل اسم الفيلم)
            paint.color = 0x88FFFFFF.toInt()
            c.drawRoundRect(RectF(w * 0.18f, h * 0.80f, w * 0.82f, h * 0.835f), 4f, 4f, paint)
            paint.color = 0x55FFFFFF
            c.drawRoundRect(RectF(w * 0.28f, h * 0.87f, w * 0.72f, h * 0.90f), 4f, 4f, paint)
            // لمعة علوية
            paint.shader = LinearGradient(0f, 0f, 0f, h * 0.35f, 0x40FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
            c.drawRoundRect(RectF(4f, 4f, w - 4f, h * 0.35f), rad, rad, paint)
            list.add(bmp)
        }
        tiles = list
    }

    override fun onDraw(canvas: Canvas) {
        if (tiles.isEmpty()) return
        val h = height.toFloat()
        for (col in 0 until colCount) {
            val x = colX[col]
            var off = colOffset[col] % cell
            if (off < 0) off += cell
            val idxArr = colTileIdx[col]
            var row = 0
            var y = -off - cell
            while (y < h + cell) {
                val tileIndex = idxArr[((row % idxArr.size) + idxArr.size) % idxArr.size]
                canvas.drawBitmap(tiles[tileIndex], x, y, tilePaint)
                y += cell
                row++
            }
        }
    }

    private fun step() {
        if (!running) return
        val now = System.nanoTime()
        val dt = if (lastFrame == 0L) 0f else (now - lastFrame) / 1_000_000_000f
        lastFrame = now
        for (col in 0 until colCount) colOffset[col] += colSpeed[col] * dt
        invalidate()
        postOnAnimation { step() }
    }

    private fun start() {
        if (running || colCount == 0) return
        running = true
        lastFrame = 0L
        postOnAnimation { step() }
    }

    private fun stop() {
        running = false
        lastFrame = 0L
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (isShown) start()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) start() else stop()
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }
}
