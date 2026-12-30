package com.flux.fotmob.md3e

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

internal enum class ActionIcon { CALENDAR, SEARCH, OVERFLOW, MATCHES, NEWS, LEAGUES }

internal class FluxGlyph(
    private val icon: ActionIcon,
    private val size: Int,
    color: Int,
) : Drawable() {
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        strokeWidth = 2f
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
    }

    private var filled = false
    private var detailColor = color

    fun setNavigationState(selected: Boolean, color: Int, container: Int) {
        if (filled == selected && pen.color == color && detailColor == container) return
        filled = selected
        detailColor = container
        pen.color = color
        invalidateSelf()
    }

    override fun getIntrinsicWidth() = size
    override fun getIntrinsicHeight() = size

    override fun draw(canvas: Canvas) {
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(bounds.width() / 24f, bounds.height() / 24f)
        val ink = pen.color
        pen.style = Paint.Style.STROKE
        when (icon) {
            ActionIcon.MATCHES -> {
                if (filled) pen.style = Paint.Style.FILL_AND_STROKE
                canvas.drawRoundRect(2f, 4.5f, 22f, 19.5f, 2.5f, 2.5f, pen)
                if (filled) {
                    pen.style = Paint.Style.STROKE
                    pen.color = detailColor
                }
                canvas.drawCircle(12f, 12f, 3f, pen)
                canvas.drawLine(12f, 5f, 12f, 9f, pen)
                canvas.drawLine(12f, 15f, 12f, 19f, pen)
                canvas.drawLine(5f, 10f, 5f, 14f, pen)
                canvas.drawLine(19f, 10f, 19f, 14f, pen)
            }
            ActionIcon.NEWS -> {
                if (filled) pen.style = Paint.Style.FILL_AND_STROKE
                canvas.drawRoundRect(3f, 3f, 21f, 21f, 3f, 3f, pen)
                if (filled) {
                    pen.style = Paint.Style.STROKE
                    pen.color = detailColor
                }
                canvas.drawLine(13f, 8f, 17f, 8f, pen)
                canvas.drawLine(13f, 12f, 17f, 12f, pen)
                canvas.drawLine(7f, 16f, 17f, 16f, pen)
                pen.style = Paint.Style.FILL
                canvas.drawRoundRect(6f, 7f, 10.5f, 13f, 1f, 1f, pen)
                pen.style = Paint.Style.STROKE
            }
            ActionIcon.LEAGUES -> {
                if (filled) {
                    pen.style = Paint.Style.FILL
                    canvas.drawRect(6f, 3f, 18f, 9f, pen)
                    canvas.drawArc(6f, 3f, 18f, 15f, 0f, 180f, true, pen)
                    canvas.drawRoundRect(8f, 19f, 16f, 21f, 1f, 1f, pen)
                    pen.style = Paint.Style.STROKE
                }
                canvas.drawLine(6f, 3f, 18f, 3f, pen)
                canvas.drawLine(6f, 3f, 6f, 9f, pen)
                canvas.drawLine(18f, 3f, 18f, 9f, pen)
                canvas.drawArc(6f, 3f, 18f, 15f, 0f, 180f, false, pen)
                canvas.drawArc(2f, 1f, 11f, 12f, 90f, 90f, false, pen)
                canvas.drawArc(13f, 1f, 22f, 12f, 0f, 90f, false, pen)
                canvas.drawLine(2f, 6f, 6f, 6f, pen)
                canvas.drawLine(18f, 6f, 22f, 6f, pen)
                canvas.drawLine(12f, 15f, 12f, 21f, pen)
                canvas.drawLine(8f, 21f, 16f, 21f, pen)
            }
            ActionIcon.SEARCH -> {
                canvas.drawCircle(10f, 10f, 6.5f, pen)
                canvas.drawLine(14.8f, 14.8f, 20.5f, 20.5f, pen)
            }
            ActionIcon.CALENDAR -> {
                canvas.drawRoundRect(3.5f, 4.5f, 20.5f, 21f, 3f, 3f, pen)
                canvas.drawLine(7.5f, 2.5f, 7.5f, 6f, pen)
                canvas.drawLine(16.5f, 2.5f, 16.5f, 6f, pen)
                canvas.drawLine(4f, 9f, 20f, 9f, pen)
                pen.style = Paint.Style.FILL
                canvas.drawRoundRect(12f, 12f, 17f, 17f, 1.4f, 1.4f, pen)
                pen.style = Paint.Style.STROKE
            }
            ActionIcon.OVERFLOW -> {
                pen.style = Paint.Style.FILL
                for (y in 5..19 step 7) canvas.drawCircle(12f, y.toFloat(), 2f, pen)
            }
        }
        pen.color = ink
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        pen.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        pen.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
