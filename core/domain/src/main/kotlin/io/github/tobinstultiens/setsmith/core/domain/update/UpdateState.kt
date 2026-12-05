package io.github.tobinstultiens.setsmith.core.domain.update

/** Why a check, a download or an install did not succeed; the screens say each in plain words. */
enum class UpdateFailure {
    /** No connection, or the server could not be reached. */
    OFFLINE,

    /** The server did not answer in time. */
    TIMEOUT,

    /** GitHub refuses more requests for now (its limit for requests without an account). */
    RATE_LIMITED,

    /** The repository or its latest release was not found. */
    NOT_FOUND,

    /** Any other answer the updater cannot use: a server error, a redirect elsewhere, garbage, a missing file. */
    UNEXPECTED_ANSWER,

    /** A file is larger than the updater accepts. */
    TOO_LARGE,

    /** The file could not be written to the app's storage. */
    STORAGE,

    /** The downloaded file failed a check ([UpdateState.verificationFailure] says which); it was deleted. */
    NOT_VERIFIED,

    /** The system refused the APK as an update of this app (conflict, incompatible or invalid); it was deleted. */
    INSTALL_REJECTED,

    /** A step ended with an error the updater did not expect; a file it was working on was deleted. */
    INTERNAL,
}

/** Why an install did not go ahead while the verified update stays ready to try again. */
enum class InstallProblem {
    /** Installing apps from this app is not allowed yet; the user is sent to the system setting. */
    PERMISSION_NEEDED,

    /** The user cancelled the system's confirmation. */
    CANCELLED,

    /** The system or a policy blocked the install. */
    BLOCKED,

    /** Not enough storage for the install. */
    STORAGE,

    /** The install failed for another reason, or took too long. */
    FAILED,

    /** The system's install never finished and sent no result (its confirmation was not shown, or was left open). */
    INTERRUPTED,
}

/** The result of an install session as the system reports it. */
enum class InstallOutcome {
    SUCCESS,
    CANCELLED,
    BLOCKED,
    CONFLICT,
    INCOMPATIBLE,
    INVALID,
    STORAGE,
    FAILED,
}

/** Where the update stands. */
sealed interface UpdateStatus {
    /** This build cannot update itself (a debug build without a test endpoint); nothing is ever checked. */
    data object Unavailable : UpdateStatus

    /** Nothing checked since the app started (or an automatic check failed, which is not shown). */
    data object Idle : UpdateStatus

    data object Checking : UpdateStatus

    data object UpToDate : UpdateStatus

    /** A newer release was found on a metered connection: it is downloaded only when the user asks. */
    data class Available(
        val update: AvailableUpdate,
    ) : UpdateStatus

    data class Downloading(
        val update: AvailableUpdate,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : UpdateStatus

    data class Verifying(
        val update: AvailableUpdate,
    ) : UpdateStatus

    /** Downloaded and verified; installs only when the user taps Install. [problem] is why the last try did not. */
    data class Ready(
        val update: AvailableUpdate,
        val problem: InstallProblem? = null,
    ) : UpdateStatus

    /** The system installer has the update; it waits for the user's confirmation or is installing. */
    data class Installing(
        val update: AvailableUpdate,
    ) : UpdateStatus

    data class Failed(
        val reason: UpdateFailure,
        val verificationFailure: VerificationFailure? = null,
    ) : UpdateStatus
}

/** What happens to the update; [UpdateState.reduce] turns each into the next state. */
sealed interface UpdateEvent {
    data object CheckStarted : UpdateEvent

    /** A failed automatic check is silent (back to [UpdateStatus.Idle]); a failed manual one is shown. */
    data class CheckFailed(
        val reason: UpdateFailure,
        val manual: Boolean,
    ) : UpdateEvent

    data object NoNewerRelease : UpdateEvent

    data class Found(
        val update: AvailableUpdate,
    ) : UpdateEvent

    data class DownloadStarted(
        val update: AvailableUpdate,
    ) : UpdateEvent

    data class DownloadProgressed(
        val downloadedBytes: Long,
    ) : UpdateEvent

    data class DownloadFailed(
        val reason: UpdateFailure,
    ) : UpdateEvent

    data class VerificationStarted(
        val update: AvailableUpdate,
    ) : UpdateEvent

    data class VerificationFailed(
        val failure: VerificationFailure,
    ) : UpdateEvent

    data object Verified : UpdateEvent

    data object InstallPermissionNeeded : UpdateEvent

    data object InstallStarted : UpdateEvent

    data class InstallFinished(
        val outcome: InstallOutcome,
    ) : UpdateEvent

    /** "Later" on the Home notice: hides it until the app is started again. */
    data object Later : UpdateEvent

    /**
     * A step ended with an unexpected error. A check is back to [UpdateStatus.Idle] when it was automatic, else
     * [UpdateFailure.INTERNAL]; a download or verification is [UpdateFailure.INTERNAL]; an install is ready again.
     */
    data class StepFailed(
        val manual: Boolean,
    ) : UpdateEvent

    /** The install session is gone or has not moved without a result: the verified update is ready again. */
    data object InstallStalled : UpdateEvent
}

/**
 * The update's state machine (UPD-01). [status] is where the update stands; [noticeHidden] is whether the user
 * chose "Later" on the Home notice since the app started (it lives only in memory, so the next start shows the
 * notice again). An event that does not fit the current status leaves the state as it is.
 */
data class UpdateState(
    val status: UpdateStatus = UpdateStatus.Idle,
    val noticeHidden: Boolean = false,
) {
    /** Whether Home shows "Version X is ready": only for a verified update the user has not put off. */
    val showNotice: Boolean get() = status is UpdateStatus.Ready && !noticeHidden

    /** Whether a check, download, verification or install runs now. */
    val isBusy: Boolean get() = isBusy(status)

    fun reduce(event: UpdateEvent): UpdateState {
        if (status == UpdateStatus.Unavailable) return this
        return when (event) {
            UpdateEvent.Later -> copy(noticeHidden = true)
            else -> copy(status = next(status, event) ?: status)
        }
    }

    private companion object {
        /** The next status, or null when [event] does not apply to [status]. */
        fun next(
            status: UpdateStatus,
            event: UpdateEvent,
        ): UpdateStatus? = nextInCheck(status, event) ?: nextInInstall(status, event) ?: nextOnTrouble(status, event)

        /** Unexpected errors and installs that never finished. */
        fun nextOnTrouble(
            status: UpdateStatus,
            event: UpdateEvent,
        ): UpdateStatus? =
            when (event) {
                is UpdateEvent.StepFailed -> {
                    when (status) {
                        UpdateStatus.Checking -> {
                            if (event.manual) UpdateStatus.Failed(UpdateFailure.INTERNAL) else UpdateStatus.Idle
                        }

                        is UpdateStatus.Downloading, is UpdateStatus.Verifying -> {
                            UpdateStatus.Failed(UpdateFailure.INTERNAL)
                        }

                        is UpdateStatus.Installing -> {
                            UpdateStatus.Ready(status.update, InstallProblem.FAILED)
                        }

                        else -> {
                            null
                        }
                    }
                }

                UpdateEvent.InstallStalled -> {
                    whenIn<UpdateStatus.Installing>(
                        status,
                    ) { UpdateStatus.Ready(it.update, InstallProblem.INTERRUPTED) }
                }

                else -> {
                    null
                }
            }

        /** Checking and downloading. */
        fun nextInCheck(
            status: UpdateStatus,
            event: UpdateEvent,
        ): UpdateStatus? =
            when (event) {
                UpdateEvent.CheckStarted -> {
                    UpdateStatus.Checking.takeUnless { isBusy(status) }
                }

                is UpdateEvent.CheckFailed -> {
                    whenIn<UpdateStatus.Checking>(status) {
                        if (event.manual) UpdateStatus.Failed(event.reason) else UpdateStatus.Idle
                    }
                }

                UpdateEvent.NoNewerRelease -> {
                    whenIn<UpdateStatus.Checking>(status) { UpdateStatus.UpToDate }
                }

                is UpdateEvent.Found -> {
                    whenIn<UpdateStatus.Checking>(status) { UpdateStatus.Available(event.update) }
                }

                is UpdateEvent.DownloadStarted -> {
                    UpdateStatus.Downloading(event.update, 0, event.update.apk.sizeBytes).takeIf {
                        status is UpdateStatus.Available && status.update == event.update
                    }
                }

                is UpdateEvent.DownloadProgressed -> {
                    whenIn<UpdateStatus.Downloading>(status) { it.copy(downloadedBytes = event.downloadedBytes) }
                }

                is UpdateEvent.DownloadFailed -> {
                    whenIn<UpdateStatus.Downloading>(status) { UpdateStatus.Failed(event.reason) }
                }

                else -> {
                    null
                }
            }

        /** Verifying and installing. */
        fun nextInInstall(
            status: UpdateStatus,
            event: UpdateEvent,
        ): UpdateStatus? =
            when (event) {
                is UpdateEvent.VerificationStarted -> {
                    UpdateStatus.Verifying(event.update).takeIf { mayVerify(status) }
                }

                is UpdateEvent.VerificationFailed -> {
                    whenIn<UpdateStatus.Verifying>(status) {
                        UpdateStatus.Failed(UpdateFailure.NOT_VERIFIED, event.failure)
                    }
                }

                UpdateEvent.Verified -> {
                    whenIn<UpdateStatus.Verifying>(status) { UpdateStatus.Ready(it.update) }
                }

                UpdateEvent.InstallPermissionNeeded -> {
                    whenIn<UpdateStatus.Ready>(status) { it.copy(problem = InstallProblem.PERMISSION_NEEDED) }
                }

                UpdateEvent.InstallStarted -> {
                    whenIn<UpdateStatus.Ready>(status) { UpdateStatus.Installing(it.update) }
                }

                is UpdateEvent.InstallFinished -> {
                    whenIn<UpdateStatus.Installing>(status) { finished(it, event.outcome) }
                }

                else -> {
                    null
                }
            }

        fun finished(
            installing: UpdateStatus.Installing,
            outcome: InstallOutcome,
        ): UpdateStatus =
            when (outcome) {
                // A self-update ends the process; a success seen here leaves nothing to do.
                InstallOutcome.SUCCESS -> {
                    UpdateStatus.UpToDate
                }

                InstallOutcome.CANCELLED -> {
                    UpdateStatus.Ready(installing.update, InstallProblem.CANCELLED)
                }

                InstallOutcome.BLOCKED -> {
                    UpdateStatus.Ready(installing.update, InstallProblem.BLOCKED)
                }

                InstallOutcome.STORAGE -> {
                    UpdateStatus.Ready(installing.update, InstallProblem.STORAGE)
                }

                InstallOutcome.FAILED -> {
                    UpdateStatus.Ready(installing.update, InstallProblem.FAILED)
                }

                InstallOutcome.CONFLICT, InstallOutcome.INCOMPATIBLE, InstallOutcome.INVALID -> {
                    UpdateStatus.Failed(UpdateFailure.INSTALL_REJECTED)
                }
            }

        fun isBusy(status: UpdateStatus) =
            status is UpdateStatus.Checking ||
                status is UpdateStatus.Downloading ||
                status is UpdateStatus.Verifying ||
                status is UpdateStatus.Installing

        /** Verification follows a download, a check that found the file already there, or a start with it. */
        fun mayVerify(status: UpdateStatus) =
            status is UpdateStatus.Downloading || status is UpdateStatus.Available || status == UpdateStatus.Idle

        inline fun <reified T : UpdateStatus> whenIn(
            status: UpdateStatus,
            next: (T) -> UpdateStatus,
        ): UpdateStatus? = (status as? T)?.let(next)
    }
}
