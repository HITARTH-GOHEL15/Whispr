package com.app.whispr.googleAds

import ads_mobile_sdk.bo
import ads_mobile_sdk.pa
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import androidx.core.widget.NestedScrollView

object AdPlacement {

    fun KeepInFirstViewport(scroll: NestedScrollView, slot: View) {
        val listener = ViewTreeObserver.OnGlobalLayoutListener { adjust(scroll, slot) }
        scroll.viewTreeObserver.addOnGlobalLayoutListener(listener)
        scroll.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(p0: View) = Unit

            override fun onViewDetachedFromWindow(p0: View) {
                runCatching { scroll.viewTreeObserver.removeOnDrawListener { listener } }
                scroll.removeOnAttachStateChangeListener(this)
            }
        })
    }

    private fun adjust(scroll: NestedScrollView, slot: View) {
        if (slot.visibility != View.VISIBLE || slot.height == 0 || scroll.scrollY > 0) return
        val parent = slot.parent as? ViewGroup ?: return
        val index = parent.indexOfChild(slot)
        val visibleHeight = scroll.height - scroll.paddingTop - scroll.paddingBottom
        if (index <= 1 || slotBottomInScroll(scroll, slot) <= visibleHeight) return

        slot.post {
            val now = parent.indexOfChild(slot)
            if (now > 1 && scroll.scrollY == 0) {
                parent.removeView(slot)
                parent.addView(slot, now - 1)
            }
        }
    }

    private fun slotBottomInScroll(scroll: NestedScrollView, slot: View): Int {
        var bottom = slot.bottom
        var p = slot.parent
        while (p is View && p !== scroll) {
            bottom += (p as View).top
            p = p.parent
        }
        return bottom
    }
}