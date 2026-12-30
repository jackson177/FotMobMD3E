package com.flux.fotmob.md3e

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Color
import android.graphics.drawable.Icon
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers

/** Only decorate the outgoing copy. The same builder may later post a match update. */
internal object NotificationBadge {

    fun install(context: () -> Context?) {
        runCatching {
            XposedHelpers.findAndHookMethod(
                NotificationManager::class.java, "notify", String::class.java,
                Int::class.javaPrimitiveType!!, Notification::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val app = context() ?: return
                        val original = param.args[2] as? Notification ?: return
                        runCatching { decorate(app, original) }.getOrNull()?.let { param.args[2] = it }
                    }
                },
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun decorate(app: Context, n: Notification): Notification? {
        if (n.contentView != null || n.bigContentView != null || n.headsUpContentView != null) return null
        val template = n.extras.getString(Notification.EXTRA_TEMPLATE)
        if (!template.isNullOrEmpty() && template != Notification.BigTextStyle::class.java.name &&
            template != Notification.InboxStyle::class.java.name) return null

        val icon = n.smallIcon ?: return null
        val logoId = app.resources.getIdentifier("ic_fotmob_logo_notification", "drawable", app.packageName)
        val replaceLogo = icon.type == Icon.TYPE_RESOURCE && logoId != 0 &&
            icon.resId == logoId && icon.resPackage.let { it.isNullOrEmpty() || it == app.packageName }
        val badge = n.largeIcon == null && n.getLargeIcon() == null &&
            n.flags and Notification.FLAG_GROUP_SUMMARY == 0
        if (!replaceLogo && !badge) return null

        val builder = Notification.Builder.recoverBuilder(app, n.clone())
        if (replaceLogo) builder.setSmallIcon(regularIcon)
        if (badge) {
            val palette = FluxPalette.resolve(app)
            builder.setLargeIcon(render(palette))
        }
        return builder.build()
    }

    private val regularIcon by lazy { render(null) }

    // Crop the launcher's adaptive safe zone. SystemUI controls small-icon tint.
    private fun render(palette: FluxPalette?): Icon {
        val size = if (palette == null) 96 else 144
        val image = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val center = size / 2f
        if (palette != null) {
            paint.color = palette.primary
            canvas.drawCircle(center, center, center, paint)
        }
        canvas.translate(center, center)
        val scale = size / (if (palette == null) 148f else 204f)
        canvas.scale(scale, scale)
        canvas.translate(-132f, -136f)
        for (layer in if (palette == null) fg else mono) {
            paint.color = palette?.onPrimary ?: layer.color
            paint.alpha = Color.alpha(layer.color)
            canvas.drawPath(layer.path, paint)
        }
        return Icon.createWithBitmap(image)
    }

    private class Layer(val color: Int, val path: Path)

    // Expressive Icons 32 v11, FotMob foreground and monochrome layers (270-unit viewport).
    private val fg = listOf(
        Layer(0xFF009960.toInt(), Path().apply {
            moveTo(94f, 124f)
            lineTo(94f, 96f)
            quadTo(94f, 76f, 115f, 76f)
            lineTo(177f, 76f)
            cubicTo(196f, 76f, 196f, 105f, 177f, 105f)
            lineTo(126f, 105f)
            lineTo(126f, 116f)
            close()
        }),
        Layer(0xFF009960.toInt(), Path().apply {
            moveTo(94f, 172f)
            lineTo(126f, 155f)
            lineTo(126f, 181f)
            cubicTo(126f, 201f, 94f, 201f, 94f, 181f)
            close()
        }),
        Layer(0xFF05B676.toInt(), Path().apply {
            moveTo(77f, 135f)
            lineTo(135f, 121f)
            quadTo(132f, 125f, 132f, 132f)
            lineTo(81f, 151f)
            cubicTo(69f, 155f, 65f, 138f, 77f, 135f)
            close()
        }),
        Layer(0xFF43CF95.toInt(), Path().apply {
            moveTo(83f, 157f)
            lineTo(133f, 138f)
            quadTo(134f, 143f, 138f, 147f)
            lineTo(91f, 171f)
            cubicTo(80f, 178f, 72f, 161f, 83f, 157f)
            close()
        }),
        Layer(0xFF006E46.toInt(), Path().apply {
            moveTo(138f, 133f)
            cubicTo(138f, 123.6109f, 145.6109f, 116f, 155f, 116f)
            cubicTo(164.3891f, 116f, 172f, 123.6109f, 172f, 133f)
            cubicTo(172f, 142.3891f, 164.3891f, 150f, 155f, 150f)
            cubicTo(145.6109f, 150f, 138f, 142.3891f, 138f, 133f)
            close()
        }),
    )
    private val mono = listOf(
        Layer(0xFF000000.toInt(), Path().apply {
            moveTo(94f, 124f)
            lineTo(94f, 96f)
            cubicTo(94f, 82.667f, 101f, 76f, 115f, 76f)
            lineTo(177f, 76f)
            cubicTo(196f, 76f, 196f, 105f, 177f, 105f)
            lineTo(126f, 105f)
            lineTo(126f, 116f)
            lineTo(94f, 124f)
            close()
        }),
        Layer(0xFF000000.toInt(), Path().apply {
            moveTo(94f, 172f)
            lineTo(126f, 155f)
            lineTo(126f, 181f)
            cubicTo(126f, 201f, 94f, 201f, 94f, 181f)
            lineTo(94f, 172f)
            close()
        }),
        Layer(0xCC000000.toInt(), Path().apply {
            moveTo(77f, 135f)
            lineTo(135f, 121f)
            cubicTo(133f, 123.667f, 132f, 127.333f, 132f, 132f)
            lineTo(81f, 151f)
            cubicTo(69f, 155f, 65f, 138f, 77f, 135f)
            close()
        }),
        Layer(0x82000000.toInt(), Path().apply {
            moveTo(83f, 157f)
            lineTo(133f, 138f)
            cubicTo(133.667f, 141.333f, 135.333f, 144.333f, 138f, 147f)
            lineTo(91f, 171f)
            cubicTo(80f, 178f, 72f, 161f, 83f, 157f)
            close()
        }),
        Layer(0xFF000000.toInt(), Path().apply {
            moveTo(138f, 133f)
            cubicTo(138f, 123.611f, 145.611f, 116f, 155f, 116f)
            cubicTo(164.389f, 116f, 172f, 123.611f, 172f, 133f)
            cubicTo(172f, 142.389f, 164.389f, 150f, 155f, 150f)
            cubicTo(145.611f, 150f, 138f, 142.389f, 138f, 133f)
            close()
        }),
    )
}
