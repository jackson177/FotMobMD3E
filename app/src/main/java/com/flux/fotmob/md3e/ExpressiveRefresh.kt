package com.flux.fotmob.md3e

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.view.View
import android.view.animation.LinearInterpolator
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
                image.foreground = indicator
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
    private var spinning = false
    private var fullSize = false
    private var finishing: ValueAnimator? = null

    // Two full turns per five morphs keeps the loop continuous.
    private val rotation = ValueAnimator.ofFloat(0f, shapes.size.toFloat()).apply {
        duration = 800L * shapes.size
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            if (!circle.isAttachedToWindow || circle.windowVisibility != View.VISIBLE ||
                (circle.parent as? View)?.isShown != true) {
                spinning = false
                fullSize = false
                it.cancel()
            } else {
                phase = it.animatedValue as Float
                this@ExpressiveRefresh.invalidateSelf()
            }
        }
    }

    private fun watch(host: ViewGroup) {
        fun reset() {
            rotation.cancel()
            finishing?.cancel()
            spinning = false
            fullSize = false
            phase = 0f
        }
        circle.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) = reset()
        })
        // Observe the parent because the child becomes GONE on completion.
        host.beforeDrawWhileAttached {
            val visible = circle.visibility == View.VISIBLE
            val running = visible && (circle.drawable as? Animatable)?.isRunning == true
            // Enlarge the native 40dp disc around its center without changing
            // AndroidX's drag threshold, offsets, or scale-in/scale-out frames.
            val diameter = min(circle.width, circle.height)
            val inset = if (visible && diameter > 0) {
                val target = (48f * circle.resources.displayMetrics.density + .5f).toInt()
                ((target - diameter) / 2).coerceAtLeast(0)
            } else 0
            if (inset > 0 && circle.scaleX == 1f && circle.scaleY == 1f) {
                val enlarged = 1f + 2f * inset / diameter
                circle.scaleX = enlarged
                circle.scaleY = enlarged
            }
            if (!ValueAnimator.areAnimatorsEnabled()) {
                if (spinning || finishing != null) reset()
                return@beforeDrawWhileAttached
            }
            if (running && !spinning) {
                finishing?.cancel()
                spinning = true
                fullSize = false
                rotation.start()
            }
            if (running && rotation.isStarted && circle.scaleX >= .99f && circle.width > 0) {
                fullSize = true
                // Save the last visible position before AndroidX moves the circle offscreen.
                tail.setBounds(circle.left - inset, circle.top - inset,
                    circle.right + inset, circle.bottom + inset)
            }
            if (spinning && fullSize && finishing == null && (!running || circle.scaleX < .99f)) {
                rotation.cancel()
                finish(host)
            }
            if (!running && spinning) {
                rotation.cancel()
                spinning = false
                fullSize = false
            }
            if (visible && !running && circle.scaleX >= .99f && circle.top < 0) finishing?.cancel()
        }
    }

    // Draw the last morph on the parent so native scale-down cannot cut it short.
    // The overlay is a drawable only and cannot intercept the next gesture.
    private var exitScale = 1f
    private var exitPhase = 0f
    private val tail = object : Drawable() {
        override fun draw(canvas: Canvas) {
            render(canvas, bounds, exitPhase, exitPhase * 144f, 1f, exitScale)
        }
        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(filter: ColorFilter?) = Unit
        @Deprecated("Legacy Drawable API")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private fun finish(host: ViewGroup) {
        fullSize = false
        val start = phase
        val target = kotlin.math.ceil(start + .65f)
        exitScale = 1f
        exitPhase = start
        host.overlay.add(tail)
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 640L
            interpolator = LinearInterpolator()
            addUpdateListener {
                val t = it.animatedFraction
                val turn = (t / .88f).coerceAtMost(1f)
                exitPhase = start + (target - start) * turn * (1.25f - .25f * turn)
                val shrink = ((t - .58f) / .42f).coerceIn(0f, 1f)
                exitScale = 1f - shrink * shrink * (3f - 2f * shrink)
                tail.invalidateSelf()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    host.overlay.remove(tail)
                    finishing = null
                }
            })
        }
        finishing = animator
        animator.start()
    }

    override fun draw(canvas: Canvas) {
        val pull = ((circle.top + circle.height) / (64f * circle.resources.displayMetrics.density))
            .coerceIn(0f, 1f)
        val dragging = !spinning && ValueAnimator.areAnimatorsEnabled()
        val progress = if (spinning) phase else 0f
        val angle = if (dragging) (pull - 1f) * 144f else progress * 144f
        val scale = if (dragging) 1f - (1f - pull) * (1f - pull) else 1f
        render(canvas, bounds, progress, angle, scale, 1f)
    }

    private fun render(canvas: Canvas, bounds: android.graphics.Rect, progress: Float,
                       angle: Float, scale: Float, outerScale: Float) {
        val radius = min(bounds.width(), bounds.height()) * .5f * outerScale
        if (radius <= 0f) return
        val index = progress.toInt() % shapes.size
        val from = shapes[index]
        val to = shapes[(index + 1) % shapes.size]
        val t = progress % 1f
        val mix = t * t * (3 - 2 * t)
        val size = radius * .78f * scale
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
