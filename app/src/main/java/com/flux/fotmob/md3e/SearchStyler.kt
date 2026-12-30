package com.flux.fotmob.md3e

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Keep FotMob's field, editor actions, voice prompt and RecyclerView adapter intact. */
internal object SearchStyler {
    private const val INSTALLED = 0x7F7E0030
    private const val SEGMENT = 0x7F7E0031
    private const val FILL = 0x7F7E0032

    fun install(container: ViewGroup, p: FluxPalette) {
        if (container.getTag(INSTALLED) == true) return
        fun child(name: String) = container.findViewById<View>(container.hostId(name))
        val field = child("editText_search") as? EditText ?: return
        val bar = field.parent as? LinearLayout ?: return
        val results = child("recyclerView_historyAndSuggestions") as? ViewGroup ?: return
        val back = child("imageView_back") as? ImageView ?: return
        if (back.parent !== bar || bar.indexOfChild(field) < 1) return
        container.setTag(INSTALLED, true)
        val density = container.resources.displayMetrics.density
        fun dp(n: Int) = (n * density + 0.5f).toInt()
        fun round(fill: Int, radius: Int) = GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(radius).toFloat()
        }
        val margin = dp(14)
        (container.layoutParams as? ViewGroup.MarginLayoutParams)?.let {
            it.marginStart = margin
            it.marginEnd = margin
            container.layoutParams = it
        }
        container.background = null
        container.elevation = 0f
        container.setPadding(0, 0, 0, 0)
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.minimumHeight = dp(58)
        val rtl = bar.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val gutter = dp(48)
        bar.background = InsetDrawable(round(p.surfaceContainerHighest, 32),
            if (rtl) 0 else gutter, 0, if (rtl) gutter else 0, 0)
        bar.setPaddingRelative(0, dp(5), dp(5), dp(5))
        for (image in listOf(back, child("imageView_clear"), child("imageView_speech"))) {
            if (image !is ImageView) continue
            val size = dp(48)
            image.layoutParams = LinearLayout.LayoutParams(size, size)
            image.scaleType = ImageView.ScaleType.CENTER_INSIDE
            image.setPadding(dp(12), dp(12), dp(12), dp(12))
            image.imageTintList = ColorStateList.valueOf(p.onSurface)
        }
        back.background = InsetDrawable(round(p.surfaceContainerHigh, 24), 0, dp(3), dp(6), dp(3))
        if (rtl) back.background = InsetDrawable(round(p.surfaceContainerHigh, 24), dp(6), dp(3), 0, dp(3))
        back.setPaddingRelative(dp(9), dp(12), dp(15), dp(12))

        // Flux Phone uses a full outer curve and a softer inner edge on the search action.
        val outer = dp(22).toFloat()
        val inner = dp(11).toFloat()
        val startRadius = if (rtl) inner else outer
        val endRadius = if (rtl) outer else inner
        val search = ImageView(field.context).apply {
            val shape = GradientDrawable().apply {
                setColor(p.primary)
                cornerRadii = floatArrayOf(startRadius, startRadius, endRadius, endRadius, endRadius, endRadius, startRadius, startRadius)
            }
            background = InsetDrawable(RippleDrawable(ColorStateList.valueOf(p.ripple), shape, null),
                dp(3), dp(3), dp(3), dp(3))
            setImageDrawable(FluxGlyph(ActionIcon.SEARCH, dp(25), p.onPrimary))
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = field.imeActionLabel ?: field.hint ?: "Search"
            isFocusable = true
            setOnClickListener {
                field.requestFocus()
                field.onEditorAction(EditorInfo.IME_ACTION_SEARCH)
            }
        }
        bar.addView(search, bar.indexOfChild(field), LinearLayout.LayoutParams(dp(56), dp(48)).apply {
            marginStart = dp(4)
        })
        field.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        field.minimumHeight = dp(48)
        field.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        field.setPaddingRelative(dp(6), 0, dp(4), 0)
        field.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        field.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        field.setTextColor(p.onSurface)
        field.setHintTextColor(p.onSurfaceVariant)
        field.highlightColor = p.secondaryContainer
        (child("textView_noSuggestionsHitSearch") as? TextView)?.apply {
            background = InsetDrawable(round(p.surfaceContainer, 22), 0, dp(5), 0, 0)
            setTextColor(p.onSurface)
        }
        results.setBackgroundColor(Color.TRANSPARENT)
        results.setPadding(0, dp(9), 0, dp(6))
        results.clipToPadding = true
        styleResults(results, p, ::dp)
    }

    private fun styleResults(list: ViewGroup, p: FluxPalette, dp: (Int) -> Int) {
        val result = list.hostId("layout_resultAndTime")
        val follow = list.hostId("button_follow")
        val title = list.hostId("textView")
        val home = list.hostId("textView_teamNameHome")
        val away = list.hostId("textView_teamNameAway")
        val score = list.hostId("textView_result")
        val time = list.hostId("textView_dateAndTime")
        val gap = dp(1)
        val outer = dp(22).toFloat()
        val join = dp(4).toFloat()
        fun segment(row: View, first: Boolean, last: Boolean) {
            val key = (if (first) 1 else 0) + (if (last) 2 else 0)
            if (row.getTag(SEGMENT) == key && row.background === row.getTag(FILL)) return
            val top = if (first) outer else join
            val bottom = if (last) outer else join
            val shape = GradientDrawable().apply {
                setColor(p.surfaceContainer)
                cornerRadii = floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom)
            }
            val bg = InsetDrawable(shape, 0, gap, 0, gap)
            val start = row.paddingStart
            val end = row.paddingEnd
            val above = row.paddingTop
            val below = row.paddingBottom
            row.background = bg
            row.setPaddingRelative(start, above, end, below)
            row.setTag(SEGMENT, key)
            row.setTag(FILL, bg)
            fun text(id: Int, ink: Int) {
                (row.findViewById<View>(id) as? TextView)?.setTextColor(ink)
            }
            text(title, p.onSurface)
            text(home, p.onSurface)
            text(away, p.onSurface)
            text(score, p.primary)
            text(time, p.onSurfaceVariant)
        }
        // A list can change in place on every keystroke. Keep headers separate and
        // recompute just the joins of the current attached rows after each rebind.
        list.beforeDrawWhileAttached {
            var previous: View? = null
            var first = true
            for (i in 0 until list.childCount) {
                val row = list.getChildAt(i)
                if (row.visibility != View.VISIBLE) continue
                val hit = row.javaClass.name.endsWith(".SearchSuggestionView") ||
                    row.findViewById<View>(result) != null ||
                    row.findViewById<View>(follow) != null || row.isClickable
                previous?.let { segment(it, first, !hit) }
                first = previous == null
                previous = if (hit) row else null
            }
            previous?.let { segment(it, first, true) }
        }
    }
}
