package com.rainbowdev.pocket.ui

import android.content.Context
import android.view.MotionEvent
import android.view.View

/**
 * The view a captured mouse talks to: plain, invisible, over the IIgs
 * picture ([PictureTouchpadLayer]).
 *
 * Android sends a captured mouse's events only to the focused view, and the
 * app's Compose view refuses focus in touch mode. The 2026-11-06 log showed
 * the capture granted, focus refused and every move and click dropped. So
 * this view takes focus for the capture: it's focusable in touch mode only
 * while capturing, and gives focus back when the capture ends, however that
 * happens (CapturedMouse's release, F12, a tap, the app losing focus).
 */
internal class CapturedMouseView(context: Context) : View(context) {

    /** Each captured mouse event, while this view holds the capture. */
    var onCapturedEvent: ((MotionEvent) -> Unit)? = null

    init {
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** Takes focus and asks Android for the capture; false when focus can't be had. */
    fun capture(): Boolean {
        isFocusableInTouchMode = true          // focusable too
        if (!requestFocus()) {
            giveBackFocus()
            return false
        }
        requestPointerCapture()
        return true
    }

    override fun onCapturedPointerEvent(event: MotionEvent): Boolean {
        val handle = onCapturedEvent ?: return false
        handle(event)
        return true
    }

    override fun onPointerCaptureChange(hasCapture: Boolean) {
        super.onPointerCaptureChange(hasCapture)
        if (!hasCapture) giveBackFocus()
    }

    /**
     * Focusable not at all, so neither Android's refocus after clearFocus
     * nor arrow-key navigation lands here outside a capture.
     */
    private fun giveBackFocus() {
        isFocusableInTouchMode = false
        isFocusable = false
        if (isFocused) clearFocus()
    }
}
