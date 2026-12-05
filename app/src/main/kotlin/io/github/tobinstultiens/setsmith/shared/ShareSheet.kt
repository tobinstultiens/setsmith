package io.github.tobinstultiens.setsmith.shared

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Hands plain text to the system share sheet, titled [title]. Tests use a fake that records what it was given. */
fun interface ShareSheet {
    fun share(
        text: String,
        title: String,
    )
}

/** The system's share sheet; with no app to share with nothing opens and the screen stays as it is. */
internal class SystemShareSheet(
    private val context: Context,
) : ShareSheet {
    override fun share(
        text: String,
        title: String,
    ) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        try {
            context.startActivity(Intent.createChooser(send, title))
        } catch (_: ActivityNotFoundException) {
            // No app to share with.
        }
    }
}

@Composable
fun rememberSystemShareSheet(): ShareSheet {
    val context = LocalContext.current
    return remember(context) { SystemShareSheet(context) }
}
