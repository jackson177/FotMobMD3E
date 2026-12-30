package com.flux.fotmob.md3e

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.ViewGroup
import android.widget.ImageView
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Leave gesture handling, accessibility and animation callbacks with SwipeRefreshLayout. */
internal class ExpressiveRefresh private constructor(
    private val circle: ImageView,
    palette: FluxPalette
) : Drawable() {
    companion object {
        fun install(host: ViewGroup, palette: FluxPalette) {
            // The bundled AndroidX circle and progress drawable have obfuscated names.
            for (index in 0 until host.childCount) {
                val image = host.getChildAt(index) as? ImageView ?: continue
                if (image.drawable !is Animatable || image.foreground != null) continue
                image.foreground = ExpressiveRefresh(image, palette)
                return
            }
        }

        private const val POINTS = 120
        private val x = FloatArray(POINTS) { cos(it * 2 * PI / POINTS).toFloat() }
        private val y = FloatArray(POINTS) { sin(it * 2 * PI / POINTS).toFloat() }
        // Equal angle samples let adjacent shapes interpolate without crossing edges.
        private val shapes = listOf(10 to .10, 4 to .13, 6 to .085, 3 to .11, 8 to .12).map { (lobes, depth) ->
            FloatArray(POINTS) {
                val angle = it * 2 * PI / POINTS + PI / 2
                ((1 + depth * cos(angle * lobes)) / (1 + depth)).toFloat()
            }
        }
    }

    private val container = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.surfaceContainerHighest }
    private val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.primary }
    private val outline = Path()
    private var started = -1L

    override fun draw(canvas: Canvas) {
        val radius = min(bounds.width(), bounds.height()) * .5f
        if (radius <= 0f) return
        val running = (circle.drawable as? Animatable)?.isRunning == true
        val now = SystemClock.uptimeMillis()
        if (!running) started = -1L else if (started < 0L) started = now
        val animate = ValueAnimator.areAnimatorsEnabled()
        val pull = ((circle.top + circle.height) / (64f * circle.resources.displayMetrics.density))
            .coerceIn(0f, 1f)
        val progress = when {
            !animate -> 0f
            running -> ((now - started) % (650L * shapes.size)) / 650f
            else -> 0f
        }
        val index = progress.toInt()
        val from = shapes[index]
        val to = shapes[(index + 1) % shapes.size]
        val t = (progress - index).coerceIn(0f, 1f)
        val mix = t * t * (3 - 2 * t)
        val scale = if (running || !animate) 1f else 1f - (1f - pull) * (1f - pull)
        val size = radius * .78f * scale
        val save = canvas.save()
        canvas.translate(bounds.exactCenterX(), bounds.exactCenterY())
        // Cover the arrow without replacing AndroidX's drawable. Its invalidations
        // drive our frames too, so no second animator survives a cancelled refresh.
        canvas.drawCircle(0f, 0f, radius, container)
        canvas.rotate(if (!running && animate) (pull - 1f) * 108f else progress * 144f)
        outline.rewind()
        for (i in 0 until POINTS) {
            val r = size * (from[i] + (to[i] - from[i]) * mix)
            if (i == 0) outline.moveTo(x[i] * r, y[i] * r)
            else outline.lineTo(x[i] * r, y[i] * r)
        }
        outline.close()
        canvas.drawPath(outline, accent)
        canvas.restoreToCount(save)
    }

    override fun setAlpha(alpha: Int) {
        container.alpha = alpha
        accent.alpha = alpha
        invalidateSelf()
    }
    override fun setColorFilter(filter: ColorFilter?) {
        container.colorFilter = filter
        accent.colorFilter = filter
        invalidateSelf()
    }
    @Deprecated("Legacy Drawable API")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
