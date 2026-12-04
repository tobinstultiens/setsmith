package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * A superset of a routine day (RTN-03): two or more exercises of the day grouped under a [name] and a [color], with
 * the rest timer's option of a workout superset ([restAfterFullRound]). Logging the day recreates it in the workout
 * (`RoutineSupersetRules.forLog`). Its members are routine exercises, not exercises, because the same exercise may be
 * in a day twice. A routine exercise is in at most one superset; moving it to another day takes it out, and a
 * superset left with fewer than `SupersetRules.MIN_EXERCISES` members dissolves itself.
 *
 * @property color an ARGB colour from the category palette (`SupersetRules.isAllowedColor`).
 * @property routineExerciseIds its members in the day's order; they are next to each other in it (`SupersetOrder`).
 */
data class RoutineSuperset(
    val id: Long,
    val dayId: Long,
    val name: String,
    val color: Int,
    val routineExerciseIds: List<Long>,
    val restAfterFullRound: Boolean = false,
) {
    /**
     * What the user chose for it, as a workout superset's settings. A routine superset has no jump option of its own:
     * the one it gets when logged is the workout default.
     */
    val settings: SupersetSettings get() = SupersetSettings(name, color, restAfterFullRound = restAfterFullRound)
}

/**
 * A superset of a logged workout as "Add from workout" recreates it in a routine day (RTN-03): its [settings], and
 * its members as positions in the list of exercises added ([exerciseIndexes], in the day's order).
 */
data class PlannedSuperset(
    val settings: SupersetSettings,
    val exerciseIndexes: List<Int>,
)
