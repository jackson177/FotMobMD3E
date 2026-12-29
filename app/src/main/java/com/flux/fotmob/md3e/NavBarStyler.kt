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
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.math.sin

/**
 * Restyles FotMob's Material `BottomNavigationView` and `NavigationRailView`
 * to match jackson177's Flux Notes / Flux Weather dock:
 *  - Clean 4-tab layout: Matches | News | Leagues | More (Menu)
 *  - Moves "Following" (`navigation_favorites`) out of the bottom bar and exposes
 *    [openFavorites] so the injected "Following" card inside the More screen opens it natively.
 *  - Animated sliding & morphing pill (`64dp + 16dp * |sin(progress * PI)|`, height `32dp`)
 *    in `secondaryContainer`.
 *  - Keeps FotMob's Matches/News/Leagues icons (filled when selected, unfilled when not).
 *  - Uses Flux Weather's `flux_menu` / `flux_menu_selected` for the More/Menu tab.
 */
object NavBarStyler {

    private const val TAG_KEY = 0x7F7E0001
    private const val TAG_PILL_HOST = "flux_md3e_nav_pill"
    private val EMPHASIZED_DECEL = PathInterpolator(0.2f, 0f, 0f, 1f)

    @Volatile
    private var lastBottomNavRef: WeakReference<View>? = null

    @Volatile
    private var favoritesItemId: Int = 0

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

    /**
     * Navigates directly to FotMob's native Following tab even though it is
     * hidden from the 4-tab bottom navigation bar.
     */
    fun openFavorites(): Boolean {
        val nav = lastBottomNavRef?.get() ?: return false
        val favId = favoritesItemId.takeIf { it != 0 }
            ?: nav.context.resources.getIdentifier("navigation_favorites", "id", nav.context.packageName)
        if (favId == 0) return false
        return try {
            val menu = XposedHelpers.callMethod(nav, "getMenu") as? Menu ?: return false
            val item = menu.findItem(favId) ?: return false
            // Try invoking the BottomNavigationView's internal OnItemSelectedListener directly
            val listener = try {
                XposedHelpers.getObjectField(nav, "selectedListener")
            } catch (_: Throwable) {
                null
            }
            if (listener != null) {
                val m = listener.javaClass.getMethod("onNavigationItemSelected", MenuItem::class.java)
                m.invoke(listener, item)
                true
            } else {
                // Fallback: temporarily show, select, then hide again
                item.isVisible = true
                XposedHelpers.callMethod(nav, "setSelectedItemId", favId)
                nav.post { item.isVisible = false }
                true
            }
        } catch (t: Throwable) {
            XposedBridge.log("FotMobMD3E: openFavorites failed: $t")
            false
        }
    }

    fun style(nav: View, modulePath: String) {
        if (isBottomNav(nav)) {
            lastBottomNavRef = WeakReference(nav)
        }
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

        // 2. Icon & label ColorStateLists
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
        tryInvoke(nav, "setLabelVisibilityMode", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(1 /* LABELED */))
        tryInvoke(nav, "setItemIconSize", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(dp(24f).toInt()))

        if (isBottomNav(nav)) {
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

        // 3. Configure menu: hide Following tab (moved into More menu) + replace More icon with Flux Weather menu
        configureMenu(nav, modulePath)

        // 4. Attach Flux Weather sliding & morphing pill overlay for BottomNavigationView
        if (isBottomNav(nav) && nav is ViewGroup) {
            attachSlidingPill(nav, p, dp(32f), dp(64f), dp(16f))
        } else if (isNavRail(nav)) {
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

    private fun configureMenu(nav: View, modulePath: String) {
        try {
            val menu = XposedHelpers.callMethod(nav, "getMenu") as? Menu ?: return
            val res = nav.context.resources
            val pkg = nav.context.packageName

            val modRes = XModuleResources.createInstance(modulePath, null)
            val selector = modRes.getDrawable(R.drawable.flux_menu_tab, null)
            val moreResId = res.getIdentifier("navigation_more", "id", pkg)
            val favResId = res.getIdentifier("navigation_favorites", "id", pkg)
            favoritesItemId = favResId

            for (i in 0 until menu.size()) {
                val item: MenuItem = menu.getItem(i)
                val title = item.title?.toString()?.lowercase() ?: ""
                // Move Following into the More menu by hiding it from the bottom bar
                if ((favResId != 0 && item.itemId == favResId) || title == "following" || title == "favorites") {
                    item.isVisible = false
                    continue
                }
                // Replace More tab icon with Flux Weather menu icon selector
                if (selector != null && ((moreResId != 0 && item.itemId == moreResId) || title == "more")) {
                    item.icon = selector.constantState?.newDrawable(res) ?: selector
                }
            }
        } catch (t: Throwable) {
            XposedBridge.log("FotMobMD3E: configureMenu skipped: $t")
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

        fun visibleChildren(): List<View> {
            val out = mutableListOf<View>()
            for (i in 0 until menuView.childCount) {
                val c = menuView.getChildAt(i)
                if (c != null && c.visibility == View.VISIBLE) out.add(c)
            }
            return out
        }

        fun visibleSelectedIndex(visible: List<View>): Int {
            for (i in visible.indices) {
                val c = visible[i]
                if (c.isSelected || c.isActivated || isItemChecked(c)) return i
            }
            return 0
        }

        val initialVisible = visibleChildren()
        val initialIdx = visibleSelectedIndex(initialVisible)
        pillDrawable.snapTo(initialIdx, initialVisible.size.coerceAtLeast(1))

        menuView.background = pillDrawable
        menuView.clipChildren = false
        menuView.clipToPadding = false

        var lastSelected = initialIdx

        val syncSelection = { animate: Boolean ->
            val visible = visibleChildren()
            val count = visible.size.coerceAtLeast(1)
            val idx = visibleSelectedIndex(visible)
            pillDrawable.isRtl = nav.layoutDirection == View.LAYOUT_DIRECTION_RTL
            findFirstIconCenterY(menuView, visible)?.let { cy ->
                pillDrawable.centerY = cy
            }
            if (idx != lastSelected || !animate) {
                if (animate) {
                    pillDrawable.animateTo(lastSelected, idx, count)
                    animateItemIcons(visible, idx)
                } else {
                    pillDrawable.snapTo(idx, count)
                    animateItemIcons(visible, idx, instant = true)
                }
                lastSelected = idx
                styleNavItems(nav, p)
            }
        }

        menuView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            syncSelection(false)
        }

        menuView.viewTreeObserver.addOnGlobalLayoutListener {
            val visible = visibleChildren()
            val idx = visibleSelectedIndex(visible)
            if (idx != lastSelected) {
                syncSelection(true)
            }
        }
    }

    private fun styleNavItems(nav: View, p: FluxPalette) {
        val menuView = findMenuView(nav) ?: return
        val visible = mutableListOf<View>()
        for (i in 0 until menuView.childCount) {
            val c = menuView.getChildAt(i)
            if (c != null && c.visibility == View.VISIBLE) visible.add(c)
        }
        var selected = 0
        for (i in visible.indices) {
            val c = visible[i]
            if (c.isSelected || c.isActivated || isItemChecked(c)) {
                selected = i
                break
            }
        }
        for (i in visible.indices) {
            applyLabelStyle(visible[i], i == selected, p)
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

    private fun animateItemIcons(visible: List<View>, activeIdx: Int, instant: Boolean = false) {
        for (i in visible.indices) {
            val icon = findIconView(visible[i]) ?: continue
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

    private fun findFirstIconCenterY(menuView: ViewGroup, visible: List<View>): Float? {
        val first = visible.firstOrNull() ?: return null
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
        }
    }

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
        private var tabCount = 4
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
