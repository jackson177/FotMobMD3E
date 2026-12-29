package com.flux.fotmob.md3e

import android.app.Application
import android.graphics.Color
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import java.lang.reflect.Modifier

/**
 * Best-effort Jetpack Compose Material 3 dynamic palette hook.
 * FotMob ships `androidx.compose.material3` 1.5.0. Because R8 may rename
 * Compose classes in release builds, every lookup is guarded so it never
 * crashes the host app.
 */
object ComposeHook {

    private val colorSchemeClasses = listOf(
        "androidx.compose.material3.ColorSchemeKt",
        "androidx.compose.material3.DynamicTonalPaletteKt",
    )

    fun install(cl: ClassLoader, appProvider: () -> Application?) {
        // Hook dynamicDarkColorScheme / dynamicLightColorScheme when un-obfuscated
        for (clsName in colorSchemeClasses) {
            val cls = XposedHelpers.findClassIfExists(clsName, cl) ?: continue
            try {
                for (method in cls.declaredMethods) {
                    if (!Modifier.isStatic(method.modifiers)) continue
                    val n = method.name
                    if (n.contains("dynamicDarkColorScheme", true) ||
                        n.contains("dynamicLightColorScheme", true) ||
                        n.contains("darkColorScheme", true) ||
                        n.contains("lightColorScheme", true)
                    ) {
                        XposedBridge.hookMethod(method, object : XC_MethodHook() {
                            override fun afterHookedMethod(param: MethodHookParam) {
                                val app = appProvider() ?: return
                                val result = param.result ?: return
                                try {
                                    patchComposeColorScheme(result, FluxPalette.resolve(app))
                                } catch (_: Throwable) {
                                }
                            }
                        })
                    }
                }
                XposedBridge.log("FotMobMD3E: hooked Compose class $clsName")
            } catch (t: Throwable) {
                XposedBridge.log("FotMobMD3E: Compose hook skipped for $clsName: $t")
            }
        }
    }

    /**
     * Compose `Color` is an inline value class packed as ULong in the upper 32 bits
     * for sRGB: `((argb.toLong() and 0xFFFFFFFFL) shl 32)`.
     */
    private fun toComposeColorLong(argb: Int): Long = (argb.toLong() and 0xFFFFFFFFL) shl 32

    private fun patchComposeColorScheme(scheme: Any, p: FluxPalette) {
        val map = mapOf(
            "primary" to p.primary,
            "onPrimary" to p.onPrimary,
            "primaryContainer" to p.primaryContainer,
            "onPrimaryContainer" to p.onPrimaryContainer,
            "secondary" to p.secondary,
            "onSecondary" to p.onSecondary,
            "secondaryContainer" to p.secondaryContainer,
            "onSecondaryContainer" to p.onSecondaryContainer,
            "tertiary" to p.tertiary,
            "onTertiary" to p.onTertiary,
            "tertiaryContainer" to p.tertiaryContainer,
            "onTertiaryContainer" to p.onTertiaryContainer,
            "background" to p.background,
            "surface" to p.surface,
            "surfaceContainerLow" to p.surfaceContainerLow,
            "surfaceContainer" to p.surfaceContainer,
            "surfaceContainerHigh" to p.surfaceContainerHigh,
            "surfaceContainerHighest" to p.surfaceContainerHighest,
            "onSurface" to p.onSurface,
            "onSurfaceVariant" to p.onSurfaceVariant,
            "outline" to p.outline,
            "outlineVariant" to p.outlineVariant,
        )
        val cls = scheme.javaClass
        for ((fieldName, argb) in map) {
            try {
                val f = cls.getDeclaredField(fieldName)
                if (f.type == Long::class.javaPrimitiveType) {
                    f.isAccessible = true
                    val existing = f.getLong(scheme)
                    if (Color.alpha((existing ushr 32).toInt()) > 0 || existing == 0L) {
                        f.setLong(scheme, toComposeColorLong(argb))
                    }
                }
            } catch (_: Throwable) {
            }
        }
    }
}
