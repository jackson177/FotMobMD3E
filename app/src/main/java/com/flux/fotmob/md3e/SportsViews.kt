package com.flux.fotmob.md3e

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.TextView
import kotlin.math.ceil

internal object SportsViews {
    private fun View.px(dp: Int) = (dp * resources.displayMetrics.density + .5f).toInt()
    private fun View.child(key: String) = findViewById<View>(hostId(key))
    private fun View.label(key: String) = child(key) as? TextView
    private fun View.shape(color: Int, radius: Int) = GradientDrawable().apply {
        cornerRadius = px(radius).toFloat()
        setColor(color)
    }

    private fun View.tile(color: Int, radius: Int, inset: Int = 0) {
        val start = paddingStart
        val end = paddingEnd
        val top = paddingTop
        val bottom = paddingBottom
        background = InsetDrawable(shape(color, radius), px(inset))
        setPaddingRelative(start, top, end, bottom)
    }

    fun round(view: View, dp: Int) {
        val r = view.px(dp).toFloat()
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setRoundRect(0, 0, v.width, v.height, r)
            }
        }
        view.clipToOutline = true
    }

    fun style(v: View, p: FluxPalette) {
        if (v.id <= 0) return
        val id = runCatching { v.resources.getResourceEntryName(v.id) }.getOrNull() ?: return
        when (id) {
            "toolbar_actionbar_live_matches" -> FollowingTeams.install(v, p)
            "scoreContainer" -> live(v, p)
            "pnltop" -> if (v.child("score_layout") != null) scoreboard(v, p)
            "view_empty_content_linearlayout" -> {
                v.label("textView_state")?.apply {
                    setTextColor(p.onSurface)
                    textSize = 21f
                    typeface = Typeface.DEFAULT_BOLD
                }
                v.label("textView_stateExtra")?.setTextColor(p.onSurfaceVariant)
                v.child("imageView_state")?.apply {
                    tile(p.secondaryContainer, 55)
                    val pad = px(12)
                    setPadding(pad, pad, pad, pad)
                }
            }
            "textViewNoMatches" -> if (v is TextView) {
                v.tile(p.secondaryContainer, 24)
                v.gravity = Gravity.CENTER
                v.minimumHeight = v.px(48)
                v.setTextColor(p.onSecondaryContainer)
            }
            "bars" -> if (v.child("homepercentage") != null) possession(v, p)
            "timeWrapper" -> if (v is android.widget.LinearLayout && v.label("time") != null) {
                v.gravity = Gravity.CENTER
                v.minimumHeight = v.px(32)
                v.tile(p.surfaceContainerHigh, 18)
                v.setPaddingRelative(v.px(3), v.px(3), v.px(3), v.px(3))
                for (key in listOf("time", "timeExtra")) v.label(key)?.apply {
                    textAlignment = View.TEXT_ALIGNMENT_GRAVITY
                    gravity = Gravity.CENTER
                    minWidth = px(26)
                    (layoutParams as? android.widget.LinearLayout.LayoutParams)?.let {
                        it.gravity = Gravity.CENTER
                        layoutParams = it
                    }
                }
            }
            "linearLayout_half_time" -> if (v is android.widget.LinearLayout) {
                v.tile(p.secondaryContainer, 24)
                v.gravity = Gravity.CENTER
                v.minimumHeight = v.px(34)
                val period = v.label("textView_time")
                val result = v.label("textView_result")
                v.isBaselineAligned = false
                period?.background = null
                result?.gravity = Gravity.CENTER
                period?.gravity = Gravity.CENTER
                v.beforeDrawWhileAttached {
                    if (period != null && period.background != null) period.background = null
                    period?.ink(p.onSecondaryContainer)
                    result?.ink(p.onSecondaryContainer)
                }
            }
            "layout_resultAndTime" -> if (v is android.widget.LinearLayout &&
                (v.parent as? View)?.child("imageView_teamLogoHome") != null) {
                v.tile(p.surfaceContainerHigh, 20)
                v.minimumHeight = v.px(30)
                v.gravity = Gravity.CENTER
                v.label("textView_dateAndTime")?.apply {
                    (layoutParams as? ViewGroup.MarginLayoutParams)?.let {
                        it.topMargin = 0
                        layoutParams = it
                    }
                    gravity = Gravity.CENTER
                    setPaddingRelative(px(8), px(4), px(8), px(4))
                    beforeDrawWhileAttached { ink(p.onSurface) }
                }
            }
            "teamFormHome", "teamFormAway" -> form(v)
            // Android replaces the form wrapper ID at each <include>.
            "form_wrapper", "form1", "form2", "form3", "form4", "form5" ->
                (v.child("indicator") ?: v.child("textView_result"))?.let { round(it, 12) }
            "pitch", "frameLayout_pitch", "playerPositionPitch", "imageView_positionPitch" ->
                round(v, 20)
            "textView_mainPosition", "textView_secondaryPosition" -> if (v is TextView) {
                v.setTextColor(p.onSecondaryContainer)
                v.tile(p.secondaryContainer, 18)
                v.setPaddingRelative(v.px(10), v.px(4), v.px(10), v.px(4))
            }
            "view_halfwayLine" -> {
                val pitch = v.parent as? ViewGroup ?: return
                if (pitch.child("layout_row_1_keeper") != null) {
                    pitch.tile(p.secondaryContainer, 24)
                    v.setBackgroundColor(p.outlineVariant)
                    for (key in listOf("pitch_half_circle_away", "imageView_box")) {
                        (pitch.child(key) as? ImageView)?.setColorFilter(p.outlineVariant)
                    }
                }
            }
            "layout_player_container" -> if (v.child("imageView_player") != null) {
                v.label("textView_name")?.apply {
                    tile(p.secondaryContainer, 12)
                    setTextColor(p.onSecondaryContainer)
                    gravity = Gravity.CENTER
                    setPaddingRelative(px(4), px(1), px(4), px(1))
                }
                v.child("imageView_player")?.let { round(it, 26) }
            }
            "layout_selected_season", "layout_select_deepstat", "spinner_season",
            "layout_leagueHome", "layout_leagueAway" -> {
                v.tile(p.surfaceContainerHigh, 28)
                v.label("textView_season")?.setTextColor(p.primary)
                v.label("textView_tournamentName")?.setTextColor(p.onSurface)
                SportsMotion.press(v)
            }
            "collapsingToolbar_content" -> {
                val photo = v.child("imageView_main") as? ImageView ?: return
                photo.layoutParams = photo.layoutParams.apply { width = v.px(64); height = width }
                photo.scaleType = ImageView.ScaleType.FIT_CENTER
                v.label("textView_title")?.apply {
                    setTextColor(p.onSurface)
                    typeface = Typeface.DEFAULT_BOLD
                    textSize = 24f
                }
                v.label("textView_subtitle")?.setTextColor(p.onSurfaceVariant)
                v.tile(p.surfaceContainerLow, 26, 3)
            }
            "layout_1", "layout_2", "layout_3", "layout_4", "layout_5", "layout_6" -> {
                val value = v.label("textView_statValue") ?: return
                v.tile(p.surfaceContainerHigh, 16, 2)
                value.setTextColor(p.primary)
                v.label("textView_statName")?.setTextColor(p.onSurfaceVariant)
                v.minimumHeight = v.px(56)
                if (v is android.widget.LinearLayout) v.gravity = Gravity.CENTER
            }
            "percentileBarView", "percentileBarView_wins", "percentileBarView_draws",
            "percentileBarView_loss", "momentumGraph", "layout_historic_table_rank_graph",
            "composeView_playerContract" -> round(v, 18)
            "layout_primaryStats", "basicPanelStats", "layout_matches_filter" -> v.tile(p.surfaceContainerLow, 22)
            "container_matches", "container_goalsOrCleanSheets", "container_assistsOrPenaltiesSaved",
            "container_rating", "relTransferAmount" -> v.tile(p.surfaceContainerHigh, 16, 2)
            "myscroll" -> reader(v, p)
        }
    }

    private fun TextView.ink(color: Int) {
        if (currentTextColor != color) setTextColor(color)
    }

    private fun possession(bars: View, p: FluxPalette) {
        val panel = bars.parent as? View ?: return
        val left = panel.label("stat_value") ?: return
        val right = panel.label("stat_value_2") ?: return
        val home = bars.child("homepercentage") ?: return
        val away = bars.child("awaypercentage") ?: return
        bars.minimumHeight = maxOf(bars.px(34), left.lineHeight + bars.px(12), right.lineHeight + bars.px(12))
        round(bars, 18)
        val homeFill = home.shape(p.primary, 16)
        val awayFill = away.shape(p.tertiary, 16)
        bars.beforeDrawWhileAttached {
            if (home.background !== homeFill) home.background = homeFill
            if (away.background !== awayFill) away.background = awayFill
            left.ink(p.onPrimary)
            right.ink(p.onTertiary)
        }
    }

    // Recycled form cells change their result drawable after binding.
    private fun form(wrapper: View) {
        val label = wrapper.label("textView_result") ?: return
        val marker = wrapper.child("view_lastMatchIndicator")
        label.gravity = Gravity.CENTER
        label.minWidth = label.px(42)
        label.minHeight = label.px(24)
        round(label, 12)
        var previous: Int? = null
        var ink = Color.WHITE
        label.beforeDrawWhileAttached {
            val fill = when (val bg = label.background) {
                is GradientDrawable -> bg.color?.defaultColor
                is ColorDrawable -> bg.color
                else -> null
            } ?: return@beforeDrawWhileAttached
            if (previous != fill) {
                previous = fill
                ink = if (Color.luminance(fill) > .179f) Color.BLACK else Color.WHITE
                marker?.backgroundTintList = android.content.res.ColorStateList.valueOf(fill)
            }
            label.ink(ink)
        }
    }

    private val minute = Regex("""^\s*(\p{Nd}{1,3})\s*['’′](?:\s*\+\s*\p{Nd}{1,2})?\s*$""")
    private fun live(box: View, p: FluxPalette) {
        val score = box.label("textView_score") ?: return
        val status = box.label("textView_matchStatus") ?: return
        val host = box.parent as? View ?: return
        val clock = host.label("textView_time")
        val original = score.background
        val ink = score.textColors
        val active = score.shape(p.primary, 16)
        val pad = score.paddingStart
        val end = score.paddingEnd
        val top = score.paddingTop
        val bottom = score.paddingBottom
        var oldTime: String? = null
        var oldStatus: String? = null
        var wasLive = false
        box.beforeDrawWhileAttached {
            val time = clock?.takeIf { it.visibility == View.VISIBLE }?.text?.toString().orEmpty()
            val state = if (status.visibility == View.VISIBLE) status.text.toString() else ""
            if (time == oldTime && state == oldStatus && (!wasLive ||
                (score.background === active && score.currentTextColor == p.onPrimary))) return@beforeDrawWhileAttached
            oldTime = time
            oldStatus = state
            // Only the dedicated clock may be a bare number. Ignore kickoff times and scores.
            val elapsed = time.trim().toIntOrNull()?.takeIf { it in 1..130 }
                ?: sequenceOf(time, state).mapNotNull { minute.matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() }
                    .firstOrNull { it in 1..130 }
            val isLive = elapsed != null || state.equals("LIVE", true) || state == "HT"
            if (isLive) {
                score.background = active
                score.setPaddingRelative(pad + box.px(5), top, end + box.px(5), bottom)
                score.setTextColor(p.onPrimary)
            } else if (wasLive) {
                score.background = original
                score.setPaddingRelative(pad, top, end, bottom)
                if (score.currentTextColor == p.onPrimary) score.setTextColor(ink)
            }
            wasLive = isLive
        }
    }

    private fun scoreboard(panel: View, p: FluxPalette) {
        val home = panel.child("imageView_teamLogoHome") as? ImageView ?: return
        val away = panel.child("imageView_awayTeam") as? ImageView ?: return
        for (crest in listOf(home, away)) {
            crest.layoutParams = crest.layoutParams.apply { height = panel.px(58) }
            crest.scaleType = ImageView.ScaleType.FIT_CENTER
        }
        for (key in listOf("textView_homeTeamScore", "textView_awayTeamScore", "textView_scoreTime")) {
            panel.label(key)?.apply {
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(p.onSurface)
                setSingleLine()
                setAutoSizeTextTypeUniformWithConfiguration(16, if (key == "textView_scoreTime") 30 else 36,
                    1, android.util.TypedValue.COMPLEX_UNIT_SP)
            }
        }
        SportsMotion.enter(panel)
        var a: Any? = null
        var b: Any? = null
        panel.beforeDrawWhileAttached {
            if (home.drawable === a && away.drawable === b) return@beforeDrawWhileAttached
            a = home.drawable
            b = away.drawable
            val base = p.surfaceContainerLow
            val start = runCatching { tone(home, base) }.getOrDefault(base)
            val end = runCatching { tone(away, base) }.getOrDefault(base)
            val colors = if (panel.layoutDirection == View.LAYOUT_DIRECTION_RTL) intArrayOf(end, base, start)
                else intArrayOf(start, base, end)
            val fill = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, colors).apply { cornerRadius = panel.px(26).toFloat() }
            val pad = panel.px(8)
            panel.background = InsetDrawable(fill, pad, 0, pad, 0)
            panel.setPadding(pad, panel.px(10), pad, panel.px(10))
        }
    }

    private fun tone(logo: ImageView, base: Int): Int {
        val bitmap = (logo.drawable as? BitmapDrawable)?.bitmap ?: return base
        if (bitmap.isRecycled || bitmap.config == Bitmap.Config.HARDWARE) return base
        val samples = IntArray(12)
        val colors = IntArray(12)
        val hsv = FloatArray(3)
        for (i in 0..11) for (j in 0..11) {
            val c = bitmap.getPixel(i * bitmap.width / 12, j * bitmap.height / 12)
            Color.colorToHSV(c, hsv)
            if (Color.alpha(c) < 180 || hsv[1] < .35f || hsv[2] < .22f) continue
            val bucket = (hsv[0] / 30).toInt().coerceIn(0, 11)
            samples[bucket]++
            colors[bucket] = c
        }
        val best = samples.indices.maxByOrNull { samples[it] } ?: return base
        return if (samples[best] == 0) base else run {
            val c = colors[best]
            Color.rgb((Color.red(base)*85 + Color.red(c)*15)/100,
                (Color.green(base)*85 + Color.green(c)*15)/100,
                (Color.blue(base)*85 + Color.blue(c)*15)/100)
        }
    }

    private fun reader(v: View, p: FluxPalette) {
        val body = v.label("textView_content") ?: return
        val date = v.label("textView_date") ?: return
        v.setBackgroundColor(p.surface)
        v.label("textView_title")?.apply {
            setTextColor(p.onSurface)
            typeface = Typeface.DEFAULT_BOLD
            textSize = 25f
        }
        v.child("imageView")?.let { round(it, 24) }
        body.setTextColor(p.onSurface)
        body.textSize = 17f
        body.setLineSpacing(0f, 1.24f)
        body.setLinkTextColor(p.primary)
        date.setTextColor(p.onSurfaceVariant)
        val words = Regex("""[\p{L}\p{N}]+""")
        var previous: CharSequence? = null
        var suffix = ""
        body.beforeDrawWhileAttached {
            if (previous === body.text || date.text.isNullOrBlank()) return@beforeDrawWhileAttached
            previous = body.text
            val count = words.findAll(body.text).count()
            val base = date.text.toString().removeSuffix(suffix)
            suffix = if (count >= 50) "  ·  ⏱ " + ceil(count / 220.0).toInt() + " min" else ""
            if (base.isNotBlank() && date.text.toString() != base + suffix) date.text = base + suffix
        }
    }
}
