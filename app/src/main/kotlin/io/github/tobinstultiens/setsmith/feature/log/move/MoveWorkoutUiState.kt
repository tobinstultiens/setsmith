package io.github.tobinstultiens.setsmith.feature.log.move

import io.github.tobinstultiens.setsmith.core.domain.calc.DayExtras
import io.github.tobinstultiens.setsmith.core.domain.calc.MoveReview
import io.github.tobinstultiens.setsmith.core.domain.calc.MoveReviewNote
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTicks
import io.github.tobinstultiens.setsmith.navigation.MoveRequest
import io.github.tobinstultiens.setsmith.shared.TickExerciseUi
import java.time.LocalDate

/**
 * The review of "Move workout" (GAP-02): the exercises and sets of [date] with their ticks, all ticked at first.
 * [isLoading] is true until the day was read. [request] is the move to hand back once a date was chosen, until it was
 * handed over. [showEffort] is whether a set shows its effort marker ("Track effort", EFF-02). [extras] is what the
 * day has besides its sets, the workout comment and time, which [note] names.
 */
data class MoveWorkoutUiState(
    val date: LocalDate,
    val isLoading: Boolean = true,
    val exercises: List<TickExerciseUi> = emptyList(),
    val ticks: WorkoutTicks = WorkoutTicks(emptyList()),
    val request: MoveRequest? = null,
    val showEffort: Boolean = true,
    val extras: DayExtras = DayExtras.NEITHER,
) {
    /** A date can be chosen only with something ticked. */
    val canChooseDate: Boolean get() = !isLoading && ticks.hasTicked

    /** The line under the hint about the workout comment and time, or null for none (`MoveReview.note`). */
    val note: MoveReviewNote? get() = MoveReview.note(ticks.isAllTicked, extras)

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
