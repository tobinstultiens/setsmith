package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * What is stored of one day of a routine: the day, its exercises, how many predefined sets each routine exercise has
 * ([setCounts], by the routine exercise's id), its supersets, and the predefined sets themselves ([sets], by the
 * routine exercise's id, each in order), whose plan the day view summarises (EFF-04).
 */
data class DayContents(
    val day: RoutineDay,
    val exercises: List<RoutineExercise>,
    val setCounts: Map<Long, Int>,
    val supersets: List<RoutineSuperset>,
    val sets: Map<Long, List<PredefinedSet>> = emptyMap(),
)
