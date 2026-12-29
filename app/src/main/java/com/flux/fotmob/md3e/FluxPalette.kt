package com.flux.fotmob.md3e

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Color
import android.os.Build

/**
 * Dynamic Material 3 Expressive wallpaper color palette mirroring
 * jackson177/FluxFiles `fluxDynamicPalette(...)`.
 */
data class FluxPalette(
    val isDark: Boolean,
    val primary: Int,
    val onPrimary: Int,
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
    val secondary: Int,
    val onSecondary: Int,
    val secondaryContainer: Int,
    val onSecondaryContainer: Int,
    val tertiary: Int,
    val onTertiary: Int,
    val tertiaryContainer: Int,
    val onTertiaryContainer: Int,
    val background: Int,
    val surface: Int,
    val surfaceContainerLow: Int,
    val surfaceContainer: Int,
    val surfaceContainerHigh: Int,
    val surfaceContainerHighest: Int,
    val onSurface: Int,
    val onSurfaceVariant: Int,
    val outline: Int,
    val outlineVariant: Int,
    val error: Int,
    val onError: Int,
    val ripple: Int,
) {
    companion object {
        fun resolve(context: Context): FluxPalette = resolve(context.resources)

        fun resolve(resources: Resources): FluxPalette {
            val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            return if (Build.VERSION.SDK_INT >= 31) {
                resolveDynamic(resources, dark)
            } else {
                fallback(dark)
            }
        }

        private fun resolveDynamic(res: Resources, dark: Boolean): FluxPalette {
            fun c(id: Int): Int = res.getColor(id, null)
            fun tone(d: Int, l: Int): Int = c(if (dark) d else l)

            val bg = c(
                if (dark) android.R.color.system_neutral1_900
                else android.R.color.system_neutral1_10
            )
            val card = c(
                if (dark) android.R.color.system_neutral2_800
                else android.R.color.system_neutral2_100
            )
            // Exact 50/50 RGB blend from FluxFiles for bottom navigation / surfaceContainerLow
            val nav = Color.rgb(
                (Color.red(bg) + Color.red(card)) / 2,
                (Color.green(bg) + Color.green(card)) / 2,
                (Color.blue(bg) + Color.blue(card)) / 2,
            )
            val high = c(
                if (dark) android.R.color.system_neutral2_700
                else android.R.color.system_neutral2_200
            )
            val highest = if (Build.VERSION.SDK_INT >= 34) {
                tone(
                    android.R.color.system_surface_container_highest_dark,
                    android.R.color.system_surface_container_highest_light,
                )
            } else {
                high
            }
            val secContainer = if (Build.VERSION.SDK_INT >= 34) {
                tone(
                    android.R.color.system_secondary_container_dark,
                    android.R.color.system_secondary_container_light,
                )
            } else {
                tone(
                    android.R.color.system_accent2_700,
                    android.R.color.system_accent2_100,
                )
            }
            val onSecContainer = if (Build.VERSION.SDK_INT >= 34) {
                tone(
                    android.R.color.system_on_secondary_container_dark,
                    android.R.color.system_on_secondary_container_light,
                )
            } else {
                tone(
                    android.R.color.system_accent2_100,
                    android.R.color.system_accent2_900,
                )
            }
            val primary = tone(
                android.R.color.system_accent1_200,
                android.R.color.system_accent1_600,
            )
            val onSurface = if (dark) 0xFFF2F3F6.toInt() else 0xFF16191D.toInt()
            val onSurfaceVariant = if (dark) 0xFFC1C7CE.toInt() else 0xFF464B54.toInt()
            val outline = tone(
                android.R.color.system_neutral2_500,
                android.R.color.system_neutral2_400,
            )
            val outlineVariant = if (dark) {
                withAlpha(c(android.R.color.system_neutral2_600), 0.35f)
            } else {
                withAlpha(c(android.R.color.system_neutral2_300), 0.45f)
            }

            return FluxPalette(
                isDark = dark,
                primary = primary,
                onPrimary = tone(android.R.color.system_accent1_800, android.R.color.system_accent1_0),
                primaryContainer = tone(android.R.color.system_accent3_800, android.R.color.system_accent3_100),
                onPrimaryContainer = tone(android.R.color.system_accent3_100, android.R.color.system_accent3_900),
                secondary = tone(android.R.color.system_accent2_200, android.R.color.system_accent2_600),
                onSecondary = tone(android.R.color.system_accent2_800, android.R.color.system_accent2_0),
                secondaryContainer = secContainer,
                onSecondaryContainer = onSecContainer,
                tertiary = tone(android.R.color.system_accent3_200, android.R.color.system_accent3_600),
                onTertiary = tone(android.R.color.system_accent3_800, android.R.color.system_accent3_0),
                tertiaryContainer = tone(android.R.color.system_accent3_700, android.R.color.system_accent3_100),
                onTertiaryContainer = tone(android.R.color.system_accent3_100, android.R.color.system_accent3_900),
                background = bg,
                surface = bg,
                surfaceContainerLow = nav,
                surfaceContainer = card,
                surfaceContainerHigh = high,
                surfaceContainerHighest = highest,
                onSurface = onSurface,
                onSurfaceVariant = onSurfaceVariant,
                outline = outline,
                outlineVariant = outlineVariant,
                error = if (dark) 0xFFFFB4AB.toInt() else 0xFFBA1A1A.toInt(),
                onError = if (dark) 0xFF690005.toInt() else 0xFFFFFFFF.toInt(),
                ripple = withAlpha(primary, if (dark) 0.18f else 0.12f),
            )
        }

        private fun fallback(dark: Boolean): FluxPalette = if (dark) {
            FluxPalette(
                isDark = true,
                primary = 0xFFC2C7CF.toInt(),
                onPrimary = 0xFF2B2E34.toInt(),
                primaryContainer = 0xFF253046.toInt(),
                onPrimaryContainer = 0xFFB7D0FA.toInt(),
                secondary = 0xFFBFC6D4.toInt(),
                onSecondary = 0xFF29303C.toInt(),
                secondaryContainer = 0xFF444647.toInt(),
                onSecondaryContainer = 0xFFF1F1F0.toInt(),
                tertiary = 0xFFC6C6FF.toInt(),
                onTertiary = 0xFF2B2B5C.toInt(),
                tertiaryContainer = 0xFF3E3F74.toInt(),
                onTertiaryContainer = 0xFFE3E2FF.toInt(),
                background = 0xFF1B1C1C.toInt(),
                surface = 0xFF1B1C1C.toInt(),
                surfaceContainerLow = 0xFF262728.toInt(),
                surfaceContainer = 0xFF2F3031.toInt(),
                surfaceContainerHigh = 0xFF38393B.toInt(),
                surfaceContainerHighest = 0xFF3D3F40.toInt(),
                onSurface = 0xFFF1F1F0.toInt(),
                onSurfaceVariant = 0xFFC2C7CF.toInt(),
                outline = 0xFF55585A.toInt(),
                outlineVariant = 0x5955585A,
                error = 0xFFFFB4AB.toInt(),
                onError = 0xFF690005.toInt(),
                ripple = withAlpha(0xFFC2C7CF.toInt(), 0.18f),
            )
        } else {
            FluxPalette(
                isDark = false,
                primary = 0xFF3B4A63.toInt(),
                onPrimary = 0xFFFFFFFF.toInt(),
                primaryContainer = 0xFFD5E4FF.toInt(),
                onPrimaryContainer = 0xFF162C48.toInt(),
                secondary = 0xFF515E74.toInt(),
                onSecondary = 0xFFFFFFFF.toInt(),
                secondaryContainer = 0xFFDCE3EE.toInt(),
                onSecondaryContainer = 0xFF1A2538.toInt(),
                tertiary = 0xFF5B5580.toInt(),
                onTertiary = 0xFFFFFFFF.toInt(),
                tertiaryContainer = 0xFFE4DFFF.toInt(),
                onTertiaryContainer = 0xFF1A153A.toInt(),
                background = 0xFFF6F7FA.toInt(),
                surface = 0xFFF6F7FA.toInt(),
                surfaceContainerLow = 0xFFECEFF4.toInt(),
                surfaceContainer = 0xFFE7EAF0.toInt(),
                surfaceContainerHigh = 0xFFDDE2EB.toInt(),
                surfaceContainerHighest = 0xFFD2D8E3.toInt(),
                onSurface = 0xFF14181F.toInt(),
                onSurfaceVariant = 0xFF4B5563.toInt(),
                outline = 0xFF94A3B8.toInt(),
                outlineVariant = 0x7394A3B8,
                error = 0xFFBA1A1A.toInt(),
                onError = 0xFFFFFFFF.toInt(),
                ripple = withAlpha(0xFF3B4A63.toInt(), 0.12f),
            )
        }

        fun withAlpha(color: Int, alpha: Float): Int {
            val a = (alpha.coerceIn(0f, 1f) * 255f).toInt()
            return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
        }

        /**
         * Returns a dynamically remapped color if [color] looks like a generic
         * FotMob dark/light surface or brand-green accent. Leaves photography,
         * team crests, red/yellow cards, and transparent pixels untouched.
         */
        fun remapBackground(color: Int, p: FluxPalette): Int? {
            val a = Color.alpha(color)
            if (a < 200) return null
            val r = Color.red(color)
            val g = Color.green(color)
            val b = Color.blue(color)
            val max = maxOf(r, g, b)
            val min = minOf(r, g, b)
            val sat = if (max == 0) 0f else (max - min).toFloat() / max.toFloat()
            val lum = (0.299f * r + 0.587f * g + 0.114f * b)

            // Neutral grayscale surfaces
            if (sat < 0.08f) {
                return if (p.isDark) {
                    when {
                        lum <= 14f -> p.background
                        lum <= 29f -> p.surfaceContainerLow
                        lum <= 44f -> p.surfaceContainer
                        lum <= 60f -> p.surfaceContainerHigh
                        else -> null
                    }
                } else {
                    when {
                        lum >= 250f -> p.surfaceContainer
                        lum >= 240f -> p.background
                        lum >= 228f -> p.surfaceContainerLow
                        else -> null
                    }
                }
            }

            // FotMob brand greens (#60DF6E, #00985F, #01985F, #1DA65D, etc.)
            if (g > r + 40 && g > b + 20 && sat > 0.35f) {
                val isBrightGreen = lum > 130f
                return if (p.isDark && isBrightGreen) p.primary else p.primary
            }

            return null
        }

        fun remapAccent(color: Int, p: FluxPalette): Int? {
            val a = Color.alpha(color)
            if (a < 180) return null
            val r = Color.red(color)
            val g = Color.green(color)
            val b = Color.blue(color)
            val max = maxOf(r, g, b)
            val min = minOf(r, g, b)
            val sat = if (max == 0) 0f else (max - min).toFloat() / max.toFloat()
            if (g > r + 40 && g > b + 20 && sat > 0.35f) {
                return withAlpha(p.primary, a / 255f)
            }
            return null
        }
    }
}
