package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerChange
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** In-memory [RestTimerStateRepository] for tests in any module: one writer at a time, like the stored one. */
class FakeRestTimerStateRepository(
    initial: RestTimerState = RestTimerState.Idle,
) : RestTimerStateRepository {
    private val stored = MutableStateFlow(initial)
    private val writes = Mutex()

    /** The state as stored now. */
    val current: RestTimerState get() = stored.value

    /** How many updates reached the repository, changed or not. */
    var updates = 0
        private set

    override val state: Flow<RestTimerState> = stored

    override suspend fun update(change: (RestTimerState) -> RestTimerState): RestTimerChange =
        writes.withLock {
            updates += 1
            val before = stored.value
            val after = change(before)
            stored.value = after
            RestTimerChange(before, after)
        }

    /** Stores [state] as if another writer had, without counting an update. */
    fun put(state: RestTimerState) {
        stored.value = state
    }
}
