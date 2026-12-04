package io.github.tobinstultiens.setsmith.feature.data

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tobinstultiens.setsmith.R

/** MIME type of a backup file: it has no registered type of its own. */
private const val BACKUP_MIME_TYPE = "application/octet-stream"

/**
 * Entry point of backup and restore: obtains the ViewModel and connects it to the system file and folder pickers
 * (Storage Access Framework, no storage permission), the share sheet, the notification permission and the app
 * restart.
 * [restartApp] is replaced in tests.
 */
@Composable
fun BackupRoute(
    onBack: () -> Unit,
    onExportClick: () -> Unit = {},
    viewModel: BackupViewModel = hiltViewModel(),
    restartApp: (Context) -> Unit = AppRestarter::restart,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.backup_share_title)

    val saveLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)) { uri ->
            viewModel.onBackupDestinationChosen(uri?.toString())
        }
    // Any type: a backup may be labelled differently by the app that stored it; the content is checked instead.
    val openLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            viewModel.onRestoreFileChosen(uri?.toString())
        }
    // The answer does not matter: without the permission, problems with the folder are shown on this screen only.
    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val folderLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            viewModel.onFolderChosen(uri?.toString())
            // The moment automatic backup starts is when being told about a lost folder starts to matter.
            if (uri != null && needsNotificationPermission(context)) {
                ignoringMissingActivity {
                    notificationPermissionLauncher.launch(
                        Manifest.permission.POST_NOTIFICATIONS,
                    )
                }
            }
        }

    LaunchedEffect(state.saveRequest) {
        state.saveRequest?.let { fileName ->
            viewModel.onSaveRequestShown()
            ignoringMissingActivity { saveLauncher.launch(fileName) }
        }
    }
    LaunchedEffect(state.shareRequest) {
        state.shareRequest?.let { uri ->
            viewModel.onShareRequestShown()
            ignoringMissingActivity { context.startActivity(shareIntent(uri, shareTitle)) }
        }
    }
    LaunchedEffect(state.restartRequired) {
        if (state.restartRequired) restartApp(context)
    }
    // Leaving while a restore is committed would leave the old data on screen until the next start.
    BackHandler(enabled = state.work == BackupWork.RESTORING || state.restartRequired) {}

    BackupScreen(
        state = state,
        onBack = onBack,
        onBackUpClick = viewModel::onBackUpClick,
        onShareClick = viewModel::onShareClick,
        onRestoreClick = { ignoringMissingActivity { openLauncher.launch(arrayOf("*/*")) } },
        onRestoreConfirm = viewModel::onRestoreConfirmed,
        onRestoreDismiss = viewModel::onRestoreDismissed,
        onChooseFolderClick = { ignoringMissingActivity { folderLauncher.launch(null) } },
        onBackUpNowClick = viewModel::onBackUpNowClick,
        onTurnOffAutomaticClick = viewModel::onTurnOffAutomaticClick,
        onExportClick = onExportClick,
    )
}

private fun needsNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED

/** A device without a document picker or share target does nothing instead of crashing. */
private inline fun ignoringMissingActivity(block: () -> Unit) {
    try {
        block()
    } catch (_: ActivityNotFoundException) {
        // Nothing to open; the screen stays as it is.
    }
}

private fun shareIntent(
    uri: String,
    title: String,
): Intent {
    val send =
        Intent(Intent.ACTION_SEND)
            .setType(BACKUP_MIME_TYPE)
            .putExtra(Intent.EXTRA_STREAM, uri.toUri())
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(title, uri.toUri())
    return Intent.createChooser(send, title)
}
