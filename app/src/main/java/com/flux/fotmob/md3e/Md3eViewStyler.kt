package com.flux.fotmob.md3e

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.CompoundButton
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import de.robv.android.xposed.XposedHelpers

/**
 * Applies Flux Notes / Flux Weather MD3E styling to FotMob's native Android Views:
 *  - Circular tonal icon containers (`40dp × 40dp`, `surfaceContainer`) for top-right toolbar icons
 *  - Flux-style segmented date `TabLayout` (Today / Yesterday / Tomorrow...).
 *  - Connected match segments styled from FotMob's exact `layout_matchLine` / `liveLineWrapper` row structure.
 *  - Injected MD3E "Following" card inside the More screen that opens native Following
 *  - Expressive rounded pills, switches, buttons, FABs, bottom sheets, and press-scale animations
 */
object Md3eViewStyler {

    private const val TAG_KEY = 0x7F7E0002
    private const val TAG_DONE = 1
    private const val TAG_FOLLOWING_ROW = "flux_md3e_following_row"
    private const val TAG_MATCH_GROUP_HOOK = 0x7F7E0003
    private const val TAG_TAB_STYLE_HOOK = 0x7F7E0006
    private val PRESS_INTERPOLATOR = PathInterpolator(0.2f, 0f, 0f, 1f)

    fun styleTree(root: View, modulePath: String) {
        val p = FluxPalette.resolve(root.context)
        walk(root, p, modulePath, MatchPage.detect(root), depth = 0)
        CalendarStyler.install(root, p)
    }

    private fun walk(view: View, p: FluxPalette, modulePath: String, match: Boolean, depth: Int) {
        if (depth > 28) return
        if (NavBarStyler.isBottomNav(view) || NavBarStyler.isNavRail(view)) {
            NavBarStyler.style(view, modulePath)
            return
        }
        styleSingle(view, p, match)
        if (view is android.widget.HorizontalScrollView && view.javaClass.name.contains("TabLayout")) return
        if (view is ViewGroup) {
            val count = view.childCount
            for (i in 0 until count) {
                val child = view.getChildAt(i) ?: continue
                walk(child, p, modulePath, match, depth + 1)
            }
        }
    }

    fun styleSingle(view: View, p: FluxPalette, match: Boolean = false) {
        val cls = view.javaClass.name
        val dm = view.context.resources.displayMetrics
        val dp = { v: Float -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, dm) }
        if (view is android.widget.HorizontalScrollView && cls.contains("TabLayout")) {
            styleSegmentedTabLayout(view, p, dp, match)
            return
        }
        if (view.getTag(TAG_KEY) == TAG_DONE) return
        view.setTag(TAG_KEY, TAG_DONE)
        if (view is TextView) SystemFonts.apply(view)

        if (view is ViewGroup) stylePageSurface(view, p, dp)
        when {
            view is android.widget.ScrollView -> SectionLists.installSettings(view, p)
            view is ViewGroup && isResourceName(view, "layout_searchContainer") -> {
                SearchStyler.install(view, p)
            }
            view is ViewGroup && (cls.endsWith(".ChipGroup") || cls.endsWith(".MaterialButtonToggleGroup")) -> {
                PillFeedback.watchGroup(view)
            }
            view is TextView && isResourceName(view, "button_today") -> {
                styleToolbarPill(view, p, dp, today = true)
                return
            }
            view is TextView && isResourceName(view, "fab_today") -> {
                styleTodayShortcut(view, p, dp)
                return
            }
            view is TextView && isInsideToolbar(view) && (isResourceName(view, "button_follow") ||
                (view.parent as? View)?.let { isResourceName(it, "menu_button_follow") } == true ||
                (isDirectChildOfActionMenu(view) && view.text.isNotBlank()) ||
                view.text.toString().equals("Following", true) || view.text.toString().equals("Follow", true)) -> {
                styleToolbarPill(view, p, dp, today = false)
                return
            }

            // 1. Cards (MaterialCardView / CardView) -> expressive 24dp corners, tonal surfaceContainer, 0 elevation
            cls.contains("CardView") -> {
                trySetFloat(view, "setRadius", dp(24f))
                trySetFloat(view, "setCardElevation", 0f)
                trySetFloat(view, "setMaxCardElevation", 0f)
                trySetInt(view, "setCardBackgroundColor", p.surfaceContainer)
                trySetInt(view, "setStrokeWidth", if (match) 0 else dp(1f).toInt())
                trySetInt(view, "setStrokeColor", p.outlineVariant)
                attachPressScale(view)
            }

            cls.endsWith(".CoordinatorLayout") -> {
                if (view.background is ColorDrawable) view.setBackgroundColor(p.surface)
                trySetInt(view, "setStatusBarBackgroundColor", Color.TRANSPARENT)
            }
            cls.endsWith(".CollapsingToolbarLayout") -> {
                trySetInt(view, "setStatusBarScrimColor", p.surface)
            }

            // 2. Toolbars / AppBars -> unified dynamic surface + circular icon buttons on the right
            cls.contains("AppBarLayout") || cls.endsWith(".Toolbar") || cls.endsWith(".MaterialToolbar") -> {
                view.setBackgroundColor(p.surface)
                view.elevation = 0f
                if (cls.endsWith(".AppBarLayout")) {
                    trySetInt(view, "setStatusBarForegroundColor", Color.TRANSPARENT)
                }
                trySetInt(view, "setTitleTextColor", p.onSurface)
                trySetInt(view, "setSubtitleTextColor", p.onSurfaceVariant)
            }

            view is TextView && isResourceName(view, "button_live") && isInsideToolbar(view) -> {
                styleLiveButton(view, dp)
            }
            cls.contains("ActionMenuItemView") || cls.contains("OverflowMenuButton") || isDirectChildOfActionMenu(view) -> {
                // Custom action containers supply their own geometry and touch targets.
                if (view !is ViewGroup && !isResourceName(view, "menu_show_ongoing")) {
                    styleToolbarCircleIcon(view, p, dp)
                }
            }

            view is ViewGroup && cls.contains("RecyclerView") -> {
                if (MenuPages.isFollowingList(view)) {
                    MenuPages(view, p).styleFollowing()
                } else if (!SectionLists.installFeed(view, p)) {
                    installMatchGroupStyler(view, p, dp)
                    SportsRows.install(view, p)
                }
            }
            view is ViewGroup && (cls.contains("SwipeRefreshLayout") ||
                cls.startsWith("androidx.swiperefreshlayout.widget.")) -> {
                ExpressiveRefresh.install(view, p)
                view.setBackgroundColor(p.background)
            }

            // 5. MaterialButton -> full pill shape, Flux dynamic colors, spring press animation
            cls.contains("MaterialButton") -> {
                trySetInt(view, "setCornerRadius", dp(28f).toInt())
                trySetColorStateList(view, "setRippleColor", ColorStateList.valueOf(p.ripple))
                view.elevation = 0f
                attachPressScale(view, 0.96f)
            }

            // 6. FloatingActionButton -> MD3E rounded squircle container in primaryContainer
            cls.contains("FloatingActionButton") -> {
                if (view is TextView) view.setTextColor(p.onPrimaryContainer)
                view.backgroundTintList = ColorStateList.valueOf(p.primaryContainer)
                trySetColorStateList(view, "setImageTintList", ColorStateList.valueOf(p.onPrimaryContainer))
                attachPressScale(view, 0.94f)
            }

            // 7. Chips -> pill shape, dynamic secondaryContainer / surfaceContainerHigh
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

            // 9. Switches (SwitchMaterial / SwitchCompat) -> dynamic M3 track & thumb colors
            cls.contains("SwitchMaterial") || cls.contains("SwitchCompat") || cls.endsWith(".MaterialSwitch") -> {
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

            // 10. BottomSheet containers (CoordinatorLayout design_bottom_sheet)
            view.id != View.NO_ID && isResourceName(view, "design_bottom_sheet") -> {
                val bg = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setColor(p.surfaceContainer)
                    val r = dp(28f)
                    cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                }
                view.background = bg
            }

            // 11. Standard ImageButtons -> circular press feedback
            view is ImageButton -> {
                if (isInsideToolbar(view)) {
                    styleToolbarCircleIcon(view, p, dp)
                } else {
                    attachPressScale(view, 0.92f)
                }
            }
        }

        if (match) MatchPage.style(view, p, dp)
        SportsViews.style(view, p)

        // 12. Inject "Following" MD3E shortcut card at the top of the More screen
        if (view is ViewGroup && isMoreScreenContainer(view)) {
            maybeInjectFollowingCard(view, p, dp)
            MenuPages(view, p).styleMore(TAG_FOLLOWING_ROW)
        }

        // 14. ONLY remap FotMob brand-green accents inside backgrounds/ripples (never neutral card shades!)
        view.background?.let { remapAccentOnly(it, p) }

        // 15. Accent-tint green TextViews (live scores, active indicators) to dynamic primary
        if (view is TextView && !cls.contains("Chip") && !cls.contains("MaterialButton")) {
            val current = view.currentTextColor
            FluxPalette.remapAccent(current, p)?.let { mapped ->
                view.setTextColor(mapped)
            }
            if (isResourceName(view, "title") || isResourceName(view, "header")) {
                view.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            }
        }

        // 16. Recolor ONLY solid-tinted brand-green vector icons (never team crests/photos)
        if (view is ImageView && view.imageTintList != null) {
            val tint = view.imageTintList!!.defaultColor
            FluxPalette.remapAccent(tint, p)?.let { mapped ->
                view.imageTintList = ColorStateList.valueOf(mapped)
            }
        }

        // 17. Ensure root content containers match deepest Flux surface
        if (isResourceName(view, "content") || isResourceName(view, "container") || isResourceName(view, "main")) {
            if (view.background is ColorDrawable) {
                view.setBackgroundColor(p.background)
            }
        }
    }

    private fun installMatchGroupStyler(recycler: ViewGroup, p: FluxPalette, dp: (Float) -> Float) {
        if (recycler.getTag(TAG_MATCH_GROUP_HOOK) == true) return
        recycler.setTag(TAG_MATCH_GROUP_HOOK, true)
        val rowId = recycler.hostId("layout_matchLine")
        val wrapperId = recycler.hostId("liveLineWrapper")
        val matchId = recycler.hostId("layout_match")
        val headerId = recycler.hostId("header")
        val sepId = recycler.hostId("sep")
        val segments = FluxSegments(recycler, p)
        val headers = FluxSegments(recycler, p, 48)
        val leagueId = recycler.hostId("leagueContent")
        val titleId = recycler.hostId("textView_name")
        val inset = recycler.paddingStart
        val crestIds = listOf("imageView_teamLogoHome", "imageView_teamLogoAway").map { recycler.hostId(it) }
        val teamIds = listOf("textView_homeTeam", "textView_awayTeam", "textView_teamNameHome",
            "textView_teamNameAway").map { recycler.hostId(it) }
        val tvId = recycler.hostId("imageView_tvListing")

        fun decorate(surface: View, first: Boolean, last: Boolean) {
            if (!segments.bind(surface, first, last, fixedHeight = true)) return
            SportsMotion.fixture(surface)
            val size = (dp(26f) + 0.5f).toInt()
            for (id in crestIds) {
                val crest = surface.findViewById<View>(id) as? ImageView ?: continue
                if (crest.layoutParams.width != size || crest.layoutParams.height != size) {
                    crest.layoutParams = crest.layoutParams.apply {
                        width = size
                        height = size
                    }
                }
            }
            for (id in teamIds) {
                val team = surface.findViewById<View>(id) as? TextView ?: continue
                team.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            }
            // The TV, audio and alert icons share one end-aligned strip. Keep
            // the strip inside the 27dp corner even when only one icon is visible.
            val tools = surface.findViewById<View>(tvId)?.parent as? LinearLayout ?: return
            val lp = tools.layoutParams as? ViewGroup.MarginLayoutParams ?: return
            val end = dp(if (last) 18f else 14f).toInt()
            if (lp.marginEnd != end) {
                lp.marginEnd = end
                tools.layoutParams = lp
            }
            tools.setPaddingRelative(tools.paddingStart, tools.paddingTop, tools.paddingEnd, dp(8f).toInt())
        }

        // Check attached rows only. Don't depend on a named RecyclerView listener
        // surviving R8 or touch the surfaces of nested lists in pager pages.
        recycler.beforeDrawWhileAttached {
            var league: View? = null
            var previous: View? = null
            var first = true
            for (i in 0 until recycler.childCount) {
                val row = recycler.getChildAt(i)
                if (row.visibility == View.GONE) continue
                var surface: View? = null
                var header = false
                if (leagueId != View.NO_ID && row.id == leagueId) {
                    segments.align(row, inset)
                    // Center on the painted card, excluding the gap before the first match.
                    // Use layout bounds so a recycled row never accumulates offsets.
                    if (row is ViewGroup && row.height > headers.gap) {
                        val center = (row.height - headers.gap) / 2f
                        for (index in 0 until row.childCount) {
                            val child = row.getChildAt(index)
                            if (child.visibility != View.VISIBLE || (child !is TextView && child !is ImageView)) continue
                            val offset = kotlin.math.round(center - (child.top + child.bottom) / 2f)
                            if (child.translationY != offset) child.translationY = offset
                        }
                    }
                    if (row.getTag(TAG_MATCH_GROUP_HOOK) != true) {
                        row.setTag(TAG_MATCH_GROUP_HOOK, true)
                        row.elevation = 0f
                        row.minimumHeight = dp(48f).toInt()
                        row.setPaddingRelative(row.paddingStart, 0, row.paddingEnd, 0)
                        SportsMotion.league(row)
                        (row.findViewById<View>(titleId) as? TextView)?.apply {
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                            setTextColor(p.onSurface)
                            typeface = Typeface.DEFAULT_BOLD
                            gravity = Gravity.START or Gravity.CENTER_VERTICAL
                            textAlignment = View.TEXT_ALIGNMENT_GRAVITY
                            includeFontPadding = false
                            maxLines = 2
                            ellipsize = android.text.TextUtils.TruncateAt.END
                        }
                    }
                } else if (row is LinearLayout) {
                    if (rowId != View.NO_ID && row.id == rowId) {
                        surface = row.findViewById<View>(wrapperId)
                        header = row.getChildAt(0)?.let { it !== surface && it.visibility == View.VISIBLE } == true
                    } else if (matchId != View.NO_ID && row.childCount >= 3 &&
                        row.getChildAt(0).id == headerId && row.getChildAt(1).id == matchId &&
                        row.getChildAt(2).id == sepId) {
                        surface = row.getChildAt(1)
                        header = row.getChildAt(0).visibility == View.VISIBLE
                        if (row.getChildAt(2).visibility != View.GONE) row.getChildAt(2).visibility = View.GONE
                        if (row.getTag(TAG_MATCH_GROUP_HOOK) != true) {
                            row.setTag(TAG_MATCH_GROUP_HOOK, true)
                            row.background = null
                            row.elevation = 0f
                        }
                        val space = if (header) dp(12f).toInt() else 0
                        if (row.paddingTop != space) row.setPadding(row.paddingLeft, space, row.paddingRight, row.paddingBottom)
                    }
                }
                surface?.let { segments.align(it, inset + row.paddingStart) }
                previous?.let { decorate(it, first, header || surface == null) }
                val joined = surface != null && !header
                league?.let { headers.bind(it, true, !joined, color = p.surfaceContainerHigh) }
                first = (previous == null && league == null) || header
                league = if (leagueId > 0 && row.id == leagueId) row else null
                previous = surface
            }
            previous?.let { decorate(it, first, true) }
            league?.let { headers.bind(it, true, true, color = p.surfaceContainerHigh) }
        }
    }

    private fun styleLiveButton(view: TextView, dp: (Float) -> Float) {
        val height = dp(48f).toInt()
        val inset = dp(4f).toInt()
        trySetInt(view, "setInsetTop", inset)
        trySetInt(view, "setInsetBottom", inset)
        trySetInt(view, "setCornerRadius", dp(20f).toInt())
        view.minimumWidth = dp(68f).toInt()
        view.minimumHeight = height
        view.gravity = Gravity.CENTER
        view.setPaddingRelative(dp(10f).toInt(), 0, dp(10f).toInt(), 0)
        view.layoutParams = view.layoutParams.apply {
            this.height = height
            if (this is ViewGroup.MarginLayoutParams) marginEnd = inset
        }
    }

    private fun styleToolbarCircleIcon(view: View, p: FluxPalette, dp: (Float) -> Float) {
        val parent = view.parent as? ViewGroup
        val action = when {
            isResourceName(view, "menu_calendar") -> ActionIcon.CALENDAR
            isResourceName(view, "menu_search") -> ActionIcon.SEARCH
            view is ImageButton && parent != null &&
                (0 until parent.childCount).any { isResourceName(parent.getChildAt(it), "menu_calendar") } ->
                ActionIcon.OVERFLOW
            else -> null
        }
        val circle = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(p.surfaceContainerHigh)
        }
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.WHITE)
        }
        val diameter = dp(40f).toInt()
        val target = dp(48f).toInt()
        val size = dp(24f).toInt()
        val ripple = RippleDrawable(ColorStateList.valueOf(p.ripple), circle, mask)
        view.background = LayerDrawable(arrayOf(ripple)).apply {
            setLayerSize(0, diameter, diameter)
            setLayerGravity(0, Gravity.CENTER)
        }
        if (action != null) {
            view.layoutParams = view.layoutParams.apply {
                width = target
                height = target
            }
            val glyph = FluxGlyph(action, size, p.onSurface)
            when (view) {
                is ImageView -> {
                    view.scaleType = ImageView.ScaleType.CENTER
                    view.setImageDrawable(glyph)
                }
                is TextView -> {
                    view.gravity = Gravity.CENTER
                    view.setCompoundDrawablesRelativeWithIntrinsicBounds(glyph, null, null, null)
                }
            }
        }
        val pad = (target - size) / 2
        view.setPadding(pad, pad, pad, pad)
        view.minimumWidth = target
        view.minimumHeight = target
        if (view is ImageView) view.imageTintList = ColorStateList.valueOf(p.onSurface)
        if (view is TextView) view.setTextColor(p.onSurface)
        attachPressScale(view, 0.90f)
    }

    private fun styleSegmentedTabLayout(tabLayout: ViewGroup, p: FluxPalette, dp: (Float) -> Float, match: Boolean) {
        val strip = tabLayout.getChildAt(0) as? LinearLayout ?: return
        val compact = isResourceName(tabLayout, "tabLayoutTableSelection")
        val appBar = tabLayout.parent as? ViewGroup
        val startAligned = match || (appBar != null && (0 until appBar.childCount).any {
            isResourceName(appBar.getChildAt(it), "toolbar_actionbar_news") ||
                isResourceName(appBar.getChildAt(it), "toolbar_actionbar_favorites")
        })
        val states = arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf())
        if (tabLayout.getTag(TAG_TAB_STYLE_HOOK) != true) {
            tabLayout.setTag(TAG_TAB_STYLE_HOOK, true)
            trySetInt(tabLayout, "setSelectedTabIndicatorHeight", 0)
            trySetInt(tabLayout, "setSelectedTabIndicatorColor", Color.TRANSPARENT)
            trySetColorStateList(tabLayout, "setTabRippleColor", ColorStateList.valueOf(Color.TRANSPARENT))
            trySetColorStateList(tabLayout, "setTabTextColors",
                ColorStateList(states, intArrayOf(p.onPrimary, p.onSurfaceVariant)))
            if (compact || startAligned) {
                // Keep natural tab widths and start at the leading edge on match and News pages.
                trySetInt(tabLayout, "setTabMode", 0)
                trySetInt(tabLayout, "setTabGravity", 2)
            }
            val side = if (compact) 0 else dp(16f).toInt()
            val edge = dp(4f).toInt()
            val inner = dp(3f).toInt()
            val track = GradientDrawable().apply {
                setColor(p.surfaceContainerLow)
                cornerRadius = dp(32f)
            }
            tabLayout.background = InsetDrawable(track, side, edge, side, edge)
            tabLayout.outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            tabLayout.clipToOutline = true
            tabLayout.clipChildren = true
            tabLayout.clipToPadding = true
            tabLayout.setPadding(side + inner, edge + inner, side + inner, edge + inner)
            val extra = (tabLayout.resources.configuration.fontScale - 1f).coerceAtLeast(0f)
            val height = dp((if (compact) 50f else 54f) + 18f * extra).toInt()
            tabLayout.minimumHeight = height
            tabLayout.layoutParams = tabLayout.layoutParams.apply { this.height = height }
            tabLayout.elevation = 0f
            tabLayout.isHorizontalScrollBarEnabled = false
            tabLayout.overScrollMode = View.OVER_SCROLL_NEVER
            strip.setPadding(0, 0, 0, 0)
            strip.gravity = if (startAligned) Gravity.START or Gravity.CENTER_VERTICAL else Gravity.CENTER
            // FotMob reassigns colors when a pager binds or changes selection.
            // Read the same selected flag that drives the background selector.
            var lastIndex = -1
            var lastCount = 0
            tabLayout.beforeDrawWhileAttached {
                var selectedIndex = -1
                for (i in 0 until strip.childCount) {
                    val tab = strip.getChildAt(i)
                    if (tab.isSelected) selectedIndex = i
                    if (tab.right < tabLayout.scrollX || tab.left > tabLayout.scrollX + tabLayout.width) continue
                    syncTabLabel(tab, if (tab.isSelected) p.onPrimary else p.onSurfaceVariant)
                }
                if (selectedIndex >= 0) {
                    if (lastIndex >= 0 && lastCount == strip.childCount && lastIndex != selectedIndex) {
                        PillFeedback.tick(tabLayout)
                    }
                    lastIndex = selectedIndex
                }
                lastCount = strip.childCount
            }
        }
        for (i in 0 until strip.childCount) {
            val tab = strip.getChildAt(i)
            if (tab.getTag(TAG_TAB_STYLE_HOOK) === tab.background && tab.background != null) continue
            val selector = android.graphics.drawable.StateListDrawable().apply {
                addState(states[0], GradientDrawable().apply {
                    setColor(p.primary)
                    cornerRadius = dp(32f)
                })
                addState(states[1], ColorDrawable(Color.TRANSPARENT))
            }
            tab.background = selector
            tab.setTag(TAG_TAB_STYLE_HOOK, selector)
            val horizontal = dp(if (compact) 10f else 12f).toInt()
            tab.setPadding(horizontal, 0, horizontal, 0)
            if (tab is LinearLayout) tab.gravity = Gravity.CENTER
            if (compact) tab.minimumWidth = dp(60f).toInt()
            syncTabLabel(tab, if (tab.isSelected) p.onPrimary else p.onSurfaceVariant)
        }
    }

    private fun syncTabLabel(view: View, ink: Int) {
        if (view is TextView) {
            if (view.currentTextColor != ink) view.setTextColor(ink)
            if (view.getTag(TAG_TAB_STYLE_HOOK) == null) {
                view.setTag(TAG_TAB_STYLE_HOOK, true)
                SystemFonts.apply(view)
                view.gravity = Gravity.CENTER
                view.includeFontPadding = false
                view.setSingleLine()
            }
            val text = view.text as? android.text.Spanned ?: return
            val spanType = android.text.style.ForegroundColorSpan::class.java
            if (text.nextSpanTransition(-1, text.length, spanType) >= text.length) return
            val clean = android.text.SpannableString(text)
            for (span in clean.getSpans(0, clean.length, spanType)) clean.removeSpan(span)
            view.text = clean
        } else if (view is ViewGroup) {
            for (i in 0 until view.childCount) syncTabLabel(view.getChildAt(i), ink)
        }
    }

    private fun stylePageSurface(view: ViewGroup, p: FluxPalette, dp: (Float) -> Float) {
        val solid = view.background as? ColorDrawable
        if (solid != null && !view.isClickable && !view.javaClass.name.contains("CardView")) {
            val color = solid.color
            if ((p.isDark && color == Color.BLACK) || (!p.isDark && color == Color.WHITE)) {
                view.setBackgroundColor(p.background)
            }
        }
        if (view.childCount == 3 && isResourceName(view.getChildAt(0), "imageView_logo") &&
            isResourceName(view.getChildAt(1), "textView_title") &&
            isResourceName(view.getChildAt(2), "button_dots_menu")) {
            // news_header.xml is recycled for Trending and other feed sections.
            view.setBackgroundColor(p.surface)
            (view.getChildAt(1) as? TextView)?.setTextColor(p.onSurface)
        }
        if (isResourceName(view, "spinner_background")) view.setBackgroundColor(p.surface)
        if (isResourceName(view, "spinner_season")) {
            view.background = GradientDrawable().apply {
                cornerRadius = dp(20f)
                setColor(p.surfaceContainerHigh)
            }
            val pad = dp(10f).toInt()
            view.setPadding(pad, 0, pad, 0)
            view.minimumHeight = dp(40f).toInt()
        }
    }

    private fun styleToolbarPill(button: TextView, p: FluxPalette, dp: (Float) -> Float, today: Boolean) {
        val fill = if (today) p.primary else p.secondaryContainer
        val ink = if (today) p.onPrimary else p.onSecondaryContainer
        val target = dp(48f).toInt()
        val inset = dp(4f).toInt()
        val host = button.parent as? ViewGroup
        // FotMob wraps Following in a compact action view. Let the wrapper
        // accommodate the full touch target without adding a second inset.
        if (host != null && !isDirectChildOfActionMenu(button) && host.childCount == 1 &&
            isInsideToolbar(button)) {
            host.setPadding(0, 0, 0, 0)
            host.minimumHeight = target
            host.layoutParams = host.layoutParams.apply {
                height = target
                width = ViewGroup.LayoutParams.WRAP_CONTENT
            }
        }
        button.layoutParams = button.layoutParams.apply {
            height = target
            width = ViewGroup.LayoutParams.WRAP_CONTENT
            if (this is ViewGroup.MarginLayoutParams) {
                topMargin = 0
                bottomMargin = 0
            }
        }
        button.minimumWidth = dp(if (today) 84f else 104f).toInt()
        button.minimumHeight = target
        button.gravity = Gravity.CENTER
        button.includeFontPadding = false
        button.setSingleLine()
        val shape = GradientDrawable().apply {
            cornerRadius = dp(24f)
            setColor(fill)
        }
        val pill = InsetDrawable(RippleDrawable(ColorStateList.valueOf(p.ripple), shape, null),
            0, inset, 0, inset)
        val pad = dp(18f).toInt()
        fun sync() {
            if (button.background !== pill) {
                button.backgroundTintList = null
                button.background = pill
                button.setPaddingRelative(pad, 0, pad, 0)
            }
            if (button.currentTextColor != ink) button.setTextColor(ink)
        }
        sync()
        button.beforeDrawWhileAttached { sync() }
    }

    private fun styleTodayShortcut(button: TextView, p: FluxPalette, dp: (Float) -> Float) {
        val fill = p.primary
        val ink = p.onPrimary
        val tint = ColorStateList.valueOf(fill)
        val iconTint = ColorStateList.valueOf(ink)
        button.gravity = Gravity.CENTER
        button.includeFontPadding = false
        button.setSingleLine()
        button.minimumHeight = dp(40f).toInt()
        button.minimumWidth = dp(80f).toInt()
        val pad = dp(16f).toInt()
        button.setPaddingRelative(pad, 0, pad, 0)
        trySetInt(button, "setCornerRadius", dp(24f).toInt())
        trySetColorStateList(button, "setIconTint", iconTint)
        trySetColorStateList(button, "setRippleColor", ColorStateList.valueOf(p.ripple))
        fun colors() {
            if (button.backgroundTintList?.defaultColor != fill) button.backgroundTintList = tint
            if (button.currentTextColor != ink) button.setTextColor(ink)
        }
        colors()
        button.beforeDrawWhileAttached { colors() }
    }

    /**
     * Detects FotMob's More screen vertical container and injects a clean MD3E
     * "Following" shortcut card at the top so users can still reach Following
     * after moving it out of the 4-tab bottom navigation bar.
     */
    private fun isMoreScreenContainer(view: ViewGroup): Boolean {
        // fragment_more.xml uses a generic linearLayout inside a ScrollView.
        // Check its direct children so other screens with the same ID are untouched.
        if (view !is LinearLayout || view.orientation != LinearLayout.VERTICAL ||
            view.parent !is android.widget.ScrollView) return false
        val lineup = view.hostId("layout_lineupBuilder")
        val settings = view.hostId("layout_settings")
        if (lineup == View.NO_ID || settings == View.NO_ID) return false
        var hasLineup = false
        var hasSettings = false
        for (i in 0 until view.childCount) {
            when (view.getChildAt(i).id) {
                lineup -> hasLineup = true
                settings -> hasSettings = true
            }
        }
        return hasLineup && hasSettings
    }

    private fun maybeInjectFollowingCard(container: ViewGroup, p: FluxPalette, dp: (Float) -> Float) {
        if (container.findViewWithTag<View>(TAG_FOLLOWING_ROW) != null) return
        val ctx: Context = container.context
        val row = LinearLayout(ctx).apply {
            tag = TAG_FOLLOWING_ROW
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            val padH = dp(13f).toInt()
            val padV = dp(11f).toInt()
            setPadding(padH, padV, padH, padV)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            setOnClickListener { NavBarStyler.openFavorites() }
        }

        // Circular tonal star icon container
        val starResId = ctx.resources.getIdentifier("fotmob_ui_icon_android_favorites_active", "drawable", ctx.packageName)
        val iconBox = ImageView(ctx).apply {
            val size = dp(54f).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginEnd = dp(14f).toInt()
            }
            val pIcon = dp(14f).toInt()
            setPadding(pIcon, pIcon, pIcon, pIcon)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(p.secondaryContainer)
            }
            setImageResource(if (starResId != 0) starResId else android.R.drawable.btn_star_big_on)
            imageTintList = ColorStateList.valueOf(p.onSecondaryContainer)
        }

        val label = TextView(ctx).apply {
            text = "Following"
            setTextColor(p.onSurface)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val chevron = TextView(ctx).apply {
            text = "›"
            setTextColor(p.onSurfaceVariant)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
        }

        row.addView(iconBox)
        row.addView(label)
        row.addView(chevron)
        container.addView(row, 0)
    }

    private fun isDirectChildOfActionMenu(view: View): Boolean {
        val parent = view.parent as? View ?: return false
        return parent.javaClass.name.contains("ActionMenuView")
    }

    private fun isInsideToolbar(view: View): Boolean {
        var parent: View? = view.parent as? View
        var depth = 0
        while (parent != null && depth < 4) {
            val n = parent.javaClass.name
            if (n.endsWith(".Toolbar") || n.endsWith(".MaterialToolbar") || n.contains("ActionMenuView")) {
                return true
            }
            parent = parent.parent as? View
            depth++
        }
        return false
    }

    private fun remapAccentOnly(drawable: android.graphics.drawable.Drawable, p: FluxPalette) {
        when (drawable) {
            is ColorDrawable -> {
                FluxPalette.remapAccent(drawable.color, p)?.let { drawable.color = it }
            }
            is GradientDrawable -> {
                drawable.color?.defaultColor?.let { c ->
                    FluxPalette.remapAccent(c, p)?.let { drawable.setColor(it) }
                }
            }
            is LayerDrawable -> {
                for (i in 0 until drawable.numberOfLayers) {
                    remapAccentOnly(drawable.getDrawable(i), p)
                }
            }
            is RippleDrawable -> {
                drawable.setColor(ColorStateList.valueOf(p.ripple))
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
            val n = view.resources.getResourceEntryName(view.id)
            n.equals(target, ignoreCase = true) || n.contains(target, ignoreCase = true)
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
