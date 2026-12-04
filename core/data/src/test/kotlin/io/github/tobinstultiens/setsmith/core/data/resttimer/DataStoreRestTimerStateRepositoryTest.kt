package io.github.tobinstultiens.setsmith.core.data.resttimer

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerChange
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Instant

/** The running rest timer's own store (TLS-01): what survives the app being killed, and what a broken file means. */
class DataStoreRestTimerStateRepositoryTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val end = Instant.parse("2026-12-03T18:01:30.250Z")

    /** One run of the app: a store on the same file, closed at the end like a process that is killed. */
    private fun <T> withStore(block: suspend (DataStoreRestTimerStateRepository) -> T): T =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val store =
                    PreferenceDataStoreFactory.create(scope = scope) { File(temporary.root, REST_TIMER_STORE_FILE) }
                block(DataStoreRestTimerStateRepository(store))
            } finally {
                scope.coroutineContext.job.cancelAndJoin()
            }
        }

    @Test
    fun `nothing stored is an idle timer`() {
        assertEquals(RestTimerState.Idle, withStore { it.state.first() })
    }

    @Test
    fun `a running timer survives the app being killed with its end to the millisecond`() {
        val running = RestTimerState.Running(end, 90)
        assertEquals(RestTimerChange(RestTimerState.Idle, running), withStore { it.update { running } })

        assertEquals(running, withStore { it.state.first() })
    }

    @Test
    fun `a paused timer survives with its remaining time, and reset leaves nothing behind`() {
        val paused = RestTimerState.Paused(42_750, 120)
        withStore { it.update { paused } }
        assertEquals(paused, withStore { it.state.first() })

        withStore { it.update { RestTimerState.Idle } }
        assertEquals(RestTimerState.Idle, withStore { it.state.first() })
        val keys =
            runBlocking {
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                val store =
                    PreferenceDataStoreFactory.create(scope = scope) { File(temporary.root, REST_TIMER_STORE_FILE) }
                store.data
                    .first()
                    .asMap()
                    .keys
                    .also { scope.coroutineContext.job.cancelAndJoin() }
            }
        assertEquals(emptySet<Any>(), keys)
    }

    @Test
    fun `the change sees what was stored and reports both sides`() {
        withStore { timer ->
            val running = RestTimerState.Running(end, 90)
            timer.update { running }
            val change =
                timer.update { before -> if (before is RestTimerState.Running) RestTimerState.Idle else before }
            assertEquals(RestTimerChange(running, RestTimerState.Idle), change)
            assertEquals(false, timer.update { it }.changed)
        }
    }

    @Test
    fun `writers that meet are applied one after the other, each to what the other wrote`() {
        withStore { timer ->
            timer.update { RestTimerState.Paused(0, 1) }
            coroutineScope {
                List(50) {
                    async(Dispatchers.IO) {
                        timer.update { before ->
                            val paused = before as RestTimerState.Paused
                            paused.copy(remainingMillis = paused.remainingMillis + 1)
                        }
                    }
                }.awaitAll()
            }
            assertEquals(RestTimerState.Paused(50, 1), timer.state.first())
        }
    }

    @Test
    fun `a file it cannot read, as from a newer version, is an idle timer`() {
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val store = PreferenceDataStoreFactory.create(scope = scope) { File(temporary.root, REST_TIMER_STORE_FILE) }
            store.edit {
                it[stringPreferencesKey("kind")] = "counting_up"
                it[longPreferencesKey("duration_s")] = 90
                it[longPreferencesKey("end_ms")] = end.toEpochMilli()
            }
            assertEquals(RestTimerState.Idle, DataStoreRestTimerStateRepository(store).state.first())
            store.edit {
                it[stringPreferencesKey("kind")] = "running"
                it.remove(longPreferencesKey("end_ms"))
            }
            assertEquals(RestTimerState.Idle, DataStoreRestTimerStateRepository(store).state.first())
            scope.coroutineContext.job.cancelAndJoin()
        }
    }
}
