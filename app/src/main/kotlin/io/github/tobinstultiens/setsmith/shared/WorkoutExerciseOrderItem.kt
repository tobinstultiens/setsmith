package io.github.tobinstultiens.setsmith.shared

import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress

/**
 * One exercise of a day's workout in [WorkoutExerciseOrderList]. [progress] is shown when not null; [isCurrent] marks
 * the exercise open on the training screen. An exercise that cannot be moved ([canMove] false: the open exercise
 * before its first set, which is not yet part of the day's order) is listed last, without a handle. [superset] is the
 * superset the exercise is in (LOG-11), or null; members of one superset come next to each other.
 */
data class WorkoutExerciseOrderItem(
    val exerciseId: Long,
    val name: String,
    val progress: CompletionProgress? = null,
    val isCurrent: Boolean = false,
    val canMove: Boolean = true,
    val superset: SupersetLabel? = null,
)
