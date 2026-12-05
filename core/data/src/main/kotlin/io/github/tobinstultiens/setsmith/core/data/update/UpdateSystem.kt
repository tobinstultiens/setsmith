package io.github.tobinstultiens.setsmith.core.data.update

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.pm.PackageInfoCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import io.github.tobinstultiens.setsmith.core.domain.update.NetworkMonitor
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateEnvironment
import io.github.tobinstultiens.setsmith.core.domain.update.UpdatePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Instant

/** Unmetered when the active network says so (Wi-Fi, Ethernet); a metered network or none counts as metered. */
internal class ConnectivityNetworkMonitor(
    private val context: Context,
) : NetworkMonitor {
    override fun isUnmetered(): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val capabilities = connectivity?.getNetworkCapabilities(connectivity.activeNetwork)
        return capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true
    }
}

/** The installed app's version from the package manager; updates are on when the build has an endpoint. */
internal class PackageUpdateEnvironment(
    context: Context,
    endpoint: UpdateEndpoint?,
) : UpdateEnvironment {
    private val info = context.packageManager.getPackageInfo(context.packageName, 0)

    override val updatesEnabled: Boolean = endpoint != null

    override val installedVersionName: String = info.versionName.orEmpty()

    override val installedVersionCode: Long = PackageInfoCompat.getLongVersionCode(info)
}

/**
 * The update's two options in the settings DataStore, so they are backed up and restored with the other settings:
 * the automatic check switch (on until stored) and the time of the last attempt in epoch milliseconds.
 */
internal class DataStoreUpdatePreferences(
    private val dataStore: DataStore<Preferences>,
) : UpdatePreferences {
    override val autoCheck: Flow<Boolean> = dataStore.data.map { it[AUTO_CHECK] ?: true }.distinctUntilChanged()

    override suspend fun setAutoCheck(enabled: Boolean) {
        dataStore.edit { it[AUTO_CHECK] = enabled }
    }

    override val lastCheck: Flow<Instant?> =
        dataStore.data
            .map { preferences ->
                preferences[LAST_CHECK_MS]?.let(Instant::ofEpochMilli)
            }.distinctUntilChanged()

    override suspend fun setLastCheck(time: Instant) {
        dataStore.edit { it[LAST_CHECK_MS] = time.toEpochMilli() }
    }

    private companion object {
        val AUTO_CHECK = booleanPreferencesKey("update_auto_check")
        val LAST_CHECK_MS = longPreferencesKey("update_last_check_ms")
    }
}
