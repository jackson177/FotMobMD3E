package com.flux.fotmob.md3e

import android.view.View
import android.view.ViewTreeObserver

// Recycler pages can detach and return under a different window observer.
internal fun View.beforeDrawWhileAttached(update: () -> Unit) {
    val listener = ViewTreeObserver.OnPreDrawListener {
        if (isShown) update()
        true
    }
    val lifecycle = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) {
            v.viewTreeObserver.addOnPreDrawListener(listener)
        }
        override fun onViewDetachedFromWindow(v: View) {
            v.viewTreeObserver.removeOnPreDrawListener(listener)
        }
    }
    addOnAttachStateChangeListener(lifecycle)
    if (isAttachedToWindow) lifecycle.onViewAttachedToWindow(this)
}

internal fun View.hostId(name: String): Int =
    resources.getIdentifier(name, "id", context.packageName).takeIf { it != 0 } ?: View.NO_ID
