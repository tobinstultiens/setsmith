package io.github.tobinstultiens.setsmith

import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.inputmethod.EditorInfo
import org.junit.Assert.assertNotNull

/**
 * Reads what the focused text field asks of the keyboard, in a Robolectric test. It asks the Compose view of each
 * window (the screen's and those of dialogs) for its input connection, as the system does when the keyboard binds,
 * and keeps the [EditorInfo] the focused field filled in (its `inputType` comes from the field's `KeyboardOptions`).
 * Focus a field first (a tap on it), then ask.
 */
internal object TextInputProbe {
    /**
     * Robolectric gives window focus to the activity only. Gives it to every other window too (a dialog), as the
     * system does when it opens; call it after a dialog is shown and let the test rule go idle.
     */
    fun focusAllWindows() {
        rootViews().filterNot { it.hasWindowFocus() }.forEach {
            it.dispatchWindowFocusChanged(true)
            // Compose listens for the window's focus here, not on the view.
            val dispatch =
                ViewTreeObserver::class.java.getDeclaredMethod(
                    "dispatchOnWindowFocusChange",
                    Boolean::class.java,
                )
            dispatch.isAccessible = true
            dispatch.invoke(it.viewTreeObserver, true)
        }
    }

    /** The `inputType` of the field that has focus; fails when no field has an input session. */
    fun inputType(): Int {
        val info = rootViews().flatMap(::composeViews).firstNotNullOfOrNull(::editorInfoOf)
        assertNotNull("no text field has focus: tap one first", info)
        return info!!.inputType
    }

    fun capitalisesWords() = inputType() and InputType.TYPE_TEXT_FLAG_CAP_WORDS != 0

    fun capitalisesSentences() = inputType() and InputType.TYPE_TEXT_FLAG_CAP_SENTENCES != 0

    fun capitalisesNothing() =
        inputType() and
            (
                InputType.TYPE_TEXT_FLAG_CAP_WORDS or
                    InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                    InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            ) == 0

    private fun editorInfoOf(view: View): EditorInfo? {
        val info = EditorInfo()
        return if (view.onCreateInputConnection(info) != null) info else null
    }

    /** Every window of the test: the activity's, and one per open dialog or popup. */
    private fun rootViews(): List<View> {
        val global = Class.forName("android.view.WindowManagerGlobal")
        val instance = global.getMethod("getInstance").invoke(null)
        val names = global.getMethod("getViewRootNames").invoke(instance) as Array<*>
        val getRootView = global.getMethod("getRootView", String::class.java)
        return names.mapNotNull { getRootView.invoke(instance, it) as? View }
    }

    private fun composeViews(root: View): List<View> =
        buildList {
            if (root.javaClass.name.endsWith("AndroidComposeView")) add(root)
            if (root is ViewGroup) for (i in 0 until root.childCount) addAll(composeViews(root.getChildAt(i)))
        }
}
