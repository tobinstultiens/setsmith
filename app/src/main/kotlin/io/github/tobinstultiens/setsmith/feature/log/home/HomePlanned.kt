package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.PlannedSets
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.RemovePlannedSetsUseCase
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * "Remove planned sets" of the home screen's menu (EFF-06): the question names how many planned sets the day has (a
 * set with its planned drops once, [PlannedSets.plannedCount]); confirmed, every planned set of the day is deleted and
 * nothing else ([RemovePlannedSetsUseCase]). The open question is kept in [savedState], so it survives rotation and the
 * app being killed; it belongs to the day it was asked on.
 */
internal class HomePlanned(
    private val savedState: SavedStateHandle,
    private val workouts: WorkoutRepository,
    private val remove: RemovePlannedSetsUseCase,
    private val host: HomeTransferHost,
) {
    /** The number the open question names, or null while it is closed. */
    val question: StateFlow<Int?> = savedState.getStateFlow(KEY_QUESTION, null)

    /** "Remove planned sets": asks, naming the number, when the selected day has any. */
    fun onRemoveClick() {
        val date = host.selection()
        host.launch {
            val count = PlannedSets.plannedCount(workouts.observeSetsOn(date).first())
            savedState[KEY_QUESTION] = count.takeIf { it > 0 }
        }
    }

    /** The question was confirmed: deletes the selected day's planned sets. */
    fun onRemoveConfirm() {
        val date = host.selection()
        close()
        host.launch { remove(date) }
    }

    /** The question was dismissed (or the day changed): nothing is removed. */
    fun close() {
        savedState[KEY_QUESTION] = null
    }

    private companion object {
        const val KEY_QUESTION = "remove_planned_question"
    }
}

/** What the home screen's "Remove planned sets" does: open the question, confirm it, dismiss it (EFF-06). */
data class HomePlannedActions(
    val onRemoveClick: () -> Unit = {},
    val onRemoveConfirm: () -> Unit = {},
    val onRemoveDismiss: () -> Unit = {},
)

/** The question of "Remove planned sets": it names the [count] of planned sets the day has; Remove deletes them. */
@Composable
internal fun RemovePlannedDialog(
    count: Int,
    actions: HomePlannedActions,
) {
    ConfirmationDialog(
        title = stringResource(R.string.remove_planned_title),
        message = pluralStringResource(R.plurals.remove_planned_message, count, count),
        confirmLabel = stringResource(R.string.remove_planned_confirm),
        dismissLabel = stringResource(R.string.action_cancel),
        onConfirm = actions.onRemoveConfirm,
        onDismiss = actions.onRemoveDismiss,
    )
}
