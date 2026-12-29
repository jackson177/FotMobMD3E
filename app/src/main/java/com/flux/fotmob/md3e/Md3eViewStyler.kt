package com.flux.fotmob.md3e

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.CompoundButton
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import de.robv.android.xposed.XposedHelpers

/**
 * Applies Material 3 Expressive (MD3E) shapes, pills, dynamic Flux wallpaper colors,
 * icon container styling, and press-scale animations to FotMob's native Android Views.
 */
object Md3eViewStyler {

    private const val TAG_KEY = 0x7F7E0002
    private const val TAG_DONE = 1
    private val PRESS_INTERPOLATOR = PathInterpolator(0.2f, 0f, 0f, 1f)

    fun styleTree(root: View, modulePath: String) {
        val p = FluxPalette.resolve(root.context)
        walk(root, p, modulePath, depth = 0)
    }

    private fun walk(view: View, p: FluxPalette, modulePath: String, depth: Int) {
        if (depth > 28) return
        if (NavBarStyler.isBottomNav(view) || NavBarStyler.isNavRail(view)) {
            NavBarStyler.style(view, modulePath)
            return
        }
        styleSingle(view, p)
        if (view is ViewGroup) {
            val count = view.childCount
            for (i in 0 until count) {
                val child = view.getChildAt(i) ?: continue
                walk(child, p, modulePath, depth + 1)
            }
        }
    }

    fun styleSingle(view: View, p: FluxPalette) {
        if (view.getTag(TAG_KEY) == TAG_DONE) return
        view.setTag(TAG_KEY, TAG_DONE)

        val cls = view.javaClass.name
        val dm = view.context.resources.displayMetrics
        fun dp(v: Float): Float = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, dm)

        when {
            // 1. Cards (MaterialCardView / CardView) -> expressive 24dp corners, tonal surfaceContainer, 0 elevation
            cls.contains("CardView") -> {
                trySetFloat(view, "setRadius", dp(24f))
                trySetFloat(view, "setCardElevation", 0f)
                trySetFloat(view, "setMaxCardElevation", 0f)
                trySetInt(view, "setCardBackgroundColor", p.surfaceContainer)
                trySetInt(view, "setStrokeColor", p.outlineVariant)
                trySetInt(view, "setStrokeWidth", dp(0.75f).toInt().coerceAtLeast(1))
                attachPressScale(view)
            }

            // 2. Toolbars / AppBars -> clean dynamic surface with no harsh shadow
            cls.contains("AppBarLayout") || cls.endsWith(".Toolbar") || cls.endsWith(".MaterialToolbar") -> {
                view.setBackgroundColor(p.surface)
                view.elevation = 0f
                trySetInt(view, "setTitleTextColor", p.onSurface)
                trySetInt(view, "setSubtitleTextColor", p.onSurfaceVariant)
            }

            // 3. MaterialButton -> full pill shape, Flux dynamic colors, spring press animation
            cls.contains("MaterialButton") -> {
                trySetInt(view, "setCornerRadius", dp(28f).toInt())
                trySetColorStateList(view, "setRippleColor", ColorStateList.valueOf(p.ripple))
                view.elevation = 0f
                attachPressScale(view, 0.96f)
            }

            // 4. FloatingActionButton -> MD3E rounded squircle container in primaryContainer
            cls.contains("FloatingActionButton") -> {
                view.backgroundTintList = ColorStateList.valueOf(p.primaryContainer)
                trySetColorStateList(view, "setImageTintList", ColorStateList.valueOf(p.onPrimaryContainer))
                attachPressScale(view, 0.94f)
            }

            // 5. Chips -> pill shape, dynamic secondaryContainer / surfaceContainerHigh
            cls.endsWith(".Chip") -> {
                trySetFloat(view, "setChipCornerRadius", dp(999f))
                val states = arrayOf(
                    intArrayOf(android.R.attr.state_checked),
                    intArrayOf(android.R.attr.state_selected),
                    intArrayOf(),
                )
                trySetColorStateList(
                    view,
                    "setChipBackgroundColor",
                    ColorStateList(states, intArrayOf(p.secondaryContainer, p.secondaryContainer, p.surfaceContainerHigh)),
                )
                if (view is TextView) {
                    view.setTextColor(
                        ColorStateList(states, intArrayOf(p.onSecondaryContainer, p.onSecondaryContainer, p.onSurfaceVariant)),
                    )
                }
                attachPressScale(view, 0.96f)
            }

            // 6. TabLayout -> dynamic surface + pill tab indicator in primary
            cls.endsWith(".TabLayout") -> {
                view.setBackgroundColor(p.surface)
                trySetInt(view, "setSelectedTabIndicatorColor", p.primary)
                trySetInt(view, "setSelectedTabIndicatorHeight", dp(3f).toInt())
                try {
                    val m = view.javaClass.getMethod("setTabTextColors", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                    m.invoke(view, p.onSurfaceVariant, p.primary)
                } catch (_: Throwable) {
                }
            }

            // 7. Switches (SwitchMaterial / SwitchCompat) -> dynamic M3 track & thumb colors
            cls.contains("SwitchMaterial") || cls.contains("SwitchCompat") -> {
                if (view is CompoundButton) {
                    val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
                    trySetColorStateList(
                        view,
                        "setThumbTintList",
                        ColorStateList(states, intArrayOf(p.onPrimary, p.outline)),
                    )
                    trySetColorStateList(
                        view,
                        "setTrackTintList",
                        ColorStateList(states, intArrayOf(p.primary, p.surfaceContainerHighest)),
                    )
                }
            }

            // 8. BottomSheet containers (CoordinatorLayout design_bottom_sheet)
            view.id != View.NO_ID && isResourceName(view, "design_bottom_sheet") -> {
                val bg = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setColor(p.surfaceContainer)
                    val r = dp(28f)
                    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                }
                view.background = bg
            }

            // 9. Icon buttons -> circular ripple container feedback
            view is ImageButton -> {
                attachPressScale(view, 0.92f)
            }
        }

        // 10. Remap generic FotMob dark/light/green background drawables dynamically
        // (never touches ImageView content bitmaps, team crests, photos, or cards)
        val bg = view.background
        if (bg != null) {
            remapDrawable(bg, p, dp)
        }

        // 11. Accent-tint green TextViews (e.g., live indicators / active labels) safely
        if (view is TextView && !cls.contains("Chip") && !cls.contains("MaterialButton")) {
            val current = view.currentTextColor
            FluxPalette.remapAccent(current, p)?.let { mapped ->
                view.setTextColor(mapped)
            }
            if (isResourceName(view, "title") || isResourceName(view, "header")) {
                view.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            }
        }

        // 12. Never recolor regular ImageView photos/crests; only recolor solid-tinted vector UI icons if accent green
        if (view is ImageView && view.imageTintList != null) {
            val tint = view.imageTintList!!.defaultColor
            FluxPalette.remapAccent(tint, p)?.let { mapped ->
                view.imageTintList = ColorStateList.valueOf(mapped)
            }
        }
    }

    private fun remapDrawable(drawable: android.graphics.drawable.Drawable, p: FluxPalette, dp: (Float) -> Float) {
        when (drawable) {
            is ColorDrawable -> {
                FluxPalette.remapBackground(drawable.color, p)?.let { mapped ->
                    drawable.color = mapped
                }
            }
            is GradientDrawable -> {
                drawable.color?.defaultColor?.let { c ->
                    FluxPalette.remapBackground(c, p)?.let { mapped ->
                        drawable.setColor(mapped)
                    }
                }
            }
            is LayerDrawable -> {
                for (i in 0 until drawable.numberOfLayers) {
                    remapDrawable(drawable.getDrawable(i), p, dp)
                }
            }
            is RippleDrawable -> {
                drawable.setColor(ColorStateList.valueOf(p.ripple))
                for (i in 0 until drawable.numberOfLayers) {
                    remapDrawable(drawable.getDrawable(i), p, dp)
                }
            }
            is StateListDrawable -> {
                // Only mutate current visible state to avoid unintended side effects
                drawable.current?.let { if (it !== drawable) remapDrawable(it, p, dp) }
            }
        }
    }

    private fun attachPressScale(view: View, scaleDown: Float = 0.97f) {
        if (!view.isClickable && !view.isLongClickable) return
        val existingListener = try {
            XposedHelpers.getObjectField(
                XposedHelpers.getObjectField(view, "mListenerInfo"),
                "mOnTouchListener",
            ) as? View.OnTouchListener
        } catch (_: Throwable) {
            null
        }
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().scaleX(scaleDown).scaleY(scaleDown)
                        .setDuration(90L).setInterpolator(PRESS_INTERPOLATOR).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f)
                        .setDuration(180L).setInterpolator(PRESS_INTERPOLATOR).start()
                }
            }
            existingListener?.onTouch(v, event) ?: false
        }
    }

    private fun isResourceName(view: View, target: String): Boolean {
        if (view.id == View.NO_ID) return false
        return try {
            view.resources.getResourceEntryName(view.id).contains(target, ignoreCase = true)
        } catch (_: Throwable) {
            false
        }
    }

    private fun trySetFloat(target: Any, method: String, value: Float) {
        try {
            target.javaClass.getMethod(method, Float::class.javaPrimitiveType).invoke(target, value)
        } catch (_: Throwable) {
        }
    }

    private fun trySetInt(target: Any, method: String, value: Int) {
        try {
            target.javaClass.getMethod(method, Int::class.javaPrimitiveType).invoke(target, value)
        } catch (_: Throwable) {
        }
    }

    private fun trySetColorStateList(target: Any, method: String, value: ColorStateList) {
        try {
            target.javaClass.getMethod(method, ColorStateList::class.java).invoke(target, value)
        } catch (_: Throwable) {
        }
    }
}
