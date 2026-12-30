package com.flux.fotmob.md3e

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Full-width feed and preference rows. Do not group nested carousels or pager pages. */
internal class SectionLists private constructor(
    private val list: ViewGroup, private val p: FluxPalette, private val page: Page,
) {
    private enum class Page { LEAGUES, NEWS, SETTINGS }

    companion object {
        private const val ROLE = 0x7F7E0060
        private const val BODY = 0x7F7E0061

        fun installFeed(list: ViewGroup, p: FluxPalette): Boolean {
            if (list.id <= 0 || list.id != list.hostId("recyclerView")) return false
            val screen = list.parent?.parent as? ViewGroup ?: return false
            val search = list.hostId("searchContainer")
            if (search != View.NO_ID && (0 until screen.childCount).any { screen.getChildAt(it).id == search }) {
                SectionLists(list, p, Page.LEAGUES).install()
                return true
            }
            val pager = list.hostId("viewPager")
            val newsBar = list.hostId("toolbar_actionbar_news")
            if (pager == View.NO_ID || newsBar == View.NO_ID) return false
            var parent: View? = screen
            while (parent != null) {
                if (parent.id == pager) {
                    val host = parent.parent as? ViewGroup ?: return false
                    if (host.findViewById<View>(newsBar) == null) return false
                    SectionLists(list, p, Page.NEWS).install()
                    return true
                }
                parent = parent.parent as? View
            }
            return false
        }

        fun installSettings(scroll: ScrollView, p: FluxPalette) {
            val content = scroll.getChildAt(0) as? LinearLayout ?: return
            val theme = content.hostId("layout_selectTheme")
            val teams = content.hostId("layout_following_teams")
            if ((0 until content.childCount).none {
                    val id = content.getChildAt(it).id
                    id > 0 && (id == theme || id == teams)
                }) return
            scroll.setBackgroundColor(p.surface)
            content.showDividers = LinearLayout.SHOW_DIVIDER_NONE
            SectionLists(content, p, Page.SETTINGS).install()
        }
    }

    private val segments = FluxSegments(list, p)
    private val density = list.resources.displayMetrics.density
    private fun dp(value: Int) = (value * density + 0.5f).toInt()
    private val ids = mutableMapOf<String, Int>()
    private fun View.child(key: String) = findViewById<View>(ids.getOrPut(key) { list.hostId(key) })
    private fun View.label(key: String) = child(key) as? TextView

    private fun install() {
        list.setBackgroundColor(p.surface)
        list.setPaddingRelative(segments.edge, list.paddingTop, segments.edge, list.paddingBottom)
        list.beforeDrawWhileAttached {
            var previous: View? = null
            var previousRole = 0
            var first = true
            for (i in 0 until list.childCount) {
                val row = list.getChildAt(i)
                if (row.visibility == View.GONE) continue
                val role = row.getTag(ROLE) as? Int ?: prepare(row).also { row.setTag(ROLE, it) }
                val split = role == 0 || role != previousRole
                previous?.let { segments.bind(it, first, split) }
                first = split
                previousRole = role
                previous = if (role == 0) null else (row.getTag(BODY) as? View ?: row)
            }
            previous?.let { segments.bind(it, first, true) }
        }
    }

    private fun prepare(row: View): Int = when (page) {
        Page.LEAGUES -> league(row)
        Page.NEWS -> article(row)
        Page.SETTINGS -> preference(row)
    }

    private fun styleTitle(label: TextView, size: Float) {
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        label.setTextColor(p.onSurface)
        label.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun heading(row: View, text: TextView?) {
        row.setBackgroundColor(p.surface)
        row.elevation = 0f
        if (text != null) styleTitle(text, 19f)
    }

    private fun league(row: View): Int {
        val text = row.label("textView_name") ?: row.label("textView") ?: return 0
        val expandable = row.child("toggle") != null
        val logo = row.child("imageView_flag") ?: row.child("imageView_icon")
        if (logo == null && !expandable && row.child("button_follow") == null) {
            heading(row, text)
            return 0
        }
        row.child("view_bottom_divider")?.visibility = View.GONE
        styleTitle(text, 16f)
        if (logo is ImageView) {
            logo.layoutParams = logo.layoutParams.apply {
                width = dp(28)
                height = dp(28)
            }
            logo.scaleType = ImageView.ScaleType.FIT_CENTER
        }
        row.child("button_follow")?.let { action ->
            if (action is Button) {
                action.backgroundTintList = ColorStateList.valueOf(p.secondaryContainer)
                action.setTextColor(p.onSecondaryContainer)
            }
        }
        SportsMotion.press(row)
        return if (expandable) 2 else 1
    }

    private fun article(row: View): Int {
        val title = row.label("textView_title")
        if (row.child("button_dots_menu") != null) {
            heading(row, title)
            return 0
        }
        if (row.id != ids.getOrPut("rootView") { list.hostId("rootView") } ||
            title == null || row.child("newsSourceIcon") == null ||
            row.child("imageView") == null) return 0
        // Some editions wrap the lead story in a MaterialCardView. Paint its
        // inner layout so the host retains its click handler and image clipping.
        val body = if (row is ViewGroup && row.javaClass.name.endsWith("CardView")) {
            val inner = row.getChildAt(0) ?: return 0
            row.elevation = 0f
            runCatching {
                row.javaClass.getMethod("setCardBackgroundColor", Int::class.javaPrimitiveType!!)
                    .invoke(row, Color.TRANSPARENT)
                row.javaClass.getMethod("setStrokeWidth", Int::class.javaPrimitiveType!!).invoke(row, 0)
            }
            row.setTag(BODY, inner)
            inner
        } else row
        val inset = dp(12)
        body.setPaddingRelative(inset, inset, inset, inset)
        val hero = row.child("layout_imageContainer") == null
        styleTitle(title, if (hero) 21f else 16f)
        title.setLineSpacing(0f, 1.08f)
        row.child("imageView")?.let { SportsViews.round(it, if (hero) 22 else 14) }
        val source = row.child("layout_source") ?: row.child("newsSourceIcon")?.parent as? View
        if (source is LinearLayout && source.orientation == LinearLayout.HORIZONTAL) {
            source.background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(p.secondaryContainer)
            }
            source.setPaddingRelative(dp(7), dp(3), dp(7), dp(3))
            row.label("textView_time")?.setTextColor(p.onSecondaryContainer)
        } else row.label("textView_time")?.setTextColor(p.onSurfaceVariant)
        SportsMotion.press(row)
        return 1
    }

    private fun preference(row: View): Int {
        if (row is TextView) {
            heading(row, row)
            return 0
        }
        val title = row.label("textView_title") ?: return 0
        styleTitle(title, 16f)
        val inset = dp(13)
        row.setPaddingRelative(inset, dp(11), inset, dp(11))
        row.label("textView_subtitle")?.apply {
            setTextColor(p.onSurfaceVariant)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        }
        (row.child("imageView_icon") as? ImageView)?.apply {
            layoutParams = layoutParams.apply {
                width = dp(44)
                height = dp(44)
            }
            val pad = dp(10)
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(p.secondaryContainer)
            }
            imageTintList = ColorStateList.valueOf(p.onSecondaryContainer)
        }
        row.label("textView_notifications_count")?.apply {
            backgroundTintList = ColorStateList.valueOf(p.primaryContainer)
            setTextColor(p.onPrimaryContainer)
        }
        return 1
    }
}
