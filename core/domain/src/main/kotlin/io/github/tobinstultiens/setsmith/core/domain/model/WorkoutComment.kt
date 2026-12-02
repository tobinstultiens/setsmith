package io.github.tobinstultiens.setsmith.core.domain.model

import java.time.LocalDate

/** The comment on a whole day's workout ("short on time"). There is at most one per date. */
data class WorkoutComment(
    val date: LocalDate,
    val text: String,
)
