package io.github.tobinstultiens.setsmith.feature.log.home

import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.shared.SupersetCreateUi
import io.github.tobinstultiens.setsmith.shared.SupersetEditorUi

/**
 * The superset dialogs of the home screen (LOG-11): the one that creates a superset from the selection, the editor of
 * one superset, the list of "Copy superset", and the message of the last superset change, each null when not shown.
 */
data class HomeSupersetUi(
    val create: SupersetCreateUi? = null,
    val editor: SupersetEditorUi? = null,
    val copyList: CopySupersetListUi? = null,
    val message: SupersetMessage? = null,
)

/** The list of "Copy superset": the supersets of the latest workouts before the selected day, newest first. */
data class CopySupersetListUi(
    val entries: List<CopySupersetEntryUi>,
)

/** One superset to copy, with the names of its exercises in its order. */
data class CopySupersetEntryUi(
    val superset: Superset,
    val exerciseNames: List<String>,
)

/** What the last superset change says. */
sealed interface SupersetMessage {
    /** "Copy superset" added [setCount] sets. */
    data class Copied(
        val setCount: Int,
    ) : SupersetMessage

    /** The chosen superset changed since it was listed: nothing was copied. */
    data object CopyChanged : SupersetMessage

    /** Nothing could be copied. */
    data object NothingToCopy : SupersetMessage

    /** The day changed meanwhile, so the change was not made. */
    data object Refused : SupersetMessage
}
