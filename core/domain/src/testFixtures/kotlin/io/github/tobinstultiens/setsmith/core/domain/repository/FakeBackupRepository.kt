package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.backup.BackupSummary
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import kotlinx.coroutines.CompletableDeferred
import java.time.Instant

/**
 * In-memory [BackupRepository] for tests. Its answers are set through the public properties; every call
 * is recorded. Set [gate] to hold calls until the test completes it, to observe the busy state.
 */
class FakeBackupRepository(
    var writeSucceeds: Boolean = true,
    var shareUri: String? = "content://backups/setsmith_backup.setsmith",
    var preparation: RestorePreparation = RestorePreparation.Ready(DEFAULT_SUMMARY),
    var commitSucceeds: Boolean = true,
    var failedRestore: Boolean = false,
) : BackupRepository {
    val writtenTo = mutableListOf<String>()
    val sharedFileNames = mutableListOf<String>()
    val preparedFrom = mutableListOf<String>()
    var commits = 0
        private set
    var discards = 0
        private set

    var gate: CompletableDeferred<Unit>? = null

    /** True between a successful [prepareRestore] and a commit or discard. */
    var hasPreparedRestore = false
        private set

    private suspend fun pass() {
        gate?.await()
    }

    override suspend fun writeBackup(destinationUri: String): Boolean {
        pass()
        writtenTo += destinationUri
        return writeSucceeds
    }

    override suspend fun writeShareableBackup(fileName: String): String? {
        pass()
        sharedFileNames += fileName
        return shareUri
    }

    override suspend fun prepareRestore(sourceUri: String): RestorePreparation {
        pass()
        preparedFrom += sourceUri
        hasPreparedRestore = preparation is RestorePreparation.Ready
        return preparation
    }

    override suspend fun commitRestore(): Boolean {
        pass()
        commits++
        val committed = hasPreparedRestore && commitSucceeds
        if (committed) hasPreparedRestore = false
        return committed
    }

    override suspend fun discardPreparedRestore() {
        discards++
        hasPreparedRestore = false
    }

    override suspend fun takeFailedRestore(): Boolean = failedRestore.also { failedRestore = false }

    companion object {
        val DEFAULT_SUMMARY =
            BackupSummary(
                createdAt = Instant.parse("2026-11-30T18:45:00Z"),
                appVersion = "0.1.0",
                schemaVersion = 1,
                needsMigration = false,
            )
    }
}
