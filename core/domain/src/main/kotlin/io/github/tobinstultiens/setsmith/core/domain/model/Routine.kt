package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * A training plan (RTN-01): named days in a set order, each with an ordered list of exercises.
 *
 * @property id database id; 0 for a routine that has not been stored yet.
 * @property name unique among all routines ignoring case (see `RoutineRules`), stored trimmed.
 * @property notes free text about the routine; empty when it has none.
 */
data class Routine(
    val id: Long = 0,
    val name: String,
    val notes: String = "",
)

/** A routine as the routine list shows it: the routine and how many days it has. */
data class RoutineSummary(
    val routine: Routine,
    val dayCount: Int,
)

/**
 * One day of a routine.
 *
 * @property name stored trimmed and never empty; two days of a routine may have the same name (two "Rest" days).
 * @property position place among the days of the routine; days are listed by position, then id.
 */
data class RoutineDay(
    val id: Long = 0,
    val routineId: Long,
    val name: String,
    val position: Int = 0,
)

/** A day as the routine screen shows it: the day and how many exercises it has. */
data class RoutineDaySummary(
    val day: RoutineDay,
    val exerciseCount: Int,
)

/**
 * One exercise in a routine day. The same exercise may appear more than once in a day and in several days, so a
 * routine exercise has its own [id].
 *
 * @property position place among the exercises of the day; they are listed by position, then id.
 */
data class RoutineExercise(
    val id: Long = 0,
    val dayId: Long,
    val exerciseId: Long,
    val position: Int = 0,
)

/**
 * What deleting a routine removes along with the routine itself: its days and the exercises in them (the
 * exercises stay in the database; only their places in the routine go). Counted in one read.
 */
data class RoutineContents(
    val dayCount: Int,
    val exerciseCount: Int,
)

/** The outcome of deleting a routine whose contents the user confirmed. */
sealed interface RoutineDeletion {
    /** The routine and its days were deleted; exactly [removed] was removed. */
    data class Deleted(
        val removed: RoutineContents,
    ) : RoutineDeletion

    /** Nothing was deleted because the routine no longer holds what the user confirmed; [current] is what it holds. */
    data class Changed(
        val current: RoutineContents,
    ) : RoutineDeletion

    /** Nothing was deleted because the routine does not exist (any more). */
    data object NotFound : RoutineDeletion
}

/** The outcome of deleting a routine day whose number of exercises the user confirmed. */
sealed interface RoutineDayDeletion {
    /** The day was deleted with exactly [exerciseCount] exercises. */
    data class Deleted(
        val exerciseCount: Int,
    ) : RoutineDayDeletion

    /** Nothing was deleted because the day no longer has the confirmed number; [exerciseCount] is what it has. */
    data class Changed(
        val exerciseCount: Int,
    ) : RoutineDayDeletion

    /** Nothing was deleted because the day does not exist (any more). */
    data object NotFound : RoutineDayDeletion
}
