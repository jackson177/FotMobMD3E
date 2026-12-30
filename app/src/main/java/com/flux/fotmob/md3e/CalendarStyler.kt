package com.flux.fotmob.md3e

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

/** FotMob uses a TimesSquare list of recyclable month grids for the date picker. */
internal object CalendarStyler {
    private const val INSTALLED = 0x7F7E0022
    private const val CELL_BACKGROUND = 0x7F7E0023

    fun install(root: View, p: FluxPalette) {
        val picker = root.findViewById<View>(root.hostId("calendar_view")) as? ViewGroup ?: return
        if (picker.getTag(INSTALLED) == true ||
            !picker.javaClass.name.endsWith(".CalendarPickerView")) return
        val gridId = root.hostId("calendar_grid")
        val namesId = root.hostId("day_names_header_row")
        fun attr(key: String) = root.resources.getIdentifier("tsquare_state_$key", "attr", root.context.packageName)
        val current = attr("current_month")
        val today = attr("today")
        if (current == 0 || today == 0 || gridId == View.NO_ID) return
        picker.setTag(INSTALLED, true)
        val density = root.resources.displayMetrics.density
        fun dp(value: Int) = (value * density + 0.5f).toInt()
        fun rounded(fill: Int, radius: Int) = GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(radius).toFloat()
        }
        picker.setBackgroundColor(p.background)
        root.findViewById<View>(root.hostId("root"))?.setBackgroundColor(p.background)
        for (i in 1..7) {
            val label = root.findViewById<View>(root.hostId("textView_day$i")) as? TextView ?: continue
            label.setTextColor(p.onSecondaryContainer)
            label.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            label.gravity = Gravity.CENTER
            label.minimumHeight = dp(36)
            if (i == 1) {
                val row = label.parent as? ViewGroup ?: continue
                val inset = dp(16)
                row.background = InsetDrawable(rounded(p.secondaryContainer, 24), inset, 0, inset, 0)
                row.setPadding(inset, 0, inset, 0)
            }
        }

        // TimesSquare emits its own state flags on the cell, not the nested label.
        val selected = intArrayOf(android.R.attr.state_selected)
        val pressed = intArrayOf(android.R.attr.state_pressed)
        val outside = intArrayOf(-current)
        val now = intArrayOf(today)
        val disabled = intArrayOf(-android.R.attr.state_enabled)
        val normal = intArrayOf()
        val colors = ColorStateList(
            arrayOf(selected, outside, pressed, now, disabled, normal),
            intArrayOf(p.onPrimary, Color.TRANSPARENT, p.onSecondaryContainer, p.primary, p.outline, p.onSurface),
        )
        fun cellBackground() = StateListDrawable().apply {
            fun day(color: Int, outlined: Boolean = false) = InsetDrawable(
                rounded(color, 32).apply {
                    if (outlined) setStroke(dp(2), p.primary)
                }, dp(3),
            )
            addState(selected, day(p.primary))
            addState(outside, day(Color.TRANSPARENT))
            addState(pressed, day(p.secondaryContainer))
            addState(now, day(Color.TRANSPARENT, outlined = true))
            addState(normal, day(Color.TRANSPARENT))
        }
        fun bind(cell: View) {
            val label = when (cell) {
                is TextView -> cell
                is ViewGroup -> cell.getChildAt(0) as? TextView
                else -> null
            } ?: return
            if (cell.background == null || cell.background !== cell.getTag(CELL_BACKGROUND)) {
                PillFeedback.bindDate(cell)
                val bg = cellBackground()
                cell.background = bg
                cell.setTag(CELL_BACKGROUND, bg)
                cell.setPadding(0, 0, 0, 0)
            }
            if (label !== cell && !label.isDuplicateParentStateEnabled) {
                label.isDuplicateParentStateEnabled = true
                label.refreshDrawableState()
            }
            if (label.textColors !== colors) label.setTextColor(colors)
            if (label.gravity != Gravity.CENTER) label.gravity = Gravity.CENTER
        }

        picker.beforeDrawWhileAttached {
            for (m in 0 until picker.childCount) {
                val month = picker.getChildAt(m)
                val grid = month.findViewById<View>(gridId) as? ViewGroup ?: continue
                if (grid.getTag(INSTALLED) != true) {
                    grid.setTag(INSTALLED, true)
                    grid.background = rounded(p.surfaceContainer, 24)
                    grid.clipToOutline = true
                }
                for (w in 0 until grid.childCount) {
                    val week = grid.getChildAt(w) as? ViewGroup ?: continue
                    if (week.id == namesId || week.visibility != View.VISIBLE) continue
                    for (d in 0 until week.childCount) bind(week.getChildAt(d))
                }
            }
        }
    }
}
