package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.component.OneLineTopBar
import io.github.tobinstultiens.setsmith.core.ui.component.TopBarAction
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

/** The test tag of the whole bar, for tests of its height and parts. */
internal const val EXERCISE_TOP_BAR_TAG = "exerciseTopBar"

/**
 * What the trophy of the exercise bar opens: the exercise's progress screen, on its Records tab, or, for a type that
 * has none (everything but weight and reps), on its Statistics tab; [hasRecords] says which, for the trophy's name.
 */
internal data class ProgressAction(
    val hasRecords: Boolean,
    val onClick: () -> Unit,
)

/** The calculators of the bar's overflow menu; an entry that is null does not apply to the exercise's type. */
internal data class CalculatorActions(
    val onOneRepMaxClick: (() -> Unit)? = null,
    val onSetCalculatorClick: (() -> Unit)? = null,
    val onPlateCalculatorClick: (() -> Unit)? = null,
) {
    val isEmpty: Boolean
        get() = onOneRepMaxClick == null && onSetCalculatorClick == null && onPlateCalculatorClick == null
}

/**
 * The top bar of an exercise (UI-03), one 56 dp line: back; the exercise name with a caret, which is one button that
 * opens the day's exercises when [onTitleClick] is given (TalkBack: "Bench Press, show today's exercises"), and a plain
 * title when it is not; the rest timer ([restTimer], not on the overview), the trophy ([progress], not while the
 * exercise is loading), the notes; and the calculator button with the menu of the [calculators] that apply, left out when none does.
 */
@Composable
internal fun ExerciseTopBar(
    title: String,
    onBackClick: () -> Unit,
    notes: TopBarAction,
    progress: ProgressAction?,
    modifier: Modifier = Modifier,
    onTitleClick: (() -> Unit)? = null,
    restTimer: TopBarAction? = null,
    calculators: CalculatorActions = CalculatorActions(),
) {
    val trophyDescription =
        stringResource(
            if (progress?.hasRecords == false) R.string.training_menu_statistics else R.string.training_menu_records,
        )
    OneLineTopBar(
        title = title,
        modifier = modifier.testTag(EXERCISE_TOP_BAR_TAG),
        navigationIcon = {
            IconButton(onClick = onBackClick) {
                Icon(SetsmithIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        },
        onTitleClick = onTitleClick,
        titleClickLabel = onTitleClick?.let { stringResource(R.string.training_title_show_exercises) },
        actions =
            listOfNotNull(
                restTimer,
                progress?.let { TopBarAction(SetsmithIcons.Trophy, trophyDescription, onClick = it.onClick) },
                notes,
            ),
        overflow = if (calculators.isEmpty) null else ({ CalculatorsMenu(calculators) }),
    )
}

/** The notes action (EXR-03): a filled sheet in the accent colour, announced as having notes, when there are some. */
@Composable
internal fun notesBarAction(
    hasNotesOrLink: Boolean,
    onClick: () -> Unit,
): TopBarAction =
    if (hasNotesOrLink) {
        TopBarAction(
            SetsmithIcons.NotesFilled,
            stringResource(R.string.training_notes_show_filled),
            tint = MaterialTheme.colorScheme.primary,
            onClick = onClick,
        )
    } else {
        TopBarAction(SetsmithIcons.Notes, stringResource(R.string.training_notes_show), onClick = onClick)
    }

/**
 * The menu of the exercise bar: the 1RM, set and plate calculators (TLS-02, TLS-03) that apply. It holds nothing
 * else, so its button is a calculator, named "Calculators"; with other entries it would be the three dots, "More
 * options".
 */
@Composable
private fun CalculatorsMenu(calculators: CalculatorActions) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(SetsmithIcons.Calculator, contentDescription = stringResource(R.string.training_calculators))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            val items =
                listOf(
                    R.string.tools_menu_one_rep_max to calculators.onOneRepMaxClick,
                    R.string.tools_menu_set_calculator to calculators.onSetCalculatorClick,
                    R.string.tools_menu_plate_calculator to calculators.onPlateCalculatorClick,
                )
            for ((label, onClick) in items) {
                if (onClick == null) continue
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    onClick = {
                        expanded = false
                        onClick()
                    },
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun ExerciseTopBarPreview() {
    SetsmithTheme {
        ExerciseTopBar(
            title = "Barbell Bench Press with a very long name that does not fit",
            onBackClick = {},
            notes = notesBarAction(hasNotesOrLink = true) {},
            progress = ProgressAction(hasRecords = true) {},
            onTitleClick = {},
            restTimer = TopBarAction(SetsmithIcons.Hourglass, "Rest timer, 1:05 left", text = "1:05") {},
            calculators = CalculatorActions({}, {}, {}),
        )
    }
}
