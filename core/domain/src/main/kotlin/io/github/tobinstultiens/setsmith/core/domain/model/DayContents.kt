package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * What is stored of one day of a routine: the day, its exercises, how many predefined sets each routine exercise has
 * ([setCounts], by the routine exercise's id) and its supersets.
 */
data class DayContents(
    val day: RoutineDay,
    val exercises: List<RoutineExercise>,
    val setCounts: Map<Long, Int>,
    val supersets: List<RoutineSuperset>,
)
