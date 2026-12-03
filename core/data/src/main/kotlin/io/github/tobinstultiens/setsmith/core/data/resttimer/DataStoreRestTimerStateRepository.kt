package io.github.tobinstultiens.setsmith.core.data.resttimer

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerChange
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.repository.RestTimerStateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.File
import java.time.Instant

/**
 * Name of the running rest timer's DataStore file, in `no_backup`: it is not the user's data (see
 * [RestTimerStateRepository]), so neither the app's backup file (which copies the database and the settings file
 * only) nor Android's own backup (which never copies `no_backup`) carries it.
 */
internal const val REST_TIMER_STORE_FILE = "rest_timer.preferences_pb"

/** Where the running rest timer is kept: [REST_TIMER_STORE_FILE] in the app's `no_backup` directory. */
internal fun restTimerStoreFile(context: Context): File = File(context.noBackupFilesDir, REST_TIMER_STORE_FILE)

/**
 * [RestTimerStateRepository] in a Preferences DataStore of its own. Each [update] is one `edit`, which DataStore
 * applies atomically and one at a time, and this is the only DataStore of the file: two writers that meet (a tap on
 * the screen and one on the notification) are applied one after the other, each to what the other wrote.
 *
 * Stored: the kind (`running` or `paused`), the end in epoch milliseconds or the remaining milliseconds, and the
 * duration it was started with. Nothing stored, or anything that cannot be read (written by a newer version), is
 * [RestTimerState.Idle]: the worst a broken file can do is stop the timer.
 */
internal class DataStoreRestTimerStateRepository(
    private val dataStore: DataStore<Preferences>,
) : RestTimerStateRepository {
    override val state: Flow<RestTimerState> = dataStore.data.map(::read).distinctUntilChanged()

    override suspend fun update(change: (RestTimerState) -> RestTimerState): RestTimerChange {
        var result: RestTimerChange? = null
        dataStore.edit { preferences ->
            val before = read(preferences)
            val after = change(before)
            write(preferences, after)
            result = RestTimerChange(before, after)
        }
        return checkNotNull(result)
    }

    private fun read(preferences: Preferences): RestTimerState {
        val duration = preferences[DURATION_S] ?: return RestTimerState.Idle
        return when (preferences[KIND]) {
            RUNNING -> preferences[END_MS]?.let { RestTimerState.Running(Instant.ofEpochMilli(it), duration) }
            PAUSED -> preferences[REMAINING_MS]?.let { RestTimerState.Paused(it, duration) }
            else -> null
        } ?: RestTimerState.Idle
    }

    private fun write(
        preferences: MutablePreferences,
        state: RestTimerState,
    ) {
        preferences.remove(KIND)
        preferences.remove(END_MS)
        preferences.remove(REMAINING_MS)
        preferences.remove(DURATION_S)
        when (state) {
            RestTimerState.Idle -> {}

            is RestTimerState.Running -> {
                preferences[KIND] = RUNNING
                preferences[END_MS] = state.end.toEpochMilli()
                preferences[DURATION_S] = state.durationSeconds
            }

            is RestTimerState.Paused -> {
                preferences[KIND] = PAUSED
                preferences[REMAINING_MS] = state.remainingMillis
                preferences[DURATION_S] = state.durationSeconds
            }
        }
    }

    private companion object {
        const val RUNNING = "running"
        const val PAUSED = "paused"
        val KIND = stringPreferencesKey("kind")
        val END_MS = longPreferencesKey("end_ms")
        val REMAINING_MS = longPreferencesKey("remaining_ms")
        val DURATION_S = longPreferencesKey("duration_s")
    }
}
