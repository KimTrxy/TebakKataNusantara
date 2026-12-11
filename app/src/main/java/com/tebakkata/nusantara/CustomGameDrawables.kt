package com.tebakkata.nusantara

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable

class BatikBackgroundDrawable : Drawable() {
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val motifPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.parseColor("#181565C0")
    }
    private val parangPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
        color = Color.parseColor("#221565C0")
    }

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0f || h <= 0f) return

        bgPaint.shader = LinearGradient(
            0f, 0f, 0f, h,
            Color.parseColor("#EAF5FD"),
            Color.parseColor("#CFE6F9"),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // Motif Batik Kawung halus di bagian atas
        val step = w / 6f
        val maxY = h * 0.42f
        var y = step * 0.5f
        while (y < maxY) {
            var x = step * 0.5f
            while (x < w) {
                val r = step * 0.34f
                canvas.drawOval(RectF(x - r, y - r * 0.55f, x + r, y + r * 0.55f), motifPaint)
                canvas.drawOval(RectF(x - r * 0.55f, y - r, x + r * 0.55f, y + r), motifPaint)
                canvas.drawCircle(x, y, 4f, motifPaint)
                x += step
            }
            y += step
        }

        // Motif Batik Parang diagonal di sudut kiri bawah & kanan bawah
        for (i in 0..5) {
            val offset = i * (w * 0.085f)
            // Kiri bawah
            val pathLeft = Path().apply {
                moveTo(0f, h * 0.72f + offset)
                quadTo(w * 0.14f, h * 0.75f + offset, w * 0.24f + offset * 0.5f, h)
            }
            canvas.drawPath(pathLeft, parangPaint)

            // Kanan bawah
            val pathRight = Path().apply {
                moveTo(w, h * 0.72f + offset)
                quadTo(w * 0.86f, h * 0.75f + offset, w * 0.76f - offset * 0.5f, h)
            }
            canvas.drawPath(pathRight, parangPaint)
        }
    }

    override fun setAlpha(alpha: Int) { bgPaint.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { bgPaint.colorFilter = colorFilter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

class LevelPlaqueDrawable : Drawable() {
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#8C500E")
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val outerStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = Color.parseColor("#9A5B13")
    }
    private val innerHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.parseColor("#FFF4C2")
    }

    private fun buildCrestPath(w: Float, h: Float, inset: Float, yShift: Float): Path {
        val left = inset
        val right = w - inset
        val bottom = h - inset + yShift
        val shoulderY = h * 0.28f + inset * 0.5f + yShift
        val archTopY = inset + yShift
        val shoulderX1 = w * 0.14f
        val shoulderX2 = w * 0.86f
        val r = 22f

        return Path().apply {
            moveTo(left + r, shoulderY)
            lineTo(shoulderX1, shoulderY)
            quadTo(w * 0.5f, archTopY - (h * 0.14f), shoulderX2, shoulderY)
            lineTo(right - r, shoulderY)
            quadTo(right, shoulderY, right, shoulderY + r)
            lineTo(right, bottom - r)
            quadTo(right, bottom, right - r, bottom)
            lineTo(left + r, bottom)
            quadTo(left, bottom, left, bottom - r)
            lineTo(left, shoulderY + r)
            quadTo(left, shoulderY, left + r, shoulderY)
            close()
        }
    }

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0f || h <= 0f) return

        // Bayangan 3D bawah
        canvas.drawPath(buildCrestPath(w, h - 6f, 2f, 6f), shadowPaint)

        // Badan plakat emas
        val mainPath = buildCrestPath(w, h - 6f, 2f, 0f)
        fillPaint.shader = LinearGradient(
            0f, 0f, 0f, h,
            Color.parseColor("#FAD470"),
            Color.parseColor("#D4902A"),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(mainPath, fillPaint)
        canvas.drawPath(mainPath, outerStrokePaint)

        // Garis kilau bagian dalam
        val innerPath = buildCrestPath(w, h - 6f, 6f, 0f)
        canvas.drawPath(innerPath, innerHighlightPaint)
    }

    override fun setAlpha(alpha: Int) { fillPaint.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { fillPaint.colorFilter = colorFilter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}