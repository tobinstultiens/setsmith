package io.github.tobinstultiens.setsmith.feature.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.update.InstallProblem
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateFailure
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateStatus
import io.github.tobinstultiens.setsmith.core.domain.update.VerificationFailure

/** A size in bytes as the system writes it ("8.58 MB"). */
@Composable
internal fun fileSize(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

/** One line that says where the update stands; null where there is nothing to say (nothing checked yet). */
@Composable
internal fun statusText(status: UpdateStatus): String? =
    when (status) {
        UpdateStatus.Unavailable -> {
            stringResource(R.string.update_status_unavailable)
        }

        UpdateStatus.Idle -> {
            null
        }

        UpdateStatus.Checking -> {
            stringResource(R.string.update_status_checking)
        }

        UpdateStatus.UpToDate -> {
            stringResource(R.string.update_status_up_to_date)
        }

        is UpdateStatus.Available -> {
            stringResource(
                R.string.update_status_available,
                status.update.version.toString(),
                fileSize(status.update.apk.sizeBytes),
            )
        }

        is UpdateStatus.Downloading -> {
            stringResource(
                R.string.update_status_downloading,
                status.update.version.toString(),
                fileSize(status.downloadedBytes),
                fileSize(status.totalBytes),
            )
        }

        is UpdateStatus.Verifying -> {
            stringResource(R.string.update_status_verifying, status.update.version.toString())
        }

        is UpdateStatus.Ready -> {
            stringResource(R.string.update_status_ready, status.update.version.toString())
        }

        is UpdateStatus.Installing -> {
            stringResource(R.string.update_status_installing, status.update.version.toString())
        }

        is UpdateStatus.Failed -> {
            failureText(status.reason, status.verificationFailure)
        }
    }

@Composable
private fun failureText(
    reason: UpdateFailure,
    verification: VerificationFailure?,
): String =
    when (reason) {
        UpdateFailure.OFFLINE -> {
            stringResource(R.string.update_failure_offline)
        }

        UpdateFailure.TIMEOUT -> {
            stringResource(R.string.update_failure_timeout)
        }

        UpdateFailure.RATE_LIMITED -> {
            stringResource(R.string.update_failure_rate_limited)
        }

        UpdateFailure.NOT_FOUND -> {
            stringResource(R.string.update_failure_not_found)
        }

        UpdateFailure.UNEXPECTED_ANSWER -> {
            stringResource(R.string.update_failure_unexpected)
        }

        UpdateFailure.TOO_LARGE -> {
            stringResource(R.string.update_failure_too_large)
        }

        UpdateFailure.STORAGE -> {
            stringResource(R.string.update_failure_storage)
        }

        UpdateFailure.INSTALL_REJECTED -> {
            stringResource(R.string.update_failure_install_rejected)
        }

        UpdateFailure.INTERNAL -> {
            stringResource(R.string.update_failure_internal)
        }

        UpdateFailure.NOT_VERIFIED -> {
            stringResource(R.string.update_failure_not_verified, verification?.let { verificationText(it) }.orEmpty())
        }
    }

@Composable
private fun verificationText(failure: VerificationFailure): String =
    stringResource(
        when (failure) {
            VerificationFailure.CHECKSUM_MISMATCH -> R.string.update_verification_checksum
            VerificationFailure.NOT_AN_APK -> R.string.update_verification_not_apk
            VerificationFailure.WRONG_PACKAGE -> R.string.update_verification_wrong_package
            VerificationFailure.NOT_NEWER -> R.string.update_verification_not_newer
            VerificationFailure.SIGNATURE_MISMATCH -> R.string.update_verification_signature
        },
    )

/** Why the last Install did not go ahead, in plain words. */
@Composable
internal fun problemText(problem: InstallProblem): String =
    stringResource(
        when (problem) {
            InstallProblem.PERMISSION_NEEDED -> R.string.update_problem_permission
            InstallProblem.CANCELLED -> R.string.update_problem_cancelled
            InstallProblem.BLOCKED -> R.string.update_problem_blocked
            InstallProblem.STORAGE -> R.string.update_problem_storage
            InstallProblem.FAILED -> R.string.update_problem_failed
            InstallProblem.INTERRUPTED -> R.string.update_problem_interrupted
        },
    )

/**
 * Opens the system setting "Install unknown apps" for this app, where the user allows it to install the update.
 * Android shows it for one app when the package is in the intent's data.
 */
internal fun openUnknownSourcesSetting(context: Context) {
    val intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // A device without the screen: the explanation stays, and Install asks again.
    }
}
