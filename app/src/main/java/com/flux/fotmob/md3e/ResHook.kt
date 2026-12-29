package com.flux.fotmob.md3e

import android.content.res.XModuleResources
import android.content.res.XResources
import android.util.TypedValue
import de.robv.android.xposed.XposedBridge

/**
 * Resource-level overlay for FotMob (`com.mobilefootie.wc2010`):
 *  - Replaces only the "More" tab icon with Flux Weather's `flux_menu` / `flux_menu_selected`
 *    while preserving FotMob's Matches / News / Leagues / Following icons.
 *  - Applies expressive MD3E rounded corner dimens.
 *  - Overrides Material 3 dynamic surface / accent colors to match Flux dynamic palette.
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

        // 1. Replace More tab icon with Flux Weather menu icons (filled when selected, outlined when not)
        safeReplace(res, "drawable", "fotmob_ui_icon_android_more_tab", modRes.fwd(R.drawable.flux_menu_tab))
        safeReplace(res, "drawable", "fotmob_ui_icon_android_more_active", modRes.fwd(R.drawable.flux_menu_selected))
        safeReplace(res, "drawable", "fotmob_ui_icon_android_more_inactive", modRes.fwd(R.drawable.flux_menu))

        // 2. Replace divider on bottom nav with transparent so the floating Flux pill dock feels clean
        safeReplace(res, "drawable", "bottom_navigation_background") {
            val p = FluxPalette.resolve(res)
            android.graphics.drawable.ColorDrawable(p.surfaceContainerLow)
        }

        // 3. Expressive MD3E corner radii overrides where named dimens exist
        val dp = { v: Float ->
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, res.displayMetrics)
        }
        val radiusTargets = mapOf(
            "card_corner_radius" to 24f,
            "mtrl_card_corner_radius" to 24f,
            "m3_card_corner_radius" to 24f,
            "bottom_sheet_corner_radius" to 28f,
            "bottomsheet_corner_radius" to 28f,
            "m3_bottom_sheet_shape_corner_size" to 28f,
            "m3_comp_nav_bar_active_indicator_height" to 32f,
            "m3_comp_nav_bar_active_indicator_width" to 64f,
            "m3_comp_nav_bar_active_indicator_shape" to 16f,
            "m3_comp_search_bar_container_height" to 52f,
            "m3_comp_filled_button_container_shape" to 26f,
        )
        radiusTargets.forEach { (name, valueDp) ->
            val id = res.getIdentifier(name, "dimen", PKG)
            if (id != 0) {
                try {
                    val px = dp(valueDp).toInt()
                    res.setReplacement(id, object : XResources.DimensionReplacement(valueDp, TypedValue.COMPLEX_UNIT_DIP) {})
                    XposedBridge.log("FotMobMD3E: dimen/$name -> ${valueDp}dp (${px}px)")
                } catch (_: Throwable) {
                }
            }
        }

        // 4. Color resource overrides for Material 3 & common FotMob theme colors
        val palette = FluxPalette.resolve(res)
        val colorMap = mapOf(
            // Material 3 surface / container tokens
            "m3_sys_color_dark_background" to palette.background,
            "m3_sys_color_dark_surface" to palette.surface,
            "m3_sys_color_dark_surface_container_low" to palette.surfaceContainerLow,
            "m3_sys_color_dark_surface_container" to palette.surfaceContainer,
            "m3_sys_color_dark_surface_container_high" to palette.surfaceContainerHigh,
            "m3_sys_color_dark_surface_container_highest" to palette.surfaceContainerHighest,
            "m3_sys_color_dark_primary" to palette.primary,
            "m3_sys_color_dark_on_primary" to palette.onPrimary,
            "m3_sys_color_dark_primary_container" to palette.primaryContainer,
            "m3_sys_color_dark_on_primary_container" to palette.onPrimaryContainer,
            "m3_sys_color_dark_secondary_container" to palette.secondaryContainer,
            "m3_sys_color_dark_on_secondary_container" to palette.onSecondaryContainer,
            "m3_sys_color_dark_on_surface" to palette.onSurface,
            "m3_sys_color_dark_on_surface_variant" to palette.onSurfaceVariant,
            "m3_sys_color_dark_outline" to palette.outline,
            "m3_sys_color_dark_outline_variant" to palette.outlineVariant,

            "m3_sys_color_light_background" to palette.background,
            "m3_sys_color_light_surface" to palette.surface,
            "m3_sys_color_light_surface_container_low" to palette.surfaceContainerLow,
            "m3_sys_color_light_surface_container" to palette.surfaceContainer,
            "m3_sys_color_light_surface_container_high" to palette.surfaceContainerHigh,
            "m3_sys_color_light_surface_container_highest" to palette.surfaceContainerHighest,
            "m3_sys_color_light_primary" to palette.primary,
            "m3_sys_color_light_on_primary" to palette.onPrimary,
            "m3_sys_color_light_primary_container" to palette.primaryContainer,
            "m3_sys_color_light_on_primary_container" to palette.onPrimaryContainer,
            "m3_sys_color_light_secondary_container" to palette.secondaryContainer,
            "m3_sys_color_light_on_secondary_container" to palette.onSecondaryContainer,
            "m3_sys_color_light_on_surface" to palette.onSurface,
            "m3_sys_color_light_on_surface_variant" to palette.onSurfaceVariant,
            "m3_sys_color_light_outline" to palette.outline,
            "m3_sys_color_light_outline_variant" to palette.outlineVariant,

            // Dynamic tokens
            "m3_sys_color_dynamic_dark_background" to palette.background,
            "m3_sys_color_dynamic_dark_surface" to palette.surface,
            "m3_sys_color_dynamic_dark_surface_container_low" to palette.surfaceContainerLow,
            "m3_sys_color_dynamic_dark_surface_container" to palette.surfaceContainer,
            "m3_sys_color_dynamic_dark_surface_container_high" to palette.surfaceContainerHigh,
            "m3_sys_color_dynamic_dark_surface_container_highest" to palette.surfaceContainerHighest,
            "m3_sys_color_dynamic_dark_primary" to palette.primary,
            "m3_sys_color_dynamic_dark_on_primary" to palette.onPrimary,
            "m3_sys_color_dynamic_dark_primary_container" to palette.primaryContainer,
            "m3_sys_color_dynamic_dark_on_primary_container" to palette.onPrimaryContainer,
            "m3_sys_color_dynamic_dark_secondary_container" to palette.secondaryContainer,
            "m3_sys_color_dynamic_dark_on_secondary_container" to palette.onSecondaryContainer,
            "m3_sys_color_dynamic_light_background" to palette.background,
            "m3_sys_color_dynamic_light_surface" to palette.surface,
            "m3_sys_color_dynamic_light_surface_container_low" to palette.surfaceContainerLow,
            "m3_sys_color_dynamic_light_surface_container" to palette.surfaceContainer,
            "m3_sys_color_dynamic_light_surface_container_high" to palette.surfaceContainerHigh,
            "m3_sys_color_dynamic_light_surface_container_highest" to palette.surfaceContainerHighest,
            "m3_sys_color_dynamic_light_primary" to palette.primary,
            "m3_sys_color_dynamic_light_on_primary" to palette.onPrimary,
            "m3_sys_color_dynamic_light_primary_container" to palette.primaryContainer,
            "m3_sys_color_dynamic_light_on_primary_container" to palette.onPrimaryContainer,
            "m3_sys_color_dynamic_light_secondary_container" to palette.secondaryContainer,
            "m3_sys_color_dynamic_light_on_secondary_container" to palette.onSecondaryContainer,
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

    private fun safeReplace(res: XResources, type: String, name: String, value: Any) {
        val id = res.getIdentifier(name, type, PKG)
        if (id == 0) {
            XposedBridge.log("FotMobMD3E: resource not found: $type/$name")
            return
        }
        try {
            res.setReplacement(id, value)
            XposedBridge.log("FotMobMD3E: replaced $type/$name")
        } catch (t: Throwable) {
            XposedBridge.log("FotMobMD3E: failed to replace $type/$name: $t")
        }
    }

    private fun safeReplace(
        res: XResources,
        type: String,
        name: String,
        factory: () -> android.graphics.drawable.Drawable,
    ) {
        val id = res.getIdentifier(name, type, PKG)
        if (id == 0) return
        try {
            res.setReplacement(id, object : XResources.DrawableLoader() {
                override fun newDrawable(res: XResources, id: Int): android.graphics.drawable.Drawable = factory()
            })
        } catch (t: Throwable) {
            XposedBridge.log("FotMobMD3E: failed drawable loader for $type/$name: $t")
        }
    }
}
