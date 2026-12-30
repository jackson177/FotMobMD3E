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
import java.lang.reflect.Proxy

/**
 * Applies Flux Notes / Flux Weather MD3E styling to FotMob's native Android Views:
 *  - Circular tonal icon containers (`40dp × 40dp`, `surfaceContainer`) for top-right toolbar icons
 *  - Compact text-only date `TabLayout` (Today / Yesterday / Tomorrow...), preserving FotMob's original date-strip layout.
 *  - Connected match segments styled from attached RecyclerView fixture rows, rather than guessed drawable names.
 *  - Injected MD3E "Following" card inside the More screen that opens native Following
 *  - Expressive rounded pills, switches, buttons, FABs, bottom sheets, and press-scale animations
 */
object Md3eViewStyler {

    private const val TAG_KEY = 0x7F7E0002
    private const val TAG_DONE = 1
    private const val TAG_FOLLOWING_ROW = "flux_md3e_following_row"
    private const val TAG_MATCH_GROUP_HOOK = 0x7F7E0003
    private const val TAG_MATCH_GROUP_POSITION = 0x7F7E0004
    private const val TAG_MATCH_ORIGINAL_BACKGROUND = 0x7F7E0005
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
        if (view.getTag(TAG_KEY) == TAG_DONE) {
            if (view.javaClass.name.contains("TabLayout")) {
                if (isDateTabLayout(view)) updatePlainDateTabs(view, p)
                else updateSegmentedTabs(view, p)
            }
            return
        }
        view.setTag(TAG_KEY, TAG_DONE)

        val cls = view.javaClass.name
        val dm = view.context.resources.displayMetrics
        val dp = { v: Float -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, dm) }

        when {
            // 1. Cards (MaterialCardView / CardView) -> expressive 24dp corners, tonal surfaceContainer, 0 elevation
            cls.contains("CardView") -> {
                trySetFloat(view, "setRadius", dp(24f))
                trySetFloat(view, "setCardElevation", 0f)
                trySetFloat(view, "setMaxCardElevation", 0f)
                trySetInt(view, "setCardBackgroundColor", p.surfaceContainer)
                trySetInt(view, "setStrokeWidth", 0)
                attachPressScale(view)
            }

            // 2. Toolbars / AppBars -> unified dynamic surface + circular icon buttons on the right
            cls.contains("AppBarLayout") || cls.endsWith(".Toolbar") || cls.endsWith(".MaterialToolbar") -> {
                view.setBackgroundColor(p.surface)
                view.elevation = 0f
                trySetInt(view, "setTitleTextColor", p.onSurface)
                trySetInt(view, "setSubtitleTextColor", p.onSurfaceVariant)
            }

            // 3. Top-right toolbar icon containers (Calendar, Search, AND 3-dot Overflow!) -> Flux Notes circular tonal pills!
            cls.contains("ActionMenuItemView") || cls.contains("OverflowMenuButton") || isDirectChildOfActionMenu(view) -> {
                // FotMob's Live control is intentionally a pill, not a toolbar circle.
                if (!isLiveControl(view)) styleToolbarCircleIcon(view, p, dp)
            }

            // 4. SwipeRefreshLayout / RecyclerView -> clean darkest surface + clean side inset so TV icons never clip
            cls.contains("RecyclerView") -> {
                view.setBackgroundColor(p.background)
                if (view is ViewGroup && view.paddingLeft == 0 && view.paddingRight == 0) {
                    val side = dp(10f).toInt()
                    view.setPadding(side, view.paddingTop, side, view.paddingBottom)
                    view.clipToPadding = false
                }
                // Fixture cards are grouped from the actual attached list rows,
                // not guessed from FotMob's card_top/card_item resource names.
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

            // 8. Date navigation remains a compact text strip (FotMob's original
            // layout); the Flux Notes segmented track is reserved for true filters.
            cls.contains("TabLayout") -> {
                if (isDateTabLayout(view)) stylePlainDateTabLayout(view, p, dp)
                else styleSegmentedTabLayout(view, p, dp)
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

    private fun installMatchGroupStyler(recyclerView: View, p: FluxPalette, dp: (Float) -> Float) {
        val group = recyclerView as? ViewGroup ?: return
        if (group.getTag(TAG_MATCH_GROUP_HOOK) == true) return
        group.setTag(TAG_MATCH_GROUP_HOOK, true)

        val refresh = {
            group.post { styleAttachedMatchGroups(group, p, dp) }
        }
        group.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> refresh() }

        // RecyclerView attachment callbacks catch data updates without polling.
        try {
            val listenerClass = group.context.classLoader.loadClass(
                "androidx.recyclerview.widget.RecyclerView\$OnChildAttachStateChangeListener",
            )
            val listener = Proxy.newProxyInstance(
                listenerClass.classLoader,
                arrayOf(listenerClass),
            ) { _, method, _ ->
                when (method.name) {
                    "onChildViewAttachedToWindow", "onChildViewDetachedFromWindow" -> refresh()
                    "hashCode" -> 0
                    "equals" -> false
                    "toString" -> "FotMobMatchGroupListener"
                }
                null
            }
            XposedHelpers.callMethod(group, "addOnChildAttachStateChangeListener", listener)
        } catch (_: Throwable) {
        }
        refresh()
    }

    private fun styleAttachedMatchGroups(recycler: ViewGroup, p: FluxPalette, dp: (Float) -> Float) {
        val surfaces = mutableListOf<View?>()
        for (i in 0 until recycler.childCount) {
            val item = recycler.getChildAt(i)
            val surface = findFixtureSurface(item, recycler.width, dp)
            restoreStyledMatchSurfacesExcept(item, surface)
            surfaces += surface
        }

        var index = 0
        while (index < surfaces.size) {
            if (surfaces[index] == null) {
                index++
                continue
            }
            val start = index
            while (index < surfaces.size && surfaces[index] != null) index++
            val end = index - 1
            for (position in start..end) {
                val shapePosition = when {
                    start == end -> 0 // isolated fixture: all four corners
                    position == start -> 1 // first fixture: rounded top only
                    position == end -> 3 // last fixture: rounded bottom only
                    else -> 2 // middle fixture: square joins
                }
                val surface = surfaces[position] ?: continue
                if (surface.getTag(TAG_MATCH_ORIGINAL_BACKGROUND) == null) {
                    surface.setTag(TAG_MATCH_ORIGINAL_BACKGROUND, surface.background ?: ColorDrawable(Color.TRANSPARENT))
                }
                if (surface.getTag(TAG_MATCH_GROUP_POSITION) == shapePosition) continue
                surface.setTag(TAG_MATCH_GROUP_POSITION, shapePosition)
                applyFixtureSegment(surface, p, dp, shapePosition, position != end)
            }
        }
    }

    private fun restoreStyledMatchSurfacesExcept(root: View, keep: View?) {
        if (root !== keep && root.getTag(TAG_MATCH_GROUP_POSITION) != null) {
            val original = root.getTag(TAG_MATCH_ORIGINAL_BACKGROUND) as? android.graphics.drawable.Drawable
            root.background = original ?: ColorDrawable(Color.TRANSPARENT)
            root.setTag(TAG_MATCH_GROUP_POSITION, null)
            root.setTag(TAG_MATCH_ORIGINAL_BACKGROUND, null)
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) restoreStyledMatchSurfacesExcept(root.getChildAt(i), keep)
        }
    }

    private fun findFixtureSurface(item: View, recyclerWidth: Int, dp: (Float) -> Float): View? {
        var best: View? = null
        var bestDepth = -1
        val minWidth = (recyclerWidth * 0.68f).toInt()
        val minHeight = dp(36f).toInt()
        val maxHeight = dp(170f).toInt()

        fun visit(view: View, depth: Int): Pair<Int, Int> {
            var imageCount = if (view is ImageView && view.visibility == View.VISIBLE) 1 else 0
            var textCount = if (view is TextView && view.visibility == View.VISIBLE && !view.text.isNullOrBlank()) 1 else 0
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) {
                    val counts = visit(view.getChildAt(i), depth + 1)
                    imageCount += counts.first
                    textCount += counts.second
                }
            }
            val plausibleRow = view is ViewGroup &&
                view.width >= minWidth &&
                view.height in minHeight..maxHeight &&
                imageCount >= 2 && textCount >= 3
            if (plausibleRow && depth >= bestDepth) {
                best = view
                bestDepth = depth
            }
            return imageCount to textCount
        }

        visit(item, 0)
        return best
    }

    private fun applyFixtureSegment(
        view: View,
        p: FluxPalette,
        dp: (Float) -> Float,
        position: Int,
        addDivider: Boolean,
    ) {
        val radius = dp(22f)
        val radii = when (position) {
            0 -> floatArrayOf(radius, radius, radius, radius, radius, radius, radius, radius)
            1 -> floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f)
            3 -> floatArrayOf(0f, 0f, 0f, 0f, radius, radius, radius, radius)
            else -> floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        }
        val fill = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(p.surfaceContainer)
            cornerRadii = radii
        }
        val content: android.graphics.drawable.Drawable = if (addDivider) {
            LayerDrawable(arrayOf(fill, ColorDrawable(p.outlineVariant))).apply {
                setLayerWidth(1, ViewGroup.LayoutParams.MATCH_PARENT)
                setLayerHeight(1, dp(1f).toInt().coerceAtLeast(1))
                setLayerGravity(1, Gravity.BOTTOM)
                val inset = dp(16f).toInt()
                setLayerInset(1, inset, 0, inset, 0)
            }
        } else fill
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.WHITE)
            cornerRadii = radii
        }
        view.background = RippleDrawable(ColorStateList.valueOf(p.ripple), content, mask)
    }

    private fun isLiveControl(root: View): Boolean {
        if (isResourceName(root, "live")) return true
        if (root is TextView && root.text?.toString()?.trim()?.equals("Live", ignoreCase = true) == true) return true
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                if (isLiveControl(root.getChildAt(i))) return true
            }
        }
        return false
    }

    /**
     * Styles top-right toolbar icons (Calendar, Search, 3-dot Overflow) inside crisp
     * circular `surfaceContainer` containers matching Flux Notes' header menu button.
     */
    private fun styleToolbarCircleIcon(view: View, p: FluxPalette, dp: (Float) -> Float) {
        val circle = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(p.surfaceContainerHigh)
        }
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.WHITE)
        }
        val inset = dp(3f).toInt()
        view.background = InsetDrawable(
            RippleDrawable(ColorStateList.valueOf(p.ripple), circle, mask),
            inset, inset, inset, inset,
        )
        val pad = dp(9f).toInt()
        view.setPadding(pad, pad, pad, pad)
        val minSize = dp(44f).toInt()
        view.minimumWidth = minSize
        view.minimumHeight = minSize
        if (view is ImageView) {
            view.imageTintList = ColorStateList.valueOf(p.onSurface)
        } else if (view is TextView) {
            view.setTextColor(p.onSurface)
            for (d in view.compoundDrawables) {
                d?.setTint(p.onSurface)
            }
        }
        attachPressScale(view, 0.90f)
    }

    private fun isDateTabLayout(root: View): Boolean {
        val labels = mutableListOf<String>()
        fun collect(view: View) {
            if (view is TextView) labels += view.text?.toString()?.trim()?.lowercase().orEmpty()
            if (view is ViewGroup) {
                for (i in 0 until view.childCount) collect(view.getChildAt(i))
            }
        }
        collect(root)
        return labels.any { it == "today" || it == "yesterday" || it == "tomorrow" }
    }

    private fun stylePlainDateTabLayout(tabLayout: View, p: FluxPalette, dp: (Float) -> Float) {
        tabLayout.background = ColorDrawable(Color.TRANSPARENT)
        tabLayout.elevation = 0f
        tabLayout.setPadding(0, 0, 0, 0)
        trySetInt(tabLayout, "setSelectedTabIndicatorHeight", 0)
        trySetInt(tabLayout, "setSelectedTabIndicatorColor", Color.TRANSPARENT)
        trySetColorStateList(tabLayout, "setTabRippleColor", ColorStateList.valueOf(Color.TRANSPARENT))
        try {
            tabLayout.javaClass.getMethod(
                "setSelectedTabIndicator",
                android.graphics.drawable.Drawable::class.java,
            ).invoke(tabLayout, ColorDrawable(Color.TRANSPARENT))
        } catch (_: Throwable) {
        }
        try {
            val listenerClass = tabLayout.context.classLoader.loadClass(
                "com.google.android.material.tabs.TabLayout\$OnTabSelectedListener",
            )
            val listener = Proxy.newProxyInstance(
                listenerClass.classLoader,
                arrayOf(listenerClass),
            ) { _, _, _ ->
                tabLayout.post { updatePlainDateTabs(tabLayout, p) }
                null
            }
            tabLayout.javaClass.getMethod("addOnTabSelectedListener", listenerClass).invoke(tabLayout, listener)
        } catch (_: Throwable) {
        }
        tabLayout.post { updatePlainDateTabs(tabLayout, p) }
        tabLayout.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            tabLayout.post { updatePlainDateTabs(tabLayout, p) }
        }
    }

    private fun updatePlainDateTabs(tabLayout: View, p: FluxPalette) {
        if (tabLayout !is ViewGroup || tabLayout.childCount == 0) return
        val strip = tabLayout.getChildAt(0) as? ViewGroup ?: return
        val dm = tabLayout.context.resources.displayMetrics
        val minHeight = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 40f, dm).toInt()
        val selectedPos = try {
            XposedHelpers.callMethod(tabLayout, "getSelectedTabPosition") as? Int ?: -1
        } catch (_: Throwable) {
            -1
        }
        for (i in 0 until strip.childCount) {
            val tabView = strip.getChildAt(i) ?: continue
            val selected = i == selectedPos || tabView.isSelected
            tabView.background = ColorDrawable(Color.TRANSPARENT)
            tabView.minimumHeight = minHeight
            styleTabText(tabView, if (selected) p.onSurface else p.onSurfaceVariant, selected)
        }
    }

    /**
     * Transforms non-date FotMob `TabLayout` filters into a Flux Notes-style segmented
     * pill control:
     *  - Outer rounded container (`surfaceContainer`, `20dp` radius)
     *  - Completely removes the green underline indicator
     *  - Selected tab = solid `primary` rounded pill with bold `onPrimary` text
     *  - Unselected tabs = tonal `surfaceContainerHigh` rounded segments with `onSurfaceVariant` text
     */
    private fun styleSegmentedTabLayout(tabLayout: View, p: FluxPalette, dp: (Float) -> Float) {
        // Kill the underline indicator 100%
        trySetInt(tabLayout, "setSelectedTabIndicatorHeight", 0)
        trySetInt(tabLayout, "setSelectedTabIndicatorColor", Color.TRANSPARENT)
        try {
            val m = tabLayout.javaClass.getMethod("setSelectedTabIndicator", android.graphics.drawable.Drawable::class.java)
            m.invoke(tabLayout, ColorDrawable(Color.TRANSPARENT))
        } catch (_: Throwable) {
        }
        trySetColorStateList(tabLayout, "setTabRippleColor", ColorStateList.valueOf(Color.TRANSPARENT))

        // Rounded outer track container
        val trackBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(p.surfaceContainer)
            cornerRadius = dp(20f)
        }
        val sideMargin = dp(12f).toInt()
        val vertMargin = dp(6f).toInt()
        tabLayout.background = InsetDrawable(trackBg, sideMargin, vertMargin, sideMargin, vertMargin)
        tabLayout.elevation = 0f
        val innerPad = dp(4f).toInt()
        tabLayout.setPadding(sideMargin + innerPad, vertMargin + innerPad, sideMargin + innerPad, vertMargin + innerPad)

        // Hook tab selection changes dynamically using a Proxy for TabLayout$OnTabSelectedListener
        try {
            val listenerCls = tabLayout.context.classLoader.loadClass(
                "com.google.android.material.tabs.TabLayout\$OnTabSelectedListener",
            )
            val proxy = Proxy.newProxyInstance(
                listenerCls.classLoader,
                arrayOf(listenerCls),
            ) { _, _, _ ->
                tabLayout.post { updateSegmentedTabs(tabLayout, p) }
                null
            }
            tabLayout.javaClass.getMethod("addOnTabSelectedListener", listenerCls).invoke(tabLayout, proxy)
        } catch (_: Throwable) {
        }

        // Initial pass once tabs are laid out
        tabLayout.post { updateSegmentedTabs(tabLayout, p) }
        tabLayout.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            tabLayout.post { updateSegmentedTabs(tabLayout, p) }
        }
    }

    private fun updateSegmentedTabs(tabLayout: View, p: FluxPalette) {
        if (tabLayout !is ViewGroup || tabLayout.childCount == 0) return
        val strip = tabLayout.getChildAt(0) as? ViewGroup ?: return
        val dm = tabLayout.context.resources.displayMetrics
        val dp = { v: Float -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, dm) }

        val selectedPos = try {
            XposedHelpers.callMethod(tabLayout, "getSelectedTabPosition") as? Int ?: -1
        } catch (_: Throwable) {
            -1
        }
        val gap = dp(3f).toInt().coerceAtLeast(1)

        for (i in 0 until strip.childCount) {
            val tabView = strip.getChildAt(i) ?: continue
            val isSelected = i == selectedPos || tabView.isSelected
            val radius = if (isSelected) dp(16f) else dp(10f)
            val fill = if (isSelected) p.primary else p.surfaceContainerHigh
            val textColor = if (isSelected) p.onPrimary else p.onSurfaceVariant

            val pill = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(fill)
                cornerRadius = radius
            }
            tabView.background = InsetDrawable(pill, gap, gap, gap, gap)
            tabView.minimumHeight = dp(38f).toInt()
            styleTabText(tabView, textColor, isSelected)
        }
    }

    private fun styleTabText(root: View, color: Int, isSelected: Boolean) {
        if (root is TextView) {
            root.setTextColor(color)
            root.typeface = Typeface.create(
                "sans-serif",
                if (isSelected) Typeface.BOLD else Typeface.NORMAL,
            )
            root.isAllCaps = false
            return
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                styleTabText(root.getChildAt(i), color, isSelected)
            }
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
