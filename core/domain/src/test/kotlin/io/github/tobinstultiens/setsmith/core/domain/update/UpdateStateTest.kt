package io.github.tobinstultiens.setsmith.core.domain.update

import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus.Available
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus.Checking
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus.Downloading
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus.Failed
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus.Idle
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus.Installing
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus.Ready
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus.Unavailable
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus.UpToDate
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus.Verifying
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateStateTest {
    private val update = UpdateFixtures.update()
    private val other = UpdateFixtures.update(AppVersion(1, 2, 0))

    private fun from(status: UpdateStatus) = UpdateState(status)

    private fun UpdateStatus.after(event: UpdateEvent): UpdateStatus = from(this).reduce(event).status

    @Test
    fun `a check starts from any status that is not busy`() {
        listOf(Idle, UpToDate, Available(update), Ready(update), Failed(UpdateFailure.OFFLINE)).forEach {
            assertEquals(Checking, it.after(UpdateEvent.CheckStarted))
        }
        listOf(Checking, Downloading(update, 1, 2), Verifying(update), Installing(update)).forEach {
            assertEquals(it, it.after(UpdateEvent.CheckStarted))
        }
    }

    @Test
    fun `a failed automatic check is silent and a failed manual one is shown`() {
        assertEquals(Idle, Checking.after(UpdateEvent.CheckFailed(UpdateFailure.TIMEOUT, manual = false)))
        assertEquals(
            Failed(UpdateFailure.RATE_LIMITED),
            Checking.after(UpdateEvent.CheckFailed(UpdateFailure.RATE_LIMITED, manual = true)),
        )
        assertEquals(Idle, Idle.after(UpdateEvent.CheckFailed(UpdateFailure.TIMEOUT, manual = true)))
    }

    @Test
    fun `a check ends up to date or with an available update`() {
        assertEquals(UpToDate, Checking.after(UpdateEvent.NoNewerRelease))
        assertEquals(Available(update), Checking.after(UpdateEvent.Found(update)))
        assertEquals(Idle, Idle.after(UpdateEvent.Found(update)))
    }

    @Test
    fun `a download starts only for the available update and reports progress`() {
        assertEquals(
            Downloading(update, 0, update.apk.sizeBytes),
            Available(update).after(UpdateEvent.DownloadStarted(update)),
        )
        assertEquals(Available(update), Available(update).after(UpdateEvent.DownloadStarted(other)))
        assertEquals(Idle, Idle.after(UpdateEvent.DownloadStarted(update)))
        assertEquals(
            Downloading(update, 500, update.apk.sizeBytes),
            Downloading(update, 0, update.apk.sizeBytes).after(UpdateEvent.DownloadProgressed(500)),
        )
        assertEquals(Idle, Idle.after(UpdateEvent.DownloadProgressed(5)))
        assertEquals(
            Failed(UpdateFailure.TOO_LARGE),
            Downloading(update, 0, 1).after(UpdateEvent.DownloadFailed(UpdateFailure.TOO_LARGE)),
        )
    }

    @Test
    fun `verification follows a download, an existing file or a start, and ends ready or failed`() {
        listOf(Downloading(update, 1, 1), Available(update), Idle).forEach {
            assertEquals(Verifying(update), it.after(UpdateEvent.VerificationStarted(update)))
        }
        listOf(Checking, Ready(update), Installing(update), UpToDate).forEach {
            assertEquals(it, it.after(UpdateEvent.VerificationStarted(update)))
        }
        assertEquals(Ready(update), Verifying(update).after(UpdateEvent.Verified))
        VerificationFailure.entries.forEach {
            assertEquals(
                Failed(UpdateFailure.NOT_VERIFIED, it),
                Verifying(update).after(UpdateEvent.VerificationFailed(it)),
            )
        }
        assertEquals(Idle, Idle.after(UpdateEvent.Verified))
    }

    @Test
    fun `install asks for the permission or starts, only when ready`() {
        assertEquals(
            Ready(update, InstallProblem.PERMISSION_NEEDED),
            Ready(update).after(UpdateEvent.InstallPermissionNeeded),
        )
        assertEquals(
            Installing(update),
            Ready(update, InstallProblem.PERMISSION_NEEDED).after(UpdateEvent.InstallStarted),
        )
        assertEquals(Available(update), Available(update).after(UpdateEvent.InstallStarted))
    }

    @Test
    fun `every install outcome has its next status`() {
        val expected =
            mapOf(
                InstallOutcome.SUCCESS to UpToDate,
                InstallOutcome.CANCELLED to Ready(update, InstallProblem.CANCELLED),
                InstallOutcome.BLOCKED to Ready(update, InstallProblem.BLOCKED),
                InstallOutcome.STORAGE to Ready(update, InstallProblem.STORAGE),
                InstallOutcome.FAILED to Ready(update, InstallProblem.FAILED),
                InstallOutcome.CONFLICT to Failed(UpdateFailure.INSTALL_REJECTED),
                InstallOutcome.INCOMPATIBLE to Failed(UpdateFailure.INSTALL_REJECTED),
                InstallOutcome.INVALID to Failed(UpdateFailure.INSTALL_REJECTED),
            )
        assertEquals(InstallOutcome.entries.toSet(), expected.keys)
        expected.forEach { (outcome, next) ->
            assertEquals(next, Installing(update).after(UpdateEvent.InstallFinished(outcome)))
        }
        assertEquals(Ready(update), Ready(update).after(UpdateEvent.InstallFinished(InstallOutcome.SUCCESS)))
    }

    @Test
    fun `Later hides the notice of a ready update without changing the status`() {
        val ready = from(Ready(update))
        assertTrue(ready.showNotice)
        val later = ready.reduce(UpdateEvent.Later)
        assertEquals(Ready(update), later.status)
        assertFalse(later.showNotice)
        // It stays hidden for the rest of the process, also for a newer ready update.
        val again = later.reduce(UpdateEvent.CheckStarted).reduce(UpdateEvent.Found(other))
        assertFalse(again.reduce(UpdateEvent.VerificationStarted(other)).reduce(UpdateEvent.Verified).showNotice)
    }

    @Test
    fun `the notice is shown only for a ready update`() {
        listOf(Idle, Checking, UpToDate, Available(update), Downloading(update, 0, 1), Verifying(update))
            .plus(listOf(Installing(update), Failed(UpdateFailure.OFFLINE), Unavailable))
            .forEach { assertFalse(it.toString(), from(it).showNotice) }
    }

    @Test
    fun `an unavailable updater ignores every event`() {
        val events =
            listOf(
                UpdateEvent.CheckStarted,
                UpdateEvent.Found(update),
                UpdateEvent.VerificationStarted(update),
                UpdateEvent.Verified,
                UpdateEvent.Later,
                UpdateEvent.StepFailed(manual = true),
                UpdateEvent.InstallStalled,
            )
        events.forEach { assertEquals(from(Unavailable), from(Unavailable).reduce(it)) }
    }

    @Test
    fun `an unexpected error ends each busy step, silently only for the automatic check`() {
        assertEquals(Idle, Checking.after(UpdateEvent.StepFailed(manual = false)))
        assertEquals(Failed(UpdateFailure.INTERNAL), Checking.after(UpdateEvent.StepFailed(manual = true)))
        assertEquals(Failed(UpdateFailure.INTERNAL), Downloading(update, 1, 2).after(UpdateEvent.StepFailed(false)))
        assertEquals(Failed(UpdateFailure.INTERNAL), Verifying(update).after(UpdateEvent.StepFailed(false)))
        assertEquals(Ready(update, InstallProblem.FAILED), Installing(update).after(UpdateEvent.StepFailed(true)))
        listOf(Idle, UpToDate, Available(update), Ready(update), Failed(UpdateFailure.OFFLINE)).forEach {
            assertEquals(it, it.after(UpdateEvent.StepFailed(manual = true)))
        }
    }

    @Test
    fun `an install that stalled is ready again, nothing else changes`() {
        assertEquals(Ready(update, InstallProblem.INTERRUPTED), Installing(update).after(UpdateEvent.InstallStalled))
        listOf(Idle, Checking, Ready(update), Failed(UpdateFailure.OFFLINE)).forEach {
            assertEquals(it, it.after(UpdateEvent.InstallStalled))
        }
    }
}
