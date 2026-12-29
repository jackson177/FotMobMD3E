package com.flux.fotmob.md3e

import android.animation.ValueAnimator
import android.content.res.ColorStateList
import android.content.res.XModuleResources
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.animation.PathInterpolator
import android.widget.ImageView
import android.widget.TextView
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import kotlin.math.abs
import kotlin.math.sin

/**
 * Restyles FotMob's Material `BottomNavigationView` and `NavigationRailView`
 * to follow Google MD3E guidelines and jackson177/FluxWeather's `Dock`:
 *  - Dynamic `surfaceContainerLow` background + edge-to-edge nav bar insets
 *  - Animated sliding & morphing pill (`64dp + 16dp * |sin(progress * PI)|`, height `32dp`)
 *    in `secondaryContainer`
 *  - Keeps FotMob's Matches/News/Leagues/Following icons (filled when selected, unfilled when not)
 *  - Replaces the "More" tab icon with Flux Weather's `flux_menu` / `flux_menu_selected`
 *  - 1.06x icon scale pop animation (150ms) and bold `onSurface` active label
 */
object NavBarStyler {

    private const val TAG_KEY = 0x7F7E0001
    private const val TAG_PILL_HOST = "flux_md3e_nav_pill"
    private val EMPHASIZED_DECEL = PathInterpolator(0.2f, 0f, 0f, 1f)

    fun isBottomNav(view: View): Boolean {
        val name = view.javaClass.name
        return name == "com.google.android.material.bottomnavigation.BottomNavigationView" ||
            name.endsWith(".BottomNavigationView")
    }

    fun isNavRail(view: View): Boolean {
        val name = view.javaClass.name
        return name == "com.google.android.material.navigationrail.NavigationRailView" ||
            name.endsWith(".NavigationRailView")
    }

    fun style(nav: View, modulePath: String) {
        if (nav.getTag(TAG_KEY) == TAG_PILL_HOST) return
        nav.setTag(TAG_KEY, TAG_PILL_HOST)

        val ctx = nav.context
        val p = FluxPalette.resolve(ctx)
        val dm = ctx.resources.displayMetrics
        fun dp(v: Float): Float = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, dm)

        // 1. Dynamic surfaceContainerLow background with no elevation shadow / divider
        nav.background = ColorDrawable(p.surfaceContainerLow)
        nav.elevation = 0f
        if (nav is ViewGroup) {
            nav.clipChildren = false
            nav.clipToPadding = false
        }

        // 2. Icon & label ColorStateLists (filled icon tinted onSecondaryContainer, inactive onSurfaceVariant)
        val checkedState = intArrayOf(android.R.attr.state_checked)
        val selectedState = intArrayOf(android.R.attr.state_selected)
        val defaultState = intArrayOf()
        val states = arrayOf(checkedState, selectedState, defaultState)

        val iconTint = ColorStateList(
            states,
            intArrayOf(p.onSecondaryContainer, p.onSecondaryContainer, p.onSurfaceVariant),
        )
        val textTint = ColorStateList(
            states,
            intArrayOf(p.onSurface, p.onSurface, p.onSurfaceVariant),
        )
        val rippleTint = ColorStateList.valueOf(Color.TRANSPARENT)

        tryInvoke(nav, "setItemIconTintList", arrayOf(ColorStateList::class.java), arrayOf(iconTint))
        tryInvoke(nav, "setItemTextColor", arrayOf(ColorStateList::class.java), arrayOf(textTint))
        tryInvoke(nav, "setItemRippleColor", arrayOf(ColorStateList::class.java), arrayOf(rippleTint))
        tryInvoke(nav, "setItemActiveIndicatorEnabled", arrayOf(Boolean::class.javaPrimitiveType!!), arrayOf(false))
        tryInvoke(nav, "setLabelVisibilityMode", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(1 /* LABEL_VISIBILITY_LABELED */))
        tryInvoke(nav, "setItemIconSize", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(dp(24f).toInt()))

        if (isBottomNav(nav)) {
            // Generous MD3E bottom nav padding + clean edge-to-edge nav bar inset
            nav.minimumHeight = dp(80f).toInt()
            nav.setOnApplyWindowInsetsListener { v, insets ->
                val bottomInset = if (Build.VERSION.SDK_INT >= 30) {
                    insets.getInsets(WindowInsets.Type.navigationBars()).bottom
                } else {
                    @Suppress("DEPRECATION")
                    insets.systemWindowInsetBottom
                }
                v.setPadding(v.paddingLeft, dp(10f).toInt(), v.paddingRight, bottomInset + dp(10f).toInt())
                insets
            }
            nav.requestApplyInsets()
        }

        // 3. Ensure "More" tab uses Flux Weather menu icon selector
        replaceMoreMenuIcon(nav, modulePath)

        // 4. Attach Flux Weather sliding & morphing pill overlay for BottomNavigationView
        if (isBottomNav(nav) && nav is ViewGroup) {
            attachSlidingPill(nav, p, dp(32f), dp(64f), dp(16f))
        } else if (isNavRail(nav)) {
            // Enable standard MD3E pill indicator on NavigationRailView with Flux palette
            tryInvoke(nav, "setItemActiveIndicatorEnabled", arrayOf(Boolean::class.javaPrimitiveType!!), arrayOf(true))
            tryInvoke(nav, "setItemActiveIndicatorColor", arrayOf(ColorStateList::class.java), arrayOf(ColorStateList.valueOf(p.secondaryContainer)))
            tryInvoke(nav, "setItemActiveIndicatorWidth", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(dp(56f).toInt()))
            tryInvoke(nav, "setItemActiveIndicatorHeight", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(dp(32f).toInt()))
        }

        // 5. Restyle internal item typography & run initial selection animation
        nav.post {
            styleNavItems(nav, p)
        }
    }

    private fun replaceMoreMenuIcon(nav: View, modulePath: String) {
        try {
            val menu = XposedHelpers.callMethod(nav, "getMenu") as? Menu ?: return
            val modRes = XModuleResources.createInstance(modulePath, null)
            val selector = modRes.getDrawable(R.drawable.flux_menu_tab, null) ?: return
            val moreResId = nav.context.resources.getIdentifier("navigation_more", "id", nav.context.packageName)

            for (i in 0 until menu.size()) {
                val item: MenuItem = menu.getItem(i)
                val title = item.title?.toString()?.lowercase() ?: ""
                if ((moreResId != 0 && item.itemId == moreResId) || title == "more" || i == menu.size() - 1) {
                    item.icon = selector.constantState?.newDrawable(nav.context.resources) ?: selector
                }
            }
        } catch (t: Throwable) {
            XposedBridge.log("FotMobMD3E: replaceMoreMenuIcon skipped: $t")
        }
    }

    private fun attachSlidingPill(nav: ViewGroup, p: FluxPalette, pillHeightPx: Float, baseWidthPx: Float, stretchPx: Float) {
        val menuView = findMenuView(nav) ?: return
        val pillDrawable = FluxSlidingPillDrawable(
            color = p.secondaryContainer,
            pillHeight = pillHeightPx,
            baseWidth = baseWidthPx,
            stretchWidth = stretchPx,
            isRtl = nav.layoutDirection == View.LAYOUT_DIRECTION_RTL,
        )

        val initialCount = menuView.childCount.coerceAtLeast(1)
        val initialIdx = findSelectedIndex(menuView)
        pillDrawable.snapTo(initialIdx, initialCount)

        // Wrap behind the menuView by replacing menuView's background with a layered drawable or directly our pill
        menuView.background = pillDrawable
        menuView.clipChildren = false
        menuView.clipToPadding = false

        var lastSelected = initialIdx

        val syncSelection = { animate: Boolean ->
            val count = menuView.childCount.coerceAtLeast(1)
            val idx = findSelectedIndex(menuView)
            pillDrawable.isRtl = nav.layoutDirection == View.LAYOUT_DIRECTION_RTL
            // Align pill vertically with the icon center of the active tab
            findFirstIconCenterY(menuView)?.let { cy ->
                pillDrawable.centerY = cy
            }
            if (idx != lastSelected || !animate) {
                if (animate) {
                    pillDrawable.animateTo(lastSelected, idx, count)
                    animateItemIcons(menuView, idx)
                } else {
                    pillDrawable.snapTo(idx, count)
                    animateItemIcons(menuView, idx, instant = true)
                }
                lastSelected = idx
                styleNavItems(nav, p)
            }
        }

        menuView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            syncSelection(false)
        }

        // Listen for selection changes on the tab items without clobbering FotMob's listener
        menuView.viewTreeObserver.addOnGlobalLayoutListener {
            val idx = findSelectedIndex(menuView)
            if (idx != lastSelected) {
                syncSelection(true)
            }
        }
    }

    private fun styleNavItems(nav: View, p: FluxPalette) {
        val menuView = findMenuView(nav) ?: return
        val selected = findSelectedIndex(menuView)
        for (i in 0 until menuView.childCount) {
            val itemView = menuView.getChildAt(i)
            val isActive = i == selected
            applyLabelStyle(itemView, isActive, p)
        }
    }

    private fun applyLabelStyle(root: View, isActive: Boolean, p: FluxPalette) {
        if (root is TextView) {
            root.setTextColor(if (isActive) p.onSurface else p.onSurfaceVariant)
            root.typeface = Typeface.create(
                "sans-serif",
                if (isActive) Typeface.BOLD else Typeface.NORMAL,
            )
            root.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            return
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                applyLabelStyle(root.getChildAt(i), isActive, p)
            }
        }
    }

    private fun animateItemIcons(menuView: ViewGroup, activeIdx: Int, instant: Boolean = false) {
        for (i in 0 until menuView.childCount) {
            val icon = findIconView(menuView.getChildAt(i)) ?: continue
            val targetScale = if (i == activeIdx) 1.06f else 1.0f
            if (instant) {
                icon.scaleX = targetScale
                icon.scaleY = targetScale
            } else {
                icon.animate()
                    .scaleX(targetScale)
                    .scaleY(targetScale)
                    .setDuration(150L)
                    .setInterpolator(EMPHASIZED_DECEL)
                    .start()
            }
        }
    }

    private fun findMenuView(nav: View): ViewGroup? {
        if (nav !is ViewGroup) return null
        for (i in 0 until nav.childCount) {
            val child = nav.getChildAt(i)
            if (child is ViewGroup && (child.javaClass.simpleName.contains("MenuView") || child.childCount >= 3)) {
                return child
            }
        }
        return null
    }

    private fun findSelectedIndex(menuView: ViewGroup): Int {
        for (i in 0 until menuView.childCount) {
            val c = menuView.getChildAt(i)
            if (c.isSelected || c.isActivated || isItemChecked(c)) return i
        }
        return 0
    }

    private fun isItemChecked(view: View): Boolean {
        return try {
            val data = XposedHelpers.callMethod(view, "getItemData") ?: return false
            (XposedHelpers.callMethod(data, "isChecked") as? Boolean) == true
        } catch (_: Throwable) {
            false
        }
    }

    private fun findIconView(root: View): ImageView? {
        if (root is ImageView) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val found = findIconView(root.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }

    private fun findFirstIconCenterY(menuView: ViewGroup): Float? {
        if (menuView.childCount == 0) return null
        val first = menuView.getChildAt(0)
        val icon = findIconView(first) ?: return null
        var y = icon.top + icon.height / 2f
        var parent: View? = icon.parent as? View
        while (parent != null && parent !== menuView) {
            y += parent.top
            parent = parent.parent as? View
        }
        return if (y > 0f) y else null
    }

    private fun tryInvoke(target: Any, name: String, paramTypes: Array<Class<*>>, args: Array<Any?>) {
        try {
            val m = target.javaClass.getMethod(name, *paramTypes)
            m.invoke(target, *args)
        } catch (_: Throwable) {
            // Method may differ across Material library versions; ignore safely.
        }
    }

    /**
     * Drawable implementing FluxWeather's sliding & morphing pill indicator:
     * `pillWidth(pos) = 64dp + 16dp * abs(sin(progress * PI))`.
     */
    private class FluxSlidingPillDrawable(
        color: Int,
        private val pillHeight: Float,
        private val baseWidth: Float,
        private val stretchWidth: Float,
        var isRtl: Boolean,
    ) : android.graphics.drawable.Drawable() {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        private val rect = RectF()
        private var currentPos = 0f
        private var tabCount = 5
        private var animProgress = 0f
        private var animator: ValueAnimator? = null
        var centerY: Float? = null

        fun snapTo(index: Int, count: Int) {
            animator?.cancel()
            tabCount = count.coerceAtLeast(1)
            currentPos = index.toFloat().coerceIn(0f, (tabCount - 1).toFloat())
            animProgress = 0f
            invalidateSelf()
        }

        fun animateTo(from: Int, to: Int, count: Int) {
            animator?.cancel()
            tabCount = count.coerceAtLeast(1)
            val start = from.toFloat().coerceIn(0f, (tabCount - 1).toFloat())
            val end = to.toFloat().coerceIn(0f, (tabCount - 1).toFloat())
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 280L
                interpolator = EMPHASIZED_DECEL
                addUpdateListener { va ->
                    val t = va.animatedValue as Float
                    currentPos = start + (end - start) * t
                    animProgress = t
                    invalidateSelf()
                }
                start()
            }
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.isEmpty) return
            val slot = b.width().toFloat() / tabCount
            val rawCx = b.left + slot * (currentPos + 0.5f)
            val cx = if (isRtl) b.right - (rawCx - b.left) else rawCx
            val width = minOf(slot, baseWidth + stretchWidth * abs(sin(animProgress * Math.PI)).toFloat())
            val cy = centerY ?: (b.top + pillHeight / 2f + (b.height() * 0.14f))
            val radius = pillHeight / 2f

            rect.set(cx - width / 2f, cy - radius, cx + width / 2f, cy + radius)
            canvas.drawRoundRect(rect, radius, radius, paint)
        }

        override fun setAlpha(alpha: Int) {
            paint.alpha = alpha
            invalidateSelf()
        }

        override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
            paint.colorFilter = colorFilter
            invalidateSelf()
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
    }
}
