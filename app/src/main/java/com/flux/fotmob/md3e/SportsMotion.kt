package com.flux.fotmob.md3e

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.StateListAnimator
import android.animation.ValueAnimator
import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.TextView
import android.widget.ImageView
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers

/** Observe native clicks without taking ownership of navigation, drag or back. */
internal object SportsMotion {
    private const val ACTION = 0x7F7E0072
    private data class Origin(val at: Long, val home: String, val away: String, val bounds: List<Rect>)
    private var pending: Origin? = null

    fun install() {
        runCatching {
            XposedHelpers.findAndHookMethod(View::class.java, "performClick", object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    val v = param.thisObject as? View ?: return
                    if (!v.hasOnClickListeners() || !v.isEnabled) return
                    runCatching {
                        when (val action = v.getTag(ACTION)) {
                            is View -> {
                                PillFeedback.tick(v)
                                pending = origin(action)
                            }
                            "tick" -> PillFeedback.tick(v)
                            "league" -> {
                                PillFeedback.tick(v)
                                if (ValueAnimator.areAnimatorsEnabled()) {
                                    v.scaleY = .91f
                                    v.animate().scaleY(1f).setDuration(340)
                                        .setInterpolator(OvershootInterpolator(1.45f)).start()
                                }
                            }
                        }
                        Unit
                    }
                }
            })
        }
    }

    fun press(v: View) {
        if (!v.isClickable) return
        if (v.getTag(ACTION) == null) v.setTag(ACTION, "tick")
        if (v.stateListAnimator != null || v.javaClass.name.endsWith("CardView")) return
        fun scale(to: Float, ms: Long) = ObjectAnimator.ofPropertyValuesHolder(v,
            PropertyValuesHolder.ofFloat(View.SCALE_X, to),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, to)).setDuration(ms)
        v.stateListAnimator = StateListAnimator().apply {
            addState(intArrayOf(android.R.attr.state_pressed), scale(.982f, 85))
            addState(intArrayOf(), scale(1f, 160))
        }
    }

    fun league(row: View) {
        row.setTag(ACTION, "league")
        row.findViewById<View>(row.hostId("imageView_toggle"))?.setTag(ACTION, "league")
    }

    fun fixture(row: View) {
        fun mark(v: View?) {
            if (v == null || !v.isClickable) return
            v.setTag(ACTION, row)
            press(v)
        }
        mark(row)
        mark(row.findViewById<View>(row.hostId("matchContent")))
        mark(row.parent as? View)
    }

    private fun View.label(id: String) = (findViewById<View>(hostId(id)) as? TextView)?.text?.toString().orEmpty()

    private fun origin(row: View): Origin? {
        val bounds = listOf("imageView_teamLogoHome", "imageView_teamLogoAway").map {
            val logo = row.findViewById<View>(row.hostId(it)) ?: return null
            val rect = Rect()
            if (!logo.getGlobalVisibleRect(rect) || rect.height() < logo.height) return null
            rect
        }
        return Origin(SystemClock.uptimeMillis(), row.label("textView_homeTeam"),
            row.label("textView_awayTeam"), bounds)
    }

    fun enter(panel: View) {
        val source = pending ?: return
        pending = null
        if (!ValueAnimator.areAnimatorsEnabled() || source.home.isBlank() || source.away.isBlank()) return
        val home = panel.findViewById<View>(panel.hostId("imageView_teamLogoHome")) as? ImageView ?: return
        val away = panel.findViewById<View>(panel.hostId("imageView_awayTeam")) as? ImageView ?: return
        // Wait briefly for the bound names and both drawables. Don't replay a
        // previous fixture's transition after a slow load or a different click.
        fun ready() {
            if (SystemClock.uptimeMillis() - source.at > 1200 || !panel.isShown) return
            if (home.drawable == null || away.drawable == null || !panel.isLaidOut ||
                source.home != panel.label("textView_homeTeam") || source.away != panel.label("textView_awayTeam")) {
                panel.postDelayed({ ready() }, 40L)
                return
            }
            listOf(home, away).forEachIndexed { i, logo ->
                val target = Rect()
                if (!logo.getGlobalVisibleRect(target) || target.height() <= 0) return@forEachIndexed
                // TableLayout gives the image the full width of the team column.
                // Fit the overlay to the same square as the visible crest.
                val size = minOf(target.width(), target.height())
                val x = target.centerX() - size / 2
                val y = target.centerY() - size / 2
                target.set(x, y, x + size, y + size)
                val sourceRect = source.bounds[i]
                // Animate an overlay copy so the app bar cannot clip the moving crest.
                val copy = logo.drawable?.constantState?.newDrawable(logo.resources)?.mutate() ?: return@forEachIndexed
                val root = panel.rootView
                root.overlay.add(copy)
                val oldAlpha = logo.alpha
                logo.alpha = 0f
                ValueAnimator.ofObject(android.animation.RectEvaluator(), sourceRect, target).apply {
                    duration = 265
                    addUpdateListener { copy.bounds = it.animatedValue as Rect }
                    addListener(object : android.animation.AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: android.animation.Animator) {
                            root.overlay.remove(copy)
                            logo.alpha = oldAlpha
                        }
                    })
                    start()
                }
            }
        }
        panel.post { ready() }
    }
}
