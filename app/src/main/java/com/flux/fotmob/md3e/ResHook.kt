package com.flux.fotmob.md3e

import android.content.res.ColorStateList
import android.content.res.XModuleResources
import android.content.res.XResources
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import de.robv.android.xposed.XposedBridge

/**
 * Resource-level MD3E overlay for FotMob (`com.mobilefootie.wc2010`):
 *  - Replaces FotMob's segmented match-list card drawables (`card_top*`, `card_item*`,
 *    `card_bottom*`, `card_league_single`, `livematches_league_header_background`) with
 *    true Material 3 Expressive segmented containers:
 *      - Consistent `surfaceContainer` fill for match rows (no checkerboard shades!)
 *      - Slightly lifted `surfaceContainerHigh` for league headers & standalone cards
 *      - 22dp outer corners, square inner joins, subtle inset dividers, and no gaps between rows
 *  - Replaces `tab_indicator` with a dynamic `primary` pill (kills FotMob green underline).
 *  - Replaces ONLY the "More" tab icon with Flux Weather's `flux_menu` / `flux_menu_selected`.
 *  - Applies Flux dynamic palette tokens to Material 3 resources.
 */
object ResHook {

    private const val PKG = "com.mobilefootie.wc2010"

    fun apply(res: XResources, modulePath: String) {
        val modRes = try {
            XModuleResources.createInstance(modulePath, res)
        } catch (t: Throwable) {
            XposedBridge.log("FotMobMD3E: failed to create XModuleResources: $t")
            return
        }

        val dp = { v: Float ->
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, res.displayMetrics)
        }

        // 1. Replace More tab icon with Flux Weather menu icons (keep Matches/News/Leagues/Following intact)
        safeReplace(res, "drawable", "fotmob_ui_icon_android_more_tab", modRes.fwd(R.drawable.flux_menu_tab))
        safeReplace(res, "drawable", "fotmob_ui_icon_android_more_active", modRes.fwd(R.drawable.flux_menu_selected))
        safeReplace(res, "drawable", "fotmob_ui_icon_android_more_inactive", modRes.fwd(R.drawable.flux_menu))

        // 2. Bottom navigation background -> clean Flux surfaceContainerLow (no divider hairline)
        safeReplaceDrawable(res, "bottom_navigation_background") {
            ColorDrawable(FluxPalette.resolve(res).surfaceContainerLow)
        }

        // 3. Match groups use one continuous container, like Flux Weather's
        // segmented forecast: only the first and last rows have outer corners.
        // There is no per-row inset/gap; fine dividers separate adjacent fixtures.
        val outerR = dp(22f)
        val innerR = dp(2f)
        val gap = dp(2f).toInt().coerceAtLeast(1) // retained for unrelated standalone row drawables
        val dividerInset = dp(16f).toInt()
        val separator = FluxPalette.resolve(res).outlineVariant
        val topRadii = floatArrayOf(outerR, outerR, outerR, outerR, 0f, 0f, 0f, 0f)
        val middleRadii = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        val bottomRadii = floatArrayOf(0f, 0f, 0f, 0f, outerR, outerR, outerR, outerR)
        val singleRadii = floatArrayOf(outerR, outerR, outerR, outerR, outerR, outerR, outerR, outerR)

        // League headers remain their own rounded group heading, with a small
        // breathing gap before the connected fixture segments below.
        safeReplaceDrawable(res, "livematches_league_header_background") {
            val p = FluxPalette.resolve(res)
            md3CardRipple(
                fill = p.surfaceContainerHigh,
                ripple = p.ripple,
                radii = singleRadii,
                insetL = 0, insetT = dp(2f).toInt(), insetR = 0, insetB = dp(8f).toInt(),
            )
        }

        safeReplaceDrawable(res, "card_league_single") {
            val p = FluxPalette.resolve(res)
            md3CardRipple(
                fill = p.surfaceContainerHigh,
                ripple = p.ripple,
                radii = singleRadii,
                insetL = 0, insetT = dp(2f).toInt(), insetR = 0, insetB = dp(2f).toInt(),
            )
        }

        // First match: rounded top, square connection to the next segment.
        safeReplaceDrawable(res, "card_top") {
            val p = FluxPalette.resolve(res)
            segmentDrawable(p.surfaceContainer, topRadii, separator, dividerInset, dp(1f).toInt())
        }
        safeReplaceDrawable(res, "card_top_clickable") {
            val p = FluxPalette.resolve(res)
            md3SegmentRipple(p.surfaceContainer, p.ripple, topRadii, separator, dividerInset, dp(1f).toInt())
        }
        safeReplaceDrawable(res, "card_top_selected") {
            val p = FluxPalette.resolve(res)
            segmentDrawable(p.secondaryContainer, topRadii, separator, dividerInset, dp(1f).toInt())
        }

        // Middle matches share the same surface and stay visually joined.
        safeReplaceDrawable(res, "card_item") {
            val p = FluxPalette.resolve(res)
            segmentDrawable(p.surfaceContainer, middleRadii, separator, dividerInset, dp(1f).toInt())
        }
        safeReplaceDrawable(res, "card_item_clickable") {
            val p = FluxPalette.resolve(res)
            md3SegmentRipple(p.surfaceContainer, p.ripple, middleRadii, separator, dividerInset, dp(1f).toInt())
        }
        safeReplaceDrawable(res, "card_item_selected") {
            val p = FluxPalette.resolve(res)
            segmentDrawable(p.secondaryContainer, middleRadii, separator, dividerInset, dp(1f).toInt())
        }

        // Last match: square connection at the top, rounded bottom edge.
        safeReplaceDrawable(res, "card_bottom") {
            val p = FluxPalette.resolve(res)
            roundedShape(p.surfaceContainer, bottomRadii)
        }
        safeReplaceDrawable(res, "card_bottom_clickable") {
            val p = FluxPalette.resolve(res)
            md3SegmentRipple(p.surfaceContainer, p.ripple, bottomRadii, null, 0, 0)
        }
        safeReplaceDrawable(res, "card_bottom_selected") {
            val p = FluxPalette.resolve(res)
            roundedShape(p.secondaryContainer, bottomRadii)
        }
        safeReplaceDrawable(res, "card_single") {
            val p = FluxPalette.resolve(res)
            roundedShape(p.surfaceContainer, singleRadii)
        }
        safeReplaceDrawable(res, "card_single_clickable") {
            val p = FluxPalette.resolve(res)
            md3SegmentRipple(p.surfaceContainer, p.ripple, singleRadii, null, 0, 0)
        }

        // Misc card & sheet drawables
        safeReplaceDrawable(res, "row_card_top") {
            val p = FluxPalette.resolve(res)
            md3CardRipple(
                fill = p.surfaceContainer,
                ripple = p.ripple,
                radii = floatArrayOf(outerR, outerR, outerR, outerR, innerR, innerR, innerR, innerR),
                insetL = 0, insetT = gap * 2, insetR = 0, insetB = gap,
            )
        }
        safeReplaceDrawable(res, "ripple_card_bottom_8dp") {
            val p = FluxPalette.resolve(res)
            md3CardRipple(
                fill = p.surfaceContainer,
                ripple = p.ripple,
                radii = floatArrayOf(innerR, innerR, innerR, innerR, outerR, outerR, outerR, outerR),
                insetL = 0, insetT = gap, insetR = 0, insetB = gap * 2,
            )
        }
        safeReplaceDrawable(res, "bottomsheet_background") {
            val p = FluxPalette.resolve(res)
            val sheetR = dp(28f)
            roundedShape(p.surfaceContainer, floatArrayOf(sheetR, sheetR, sheetR, sheetR, 0f, 0f, 0f, 0f))
        }
        safeReplaceDrawable(res, "card_background_no_shadow") {
            val p = FluxPalette.resolve(res)
            roundedShape(p.surfaceContainer, floatArrayOf(outerR, outerR, outerR, outerR, outerR, outerR, outerR, outerR))
        }

        // 4. Remove underline indicator completely (date strip now uses Flux Notes segmented pills)
        safeReplaceDrawable(res, "tab_indicator") {
            ColorDrawable(Color.TRANSPARENT)
        }

        // 5. Expressive corner radius dimens
        val radiusTargets = mapOf(
            "card_corner_radius" to 24f,
            "mtrl_card_corner_radius" to 24f,
            "m3_card_corner_radius" to 24f,
            "bottom_sheet_corner_radius" to 28f,
            "bottomsheet_corner_radius" to 28f,
            "m3_bottom_sheet_shape_corner_size" to 28f,
            "m3_comp_nav_bar_container_height" to 64f,
            "m3_comp_nav_bar_active_indicator_height" to 32f,
            "m3_comp_nav_bar_active_indicator_width" to 56f,
            "m3_comp_nav_bar_active_indicator_shape" to 16f,
            "m3_comp_search_bar_container_height" to 52f,
            "m3_comp_filled_button_container_shape" to 26f,
        )
        radiusTargets.forEach { (name, valueDp) ->
            val id = res.getIdentifier(name, "dimen", PKG)
            if (id != 0) {
                try {
                    res.setReplacement(id, object : XResources.DimensionReplacement(valueDp, TypedValue.COMPLEX_UNIT_DIP) {})
                } catch (_: Throwable) {
                }
            }
        }

        // 6. Material 3 color resource overrides
        val p = FluxPalette.resolve(res)
        val colorMap = mapOf(
            "m3_sys_color_dark_background" to p.background,
            "m3_sys_color_dark_surface" to p.surface,
            "m3_sys_color_dark_surface_container_low" to p.surfaceContainerLow,
            "m3_sys_color_dark_surface_container" to p.surfaceContainer,
            "m3_sys_color_dark_surface_container_high" to p.surfaceContainerHigh,
            "m3_sys_color_dark_surface_container_highest" to p.surfaceContainerHighest,
            "m3_sys_color_dark_primary" to p.primary,
            "m3_sys_color_dark_on_primary" to p.onPrimary,
            "m3_sys_color_dark_primary_container" to p.primaryContainer,
            "m3_sys_color_dark_on_primary_container" to p.onPrimaryContainer,
            "m3_sys_color_dark_secondary_container" to p.secondaryContainer,
            "m3_sys_color_dark_on_secondary_container" to p.onSecondaryContainer,
            "m3_sys_color_dark_on_surface" to p.onSurface,
            "m3_sys_color_dark_on_surface_variant" to p.onSurfaceVariant,
            "m3_sys_color_dark_outline" to p.outline,
            "m3_sys_color_dark_outline_variant" to p.outlineVariant,

            "m3_sys_color_light_background" to p.background,
            "m3_sys_color_light_surface" to p.surface,
            "m3_sys_color_light_surface_container_low" to p.surfaceContainerLow,
            "m3_sys_color_light_surface_container" to p.surfaceContainer,
            "m3_sys_color_light_surface_container_high" to p.surfaceContainerHigh,
            "m3_sys_color_light_surface_container_highest" to p.surfaceContainerHighest,
            "m3_sys_color_light_primary" to p.primary,
            "m3_sys_color_light_on_primary" to p.onPrimary,
            "m3_sys_color_light_primary_container" to p.primaryContainer,
            "m3_sys_color_light_on_primary_container" to p.onPrimaryContainer,
            "m3_sys_color_light_secondary_container" to p.secondaryContainer,
            "m3_sys_color_light_on_secondary_container" to p.onSecondaryContainer,
            "m3_sys_color_light_on_surface" to p.onSurface,
            "m3_sys_color_light_on_surface_variant" to p.onSurfaceVariant,
            "m3_sys_color_light_outline" to p.outline,
            "m3_sys_color_light_outline_variant" to p.outlineVariant,

            "m3_sys_color_dynamic_dark_background" to p.background,
            "m3_sys_color_dynamic_dark_surface" to p.surface,
            "m3_sys_color_dynamic_dark_surface_container_low" to p.surfaceContainerLow,
            "m3_sys_color_dynamic_dark_surface_container" to p.surfaceContainer,
            "m3_sys_color_dynamic_dark_surface_container_high" to p.surfaceContainerHigh,
            "m3_sys_color_dynamic_dark_surface_container_highest" to p.surfaceContainerHighest,
            "m3_sys_color_dynamic_dark_primary" to p.primary,
            "m3_sys_color_dynamic_dark_on_primary" to p.onPrimary,
            "m3_sys_color_dynamic_dark_primary_container" to p.primaryContainer,
            "m3_sys_color_dynamic_dark_on_primary_container" to p.onPrimaryContainer,
            "m3_sys_color_dynamic_dark_secondary_container" to p.secondaryContainer,
            "m3_sys_color_dynamic_dark_on_secondary_container" to p.onSecondaryContainer,
            "m3_sys_color_dynamic_light_background" to p.background,
            "m3_sys_color_dynamic_light_surface" to p.surface,
            "m3_sys_color_dynamic_light_surface_container_low" to p.surfaceContainerLow,
            "m3_sys_color_dynamic_light_surface_container" to p.surfaceContainer,
            "m3_sys_color_dynamic_light_surface_container_high" to p.surfaceContainerHigh,
            "m3_sys_color_dynamic_light_surface_container_highest" to p.surfaceContainerHighest,
            "m3_sys_color_dynamic_light_primary" to p.primary,
            "m3_sys_color_dynamic_light_on_primary" to p.onPrimary,
            "m3_sys_color_dynamic_light_primary_container" to p.primaryContainer,
            "m3_sys_color_dynamic_light_on_primary_container" to p.onPrimaryContainer,
            "m3_sys_color_dynamic_light_secondary_container" to p.secondaryContainer,
            "m3_sys_color_dynamic_light_on_secondary_container" to p.onSecondaryContainer,
        )
        colorMap.forEach { (name, color) ->
            val id = res.getIdentifier(name, "color", PKG)
            if (id != 0) {
                try {
                    res.setReplacement(id, color)
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun roundedShape(fill: Int, radii: FloatArray): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(fill)
            cornerRadii = radii
        }
    }

    private fun segmentDrawable(
        fill: Int,
        radii: FloatArray,
        dividerColor: Int?,
        dividerInset: Int,
        dividerHeight: Int,
    ): Drawable {
        val shape = roundedShape(fill, radii)
        if (dividerColor == null || dividerHeight <= 0) return shape
        return LayerDrawable(arrayOf(shape, ColorDrawable(dividerColor))).apply {
            setLayerWidth(1, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
            setLayerHeight(1, dividerHeight)
            setLayerGravity(1, Gravity.BOTTOM)
            setLayerInset(1, dividerInset, 0, dividerInset, 0)
        }
    }

    private fun md3SegmentRipple(
        fill: Int,
        ripple: Int,
        radii: FloatArray,
        dividerColor: Int?,
        dividerInset: Int,
        dividerHeight: Int,
    ): Drawable {
        val content = segmentDrawable(fill, radii, dividerColor, dividerInset, dividerHeight)
        val mask = roundedShape(Color.WHITE, radii)
        return RippleDrawable(ColorStateList.valueOf(ripple), content, mask)
    }

    private fun md3CardRipple(
        fill: Int,
        ripple: Int,
        radii: FloatArray,
        insetL: Int,
        insetT: Int,
        insetR: Int,
        insetB: Int,
    ): Drawable {
        val content = roundedShape(fill, radii)
        val mask = roundedShape(Color.WHITE, radii)
        val rippleDrawable = RippleDrawable(ColorStateList.valueOf(ripple), content, mask)
        return InsetDrawable(rippleDrawable, insetL, insetT, insetR, insetB)
    }

    private fun safeReplace(res: XResources, type: String, name: String, value: Any) {
        val id = res.getIdentifier(name, type, PKG)
        if (id == 0) return
        try {
            res.setReplacement(id, value)
        } catch (t: Throwable) {
            XposedBridge.log("FotMobMD3E: failed to replace $type/$name: $t")
        }
    }

    private fun safeReplaceDrawable(res: XResources, name: String, factory: () -> Drawable) {
        val id = res.getIdentifier(name, "drawable", PKG)
        if (id == 0) return
        try {
            res.setReplacement(id, object : XResources.DrawableLoader() {
                override fun newDrawable(res: XResources, id: Int): Drawable = factory()
            })
        } catch (t: Throwable) {
            XposedBridge.log("FotMobMD3E: failed drawable loader for drawable/$name: $t")
        }
    }
}
