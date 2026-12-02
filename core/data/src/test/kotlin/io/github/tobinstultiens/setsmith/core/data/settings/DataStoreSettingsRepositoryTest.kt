package io.github.tobinstultiens.setsmith.core.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreSettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun CoroutineScope.dataStore() =
        PreferenceDataStoreFactory.create(scope = this) {
            folder.root.resolve("settings.preferences_pb")
        }

    private fun newScope() = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Test
    fun `theme defaults to following the system`() =
        runBlocking {
            val scope = newScope()
            assertEquals(ThemeMode.SYSTEM, DataStoreSettingsRepository(scope.dataStore()).themeMode.first())
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `each theme choice is stored and read back`() =
        runBlocking {
            val scope = newScope()
            val repository = DataStoreSettingsRepository(scope.dataStore())
            for (mode in ThemeMode.entries) {
                repository.setThemeMode(mode)
                assertEquals(mode, repository.themeMode.first())
            }
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `the choice is still there after the store is reopened on the same file`() =
        runBlocking {
            val firstScope = newScope()
            DataStoreSettingsRepository(firstScope.dataStore()).setThemeMode(ThemeMode.DARK)
            firstScope.coroutineContext[Job]!!.cancelAndJoin()

            val secondScope = newScope()
            assertEquals(ThemeMode.DARK, DataStoreSettingsRepository(secondScope.dataStore()).themeMode.first())
            secondScope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `an unknown stored value falls back to following the system`() =
        runBlocking {
            val scope = newScope()
            val store = scope.dataStore()
            store.edit { it[stringPreferencesKey("theme_mode")] = "SEPIA" }

            assertEquals(ThemeMode.SYSTEM, DataStoreSettingsRepository(store).themeMode.first())
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }
}
