package io.github.tobinstultiens.setsmith.feature.log.move

import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTicks
import io.github.tobinstultiens.setsmith.navigation.MoveRequest
import io.github.tobinstultiens.setsmith.shared.TickExerciseUi
import java.time.LocalDate

/**
 * The review of "Move workout" (GAP-02): the exercises and sets of [date] with their ticks, all ticked at first.
 * [isLoading] is true until the day was read. [request] is the move to hand back once a date was chosen, until it was
 * handed over. [showEffort] is whether a set shows its effort marker ("Track effort", EFF-02).
 */
data class MoveWorkoutUiState(
    val date: LocalDate,
    val isLoading: Boolean = true,
    val exercises: List<TickExerciseUi> = emptyList(),
    val ticks: WorkoutTicks = WorkoutTicks(emptyList()),
    val request: MoveRequest? = null,
    val showEffort: Boolean = true,
) {
    /** A date can be chosen only with something ticked. */
    val canChooseDate: Boolean get() = !isLoading && ticks.hasTicked

    /** Every set is ticked, so the workout comment and time move too (`WorkoutMove.plan`). */
    val isWholeWorkout: Boolean get() = ticks.isAllTicked

    /** The day has no sets (any more); there is nothing to move. */
    val isDayEmpty: Boolean get() = !isLoading && exercises.isEmpty()
}

/** What the move review does: back and choosing a date go to the route, ticking to the ViewModel. */
data class MoveWorkoutActions(
    val onBack: () -> Unit = {},
    val onSetTickChange: (setId: Long, ticked: Boolean) -> Unit = { _, _ -> },
    val onExerciseTickToggle: (exerciseId: Long) -> Unit = {},
    val onChooseDateClick: () -> Unit = {},
)
