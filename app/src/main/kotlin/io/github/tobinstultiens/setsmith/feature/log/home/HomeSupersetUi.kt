package io.github.tobinstultiens.setsmith.feature.log.home

import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.shared.SupersetLabel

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

/**
 * The dialog that groups the selected exercises. [name] is what was typed, or null while the user has not changed the
 * offered name: the screen then shows the default name, the lowest "Superset N" none of [usedNames] (the day's
 * supersets) has (`SupersetRules.defaultName`). [color] is the chosen colour of [colors] (the category palette).
 */
data class SupersetCreateUi(
    val name: String?,
    val usedNames: List<String>,
    val color: Int,
    val colors: List<Int>,
)

/**
 * The editor of [superset]: its [name], [color], [jumpBetweenExercises] and [restAfterFullRound] (TLS-01) as edited
 * (stored by "Save"), and its members by name (each can be removed at once).
 */
data class SupersetEditorUi(
    val superset: SupersetLabel,
    val name: String,
    val color: Int,
    val jumpBetweenExercises: Boolean,
    val members: List<SupersetMemberUi>,
    val colors: List<Int>,
    val restAfterFullRound: Boolean = false,
) {
    val canSave: Boolean get() = name.isNotBlank()

    /** What "Save" stores. */
    val settings: SupersetSettings get() = SupersetSettings(name, color, jumpBetweenExercises, restAfterFullRound)
}

/** A member of a superset in the editor. */
data class SupersetMemberUi(
    val exerciseId: Long,
    val name: String,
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
