package io.github.tobinstultiens.setsmith

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateManager
import io.github.tobinstultiens.setsmith.core.ui.component.LocalFirstDayOfWeek
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.isDark
import io.github.tobinstultiens.setsmith.feature.log.timer.RestTimerSync
import io.github.tobinstultiens.setsmith.feature.log.timer.WorkoutTimerNotification
import io.github.tobinstultiens.setsmith.feature.log.timer.WorkoutTimerNotificationSync
import io.github.tobinstultiens.setsmith.navigation.DayRequest
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import io.github.tobinstultiens.setsmith.shared.LocalClock
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** Tells the user, at start, that the last restore could not be completed and the data from before it was kept. */
@Composable
private fun RestoreFailedDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.restore_failed_title)) },
        text = { Text(stringResource(R.string.backup_message_previous_restore_failed)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.restore_failed_ok)) } },
    )
}

/**
 * The only activity; every screen is a Navigation 3 entry hosted by [SetsmithNavDisplay].
 *
 * While it is in the foreground it keeps the workout timer's notification in step with the stored timers (LOG-10,
 * [WorkoutTimerNotificationSync]) and brings up the rest timer's service while that timer runs or is paused (TLS-01,
 * [RestTimerSync]); a tap on the workout timer's notification opens it on today ([openDay]). [LocalClock] is the
 * injected clock, from which the screens derive a running timer's elapsed time.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    @Inject
    lateinit var clock: Clock

    @Inject
    lateinit var timerNotification: WorkoutTimerNotificationSync

    @Inject
    lateinit var restTimer: RestTimerSync

    @Inject
    lateinit var updates: UpdateManager

    // The number of the last "open on today" request (the timer notification's tap), kept across recreation, and
    // that request while it is not applied; numbered, so each one is applied once.
    private var lastRequest = 0
    private var openDay by mutableStateOf<DayRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A recreated activity still has the intent it was first opened with: that request was applied already.
        if (savedInstanceState == null) {
            takeRequest(intent)
        } else {
            lastRequest = savedInstanceState.getInt(OPEN_DAY_REQUEST)
        }
        timerNotification.follow(this)
        restTimer.follow(this)
        // The in-app update (UPD-01): once per process, on the update's own background scope, so the first frame
        // never waits for it; a recreated activity calls it again and nothing happens.
        updates.onAppStart()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            (state as? MainUiState.Ready)?.let { ready ->
                val dark = ready.themeMode.isDark(isSystemInDarkTheme())
                // Keep the system bar icons readable when the chosen theme differs from the device's.
                DisposableEffect(dark) {
                    enableEdgeToEdge(
                        statusBarStyle =
                            if (dark) {
                                SystemBarStyle.dark(Color.TRANSPARENT)
                            } else {
                                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                            },
                        navigationBarStyle =
                            if (dark) {
                                SystemBarStyle.dark(Color.TRANSPARENT)
                            } else {
                                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                            },
                    )
                    onDispose {}
                }
                SetsmithTheme(themeMode = ready.themeMode) {
                    CompositionLocalProvider(
                        LocalClock provides clock,
                        LocalFirstDayOfWeek provides ready.weekStart.firstDay,
                    ) {
                        SetsmithNavDisplay(openDay = openDay)
                    }
                    if (ready.restoreFailed) RestoreFailedDialog(onDismiss = viewModel::onRestoreFailureShown)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Back from the system's install confirmation (or from anywhere): an install that sent no result is looked
        // at, so it does not stay "Installing" (UPD-01). Does nothing unless an install waits for its result.
        updates.onForeground()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        takeRequest(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(OPEN_DAY_REQUEST, lastRequest)
    }

    /** Makes a new request to open today if [intent] asks for it (the timer notification's tap). */
    private fun takeRequest(intent: Intent?) {
        if (intent?.getBooleanExtra(WorkoutTimerNotification.EXTRA_OPEN_TODAY, false) == true) {
            lastRequest += 1
            openDay = DayRequest(lastRequest, LocalDate.now(clock).toString())
        }
    }

    private companion object {
        const val OPEN_DAY_REQUEST = "open_day_request"
    }
}
