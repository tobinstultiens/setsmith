package io.github.tobinstultiens.setsmith.feature.data.export

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.export.ExportKind

/**
 * Entry point of the CSV export: obtains the ViewModel and connects it to the system file picker (Storage Access
 * Framework, no storage permission) and the share sheet.
 */
@Composable
fun ExportRoute(
    onBack: () -> Unit,
    viewModel: ExportViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.export_share_title)

    val saveLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportKind.MIME_TYPE)) { uri ->
            viewModel.onDestinationChosen(uri?.toString())
        }

    LaunchedEffect(state.saveRequest) {
        state.saveRequest?.let { request ->
            viewModel.onSaveRequestShown()
            ignoringMissingActivity { saveLauncher.launch(request.fileName) }
        }
    }
    LaunchedEffect(state.shareRequest) {
        state.shareRequest?.let { uri ->
            viewModel.onShareRequestShown()
            ignoringMissingActivity { context.startActivity(shareIntent(uri, shareTitle)) }
        }
    }

    ExportScreen(
        state = state,
        onBack = onBack,
        onStartChanged = viewModel::onStartChanged,
        onEndChanged = viewModel::onEndChanged,
        onSaveClick = viewModel::onSaveClick,
        onShareClick = viewModel::onShareClick,
    )
}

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
            .setType(ExportKind.MIME_TYPE)
            .putExtra(Intent.EXTRA_STREAM, uri.toUri())
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(title, uri.toUri())
    return Intent.createChooser(send, title)
}
