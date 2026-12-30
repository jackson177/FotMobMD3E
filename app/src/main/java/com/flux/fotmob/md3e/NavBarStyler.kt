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
 *  - Keeps a stable navigation height plus FotMob's own inset padding.
 *  - SINGLE crisp indicator animation: the selected pill expands symmetrically from
 *    the actual center of its item, without a second Material item-motion animation.
 *  - Uses Flux Weather's `flux_menu` / `flux_menu_selected` for the More/Menu tab.
 */
object NavBarStyler {

    private const val TAG_KEY = 0x7F7E0001
    private const val TAG_PILL_HOST = "flux_md3e_nav_pill"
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
            if (!item.isEnabled) return false
            // Dispatch the hidden destination through the same menu callback as a tap.
            // Temporarily showing the item would remeasure the bar with five buttons.
            try {
                nav.javaClass.getMethod("setSelectedItemId", Int::class.javaPrimitiveType!!)
                    .invoke(nav, favId)
                true
            } catch (_: NoSuchMethodException) {
                menu.performIdentifierAction(favId, 0)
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

        if (nav.getTag(TAG_KEY) == TAG_PILL_HOST) return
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
        // The selected icon container owns the only animated indicator.
        tryInvoke(nav, "setItemBackground", arrayOf(Drawable::class.java), arrayOf<Any?>(null))
        tryInvoke(nav, "setItemBackgroundResource", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(0))
        tryInvoke(nav, "setItemActiveIndicatorEnabled", arrayOf(Boolean::class.javaPrimitiveType!!), arrayOf(false))
        tryInvoke(nav, "setLabelVisibilityMode", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(1 /* LABELED */))
        tryInvoke(nav, "setItemIconSize", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(dp(25f).toInt()))
        tryInvoke(nav, "setItemPaddingTop", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(0))
        tryInvoke(nav, "setItemPaddingBottom", arrayOf(Int::class.javaPrimitiveType!!), arrayOf(0))
        // Do not let the selected tab translate or resize the other navigation items.
        tryInvoke(nav, "setItemHorizontalTranslationEnabled", arrayOf(Boolean::class.javaPrimitiveType!!), arrayOf(false))

        if (isBottomNav(nav)) {
            // Material changes child margins in setChecked. Keep those intermediate
            // measurements out of the weighted fragment column above the bar.
            val labelExtra = (ctx.resources.configuration.fontScale - 1f).coerceAtLeast(0f)
            val barHeight = dp(74f + 17f * labelExtra).toInt()
            // A transient IME inset can be hundreds of dp. Never feed host
            // padding back into the height of the weighted main-screen column.
            fun sizeForInsets() {
                val params = nav.layoutParams ?: return
                val system = nav.rootWindowInsets
                val bottom = system?.getInsets(WindowInsets.Type.navigationBars() or
                    WindowInsets.Type.displayCutout())?.bottom ?: 0
                val height = barHeight + bottom
                if (system != null && (nav.paddingTop != 0 || nav.paddingBottom != bottom)) {
                    nav.setPaddingRelative(nav.paddingStart, 0, nav.paddingEnd, bottom)
                }
                if (params.height != height) {
                    params.height = height
                    nav.layoutParams = params
                }
            }
            nav.minimumHeight = barHeight
            sizeForInsets()
            // A padding change need not change the view bounds. Reconcile it
            // before draw, even if no layout-change callback was delivered.
            nav.beforeDrawWhileAttached { sizeForInsets() }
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
        val iconId = nav.hostId("navigation_bar_item_icon_view")
        if (iconId == View.NO_ID) return
        val boxId = nav.hostId("navigation_bar_item_icon_container")
        val contentId = nav.hostId("navigation_bar_item_content_container")
        val indicatorId = nav.hostId("navigation_bar_item_active_indicator_view")
        val labelsId = nav.hostId("navigation_bar_item_labels_group")
        val icons = mapOf(
            nav.hostId("navigation_matches") to ActionIcon.MATCHES,
            nav.hostId("navigation_news") to ActionIcon.NEWS,
            nav.hostId("navigation_leagues") to ActionIcon.LEAGUES,
        ).minus(View.NO_ID)
        val density = nav.resources.displayMetrics.density
        val more = nav.hostId("navigation_more")
        val favorites = nav.hostId("navigation_favorites")
        val pill = CenterExpandPillDrawable(p.secondaryContainer, pillHeightPx, targetWidthPx)
        var previous: View? = null
        var selectedId = View.NO_ID

        // Material's internal menu class may be renamed. Discover it by its item hierarchy.
        nav.beforeDrawWhileAttached {
            val menu = (0 until nav.childCount).asSequence()
                .mapNotNull { nav.getChildAt(it) as? ViewGroup }
                .firstOrNull { it.findViewById<View>(iconId) != null }
                ?: return@beforeDrawWhileAttached
            val followingOpen = favorites != View.NO_ID &&
                menu.findViewById<View>(favorites)?.isSelected == true
            var active: View? = null
            var activeId = View.NO_ID
            for (i in 0 until menu.childCount) {
                val item = menu.getChildAt(i) as? ViewGroup ?: continue
                if (item.visibility != View.VISIBLE) continue
                val icon = item.findViewById<ImageView>(iconId) ?: continue
                val box = item.findViewById<View>(boxId) ?: continue
                val selected = if (followingOpen) item.id == more else
                    item.isSelected || item.drawableState.contains(android.R.attr.state_checked)
                if (item.getTag(TAG_MENU_LABELS_STYLED) != icon) {
                    item.setTag(TAG_MENU_LABELS_STYLED, icon)
                    item.background = null
                    item.clipChildren = false
                    box.foreground = null
                    item.findViewById<View>(indicatorId)?.background = null
                    box.layoutParams = box.layoutParams.apply {
                        width = targetWidthPx.toInt()
                        height = pillHeightPx.toInt()
                    }
                    icon.layoutParams = icon.layoutParams.apply {
                        width = (25 * density).toInt()
                        height = width
                    }
                    val labels = item.findViewById<ViewGroup>(labelsId)
                    if (labels != null) {
                        for (j in 0 until labels.childCount) {
                            val label = labels.getChildAt(j) as? TextView ?: continue
                            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                            label.includeFontPadding = false
                            label.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        }
                    }
                }
                val content = item.findViewById<View>(contentId) ?: continue
                // Material rewrites the content gravity/margins on every check and
                // animates the resulting bounds. Anchor the whole column in bar
                // coordinates before the frame is drawn, without requesting layout.
                if (content.parent === item && box.parent === content && menu.parent === nav) {
                    val top = nav.paddingTop + (11 * density).toInt()
                    val offset = top - menu.y - item.y - content.top - box.y
                    if (content.translationY != offset) content.translationY = offset
                }
                val labels = item.findViewById<View>(labelsId)
                val gap = (4 * density).toInt()
                if (labels != null && (labels.paddingBottom != 0 || labels.paddingTop != gap)) {
                    labels.setPadding(labels.paddingLeft, gap, labels.paddingRight, 0)
                }
                val tint = if (selected) p.onSecondaryContainer else p.onSurfaceVariant
                val glyph = icons[item.id]
                if (glyph != null && icon.drawable !is FluxGlyph) {
                    icon.setImageDrawable(FluxGlyph(glyph, (25 * density).toInt(), tint))
                }
                // Canvas glyphs own their paint. The native More selector uses image tint.
                val drawnIcon = icon.drawable as? FluxGlyph
                if (drawnIcon != null) {
                    drawnIcon.setNavigationState(selected, tint, p.secondaryContainer)
                } else if (icon.imageTintList?.defaultColor != tint || icon.imageTintList?.isStateful == true) {
                    icon.imageTintList = ColorStateList.valueOf(tint)
                }
                if (selected) {
                    active = box
                    activeId = item.id
                }
            }
            if (active == null) return@beforeDrawWhileAttached
            if (active !== previous || active.background !== pill) {
                if (previous?.background === pill) previous?.background = null
                active.background = pill
                if (selectedId != View.NO_ID && selectedId != activeId) {
                    pill.expandToGeometry()
                    if (nav.hasWindowFocus()) {
                        nav.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                    }
                } else pill.snapToGeometry()
                selectedId = activeId
                previous = active
            }
        }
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
        private var fraction = 1f
        private var animator: ValueAnimator? = null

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
            val centerX = b.exactCenterX()
            val centerY = b.exactCenterY()
            val width = minOf(targetWidth, b.width().toFloat()) * fraction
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
