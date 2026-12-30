package com.flux.fotmob.md3e

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView

/** Session-only names from FotMob's Following cards. Never infer fandom from an opponent. */
internal object FollowingTeams {
    private val names = linkedSetOf<String>()
    private var revision = 0
    fun contains(text: CharSequence?) = names.isNotEmpty() && text != null && text.toString().trim() in names

    fun observe(list: ViewGroup) {
        val team = list.hostId("textView_team_name")
        val empty = list.hostId("no_favorites_added")
        val edit = list.hostId("imageView_reorder")
        var refresh = true
        var hadTeams = false
        list.beforeDrawWhileAttached {
            if (!list.hasWindowFocus()) return@beforeDrawWhileAttached
            val visible = mutableListOf<String>()
            for (i in 0 until list.childCount) {
                val row = list.getChildAt(i)
                if (hadTeams && row.findViewById<View>(empty)?.isShown == true && names.isNotEmpty()) {
                    names.clear()
                    revision++
                }
                val label = row.findViewById<View>(team) as? TextView ?: continue
                if (row.findViewById<View>(edit)?.isShown == true) {
                    refresh = true
                    return@beforeDrawWhileAttached
                }
                val name = label.text.toString().trim()
                if (label.isShown && name.isNotEmpty()) visible.add(name)
            }
            if (visible.isEmpty()) return@beforeDrawWhileAttached
            hadTeams = true
            if (refresh) {
                names.clear()
                refresh = false
            }
            if (names.addAll(visible)) revision++
        }
    }

    fun install(toolbar: View, p: FluxPalette) {
        val bar = toolbar.parent as? LinearLayout ?: return
        val ctx = bar.context
        fun px(n: Int) = (n * bar.resources.displayMetrics.density + .5f).toInt()
        val rail = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            visibility = View.GONE
            setPaddingRelative(px(14), 0, px(14), 0)
            clipToPadding = false
        }
        val chips = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
        rail.addView(chips)
        bar.post {
            if (bar.isAttachedToWindow && rail.parent == null) bar.addView(rail, -1, px(52))
        }
        var version = -1
        bar.beforeDrawWhileAttached {
            if (version == revision) return@beforeDrawWhileAttached
            version = revision
            chips.removeAllViews()
            rail.visibility = if (names.isEmpty()) View.GONE else View.VISIBLE
            names.forEach { team ->
                val chip = TextView(ctx).apply {
                    text = "★  $team"
                    gravity = Gravity.CENTER
                    setTextColor(p.onSecondaryContainer)
                    setPaddingRelative(px(16), 0, px(16), 0)
                    background = GradientDrawable().apply {
                        cornerRadius = px(24).toFloat()
                        setColor(p.secondaryContainer)
                    }
                    setOnClickListener {
                        val root = bar.rootView
                        val id = toolbar.hostId("viewPager")
                        val pager = (toolbar.parent?.parent as? ViewGroup)?.findViewById<View>(id)
                        val result = arrayListOf<View>()
                        pager?.findViewsWithText(result, team, View.FIND_VIEWS_WITH_TEXT)
                        val match = result.firstOrNull { v ->
                            v is TextView && v.text.toString() == team &&
                                (v.id == root.hostId("textView_homeTeam") || v.id == root.hostId("textView_awayTeam")) &&
                                v.getGlobalVisibleRect(android.graphics.Rect())
                        }
                        var target = match?.parent as? View
                        while (target != null && !target.isClickable && target !== pager) target = target.parent as? View
                        if (target == null || target === pager || !target.performClick()) NavBarStyler.openFavorites()
                    }
                }
                chips.addView(chip, LinearLayout.LayoutParams(-2, px(44)).apply { marginEnd = px(6) })
                SportsMotion.press(chip)
            }
        }
    }
}
