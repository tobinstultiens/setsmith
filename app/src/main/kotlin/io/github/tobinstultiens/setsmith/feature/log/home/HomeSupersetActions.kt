package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.runtime.Composable
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.shared.SupersetCreateDialog
import io.github.tobinstultiens.setsmith.shared.SupersetDialogActions
import io.github.tobinstultiens.setsmith.shared.SupersetEditorDialog

/** What the superset dialogs of the home screen do (LOG-11); each goes to the ViewModel. */
data class HomeSupersetActions(
    val onCreateNameChange: (String) -> Unit = {},
    val onCreateColorChange: (Int) -> Unit = {},
    val onCreateConfirm: (name: String) -> Unit = {},
    val onCreateDismiss: () -> Unit = {},
    val onEdit: (supersetId: Long) -> Unit = {},
    val onEditorNameChange: (String) -> Unit = {},
    val onEditorColorChange: (Int) -> Unit = {},
    val onEditorJumpChange: (Boolean) -> Unit = {},
    val onEditorRestAfterRoundChange: (Boolean) -> Unit = {},
    val onEditorSave: (SupersetSettings) -> Unit = {},
    val onEditorRemove: (exerciseId: Long) -> Unit = {},
    val onEditorDissolve: () -> Unit = {},
    val onEditorDismiss: () -> Unit = {},
    val onCopyClick: () -> Unit = {},
    val onCopyPick: (CopySupersetEntryUi) -> Unit = {},
    val onCopyDismiss: () -> Unit = {},
    val onMessageShown: () -> Unit = {},
) {
    /** What the create dialog and the editor do. */
    val dialogs: SupersetDialogActions
        get() =
            SupersetDialogActions(
                onCreateNameChange = onCreateNameChange,
                onCreateColorChange = onCreateColorChange,
                onCreateConfirm = onCreateConfirm,
                onCreateDismiss = onCreateDismiss,
                onEditorNameChange = onEditorNameChange,
                onEditorColorChange = onEditorColorChange,
                onEditorJumpChange = onEditorJumpChange,
                onEditorRestAfterRoundChange = onEditorRestAfterRoundChange,
                onEditorSave = onEditorSave,
                onEditorRemove = onEditorRemove,
                onEditorDissolve = onEditorDissolve,
                onEditorDismiss = onEditorDismiss,
            )
}

/** The open superset dialogs, if any. */
@Composable
internal fun SupersetDialogs(
    state: HomeSupersetUi,
    actions: HomeSupersetActions,
) {
    state.create?.let { SupersetCreateDialog(it, actions.dialogs) }
    state.editor?.let { SupersetEditorDialog(it, actions.dialogs) }
    state.copyList?.let { CopySupersetDialog(it, actions) }
}
