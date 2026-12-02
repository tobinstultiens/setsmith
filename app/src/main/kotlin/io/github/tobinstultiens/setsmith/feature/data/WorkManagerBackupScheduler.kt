package io.github.tobinstultiens.setsmith.feature.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupRules
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupSchedule
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.repository.AutomaticBackupStateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [AutomaticBackupScheduler] with WorkManager unique work: one [AutomaticBackupWorker] named [WORK_NAME], waiting
 * or running. Every new request replaces the one before (`REPLACE`), so the last change of a workout decides when
 * the backup runs, and "Back up now" replaces a waiting backup instead of adding a second one. WorkManager keeps the
 * request in its own database: it runs when it is due even if the app was closed or the phone restarted.
 *
 * WorkManager is reached only when one of these functions is called, never at construction, so creating this object
 * (it is injected into the workout repository) starts nothing.
 */
@Singleton
class WorkManagerBackupScheduler
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val state: AutomaticBackupStateRepository,
    ) : AutomaticBackupScheduler {
        private val workManager: WorkManager get() = WorkManager.getInstance(context)

        override suspend fun scheduleAfterChange() {
            if (state.status.first().folder == null) return
            enqueue(AutomaticBackupRules.DELAY_AFTER_CHANGE)
        }

        override fun runNow() {
            enqueue(Duration.ZERO)
        }

        override fun cancel() {
            workManager.cancelUniqueWork(WORK_NAME)
        }

        override val schedule: Flow<AutomaticBackupSchedule>
            get() =
                workManager.getWorkInfosForUniqueWorkFlow(WORK_NAME).map { infos ->
                    AutomaticBackupSchedule(
                        running = infos.any { it.state == WorkInfo.State.RUNNING },
                        nextRunAt =
                            infos
                                .firstOrNull { it.state == WorkInfo.State.ENQUEUED }
                                ?.nextScheduleTimeMillis
                                ?.takeIf { it in 1 until Long.MAX_VALUE }
                                ?.let(Instant::ofEpochMilli),
                    )
                }

        private fun enqueue(delay: Duration) {
            val request =
                OneTimeWorkRequestBuilder<AutomaticBackupWorker>()
                    .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, RETRY_DELAY_MINUTES, TimeUnit.MINUTES)
                    .build()
            workManager.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        }

        companion object {
            const val WORK_NAME = "automatic-backup"
            private const val RETRY_DELAY_MINUTES = 5L
        }
    }
