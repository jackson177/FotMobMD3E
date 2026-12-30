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

/**
 * Restyles FotMob's Material `BottomNavigationView` and `NavigationRailView`:
 *  - Clean 4-tab layout: Matches | News | Leagues | More (Menu)
 *  - Moves "Following" (`navigation_favorites`) into the More menu ([openFavorites]).
 *  - Compact M3 Expressive navigation height (`64dp` content + the system navigation inset).
 *  - SINGLE crisp Google-style indicator animation: pill expands from the center of the
 *    selected tab outward to full width (`64dp × 32dp`) — no double animation, no sliding!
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

    fun openFavorites(): Boolean {
        val nav = lastBottomNavRef?.get() ?: return false
        val favId = favoritesItemId.takeIf { it != 0 }
            ?: nav.context.resources.getIdentifier("navigation_favorites", "id", nav.context.packageName)
        if (favId == 0) return false
        return try {
            val menu = XposedHelpers.callMethod(nav, "getMenu") as? Menu ?: return false
            val item = menu.findItem(favId) ?: return false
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
        val dp = { v: Float -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, dm) }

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
        tryInvoke(nav, "setItemPaddingTop", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(dp(6f).toInt()))
        tryInvoke(nav, "setItemPaddingBottom", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(dp(6f).toInt()))
        // Do not let the selected tab translate or resize the other navigation items.
        tryInvoke(nav, "setItemHorizontalTranslationEnabled", arrayOf(Boolean::class.javaPrimitiveType!!), arrayOf(false))

        // M3 Expressive navigation content is 64dp. The system gesture area is
        // added once, as bottom padding, rather than becoming extra content height.
        if (isBottomNav(nav)) {
            nav.minimumHeight = 0
            val baseLeft = nav.paddingLeft
            val baseRight = nav.paddingRight
            nav.setOnApplyWindowInsetsListener { v, insets ->
                val bottomInset = if (Build.VERSION.SDK_INT >= 30) {
                    insets.getInsets(WindowInsets.Type.navigationBars()).bottom
                } else {
                    @Suppress("DEPRECATION")
                    insets.systemWindowInsetBottom
                }
                val contentHeight = dp(64f).toInt()
                v.setPadding(baseLeft, 0, baseRight, bottomInset)
                val desiredHeight = contentHeight + bottomInset
                val lp = v.layoutParams
                if (lp != null && lp.height != desiredHeight) {
                    lp.height = desiredHeight
                    v.layoutParams = lp
                }
                insets
            }
            nav.requestApplyInsets()
        }

        // 3. Configure menu: hide Following tab (moved into More menu) + Flux Weather menu icon
        configureMenu(nav, modulePath)

        // 4. Attach SINGLE center-expand pill indicator (Google MD3 standard)
        if (isBottomNav(nav) && nav is ViewGroup) {
            attachCenterExpandPill(nav, p, dp(32f), dp(56f))
        } else if (isNavRail(nav)) {
            tryInvoke(nav, "setItemActiveIndicatorEnabled", arrayOf(Boolean::class.javaPrimitiveType!!), arrayOf(true))
            tryInvoke(nav, "setItemActiveIndicatorColor", arrayOf(ColorStateList::class.java), arrayOf(ColorStateList.valueOf(p.secondaryContainer)))
            tryInvoke(nav, "setItemActiveIndicatorWidth", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(dp(56f).toInt()))
            tryInvoke(nav, "setItemActiveIndicatorHeight", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(dp(32f).toInt()))
        }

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
                if ((favResId != 0 && item.itemId == favResId) || title == "following" || title == "favorites") {
                    item.isVisible = false
                    continue
                }
                if (selector != null && ((moreResId != 0 && item.itemId == moreResId) || title == "more")) {
                    item.icon = selector.constantState?.newDrawable(res) ?: selector
                }
            }
        } catch (t: Throwable) {
            XposedBridge.log("FotMobMD3E: configureMenu skipped: $t")
        }
    }

    private fun attachCenterExpandPill(nav: ViewGroup, p: FluxPalette, pillHeightPx: Float, targetWidthPx: Float) {
        val menuView = findMenuView(nav) ?: return
        val pillDrawable = CenterExpandPillDrawable(
            baseColor = p.secondaryContainer,
            pillHeight = pillHeightPx,
            targetWidth = targetWidthPx,
            isRtl = nav.layoutDirection == View.LAYOUT_DIRECTION_RTL,
        )

        fun visibleChildren(): List<View> {
            val out = mutableListOf<View>()
            for (i in 0 until menuView.childCount) {
                val child = menuView.getChildAt(i)
                if (child.visibility == View.VISIBLE) out.add(child)
            }
            return out
        }

        fun selectedIndex(visible: List<View>): Int {
            for (i in visible.indices) {
                val child = visible[i]
                if (child.isSelected || child.isActivated || isItemChecked(child)) return i
            }
            return 0
        }

        val initial = visibleChildren()
        var lastSelected = selectedIndex(initial)
        var lastCount = initial.size.coerceAtLeast(1)
        pillDrawable.snapTo(lastSelected, lastCount)

        menuView.background = pillDrawable
        menuView.clipChildren = false
        menuView.clipToPadding = false
        // Selection should not trigger a second layout-transition animation.
        menuView.layoutTransition = null

        val syncSelection = {
            val visible = visibleChildren()
            val count = visible.size.coerceAtLeast(1)
            val index = selectedIndex(visible)
            pillDrawable.isRtl = nav.layoutDirection == View.LAYOUT_DIRECTION_RTL
            findFirstIconCenterY(menuView, visible)?.let { pillDrawable.centerY = it }

            if (count != lastCount) {
                lastCount = count
                lastSelected = index
                pillDrawable.snapTo(index, count)
                styleNavItems(nav, p)
            } else if (index != lastSelected) {
                lastSelected = index
                // Cancel any framework item/label motion so the expanding pill is
                // the only visible selection animation.
                visible.forEach { cancelItemMotion(it) }
                pillDrawable.expandAt(index, count)
                styleNavItems(nav, p)
            }
        }

        // Pre-draw catches selection changes whether they came from a tap or a
        // programmatic menu update, without attaching another click listener.
        menuView.viewTreeObserver.addOnPreDrawListener {
            visibleChildren().forEach { resetItemTransforms(it) }
            syncSelection()
            true
        }
    }

    private fun cancelItemMotion(root: View) {
        root.animate().cancel()
        root.clearAnimation()
        root.translationX = 0f
        resetItemTransforms(root)
    }

    private fun resetItemTransforms(root: View) {
        root.translationX = 0f
        root.translationY = 0f
        root.scaleX = 1f
        root.scaleY = 1f
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) resetItemTransforms(root.getChildAt(i))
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
            root.scaleX = 1f
            root.scaleY = 1f
            return
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                applyLabelStyle(root.getChildAt(i), isActive, p)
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

    /**
     * Single Google MD3 standard active indicator animation:
     * Expands cleanly from the center of the selected tab outward to both sides.
     */
    private class CenterExpandPillDrawable(
        private val baseColor: Int,
        private val pillHeight: Float,
        private val targetWidth: Float,
        var isRtl: Boolean,
    ) : android.graphics.drawable.Drawable() {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            style = Paint.Style.FILL
        }
        private val rect = RectF()
        private var tabIndex = 0
        private var tabCount = 4
        private var fraction = 1f
        private var animator: ValueAnimator? = null
        var centerY: Float? = null

        fun snapTo(index: Int, count: Int) {
            tabCount = count.coerceAtLeast(1)
            tabIndex = index.coerceIn(0, tabCount - 1)
            if (animator?.isRunning != true) {
                fraction = 1f
            }
            invalidateSelf()
        }

        fun expandAt(index: Int, count: Int) {
            animator?.cancel()
            tabCount = count.coerceAtLeast(1)
            tabIndex = index.coerceIn(0, tabCount - 1)
            fraction = 0f
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 280L
                interpolator = EMPHASIZED_DECEL
                addUpdateListener { va ->
                    fraction = va.animatedValue as Float
                    invalidateSelf()
                }
                start()
            }
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.isEmpty) return
            val slot = b.width().toFloat() / tabCount
            val rawCx = b.left + slot * (tabIndex + 0.5f)
            val cx = if (isRtl) b.right - (rawCx - b.left) else rawCx
            val width = minOf(slot, targetWidth * fraction)
            val cy = centerY ?: (b.top + pillHeight / 2f + (b.height() * 0.14f))
            val radius = pillHeight / 2f

            // Keep opacity constant: the sole transition is the pill expanding
            // horizontally from its own center, like Google's navigation indicator.
            paint.color = baseColor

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
