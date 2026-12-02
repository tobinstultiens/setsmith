package io.github.tobinstultiens.setsmith.feature.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupOutcome
import io.github.tobinstultiens.setsmith.core.domain.usecase.RunAutomaticBackupUseCase

/**
 * Runs one automatic backup (DAT-02) in the background, scheduled by [WorkManagerBackupScheduler]; the app does not
 * have to be open. The backup itself, and which old backups go, is [RunAutomaticBackupUseCase].
 *
 * - Written: an earlier problem notification is removed.
 * - The folder is gone or its permission lost: the user is notified at once and the screen shows it; trying again
 *   would not help until the user chooses a folder.
 * - The backup could not be written: tried again with WorkManager's back-off, up to [MAX_ATTEMPTS] runs in all,
 *   then the user is notified. Nothing but the failed run's own document is ever deleted.
 */
class AutomaticBackupWorker(
    context: Context,
    parameters: WorkerParameters,
    private val runBackup: RunAutomaticBackupUseCase,
    private val notifier: BackupNotifier,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val outcome = runBackup() ?: return Result.success()
        return when {
            outcome == AutomaticBackupOutcome.WRITTEN -> {
                notifier.clear()
                Result.success()
            }

            outcome.folderProblem != null -> {
                notifier.notifyProblem(outcome)
                Result.success()
            }

            runAttemptCount + 1 < MAX_ATTEMPTS -> {
                Result.retry()
            }

            else -> {
                notifier.notifyProblem(outcome)
                Result.failure()
            }
        }
    }

    companion object {
        /** How often a backup that could not be written is tried before the user is told. */
        const val MAX_ATTEMPTS = 3
    }
}
