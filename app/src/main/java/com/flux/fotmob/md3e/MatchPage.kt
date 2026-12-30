package com.flux.fotmob.md3e

import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

/** Match-only treatments. Many IDs, especially title and header, recur in other activities. */
internal object MatchPage {
    fun detect(root: View): Boolean {
        val panel = root.findViewById<View>(root.hostId("pnltop")) ?: return false
        return panel.findViewById<View>(root.hostId("score_layout")) != null
    }

    private fun name(view: View): String {
        if (view.id <= 0) return ""
        return try {
            view.resources.getResourceEntryName(view.id)
        } catch (_: android.content.res.Resources.NotFoundException) {
            ""
        }
    }

    fun style(view: View, p: FluxPalette, dp: (Float) -> Float) {
        val id = name(view)
        fun surface(color: Int, radius: Float, side: Float = 0f, edge: Float = 0f) {
            val left = view.paddingLeft
            val right = view.paddingRight
            val top = view.paddingTop
            val bottom = view.paddingBottom
            val fill = GradientDrawable().apply {
                setColor(color)
                cornerRadius = dp(radius)
            }
            val shape: Drawable = if (view.isClickable) {
                RippleDrawable(ColorStateList.valueOf(p.ripple), fill, null)
            } else fill
            val x = dp(side).toInt()
            val y = dp(edge).toInt()
            view.background = if (x == 0 && y == 0) shape else InsetDrawable(shape, x, y, x, y)
            view.setPadding(left, top, right, bottom)
        }

        when (id) {
            "coordinatorLayout", "collapsingToolbarLayout", "pager", "recyclerView_matchEvents" ->
                view.setBackgroundColor(p.surface)
            "pnltop" -> {
                surface(p.surfaceContainerLow, 26f, side = 8f)
                val pad = dp(10f).toInt()
                view.setPadding(view.paddingLeft, pad, view.paddingRight, pad)
            }
            "chip_homeFifaRank", "chip_awayFifaRank", "textView_added_time" -> {
                view.backgroundTintList = ColorStateList.valueOf(p.secondaryContainer)
                (view as? TextView)?.setTextColor(p.onSecondaryContainer)
            }
            "textView_scoreTime", "textView_homeTeamScore", "textView_awayTeamScore",
            "textView_insights_header", "textView_seeAllStats", "textView_statValue" ->
                (view as? TextView)?.setTextColor(p.primary)
            "imageView_insights_icon" ->
                (view as? ImageView)?.imageTintList = ColorStateList.valueOf(p.primary)
            "textView_homeTeam", "textView_awayTeam", "textView_title", "textView_header",
            "textView_stadium", "textView_insight", "textView_last5Matches", "textView_team",
            "textView_firstName", "textView_lastName", "lblPlayer", "textView_result",
            "stat_value", "stat_value_2", "textView_statValueHome", "textView_statValueAway",
            "textView_homeWins", "textView_draws", "textView_awayWins", "textView_points",
            "textView_homeTeamPercentage", "textView_awayTeamPercentage", "textView_drawPercentage",
            "textView_draw", "textView_teamNameHome", "textView_teamNameAway" ->
                (view as? TextView)?.setTextColor(p.onSurface)
            "textView_time", "textView_totalVotes", "textView_aggregated", "textView_countDown",
            "textView_scorersHome", "textView_scorersAway", "textView_hyphen", "textView_legalMessage",
            "textView_location", "textView_surfaceType", "textView_capacity", "textView_attendance",
            "textView_dateAndTime", "dateOfMatch", "stat_name", "textView_statName", "lblPlayerAssist",
            "textView_homeWinsLabel", "textView_drawLabel", "textView_awayWinsLabel" ->
                (view as? TextView)?.setTextColor(p.onSurfaceVariant)
            "materialButton_playPredictor" -> {
                view.backgroundTintList = ColorStateList.valueOf(p.primaryContainer)
                (view as? TextView)?.setTextColor(p.onPrimaryContainer)
            }
            "layoutOutcome1", "layoutOutcome2", "layoutOutcome3" -> {
                surface(p.surfaceContainerHigh, 16f, side = 1f, edge = 1f)
                view.backgroundTintList = ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf(android.R.attr.state_activated), intArrayOf()),
                    intArrayOf(p.secondaryContainer, p.secondaryContainer, p.surfaceContainerHigh),
                )
            }
            "layout_player_container" -> {
                // Leave the pitch, shirt colors, bookings and rating pills intact.
                if (view is ViewGroup) {
                    val label = view.findViewById<View>(view.hostId("textView_name")) as? TextView
                    if (label != null) {
                        surface(p.surfaceContainerLow, 14f)
                        label.setTextColor(p.onSurface)
                    }
                }
            }
            "frameLayout_table_line", "linearLayoutWrapper" -> {
                // Only replace flat base fills, preserving stateful team highlights.
                val fill = view.background as? ColorDrawable
                if (fill != null && FluxPalette.remapBackground(fill.color, p) != null &&
                    FluxPalette.remapAccent(fill.color, p) == null) {
                    surface(p.surfaceContainer, 4f, edge = 0.5f)
                }
            }
            "layout_venueContainer", "layout_capacityWithAttendance", "layout_capacityNoAttendance",
            "linearLayout_half_time", "tableHeader", "layout_topPlayerContainer" ->
                surface(p.surfaceContainer, 18f, edge = 1f)
            "layout_resultAndTime", "timeWrapper" -> surface(p.surfaceContainerHigh, 12f)
            "button_1", "button_2", "button_3" -> {
                if (view.javaClass.name.endsWith(".OddsButton")) {
                    view.backgroundTintList = ColorStateList.valueOf(p.surfaceContainerHigh)
                }
            }
            "view_separator1", "view_separator2", "view_separator3", "view_separator_spinner" ->
                if (view.background is ColorDrawable) view.setBackgroundColor(p.outlineVariant)
            "composeView_matchInfo", "composeView_matchTv", "composeView_filterButtons" ->
                surface(p.surfaceContainer, 22f, side = 8f, edge = 2f)
        }

        // These panels have no root ID. Match their immediate child so a pager or
        // recycler containing the same content never inherits an individual card.
        if (view is ViewGroup && view.id == View.NO_ID && view.childCount > 1 &&
            name(view.getChildAt(1)) == "textView_homeWins") {
            surface(p.surfaceContainer, 22f, side = 8f, edge = 2f)
        }
    }
}
