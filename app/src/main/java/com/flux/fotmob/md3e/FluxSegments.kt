package com.flux.fotmob.md3e

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewGroup
import kotlin.math.roundToInt

/** Flux Phone Recents geometry, including the reference's 3dp row spacing. */
internal class FluxSegments(host: View, private val p: FluxPalette, private val contentHeight: Int = 76) {
    private class Binding(val bottomPadding: Int) {
        var color = 0
        var position = -1
        var drawable: InsetDrawable? = null
    }

    private val density = host.resources.displayMetrics.density
    private fun px(dp: Int) = (dp * density).roundToInt()
    val edge = px(14)
    val avatar = px(54)
    val gap = px(3)
    private val minHeight = px(contentHeight) + gap
    private val outer = px(minOf(27, contentHeight / 2)).toFloat()
    private val inner = px(4).toFloat()

    fun align(view: View, existingInset: Int) {
        val lp = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        val margin = (edge - existingInset).coerceAtLeast(0)
        if (lp.marginStart == margin && lp.marginEnd == margin) return
        lp.marginStart = margin
        lp.marginEnd = margin
        view.layoutParams = lp
    }

    fun bind(row: View, first: Boolean, last: Boolean, fixedHeight: Boolean = false, color: Int = p.surfaceContainer): Boolean {
        val binding = row.getTag(BINDING) as? Binding ?: Binding(row.paddingBottom).also {
            row.setTag(BINDING, it)
            row.elevation = 0f
            if (row.minimumHeight < minHeight) row.minimumHeight = minHeight
            if (fixedHeight && row.layoutParams.height in 1 until minHeight) {
                row.layoutParams = row.layoutParams.apply { height = minHeight }
            }
        }
        val position = (if (first) 1 else 0) + (if (last) 2 else 0)
        if (position == binding.position && color == binding.color && row.background === binding.drawable) return false
        val top = if (first) outer else inner
        val bottom = if (last) outer else inner
        fun fill(color: Int) = GradientDrawable().apply {
            setColor(color)
            cornerRadii = floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom)
        }
        val base = fill(color)
        binding.color = color
        val shape = if (row.isClickable && row.foreground == null) {
            RippleDrawable(ColorStateList.valueOf(p.ripple), base, fill(Color.WHITE))
        } else base
        // Round once, on one edge only. Two half-insets drift at fractional densities.
        val bg = InsetDrawable(shape, 0, 0, 0, gap)
        val start = row.paddingStart
        val end = row.paddingEnd
        val above = row.paddingTop
        row.background = bg
        row.setPaddingRelative(start, above, end, binding.bottomPadding + gap)
        binding.position = position
        binding.drawable = bg
        return true
    }

    private companion object {
        const val BINDING = 0x7F7E0050
    }
}
