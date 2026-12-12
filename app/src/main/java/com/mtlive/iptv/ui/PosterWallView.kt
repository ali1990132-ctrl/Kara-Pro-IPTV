package com.mtlive.iptv.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.math.abs
import kotlin.random.Random

/**
 * خلفية متحركة: جدار مربعات أفلام ينزلق ببطء (أعمدة باتجاهات وسرعات مختلفة).
 * مرسومة بالكامل داخل التطبيق (بدون صور خارجية) فما بيها أي حقوق.
 */
class PosterWallView @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null)
    : View(ctx, attrs) {

    private val dp = resources.displayMetrics.density
    private val tileW = (118 * dp)
    private val tileH = tileW * 1.42f
    private val gap = (12 * dp)
    private val cell = tileH + gap

    private var tiles: List<Bitmap> = emptyList()
    private var colCount = 0
    private var colX = FloatArray(0)
    private var colSpeed = FloatArray(0)
    private var colOffset = FloatArray(0)
    private var colTileIdx = Array(0) { IntArray(0) }

    private val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 150 }
    private var lastFrame = 0L
    private var running = false

    // لوحة ألوان سينمائية
    private val palette = arrayOf(
        intArrayOf(0xFF1C3C86.toInt(), 0xFF0A1C4A.toInt()),
        intArrayOf(0xFF123066.toInt(), 0xFF071634.toInt()),
        intArrayOf(0xFF3A2B6E.toInt(), 0xFF140A33.toInt()),
        intArrayOf(0xFF0E4C6E.toInt(), 0xFF06202F.toInt()),
        intArrayOf(0xFF7A3550.toInt(), 0xFF2A0F1C.toInt()),
        intArrayOf(0xFF8A5A24.toInt(), 0xFF2E1B0A.toInt()),
        intArrayOf(0xFF1E5E7E.toInt(), 0xFF08242E.toInt()),
        intArrayOf(0xFF2A4C9E.toInt(), 0xFF0C1E44.toInt())
    )

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w <= 0 || h <= 0) return
        buildTiles()
        colCount = (w / (tileW + gap)).toInt().coerceAtLeast(1) + 1
        val spread = (w - gap) / colCount
        colX = FloatArray(colCount) { gap / 2 + it * spread }
        val rnd = Random(7)
        colSpeed = FloatArray(colCount) { (8f + rnd.nextFloat() * 16f) * dp * (if (it % 2 == 0) 1f else -1f) }
        colOffset = FloatArray(colCount) { rnd.nextFloat() * cell }
        val rowsNeeded = (h / cell).toInt() + 3
        colTileIdx = Array(colCount) { IntArray(rowsNeeded) { rnd.nextInt(tiles.size) } }
    }

    private fun buildTiles() {
        val w = tileW.toInt(); val h = tileH.toInt()
        val list = ArrayList<Bitmap>(palette.size)
        val rnd = Random(3)
        for (p in palette) {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val r = RectF(0f, 0f, w.toFloat(), h.toFloat())
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), p[0], p[1], Shader.TileMode.CLAMP)
            val rad = 14 * dp
            c.drawRoundRect(r, rad, rad, paint)
            // إطار خفيف
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.5f * dp
            paint.color = 0x33A6C8FF
            c.drawRoundRect(RectF(2f, 2f, w - 2f, h - 2f), rad, rad, paint)
            paint.style = Paint.Style.FILL
            // عنصر: مثلث تشغيل أو ثقوب فيلم
            if (rnd.nextBoolean()) {
                val cx = w / 2f; val cy = h / 2f; val s = (minOf(w, h) / 5f)
                val path = Path()
                path.moveTo(cx - s * 0.5f, cy - s)
                path.lineTo(cx - s * 0.5f, cy + s)
                path.lineTo(cx + s, cy)
                path.close()
                paint.color = 0x3CCBE0FF
                c.drawPath(path, paint)
            } else {
                paint.color = 0x55081028
                var y = 10 * dp
                while (y < h - 10 * dp) {
                    c.drawRect(6 * dp, y, 12 * dp, y + 9 * dp, paint)
                    c.drawRect(w - 12 * dp, y, w - 6 * dp, y + 9 * dp, paint)
                    y += 18 * dp
                }
            }
            // لمعة علوية
            paint.shader = LinearGradient(0f, 0f, 0f, h * 0.4f, 0x33FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
            c.drawRoundRect(RectF(4f, 4f, w - 4f, h * 0.4f), rad, rad, paint)
            list.add(bmp)
        }
        tiles = list
    }

    override fun onDraw(canvas: Canvas) {
        if (tiles.isEmpty()) return
        val h = height.toFloat()
        for (col in 0 until colCount) {
            val x = colX[col]
            // الإزاحة الحالية ضمن دورة الخلية
            var off = colOffset[col] % cell
            if (off < 0) off += cell
            val idxArr = colTileIdx[col]
            var row = 0
            var y = -off - cell
            while (y < h + cell) {
                val bmp = tiles[idxArr[((row % idxArr.size) + idxArr.size) % idxArr.size]]
                canvas.drawBitmap(bmp, x, y, tilePaint)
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
        for (col in 0 until colCount) {
            colOffset[col] += colSpeed[col] * dt
        }
        invalidate()
        postOnAnimation { step() }
    }

    private fun start() {
        if (running) return
        running = true
        lastFrame = 0L
        postOnAnimation { step() }
    }

    private fun stop() {
        running = false
        lastFrame = 0L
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
