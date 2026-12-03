package io.github.tobinstultiens.setsmith.core.domain.model

import java.time.LocalDate

/**
 * How much an exercise has been used, for the picker's optional usage line (EXR-03): [workoutCount] days with at
 * least one set of it and [lastDate], the latest of them. An exercise that was never logged has no usage at all.
 */
data class ExerciseUsage(
    val workoutCount: Int,
    val lastDate: LocalDate,
)
