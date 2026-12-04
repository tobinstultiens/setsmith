package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerChange
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import kotlinx.coroutines.flow.Flow

/**
 * Where the running rest timer (TLS-01) is kept: its end moment, or the time left while paused. It survives the app
 * being killed, but it is not part of the user's data: it is kept apart from the database and the settings file, so
 * neither a backup nor Android's own backup carries a running timer to another installation. For the same reason
 * its changes do not schedule the automatic backup.
 *
 * There is one writer at a time: [update] reads and writes in one step, so the training screen, an automatic start
 * and the notification's actions may meet without one undoing the other. All functions are main-safe.
 */
interface RestTimerStateRepository {
    /** The stored state, [RestTimerState.Idle] until one is stored; emits again whenever it changes. */
    val state: Flow<RestTimerState>

    /** Replaces the stored state by [change] of it, read and written as one step; returns both. */
    suspend fun update(change: (RestTimerState) -> RestTimerState): RestTimerChange
}
