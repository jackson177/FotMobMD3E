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
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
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
 *  - Keeps FotMob's wrap-content navigation height and native system-inset handling.
 *  - SINGLE crisp indicator animation: the selected pill expands symmetrically from
 *    the actual center of its item, without a second Material item-motion animation.
 *  - Uses Flux Weather's `flux_menu` / `flux_menu_selected` for the More/Menu tab.
 */
object NavBarStyler {

    private const val TAG_KEY = 0x7F7E0001
    private const val TAG_PILL_HOST = "flux_md3e_nav_pill"
    private const val TAG_MENU_PILL_INSTALLED = 0x7F7E0010
    private const val TAG_MENU_CONFIGURED = 0x7F7E0011
    private const val TAG_MENU_LABELS_STYLED = 0x7F7E0012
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

        val ctx = nav.context
        val p = FluxPalette.resolve(ctx)
        val dm = ctx.resources.displayMetrics
        val dp = { v: Float -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, dm) }

        if (nav.getTag(TAG_KEY) == TAG_PILL_HOST) {
            if (isBottomNav(nav) && nav is ViewGroup) {
                val menuView = findMenuView(nav)
                if (menuView != null) {
                    if (nav.getTag(TAG_MENU_CONFIGURED) != true) {
                        configureMenu(nav, modulePath)
                        nav.setTag(TAG_MENU_CONFIGURED, true)
                    }
                    if (menuView.getTag(TAG_MENU_PILL_INSTALLED) != true) {
                        attachCenterExpandPill(nav, p, dp(32f), dp(56f))
                    }
                    if (nav.getTag(TAG_MENU_LABELS_STYLED) != true) {
                        nav.post {
                            styleNavItems(nav, p)
                            if (findMenuView(nav) != null) nav.setTag(TAG_MENU_LABELS_STYLED, true)
                        }
                    }
                }
            }
            return
        }
        nav.setTag(TAG_KEY, TAG_PILL_HOST)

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
            intArrayOf(p.onPrimary, p.onPrimary, p.onSurfaceVariant),
        )
        val textTint = ColorStateList(
            states,
            intArrayOf(p.onSurface, p.onSurface, p.onSurfaceVariant),
        )
        val rippleTint = ColorStateList.valueOf(Color.TRANSPARENT)

        tryInvoke(nav, "setItemIconTintList", arrayOf(ColorStateList::class.java), arrayOf(iconTint))
        tryInvoke(nav, "setItemTextColor", arrayOf(ColorStateList::class.java), arrayOf(textTint))
        tryInvoke(nav, "setItemRippleColor", arrayOf(ColorStateList::class.java), arrayOf(rippleTint))
        // Remove FotMob/Material's per-item selected background. The menu view gets
        // one custom pill behind the items, so no second selector can animate too.
        tryInvoke(nav, "setItemBackground", arrayOf(Drawable::class.java), arrayOf<Any?>(null))
        tryInvoke(nav, "setItemBackgroundResource", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(0))
        tryInvoke(nav, "setItemActiveIndicatorEnabled", arrayOf(Boolean::class.javaPrimitiveType!!), arrayOf(false))
        tryInvoke(nav, "setLabelVisibilityMode", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(1 /* LABELED */))
        tryInvoke(nav, "setItemIconSize", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(dp(24f).toInt()))
        tryInvoke(nav, "setItemPaddingTop", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(dp(4f).toInt()))
        tryInvoke(nav, "setItemPaddingBottom", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(dp(4f).toInt()))
        // Do not let the selected tab translate or resize the other navigation items.
        tryInvoke(nav, "setItemHorizontalTranslationEnabled", arrayOf(Boolean::class.javaPrimitiveType!!), arrayOf(false))

        // Do not install a second WindowInsets listener or force a custom height.
        // FotMob's BottomNavigationView is declared wrap_content and Material's
        // NavigationBarView already owns its system-window inset behavior. We only
        // compact the item content with modest vertical padding above.

        // 3. Configure menu: hide Following tab (moved into More menu) + Flux Weather menu icon
        configureMenu(nav, modulePath)
        nav.setTag(TAG_MENU_CONFIGURED, true)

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
            if (findMenuView(nav) != null) nav.setTag(TAG_MENU_LABELS_STYLED, true)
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
        if (menuView.getTag(TAG_MENU_PILL_INSTALLED) == true) return
        menuView.setTag(TAG_MENU_PILL_INSTALLED, true)

        val pillDrawable = CenterExpandPillDrawable(
            baseColor = p.primary,
            pillHeight = pillHeightPx,
            targetWidth = targetWidthPx,
        )

        fun visibleChildren(): List<View> = (0 until menuView.childCount)
            .map { menuView.getChildAt(it) }
            .filter { it.visibility == View.VISIBLE }

        fun selectedIndex(visible: List<View>): Int = visible.indexOfFirst { child ->
            child.isSelected || child.isActivated || isItemChecked(child)
        }.let { if (it < 0) 0 else it }

        fun itemCenterX(item: View): Float = item.left + item.width / 2f

        fun centerYFor(item: View): Float? {
            val icon = findIconView(item) ?: return null
            var y = icon.top + icon.height / 2f
            var parent = icon.parent as? View
            while (parent != null && parent !== menuView) {
                y += parent.top
                parent = parent.parent as? View
            }
            return y.takeIf { it > 0f }
        }

        var lastSelected = -1
        var lastCount = -1
        menuView.background = pillDrawable
        menuView.clipChildren = false
        menuView.clipToPadding = false
        menuView.layoutTransition = null

        fun syncSelection() {
            if (!menuView.isLaidOut || menuView.width <= 0 || menuView.height <= 0) return
            val visible = visibleChildren()
            if (visible.isEmpty()) return
            val index = selectedIndex(visible)
            val item = visible[index]
            val centerX = itemCenterX(item)
            val centerY = centerYFor(item) ?: (menuView.height * 0.38f)
            val maxWidth = minOf(targetWidthPx, item.width * 0.82f)
            pillDrawable.updateGeometry(centerX, centerY, maxWidth)

            if (visible.size != lastCount) {
                lastCount = visible.size
                lastSelected = index
                pillDrawable.snapToGeometry()
                styleNavItems(nav, p)
            } else if (index != lastSelected) {
                lastSelected = index
                // Cancel framework item-property animators once, at the moment of
                // selection, rather than resetting transforms on every frame.
                visible.forEach { cancelItemMotion(it) }
                pillDrawable.expandToGeometry()
                styleNavItems(nav, p)
            }
        }

        menuView.viewTreeObserver.addOnPreDrawListener {
            syncSelection()
            true
        }
        menuView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> syncSelection() }
    }

    private fun cancelItemMotion(root: View) {
        root.animate().cancel()
        root.clearAnimation()
        root.translationX = 0f
        root.translationY = 0f
        root.scaleX = 1f
        root.scaleY = 1f
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) cancelItemMotion(root.getChildAt(i))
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

    private fun findMenuView(root: View): ViewGroup? {
        if (root !is ViewGroup) return null
        for (i in 0 until root.childCount) {
            val child = root.getChildAt(i)
            if (child is ViewGroup && child.javaClass.simpleName.contains("MenuView")) return child
            findMenuView(child)?.let { return it }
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

    private fun tryInvoke(target: Any, name: String, paramTypes: Array<Class<*>>, args: Array<Any?>) {
        try {
            val m = target.javaClass.getMethod(name, *paramTypes)
            m.invoke(target, *args)
        } catch (_: Throwable) {
        }
    }

    /** The only selection transition: a pill expands left and right from its new center. */
    private class CenterExpandPillDrawable(
        private val baseColor: Int,
        private val pillHeight: Float,
        private val targetWidth: Float,
    ) : android.graphics.drawable.Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            style = Paint.Style.FILL
        }
        private val rect = RectF()
        private var centerX = 0f
        private var centerY = 0f
        private var currentWidth = targetWidth
        private var fraction = 1f
        private var animator: ValueAnimator? = null

        fun updateGeometry(x: Float, y: Float, width: Float) {
            centerX = x
            centerY = y
            currentWidth = width.coerceIn(0f, targetWidth)
            invalidateSelf()
        }

        fun snapToGeometry() {
            animator?.cancel()
            fraction = 1f
            invalidateSelf()
        }

        fun expandToGeometry() {
            animator?.cancel()
            fraction = 0f
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 280L
                interpolator = EMPHASIZED_DECEL
                addUpdateListener { valueAnimator ->
                    fraction = valueAnimator.animatedValue as Float
                    invalidateSelf()
                }
                start()
            }
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.isEmpty || currentWidth <= 0f || centerY <= 0f) return
            val width = currentWidth * fraction
            val radius = pillHeight / 2f
            rect.set(centerX - width / 2f, centerY - radius, centerX + width / 2f, centerY + radius)
            paint.color = baseColor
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
