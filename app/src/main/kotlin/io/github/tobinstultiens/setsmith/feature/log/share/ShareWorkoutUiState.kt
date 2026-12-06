package io.github.tobinstultiens.setsmith.feature.log.share

import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutShare
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTicks
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import io.github.tobinstultiens.setsmith.shared.TickExerciseUi
import java.time.LocalDate

/**
 * The share review (GAP-01): the day's exercises and sets of [date] with their ticks, all ticked at first, and the two
 * remembered [options]. [isLoading] is true until the day was read. [request] is the workout to hand to the share
 * sheet, until it was handed over. [showEffort] is whether a set shows its effort marker ("Track effort", EFF-02).
 */
data class ShareWorkoutUiState(
    val date: LocalDate,
    val isLoading: Boolean = true,
    val exercises: List<TickExerciseUi> = emptyList(),
    val ticks: WorkoutTicks = WorkoutTicks(emptyList()),
    val options: WorkoutShareOptions = WorkoutShareOptions.Default,
    val request: WorkoutShare? = null,
    val showEffort: Boolean = true,
) {
    /** How many sets are ticked to be shared, a set with its drops once (EFF-01). */
    val tickedCount: Int get() = ticks.tickedCount

    /** Sharing is possible only with something ticked. */
    val canShare: Boolean get() = !isLoading && ticks.hasTickedDone

    /** The day has no sets (any more); there is nothing to share. */
    val isDayEmpty: Boolean get() = !isLoading && exercises.isEmpty()
}

/** What the share review does: everything but back goes to the ViewModel. */
data class ShareWorkoutActions(
    val onBack: () -> Unit = {},
    val onSetTickChange: (setId: Long, ticked: Boolean) -> Unit = { _, _ -> },
    val onExerciseTickToggle: (exerciseId: Long) -> Unit = {},
    val onOptionsChange: (WorkoutShareOptions) -> Unit = {},
    val onShareClick: () -> Unit = {},
)
