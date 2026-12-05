package io.github.tobinstultiens.setsmith.core.data.settings

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.text.util.LocalePreferences
import io.github.tobinstultiens.setsmith.core.domain.settings.DeviceWeekStart
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.DayOfWeek
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * "Phone default" read from the device: the first-day-of-week preference of the system's regional settings where
 * the Android version offers one (13 and later, through [LocalePreferences]), otherwise the first day of the week of
 * the current locale's region ([WeekFields]). The value is read again each time the flow is collected and whenever
 * Android reports a locale change (a changed language, region or first-day preference), so a running app follows it.
 */
internal class AndroidDeviceWeekStart(
    private val context: Context,
) : DeviceWeekStart {
    override val firstDay: Flow<WeekStart> =
        callbackFlow {
            val receiver =
                object : BroadcastReceiver() {
                    override fun onReceive(
                        context: Context,
                        intent: Intent,
                    ) {
                        trySend(read())
                    }
                }
            trySend(read())
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(Intent.ACTION_LOCALE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            awaitClose { context.unregisterReceiver(receiver) }
        }.distinctUntilChanged()

    private fun read(): WeekStart = firstDayOf(context.resources.configuration.locales[0])

    internal companion object {
        /** The first day of the week for [locale], including a first-day preference carried by it (`-u-fw-`). */
        fun firstDayOf(locale: Locale): WeekStart {
            val fromSystem =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    dayOfCode(LocalePreferences.getFirstDayOfWeek(locale, true))
                } else {
                    null
                }
            return WeekStart.of(fromSystem ?: WeekFields.of(locale).firstDayOfWeek)
        }

        private fun dayOfCode(code: String): DayOfWeek? =
            when (code) {
                LocalePreferences.FirstDayOfWeek.MONDAY -> DayOfWeek.MONDAY
                LocalePreferences.FirstDayOfWeek.TUESDAY -> DayOfWeek.TUESDAY
                LocalePreferences.FirstDayOfWeek.WEDNESDAY -> DayOfWeek.WEDNESDAY
                LocalePreferences.FirstDayOfWeek.THURSDAY -> DayOfWeek.THURSDAY
                LocalePreferences.FirstDayOfWeek.FRIDAY -> DayOfWeek.FRIDAY
                LocalePreferences.FirstDayOfWeek.SATURDAY -> DayOfWeek.SATURDAY
                LocalePreferences.FirstDayOfWeek.SUNDAY -> DayOfWeek.SUNDAY
                else -> null
            }
    }
}
