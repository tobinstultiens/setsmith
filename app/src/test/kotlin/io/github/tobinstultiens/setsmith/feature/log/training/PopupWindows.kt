package io.github.tobinstultiens.setsmith.feature.log.training

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View

/**
 * A tap outside an open Compose pop-up (a `Popup` or a Material `DropdownMenu`), as Android delivers it: an
 * `ACTION_OUTSIDE` event to the pop-up's own window. The Compose test API sends touches only to the window of the node
 * it touches, so it cannot tap beside a pop-up; this finds the pop-up's window view among the app's windows.
 */
object PopupWindows {
    /** Sends a tap outside every open pop-up window. Call on the UI thread. */
    fun tapOutside() {
        val popups = windowViews().filter { it.javaClass.name == POPUP_LAYOUT }
        check(popups.isNotEmpty()) { "no pop-up window is open" }
        for (popup in popups) {
            val time = SystemClock.uptimeMillis()
            val event = MotionEvent.obtain(time, time, MotionEvent.ACTION_OUTSIDE, -1f, -1f, 0)
            popup.dispatchTouchEvent(event)
            event.recycle()
        }
    }

    /** The root views of the app's windows, from the platform's window list (Robolectric runs the real one). */
    private fun windowViews(): List<View> {
        val global = Class.forName("android.view.WindowManagerGlobal")
        val instance = global.getMethod("getInstance").invoke(null)
        val views = global.getDeclaredField("mViews").apply { isAccessible = true }.get(instance)
        return (views as List<*>).filterIsInstance<View>()
    }

    private const val POPUP_LAYOUT = "androidx.compose.ui.window.PopupLayout"
}
