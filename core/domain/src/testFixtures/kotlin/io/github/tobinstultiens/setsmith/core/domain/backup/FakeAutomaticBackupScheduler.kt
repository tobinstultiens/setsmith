package io.github.tobinstultiens.setsmith.core.domain.backup

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** [AutomaticBackupScheduler] for tests: counts the calls; the schedule is set through [current]. */
class FakeAutomaticBackupScheduler : AutomaticBackupScheduler {
    var scheduled = 0
        private set
    var runs = 0
        private set
    var cancels = 0
        private set

    /** When set, [scheduleAfterChange] throws it, to prove callers never fail because of scheduling. */
    var failure: RuntimeException? = null

    val current = MutableStateFlow(AutomaticBackupSchedule())

    override suspend fun scheduleAfterChange() {
        failure?.let { throw it }
        scheduled++
    }

    override fun runNow() {
        runs++
    }

    override fun cancel() {
        cancels++
    }

    override val schedule: Flow<AutomaticBackupSchedule> = current
}
