package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupAttempt
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupOutcome
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupStatus
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupFolder
import io.github.tobinstultiens.setsmith.core.domain.backup.FolderDocument
import io.github.tobinstultiens.setsmith.core.domain.backup.PendingBackup
import io.github.tobinstultiens.setsmith.core.domain.backup.WrittenBackup
import io.github.tobinstultiens.setsmith.core.domain.repository.AutomaticBackupStateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.net.URLDecoder
import java.net.URLEncoder
import java.time.Instant

/** Name of the automatic backup DataStore file, in `no_backup`: see [AutomaticBackupStateRepository] for why. */
internal const val AUTOMATIC_BACKUP_STORE_FILE = "automatic_backup.preferences_pb"

/**
 * [AutomaticBackupStateRepository] in a Preferences DataStore of its own. Each change is one `edit`, which DataStore
 * applies atomically and one at a time, so a check of the chosen folder and the write it guards cannot be split by a
 * concurrent change of folder.
 *
 * The record of written backups is one string, a line per backup: `sequence folder id name`, each field URL-encoded.
 * Lines that cannot be read are dropped, which can only make the app forget a file, never delete one.
 */
internal class DataStoreAutomaticBackupStateRepository(
    private val dataStore: DataStore<Preferences>,
) : AutomaticBackupStateRepository {
    override val status: Flow<AutomaticBackupStatus> =
        dataStore.data.map { preferences ->
            val folderUri = preferences[FOLDER_URI]
            val folder = folderUri?.let { BackupFolder(it, preferences[FOLDER_NAME].orEmpty()) }
            val outcome = AutomaticBackupOutcome.entries.firstOrNull { it.name == preferences[LAST_OUTCOME] }
            val attemptAt = preferences[LAST_ATTEMPT_AT]
            AutomaticBackupStatus(
                folder = folder,
                lastAttempt =
                    if (folder != null && outcome != null && attemptAt != null) {
                        AutomaticBackupAttempt(Instant.ofEpochMilli(attemptAt), outcome)
                    } else {
                        null
                    },
                lastSuccessAt = preferences[LAST_SUCCESS_AT]?.takeIf { folder != null }?.let(Instant::ofEpochMilli),
            )
        }

    override suspend fun setFolder(
        folder: BackupFolder?,
        sameFolderUris: Set<String>,
    ) {
        dataStore.edit { preferences ->
            preferences.remove(LAST_ATTEMPT_AT)
            preferences.remove(LAST_OUTCOME)
            if (folder == null) {
                // The record and the pending document stay for a later choice of the same folder.
                preferences.remove(FOLDER_URI)
                preferences.remove(FOLDER_NAME)
                preferences.remove(LAST_SUCCESS_AT)
                return@edit
            }
            val kept = sameFolderUris + folder.uri
            if (preferences[FOLDER_URI] !in kept) preferences.remove(LAST_SUCCESS_AT)
            preferences[FOLDER_URI] = folder.uri
            preferences[FOLDER_NAME] = folder.name
            preferences.setRecord(
                decodeRecord(preferences[WRITTEN])
                    .filter { it.folderUri in kept }
                    .map { it.copy(folderUri = folder.uri) },
            )
            if (preferences[PENDING]?.let(::decodeLine)?.folderUri != folder.uri) preferences.remove(PENDING)
        }
    }

    override suspend fun writtenBackups(): List<WrittenBackup> = decodeRecord(dataStore.data.first()[WRITTEN])

    override suspend fun pendingBackup(): PendingBackup? =
        dataStore.data.first()[PENDING]?.let { line ->
            decodeLine(line)?.let { PendingBackup(it.folderUri, it.document) }
        }

    override suspend fun setPendingBackup(pending: PendingBackup) {
        dataStore.edit { it[PENDING] = encodeLine(WrittenBackup(pending.folderUri, pending.document, 0)) }
    }

    override suspend fun clearPendingBackup() {
        dataStore.edit { it.remove(PENDING) }
    }

    override suspend fun addWrittenBackup(
        folderUri: String,
        document: FolderDocument,
    ) {
        dataStore.edit { preferences ->
            if (preferences[FOLDER_URI] != folderUri) return@edit
            val sequence = preferences[NEXT_SEQUENCE] ?: 1L
            preferences[NEXT_SEQUENCE] = sequence + 1
            preferences.setRecord(decodeRecord(preferences[WRITTEN]) + WrittenBackup(folderUri, document, sequence))
            preferences.remove(PENDING)
        }
    }

    override suspend fun forgetBackups(backups: Collection<WrittenBackup>) {
        if (backups.isEmpty()) return
        val forgotten = backups.toSet()
        dataStore.edit { preferences ->
            preferences.setRecord(decodeRecord(preferences[WRITTEN]).filter { it !in forgotten })
        }
    }

    override suspend fun recordAttempt(
        folderUri: String,
        attempt: AutomaticBackupAttempt,
    ) {
        dataStore.edit { preferences ->
            if (preferences[FOLDER_URI] != folderUri) return@edit
            preferences[LAST_ATTEMPT_AT] = attempt.at.toEpochMilli()
            preferences[LAST_OUTCOME] = attempt.outcome.name
            if (attempt.outcome ==
                AutomaticBackupOutcome.WRITTEN
            ) {
                preferences[LAST_SUCCESS_AT] = attempt.at.toEpochMilli()
            }
        }
    }

    private fun MutablePreferences.setRecord(record: List<WrittenBackup>) {
        if (record.isEmpty()) remove(WRITTEN) else this[WRITTEN] = record.joinToString("\n") { encodeLine(it) }
    }

    private companion object {
        val FOLDER_URI = stringPreferencesKey("folder_uri")
        val FOLDER_NAME = stringPreferencesKey("folder_name")
        val LAST_ATTEMPT_AT = longPreferencesKey("last_attempt_at")
        val LAST_OUTCOME = stringPreferencesKey("last_outcome")
        val LAST_SUCCESS_AT = longPreferencesKey("last_success_at")
        val WRITTEN = stringPreferencesKey("written")
        val PENDING = stringPreferencesKey("pending")
        val NEXT_SEQUENCE = longPreferencesKey("next_sequence")

        const val FIELDS = 4
        const val SEQUENCE = 0
        const val FOLDER = 1
        const val ID = 2
        const val NAME = 3

        fun decodeRecord(value: String?): List<WrittenBackup> =
            value
                ?.lineSequence()
                ?.filter { it.isNotBlank() }
                ?.mapNotNull(::decodeLine)
                ?.toList()
                .orEmpty()

        fun encodeLine(backup: WrittenBackup): String =
            listOf(backup.sequence.toString(), backup.folderUri, backup.document.id, backup.document.name)
                .joinToString(" ") { URLEncoder.encode(it, "UTF-8") }

        fun decodeLine(line: String): WrittenBackup? {
            val fields = line.split(' ').takeIf { it.size == FIELDS }?.map(::decodeField)
            if (fields == null || fields.any { it == null }) return null
            val values = fields.map { checkNotNull(it) }
            return values[SEQUENCE].toLongOrNull()?.let { sequence ->
                WrittenBackup(values[FOLDER], FolderDocument(values[ID], values[NAME]), sequence)
            }
        }

        fun decodeField(field: String): String? =
            try {
                URLDecoder.decode(field, "UTF-8")
            } catch (_: IllegalArgumentException) {
                null
            }
    }
}
