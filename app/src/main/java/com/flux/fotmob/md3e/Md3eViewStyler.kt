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
    private const val TAG_MATCH_GROUP_POSITION = 0x7F7E0004
    private const val TAG_MATCH_BACKGROUND = 0x7F7E0005
    private const val TAG_TAB_STYLE_HOOK = 0x7F7E0006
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
        if (view is android.widget.HorizontalScrollView && view.javaClass.name.contains("TabLayout")) return
        if (view is ViewGroup) {
            val count = view.childCount
            for (i in 0 until count) {
                val child = view.getChildAt(i) ?: continue
                walk(child, p, modulePath, depth + 1)
            }
        }
    }

    fun styleSingle(view: View, p: FluxPalette) {
        val cls = view.javaClass.name
        val dm = view.context.resources.displayMetrics
        val dp = { v: Float -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, dm) }
        if (view is android.widget.HorizontalScrollView && cls.contains("TabLayout")) {
            styleSegmentedTabLayout(view, p, dp)
            return
        }
        if (view.getTag(TAG_KEY) == TAG_DONE) return
        view.setTag(TAG_KEY, TAG_DONE)

        when {
            // 1. Cards (MaterialCardView / CardView) -> expressive 24dp corners, tonal surfaceContainer, 0 elevation
            cls.contains("CardView") -> {
                trySetFloat(view, "setRadius", dp(24f))
                trySetFloat(view, "setCardElevation", 0f)
                trySetFloat(view, "setMaxCardElevation", 0f)
                trySetInt(view, "setCardBackgroundColor", p.surfaceContainer)
                trySetInt(view, "setStrokeWidth", dp(1f).toInt())
                trySetInt(view, "setStrokeColor", p.outlineVariant)
                attachPressScale(view)
            }

            // 2. Toolbars / AppBars -> unified dynamic surface + circular icon buttons on the right
            cls.contains("AppBarLayout") || cls.endsWith(".Toolbar") || cls.endsWith(".MaterialToolbar") -> {
                view.setBackgroundColor(p.surface)
                view.elevation = 0f
                trySetInt(view, "setTitleTextColor", p.onSurface)
                trySetInt(view, "setSubtitleTextColor", p.onSurfaceVariant)
            }

            view is TextView && isResourceName(view, "button_live") && isInsideToolbar(view) -> {
                styleLiveButton(view, dp)
            }
            cls.contains("ActionMenuItemView") || cls.contains("OverflowMenuButton") || isDirectChildOfActionMenu(view) -> {
                if (!isResourceName(view, "menu_show_ongoing") &&
                    !(view is ViewGroup && view.findViewById<View>(view.hostId("button_live")) != null)) {
                    styleToolbarCircleIcon(view, p, dp)
                }
            }

            view is ViewGroup && cls.contains("RecyclerView") -> {
                installMatchGroupStyler(view, p, dp)
            }
            cls.contains("SwipeRefreshLayout") -> {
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

        // 12. Inject "Following" MD3E shortcut card at the top of the More screen
        if (view is ViewGroup && isMoreScreenContainer(view)) {
            maybeInjectFollowingCard(view, p, dp)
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
        val outer = dp(20f)
        val inner = dp(4f)
        val gap = dp(1f).toInt()

        fun segment(surface: View, first: Boolean, last: Boolean) {
            val position = (if (first) 1 else 0) + (if (last) 2 else 0)
            // FotMob replaces backgrounds on bind, even if the row position hasn't changed.
            if (surface.getTag(TAG_MATCH_GROUP_POSITION) == position &&
                surface.background === surface.getTag(TAG_MATCH_BACKGROUND)) return
            val top = if (first) outer else inner
            val bottom = if (last) outer else inner
            val corners = floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom)
            fun shape(color: Int) = GradientDrawable().apply {
                setColor(color)
                cornerRadii = corners
            }
            val ripple = RippleDrawable(ColorStateList.valueOf(p.ripple), shape(p.surfaceContainer), shape(Color.WHITE))
            val drawable = InsetDrawable(ripple, 0, gap, 0, gap)
            val left = surface.paddingLeft
            val right = surface.paddingRight
            val above = surface.paddingTop
            val below = surface.paddingBottom
            surface.background = drawable
            surface.setPadding(left, above, right, below)
            surface.setTag(TAG_MATCH_GROUP_POSITION, position)
            surface.setTag(TAG_MATCH_BACKGROUND, drawable)
        }

        // Check attached rows only. Don't depend on a named RecyclerView listener
        // surviving R8 or touch the surfaces of nested lists in pager pages.
        recycler.beforeDrawWhileAttached {
            var previous: View? = null
            var first = true
            for (i in 0 until recycler.childCount) {
                val row = recycler.getChildAt(i)
                if (row.visibility == View.GONE) continue
                var surface: View? = null
                var header = false
                if (row is LinearLayout) {
                    if (rowId != View.NO_ID && row.id == rowId) {
                        surface = row.findViewById<View>(wrapperId)
                        header = row.getChildAt(0)?.let { it !== surface && it.visibility == View.VISIBLE } == true
                    } else if (matchId != View.NO_ID && row.childCount >= 3 &&
                        row.getChildAt(0).id == headerId && row.getChildAt(1).id == matchId &&
                        row.getChildAt(2).id == sepId) {
                        surface = row.getChildAt(1)
                        header = row.getChildAt(0).visibility == View.VISIBLE
                    }
                }
                previous?.let { segment(it, first, header || surface == null) }
                first = previous == null || header
                previous = surface
            }
            previous?.let { segment(it, first, true) }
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

    private fun styleSegmentedTabLayout(tabLayout: ViewGroup, p: FluxPalette, dp: (Float) -> Float) {
        if (tabLayout.getTag(TAG_TAB_STYLE_HOOK) != true) {
            tabLayout.setTag(TAG_TAB_STYLE_HOOK, true)
            trySetInt(tabLayout, "setSelectedTabIndicatorHeight", 0)
            trySetInt(tabLayout, "setSelectedTabIndicatorColor", Color.TRANSPARENT)
            trySetColorStateList(tabLayout, "setTabRippleColor", ColorStateList.valueOf(Color.TRANSPARENT))
            val side = dp(16f).toInt()
            val edge = dp(4f).toInt()
            val inner = dp(3f).toInt()
            val track = GradientDrawable().apply {
                setColor(p.surfaceContainerLow)
                cornerRadius = dp(26f)
            }
            tabLayout.background = InsetDrawable(track, side, edge, side, edge)
            tabLayout.outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            tabLayout.clipToOutline = true
            tabLayout.clipChildren = true
            tabLayout.clipToPadding = true
            tabLayout.setPadding(side + inner, edge + inner, side + inner, edge + inner)
            tabLayout.minimumHeight = dp(50f).toInt()
            tabLayout.elevation = 0f
            tabLayout.isHorizontalScrollBarEnabled = false
            tabLayout.overScrollMode = View.OVER_SCROLL_NEVER
        }

        val strip = tabLayout.getChildAt(0) as? ViewGroup ?: return
        val states = arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf())
        val colors = ColorStateList(states, intArrayOf(p.onPrimary, p.onSurfaceVariant))
        fun styleLabel(view: View) {
            view.isDuplicateParentStateEnabled = true
            if (view is TextView) {
                view.setTextColor(colors)
                view.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                view.setSingleLine()
            } else if (view is ViewGroup) {
                for (i in 0 until view.childCount) styleLabel(view.getChildAt(i))
            }
        }
        for (i in 0 until strip.childCount) {
            val tab = strip.getChildAt(i)
            if (tab.getTag(TAG_TAB_STYLE_HOOK) === tab.background && tab.background != null) continue
            // Use TabView's own selected state. No separate scroll animator, delayed
            // selection callback or font width change competing with the pager.
            val selector = android.graphics.drawable.StateListDrawable().apply {
                addState(states[0], GradientDrawable().apply {
                    setColor(p.primary)
                    cornerRadius = dp(24f)
                })
                addState(states[1], ColorDrawable(Color.TRANSPARENT))
            }
            tab.background = selector
            tab.setTag(TAG_TAB_STYLE_HOOK, selector)
            if (tab is ViewGroup) {
                for (j in 0 until tab.childCount) styleLabel(tab.getChildAt(j))
            } else if (tab is TextView) tab.setTextColor(colors)
        }
    }

    /**
     * Detects FotMob's More screen vertical container and injects a clean MD3E
     * "Following" shortcut card at the top so users can still reach Following
     * after moving it out of the 4-tab bottom navigation bar.
     */
    private fun isMoreScreenContainer(view: ViewGroup): Boolean {
        val name = view.id.takeIf { it != View.NO_ID }?.let {
            try { view.resources.getResourceEntryName(it).lowercase() } catch (_: Throwable) { "" }
        } ?: ""
        return view is LinearLayout &&
            view.orientation == LinearLayout.VERTICAL &&
            (name.contains("more_menu") || name.contains("more_list") || name.contains("settings_container"))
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
            val padH = dp(16f).toInt()
            val padV = dp(14f).toInt()
            setPadding(padH, padV, padH, padV)
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(p.surfaceContainer)
                cornerRadius = dp(24f)
            }
            val mask = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(Color.WHITE)
                cornerRadius = dp(24f)
            }
            background = RippleDrawable(ColorStateList.valueOf(p.ripple), bg, mask)
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                setMargins(dp(12f).toInt(), dp(8f).toInt(), dp(12f).toInt(), dp(8f).toInt())
            }
            layoutParams = lp
            setOnClickListener { NavBarStyler.openFavorites() }
        }

        // Circular tonal star icon container
        val starResId = ctx.resources.getIdentifier("fotmob_ui_icon_android_favorites_active", "drawable", ctx.packageName)
        val iconBox = ImageView(ctx).apply {
            val size = dp(40f).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginEnd = dp(14f).toInt()
            }
            val pIcon = dp(9f).toInt()
            setPadding(pIcon, pIcon, pIcon, pIcon)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(p.secondaryContainer)
            }
            if (starResId != 0) setImageResource(starResId)
            imageTintList = ColorStateList.valueOf(p.onSecondaryContainer)
        }

        val label = TextView(ctx).apply {
            text = "Following"
            setTextColor(p.onSurface)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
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
        attachPressScale(row, 0.97f)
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
