package com.flux.fotmob.md3e

import android.app.Activity
import android.app.Application
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsetsController
import de.robv.android.xposed.IXposedHookInitPackageResources
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.IXposedHookZygoteInit
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_InitPackageResources
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * LSPosed entry point for FotMob MD3E (`com.mobilefootie.wc2010`).
 */
class MainHook : IXposedHookZygoteInit, IXposedHookLoadPackage, IXposedHookInitPackageResources {

    companion object {
        private const val TARGET_PKG = "com.mobilefootie.wc2010"

        @Volatile
        var modulePath: String = ""
            private set

        @Volatile
        private var currentApp: Application? = null
    }

    override fun initZygote(startupParam: IXposedHookZygoteInit.StartupParam) {
        modulePath = startupParam.modulePath
    }

    override fun handleInitPackageResources(resparam: XC_InitPackageResources.InitPackageResourcesParam) {
        if (resparam.packageName != TARGET_PKG) return
        if (modulePath.isEmpty()) return
        ResHook.apply(resparam.res, modulePath)
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != TARGET_PKG) return
        XposedBridge.log("FotMobMD3E: hooking $TARGET_PKG")

        SystemFonts.install()

        // 1. Capture Application reference and install Activity lifecycle styling
        XposedHelpers.findAndHookMethod(
            Application::class.java,
            "onCreate",
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val app = param.thisObject as? Application ?: return
                    if (currentApp != null) return
                    currentApp = app
                    registerActivityCallbacks(app)
                }
            },
        )

        // 2. Hook Activity.onResume directly as backup in case Application.onCreate already ran
        XposedHelpers.findAndHookMethod(
            Activity::class.java,
            "onResume",
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val activity = param.thisObject as? Activity ?: return
                    if (activity.packageName != TARGET_PKG) return
                    scheduleStyling(activity)
                }
            },
        )

        // 3. Hook BottomNavigationView / NavigationRailView attachment immediately
        val navClasses = listOf(
            "com.google.android.material.bottomnavigation.BottomNavigationView",
            "com.google.android.material.navigationrail.NavigationRailView",
        )
        for (clsName in navClasses) {
            val cls = XposedHelpers.findClassIfExists(clsName, lpparam.classLoader) ?: continue
            try {
                XposedHelpers.findAndHookMethod(
                    cls,
                    "onAttachedToWindow",
                    object : XC_MethodHook() {
                        override fun afterHookedMethod(param: MethodHookParam) {
                            val nav = param.thisObject as? View ?: return
                            if (nav.context.packageName != TARGET_PKG) return
                            NavBarStyler.style(nav, modulePath)
                        }
                    },
                )
            } catch (t: Throwable) {
                XposedBridge.log("FotMobMD3E: nav hook failed for $clsName: $t")
            }
        }

        // 4. Hook Jetpack Compose Material3 ColorScheme factories (guarded against R8)
        ComposeHook.install(lpparam.classLoader) { currentApp }
        SportsMotion.install()
        NotificationBadge.install { currentApp }
    }

    private fun registerActivityCallbacks(app: Application) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityResumed(activity: Activity) = scheduleStyling(activity)

            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }

    // FloatingSearchActivity has no decor yet during dispatchActivityCreated.
    // Post to the resumed window and use the attached view's own controller.
    private fun scheduleStyling(activity: Activity) {
        val decor = activity.window?.peekDecorView() ?: return
        if (decor.getTag(0x7F7E0020) == true) return
        decor.setTag(0x7F7E0020, true)
        decor.post {
            decor.setTag(0x7F7E0020, null)
            if (!decor.isAttachedToWindow || activity.isDestroyed || activity.isFinishing ||
                decor !== activity.window?.peekDecorView()) return@post
            applyEdgeToEdge(activity, decor)
            // Re-dispatch insets on return from floating windows and cancelled back gestures.
            decor.requestApplyInsets()
            Md3eViewStyler.styleTree(decor, modulePath)
            if (decor.getTag(0x7F7E0021) != true) {
                decor.setTag(0x7F7E0021, true)
                var pending = false
                decor.viewTreeObserver.addOnGlobalLayoutListener {
                    if (pending) return@addOnGlobalLayoutListener
                    pending = true
                    decor.postDelayed({
                        pending = false
                        if (decor.isAttachedToWindow && !activity.isDestroyed && !activity.isFinishing && decor.hasWindowFocus()) {
                            Md3eViewStyler.styleTree(decor, modulePath)
                        }
                    }, 60L)
                }
            }
        }
    }

    private fun applyEdgeToEdge(activity: Activity, decor: View) {
        val window = activity.window ?: return
        val p = FluxPalette.resolve(activity)
        if (!activity.javaClass.name.endsWith(".FloatingSearchActivity")) {
            window.setBackgroundDrawable(ColorDrawable(p.surface))
            // The main activity wraps its inset-aware content in a full-screen
            // FrameLayout with a separate, theme-defined window background.
            val column = decor.findViewById<View>(decor.hostId("linearLayout_listColumn"))
            val root = column?.parent as? View
            if (root != null && root.id == decor.hostId("rootView")) {
                (root.parent as? android.widget.FrameLayout)?.setBackgroundColor(p.surface)
                root.setBackgroundColor(p.surface)
            }
        }
        // Keep FotMob's own edge-to-edge/inset policy intact. Color the system
        // bars to match the corresponding Flux surfaces without changing how
        // the host lays out its content behind them.
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = p.surfaceContainerLow
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= 30) {
            val controller = decor.windowInsetsController
            if (controller != null) {
                val flags = if (p.isDark) {
                    0
                } else {
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                }
                val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                controller.setSystemBarsAppearance(flags, mask)
            }
        }
    }
}
