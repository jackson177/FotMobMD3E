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
import android.view.View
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
                val indicator = ExpressiveRefresh(image, palette)
                indicator.watch(host)
                return
            }
        }

        private const val POINTS = 120
        private val x = FloatArray(POINTS) { cos(it * 2 * PI / POINTS).toFloat() }
        private val y = FloatArray(POINTS) { sin(it * 2 * PI / POINTS).toFloat() }
        // Equal angle samples let adjacent shapes interpolate without crossing edges.
        private val shapes = listOf(10 to .12, 4 to .17, 6 to .14, 3 to .16, 8 to .14).map { (lobes, depth) ->
            FloatArray(POINTS) {
                val angle = it * 2 * PI / POINTS + PI / 2
                ((1 + depth * cos(angle * lobes)) / (1 + depth)).toFloat()
            }
        }
    }

    private val container = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.surfaceContainerHighest }
    private val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.primary }
    private val outline = Path()
    private var phase = 0f
    private var angle = 0f
    private var scale = 1f

    // AndroidX still drives the pull, settling and refresh callback. A single
    // parent overlay owns the pixels from first drag to final dismissal.
    private fun watch(host: ViewGroup) {
        var attached = false
        var originalAlpha = 1f
        var started = -1L
        var ending = -1L
        var finalPhase = 0f
        val density = circle.resources.displayMetrics.density

        fun clear() {
            if (attached) {
                host.overlay.remove(this@ExpressiveRefresh)
                circle.alpha = originalAlpha
                attached = false
            }
            started = -1L
            ending = -1L
        }
        circle.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) = clear()
        })
        host.beforeDrawWhileAttached {
            val visible = circle.visibility == View.VISIBLE && circle.width > 0
            val running = visible && (circle.drawable as? Animatable)?.isRunning == true
            val animate = ValueAnimator.areAnimatorsEnabled()
            val now = SystemClock.uptimeMillis()
            if (visible) {
                if (!attached) {
                    originalAlpha = circle.alpha
                    host.overlay.add(this@ExpressiveRefresh)
                    attached = true
                }
                if (circle.alpha != 0f) circle.alpha = 0f
                val r = (24f * density + .5f).toInt()
                val cx = circle.left + circle.width / 2
                val cy = circle.top + circle.height / 2
                setBounds(cx - r, cy - r, cx + r, cy + r)
                ending = -1L
                if (running) {
                    if (started < 0L) started = now
                    phase = if (animate) ((now - started) % (800L * shapes.size)) / 800f else 0f
                    angle = phase * 144f
                    scale = 1f
                } else {
                    started = -1L
                    val pull = (circle.bottom / (64f * density)).coerceIn(0f, 1f)
                    phase = 0f
                    angle = if (animate) (pull - 1f) * 144f else 0f
                    scale = min(circle.scaleX, 1f) * (1f - (1f - pull) * (1f - pull))
                }
            } else if (started >= 0L && animate) {
                // Hold the last bounds when AndroidX resets its child offscreen.
                if (ending < 0L) {
                    ending = now
                    finalPhase = phase
                }
                val t = ((now - ending) / 600f).coerceAtMost(1f)
                if (t == 1f) {
                    clear()
                    return@beforeDrawWhileAttached
                }
                val turn = (t / .9f).coerceAtMost(1f)
                phase = finalPhase + (kotlin.math.ceil(finalPhase + .55f) - finalPhase) *
                    turn * (1.2f - .2f * turn)
                angle = phase * 144f
                val shrink = ((t - .5f) * 2f).coerceAtLeast(0f)
                scale = 1f - shrink * shrink * (3f - 2f * shrink)
            } else {
                clear()
                return@beforeDrawWhileAttached
            }
            if (animate && started >= 0L) {
                invalidateSelf()
                host.postInvalidateOnAnimation()
            }
        }
    }

    override fun draw(canvas: Canvas) {
        val progress = phase
        val radius = min(bounds.width(), bounds.height()) * .5f * scale
        if (radius <= 0f) return
        val index = progress.toInt() % shapes.size
        val from = shapes[index]
        val to = shapes[(index + 1) % shapes.size]
        val t = progress % 1f
        val mix = t * t * (3 - 2 * t)
        val size = radius * .78f
        val save = canvas.save()
        canvas.translate(bounds.exactCenterX(), bounds.exactCenterY())
        canvas.drawCircle(0f, 0f, radius, container)
        canvas.rotate(angle)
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
