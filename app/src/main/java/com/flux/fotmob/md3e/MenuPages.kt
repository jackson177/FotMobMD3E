package com.flux.fotmob.md3e

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

/** More's native menu and the individual lists within Following's ViewPager. */
internal class MenuPages(private val list: ViewGroup, private val p: FluxPalette) {
    companion object {
        private const val GROUP = 0x7F7E0040
        private const val SHAPE = 0x7F7E0041
        private const val FILL = 0x7F7E0042
        private const val CARD_BODY = 0x7F7E0043

        fun isFollowingList(view: ViewGroup): Boolean {
            if (view.id <= 0 || view.id != view.hostId("recyclerView")) return false
            val pager = view.hostId("pager_favorites_tab")
            if (pager == View.NO_ID) return false
            var parent = view.parent as? View
            while (parent != null) {
                if (parent.id == pager) return true
                parent = parent.parent as? View
            }
            return false
        }
    }

    private val density = list.resources.displayMetrics.density
    private fun dp(value: Int) = (value * density + 0.5f).toInt()
    private fun name(v: View): String {
        if (v.id <= 0) return ""
        return try {
            v.resources.getResourceEntryName(v.id)
        } catch (_: android.content.res.Resources.NotFoundException) {
            ""
        }
    }

    private fun rounded(color: Int, top: Int, bottom: Int = top) = GradientDrawable().apply {
        val a = dp(top).toFloat()
        val b = dp(bottom).toFloat()
        cornerRadii = floatArrayOf(a, a, a, a, b, b, b, b)
        setColor(color)
    }

    private fun surface(v: View, top: Int, bottom: Int, color: Int, gap: Int = 0) {
        val start = v.paddingStart
        val end = v.paddingEnd
        val above = v.paddingTop
        val below = v.paddingBottom
        val fill = rounded(color, top, bottom)
        val shape = if (v.isClickable) {
            RippleDrawable(ColorStateList.valueOf(p.ripple), fill, rounded(Color.WHITE, top, bottom))
        } else fill
        v.background = if (gap == 0) shape else InsetDrawable(shape, 0, gap, 0, gap)
        v.setPaddingRelative(start, above, end, below)
    }

    private fun styleAction(button: TextView) {
        val states = arrayOf(intArrayOf(android.R.attr.state_checked),
            intArrayOf(android.R.attr.state_selected), intArrayOf())
        val ink = ColorStateList(states, intArrayOf(p.onPrimary, p.onPrimary, p.onSecondaryContainer))
        button.backgroundTintList = ColorStateList(states,
            intArrayOf(p.primary, p.primary, p.secondaryContainer))
        button.setTextColor(ink)
        button.compoundDrawableTintList = ink
        button.minimumHeight = dp(40)
        button.elevation = 0f
        runCatching {
            button.javaClass.getMethod("setIconTint", ColorStateList::class.java).invoke(button, ink)
        }
    }

    fun styleMore(shortcutTag: String) {
        val groups = mapOf(
            "layout_signIn" to 1, "layout_fotMobPlus" to 1,
            "layout_lineupBuilder" to 2, "layout_predictor" to 2,
            "layout_transferCenter" to 2, "layout_tvSchedules" to 2,
            "relNotifications" to 3, "layout_settings" to 3,
        )
        val themedIcons = setOf("imageView_tvIcon", "imageView_notifications",
            "imageView_settings", "imageView_profile")
        val subtitle = setOf("textView_fotMobPlusSubtitle", "textView_lineupBuilderSubtitle",
            "textView_predictorSubtitle", "textView_selected_country", "textView_edit_notifications_desc")
        val scroll = list.parent as? View
        val inset = (scroll?.parent as? View)?.paddingStart ?: 0
        val edge = (dp(16) - inset).coerceAtLeast(0)
        list.setPaddingRelative(edge, dp(8), edge, dp(20))
        list.setBackgroundColor(p.surface)
        for (i in 0 until list.childCount) {
            val row = list.getChildAt(i) as? ViewGroup ?: continue
            val shortcut = row.tag == shortcutTag
            val group = if (shortcut) 1 else groups[name(row)] ?: continue
            row.setTag(GROUP, group)
            row.foreground = null
            if (shortcut) continue
            if (name(row) != "layout_signIn") {
                row.setPaddingRelative(dp(16), dp(14), dp(16), dp(14))
                row.minimumHeight = dp(60)
            }
            for (j in 0 until row.childCount) {
                val child = row.getChildAt(j)
                val id = name(child)
                if (child is TextView) {
                    when {
                        id == "button_signIn" -> styleAction(child)
                        id in subtitle -> child.setTextColor(p.onSurfaceVariant)
                        else -> {
                            child.setTextColor(p.onSurface)
                            child.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        }
                    }
                } else if (child is ImageView && id in themedIcons) {
                    child.imageTintList = ColorStateList.valueOf(p.primary)
                }
            }
        }
        watchSegments(more = true)
    }

    fun styleFollowing() {
        list.setBackgroundColor(p.surface)
        val padding = maxOf(list.paddingStart, dp(12))
        list.setPaddingRelative(padding, list.paddingTop, padding, maxOf(dp(16), list.paddingBottom))
        watchSegments(more = false)
    }

    private fun prepareFollowingRow(row: View): Int {
        val group = when (name(row)) {
            "layout_cardContainer", "pnlLineup" -> 1
            else -> if (row.javaClass.name.endsWith(".SearchSuggestionView")) 2 else 0
        }
        row.setTag(GROUP, group)
        if (row !is ViewGroup) return group
        if (group != 0) row.minimumHeight = maxOf(row.minimumHeight, dp(56))
        if (row.javaClass.name.endsWith("CardView")) {
            // Let Material keep its native rounded clipping and checked/drag states.
            runCatching {
                row.javaClass.getMethod("setStrokeWidth", Int::class.javaPrimitiveType!!).invoke(row, 0)
            }
            val body = row.getChildAt(0)
            if (body is ViewGroup) {
                surface(body, 22, 22, p.surfaceContainer)
                body.setTag(FILL, body.background)
                row.setTag(CARD_BODY, body)
            }
        }
        for (i in 0 until row.childCount) {
            val child = row.getChildAt(i)
            when (name(child)) {
                "button_edit", "button_dont_show_again" -> {
                    row.elevation = 0f
                    row.setBackgroundColor(p.surface)
                    if (child is TextView) styleAction(child)
                }
                "no_favorites_added" -> {
                    if (child is ImageView) child.imageTintList = ColorStateList.valueOf(p.primary)
                }
            }
        }
        themeChildren(row)
        return group
    }

    private fun themeChildren(group: ViewGroup) {
        for (i in 0 until group.childCount) {
            val v = group.getChildAt(i)
            val id = name(v)
            when (v) {
                is TextView -> when (id) {
                    "button_follow" -> styleAction(v)
                    "textView_team_name", "textView_title", "textView_title_edit_mode",
                    "textView_team_name_edit_mode", "textView_name", "textView" -> {
                        v.setTextColor(p.onSurface)
                        v.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    }
                    "textView_nextMatchDate", "textView_subtitle" -> v.setTextColor(p.onSurfaceVariant)
                    "textView_nextMatch_team" -> v.setTextColor(p.onSurface)
                    "textView_matches_played", "textView_matches_goals" -> v.setTextColor(p.onSecondaryContainer)
                    "" -> if (v !is android.widget.Button) v.setTextColor(p.onSurfaceVariant)
                }
                is ImageView -> when (id) {
                    "imageView_delete", "imageView_remove" -> v.imageTintList = ColorStateList.valueOf(p.error)
                    "imageView_reorder", "imageView_homeOrAway" -> v.imageTintList = ColorStateList.valueOf(p.onSurfaceVariant)
                    "imageView_matches_played", "imageView_matches_goals" ->
                        v.imageTintList = ColorStateList.valueOf(p.onSecondaryContainer)
                }
                is ViewGroup -> {
                    when (id) {
                        "layout_nextMatch" -> surface(v, 6, 22, p.surfaceContainerHigh)
                        "linearLayout_matches_played", "linearLayout_matches_goals" ->
                            surface(v, 16, 16, p.secondaryContainer)
                        "layout_matches" -> surface(v, 18, 18, p.surfaceContainerHigh)
                    }
                    themeChildren(v)
                }
            }
        }
    }

    // Account warnings, section headers and grid cards separate full-width runs.
    // Hidden options must not leave a square end or a gap in the middle.
    private fun watchSegments(more: Boolean) {
        fun draw(row: View, first: Boolean, last: Boolean) {
            val key = (if (first) 1 else 0) + (if (last) 2 else 0)
            if (row.getTag(SHAPE) == key && row.background === row.getTag(FILL)) return
            if (more) {
                val lp = row.layoutParams as? ViewGroup.MarginLayoutParams
                val margin = if (first && row.getTag(GROUP) != 1) dp(12) else 0
                if (lp != null && lp.topMargin != margin) {
                    lp.topMargin = margin
                    row.layoutParams = lp
                }
            }
            surface(row, if (first) 24 else 4, if (last) 24 else 4, p.surfaceContainer, dp(1))
            row.setTag(FILL, row.background)
            row.setTag(SHAPE, key)
        }
        list.beforeDrawWhileAttached {
            var previous: View? = null
            var lastGroup = 0
            var first = true
            for (i in 0 until list.childCount) {
                val row = list.getChildAt(i)
                if (row.visibility == View.GONE) continue
                val group = row.getTag(GROUP) as? Int ?: if (more) 0 else prepareFollowingRow(row)
                // Team and player cards can rebind with a fresh background even
                // though their holder and place in the grid have not changed.
                val body = row.getTag(CARD_BODY) as? View
                if (body != null && body.background !== body.getTag(FILL)) {
                    surface(body, 22, 22, p.surfaceContainer)
                    body.setTag(FILL, body.background)
                }
                val newGroup = group != lastGroup || group == 0
                previous?.let { draw(it, first, newGroup) }
                first = newGroup
                previous = if (group == 0) null else row
                lastGroup = group
            }
            previous?.let { draw(it, first, true) }
        }
    }
}
