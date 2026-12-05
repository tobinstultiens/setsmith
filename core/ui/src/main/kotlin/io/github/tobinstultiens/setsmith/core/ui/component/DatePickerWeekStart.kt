package io.github.tobinstultiens.setsmith.core.ui.component

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import java.time.DayOfWeek
import java.util.Locale

/**
 * The first day of the week the app shows (the choice in Settings, else the phone's default), provided once at the
 * root. Null where nobody provides it (previews, tests), in which case a picker keeps its locale's own week.
 */
val LocalFirstDayOfWeek = staticCompositionLocalOf<DayOfWeek?> { null }

/**
 * Wraps a Material date picker or date-range picker (the dialog and the `rememberDatePickerState` call both go
 * inside [content]) so that its week starts on [LocalFirstDayOfWeek], like the app's own calendar.
 *
 * Material 3 offers no first-day parameter: its picker asks the locale of the composition's [LocalConfiguration] for
 * it. So the content sees a configuration whose first locale carries the Unicode extension `-u-fw-<day>` (the same
 * keyword the system's own first-day preference uses); the language, the region and so every label stay as they are.
 */
@Composable
fun WithAppFirstDayOfWeek(content: @Composable () -> Unit) {
    val first = LocalFirstDayOfWeek.current
    val configuration = LocalConfiguration.current
    if (first == null) {
        content()
        return
    }
    val adjusted = remember(configuration, first) { configuration.withFirstDayOfWeek(first) }
    CompositionLocalProvider(LocalConfiguration provides adjusted, content = content)
}

internal fun Configuration.withFirstDayOfWeek(first: DayOfWeek): Configuration {
    val copy = Configuration(this)
    val base = locales[0] ?: Locale.getDefault()
    val code = first.name.take(CODE_LENGTH).lowercase(Locale.ROOT)
    copy.setLocale(
        Locale
            .Builder()
            .setLocale(base)
            .setUnicodeLocaleKeyword("fw", code)
            .build(),
    )
    return copy
}

private const val CODE_LENGTH = 3
