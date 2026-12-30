package com.flux.fotmob.md3e

import android.content.res.Resources
import android.content.res.TypedArray
import android.graphics.Typeface
import android.text.method.PasswordTransformationMethod
import android.widget.TextView
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers

/** Resolve FotMob's bundled text fonts to the device family, retaining emphasis. */
internal object SystemFonts {
    private val weights = mapOf(
        "flex_regular" to 400, "flex_native_ad_body" to 400, "roboto_flex" to 400,
        "flex_medium" to 500, "roboto_medium_numbers" to 500,
        "flex_semi_bold" to 600, "flex_native_ad_title" to 700, "flex_bold" to 700,
        "flex_splash_tagline" to 700, "flex_extra_bold" to 800,
    )

    fun install() {
        // Resource-backed Compose text and XML text appearances use different entry points.
        for (owner in listOf(Resources::class.java, TypedArray::class.java)) {
            runCatching {
                XposedHelpers.findAndHookMethod(owner, "getFont", Int::class.javaPrimitiveType!!,
                    object : XC_MethodHook() {
                        override fun afterHookedMethod(param: MethodHookParam) {
                            val font = param.result as? Typeface ?: return
                            val arg = param.args[0] as? Int ?: return
                            runCatching {
                                val array = param.thisObject as? TypedArray
                                val res = array?.resources ?: param.thisObject as? Resources ?: return
                                val id = array?.getResourceId(arg, 0) ?: arg
                                if (id <= 0 || res.getResourcePackageName(id) != "com.mobilefootie.wc2010") return
                                val weight = weights[res.getResourceEntryName(id)] ?: return
                                param.result = Typeface.create(Typeface.DEFAULT, weight, font.isItalic)
                            }
                        }
                    })
            }
        }
    }

    // Covers programmatically assigned faces and compatibility-library loaders.
    fun apply(label: TextView) {
        if (label.transformationMethod is PasswordTransformationMethod) return
        val font = label.typeface ?: return
        if (font == Typeface.MONOSPACE) return
        val system = Typeface.create(Typeface.DEFAULT, font.weight, font.isItalic)
        if (font != system) label.typeface = system
    }
}
