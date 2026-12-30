package com.flux.fotmob.md3e

import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.Checkable
import de.robv.android.xposed.XposedHelpers

internal object PillFeedback {
    private const val LAST_CHECKED = 0x7F7E0033
    private const val DATE_CLICK = 0x7F7E0034

    fun tick(view: View) {
        if (view.isShown && view.hasWindowFocus() && view.isEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    // Observe the final group state so unchecking one option and checking the
    // next produces one tick. Leave the host's checked listeners untouched.
    fun watchGroup(group: ViewGroup) {
        group.beforeDrawWhileAttached {
            var changed = false
            for (i in 0 until group.childCount) {
                val child = group.getChildAt(i)
                if (child !is Checkable) continue
                val checked = child.isChecked
                val previous = child.getTag(LAST_CHECKED) as? Boolean
                if (previous == checked) continue
                child.setTag(LAST_CHECKED, checked)
                if (previous != null && child.isShown && child.isEnabled) changed = true
            }
            if (changed) tick(group)
        }
    }

    // The date picker can finish in its click handler before another frame.
    // Delegate to TimesSquare's own click, including keyboard/accessibility clicks.
    fun bindDate(cell: View) {
        if (!cell.hasOnClickListeners()) return
        val listener = runCatching {
            val info = XposedHelpers.getObjectField(cell, "mListenerInfo") ?: return
            XposedHelpers.getObjectField(info, "mOnClickListener") as? View.OnClickListener
        }.getOrNull() ?: return
        if (cell.getTag(DATE_CLICK) === listener) return
        val wrapper = View.OnClickListener { v ->
            if (!v.isSelected) tick(v)
            listener.onClick(v)
        }
        cell.setTag(DATE_CLICK, wrapper)
        cell.setOnClickListener(wrapper)
    }
}
