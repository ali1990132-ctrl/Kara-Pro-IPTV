package com.mtlive.iptv.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import kotlin.random.Random

/**
 * خلفية متحركة: جدار أغلفة أفلام (بوسترات حقيقية من كتالوج المستخدم) تنزلق بأعمدة
 * بعضها صاعد وبعضها نازل، بشكل متناسق. قبل تحميل البوسترات تظهر أيقونات أفلام مرسومة.
 */
class PosterWallView @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null)
    : View(ctx, attrs) {

    private val dp = resources.displayMetrics.density
    private val tileW = (100 * dp)
    private val tileH = tileW * 1.5f
    private val gap = (10 * dp)
    private val cell = tileH + gap
    private val rad = 12 * dp

    private var fallback: List<Bitmap> = emptyList()
    private val posters = ArrayList<Bitmap>()
    private var pendingUrls: List<String>? = null
    private var requested = false

    private var colCount = 0
    private var colX = FloatArray(0)
    private var colSpeed = FloatArray(0)
    private var colOffset = FloatArray(0)
    private var colTileIdx = Array(0) { IntArray(0) }

    private val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 240 }
    private var lastFrame = 0L
    private var running = false

    private val palette = arrayOf(
        intArrayOf(0xFF2E6BFF.toInt(), 0xFF0E255E.toInt()),
        intArrayOf(0xFF6A3BC8.toInt(), 0xFF1E1046.toInt()),
        intArrayOf(0xFF1296C8.toInt(), 0xFF06303F.toInt()),
        intArrayOf(0xFFC84B6E.toInt(), 0xFF3A1322.toInt()),
        intArrayOf(0xFFD08A2A.toInt(), 0xFF3E260C.toInt()),
        intArrayOf(0xFF2BB0A0.toInt(), 0xFF0C3A34.toInt())
    )

    /** يستلم روابط أغلفة الأفلام من الكتالوج */
    fun setPosters(urls: List<String>) {
        val clean = urls.filter { it.isNotBlank() }.distinct()
        if (clean.isEmpty()) return
        if (tileW <= 0f || !isAttachedToWindow) { pendingUrls = clean; return }
        if (requested) return
        requested = true
        val pick = clean.shuffled(Random(5)).take(24)
        val loader = context.imageLoader
        val w = tileW.toInt(); val h = tileH.toInt()
        for (u in pick) {
            val req = ImageRequest.Builder(context)
                .data(u)
                .size(w, h)
                .allowHardware(false)
                .target(onSuccess = { d: Drawable -> addPoster(d) }, onError = {})
                .build()
            loader.enqueue(req)
        }
    }

    private fun addPoster(d: Drawable) {
        try {
            val src = d.toBitmap()
            posters.add(cropRounded(src))
            invalidate()
        } catch (e: Throwable) { }
    }

    private fun cropRounded(src: Bitmap): Bitmap {
        val w = tileW.toInt(); val h = tileH.toInt()
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // قص مركزي (center-crop)
        val scale = maxOf(w.toFloat() / src.width, h.toFloat() / src.height)
        val m = Matrix().apply {
            setScale(scale, scale)
            postTranslate((w - src.width * scale) / 2f, (h - src.height * scale) / 2f)
        }
        val shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        shader.setLocalMatrix(m)
        paint.shader = shader
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), rad, rad, paint)
        // إطار خفيف للتناسق
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * dp
        paint.color = 0x55BFD8FF
        c.drawRoundRect(RectF(1f, 1f, w - 1f, h - 1f), rad, rad, paint)
        return out
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        if (w <= 0 || h <= 0) return
        buildFallback()
        colCount = (w / (tileW + gap)).toInt().coerceAtLeast(1) + 1
        val spread = (w - gap) / colCount
        colX = FloatArray(colCount) { gap / 2 + it * spread }
        val rnd = Random(11)
        colSpeed = FloatArray(colCount) { (20f + rnd.nextFloat() * 22f) * dp * (if (it % 2 == 0) 1f else -1f) }
        colOffset = FloatArray(colCount) { rnd.nextFloat() * cell }
        val rowsNeeded = (h / cell).toInt() + 4
        colTileIdx = Array(colCount) { IntArray(rowsNeeded) { rnd.nextInt(64) } }
        pendingUrls?.let { val u = it; pendingUrls = null; setPosters(u) }
        if (isShown) start()
    }

    private fun buildFallback() {
        val w = tileW.toInt(); val h = tileH.toInt()
        val list = ArrayList<Bitmap>(palette.size)
        for (p in palette) {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), p[0], p[1], Shader.TileMode.CLAMP)
            c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), rad, rad, paint)
            paint.shader = null
            paint.color = 0x66000000
            c.drawRect(0f, h * 0.74f, w.toFloat(), h.toFloat(), paint)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f * dp; paint.color = 0x55BFD8FF
            c.drawRoundRect(RectF(2f, 2f, w - 2f, h - 2f), rad, rad, paint)
            paint.style = Paint.Style.FILL
            val cx = w / 2f; val cy = h * 0.42f; val rr = minOf(w, h) * 0.17f
            paint.color = 0xCCEFF5FF.toInt(); c.drawCircle(cx, cy, rr, paint)
            val tri = Path(); tri.moveTo(cx - rr * 0.42f, cy - rr * 0.6f); tri.lineTo(cx - rr * 0.42f, cy + rr * 0.6f); tri.lineTo(cx + rr * 0.72f, cy); tri.close()
            paint.color = 0xFF0A1C44.toInt(); c.drawPath(tri, paint)
            list.add(bmp)
        }
        fallback = list
    }

    override fun onDraw(canvas: Canvas) {
        val source = if (posters.size >= 6) posters else fallback
        if (source.isEmpty()) return
        val n = source.size
        val h = height.toFloat()
        for (col in 0 until colCount) {
            val x = colX[col]
            var off = colOffset[col] % cell
            if (off < 0) off += cell
            val idxArr = colTileIdx[col]
            var row = 0
            var y = -off - cell
            while (y < h + cell) {
                val pick = idxArr[((row % idxArr.size) + idxArr.size) % idxArr.size] % n
                canvas.drawBitmap(source[pick], x, y, tilePaint)
                y += cell
                row++
            }
        }
    }

    private fun step() {
        if (!running) return
        val now = System.nanoTime()
        val elapsed = if (lastFrame == 0L) 0L else now - lastFrame
        // ~30 إطار بالثانية يكفي للحركة الهادئة ويخفف الحمل على الجهاز
        if (lastFrame != 0L && elapsed < 32_000_000L) { postOnAnimation { step() }; return }
        val dt = if (lastFrame == 0L) 0f else elapsed / 1_000_000_000f
        lastFrame = now
        for (col in 0 until colCount) colOffset[col] += colSpeed[col] * dt
        invalidate()
        postOnAnimation { step() }
    }

    private fun start() {
        if (running || colCount == 0) return
        running = true; lastFrame = 0L
        postOnAnimation { step() }
    }

    private fun stop() { running = false; lastFrame = 0L }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (isShown) start() }
    override fun onWindowVisibilityChanged(v: Int) { super.onWindowVisibilityChanged(v); if (v == VISIBLE) start() else stop() }
    override fun onDetachedFromWindow() { stop(); super.onDetachedFromWindow() }
}
