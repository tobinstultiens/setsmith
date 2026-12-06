package io.github.tobinstultiens.setsmith.core.domain.model

import java.time.LocalDate

/**
 * One logged set. Values are in canonical units: kilograms, metres and seconds.
 * Values that the exercise's [ExerciseType] does not record are zero.
 *
 * @property id database id; 0 for a set that has not been stored yet.
 * @property order position of the set among the sets of the same exercise on the same date, starting at 1.
 * @property distanceUnit the unit the distance was entered in, used to show it again.
 * @property comment the set's comment; empty when it has none (never blank text, see `CommentText`).
 * @property setType [SetType.NORMAL], or [SetType.DROP] for a drop set (EFF-01).
 * @property parentSetId for a drop, the set it follows (never a drop, always of the same exercise and date); null for
 *   any other set. A set with its drops is a chain (`DropChains`).
 * @property exercisePosition the place of the set's exercise in the order of the exercises of its date (LOG-07),
 *   the same for every set of that exercise on that date; lower comes first. It is kept by the repository
 *   (`WorkoutOrder`): adding a set ignores it, and only the writes that rearrange a day change it.
 * @property effort how hard the set was (EFF-01), or null; it takes part in no calculation, and a copy loses it.
 * @property plan what a routine planned for the set (its rep range and target effort), copied when the routine day was
 *   logged (EFF-01); [SetPlan.None] for a set that did not come from a routine. A copy keeps it.
 * @property dropPercent for a drop made with a percentage of its set's weight (the Drop pop-up, or a drop a routine
 *   planned), that percentage; null for a drop whose weight was typed and for every other set.
 * @property isPlanned a planned set (EFF-01, EFF-06): written by a routine, not done yet. It exists only in its day's
 *   workout and counts nowhere (`PlannedSets`); false for a done set, which every set was before planned sets existed.
 */
data class WorkoutSet(
    val id: Long = 0,
    val exerciseId: Long,
    val date: LocalDate,
    val order: Int = 0,
    val weightKg: Double = 0.0,
    val reps: Int = 0,
    val distanceMetres: Double = 0.0,
    val durationSeconds: Long = 0,
    val distanceUnit: DistanceUnit = DistanceUnit.METRES,
    val comment: String = "",
    val isCompleted: Boolean = false,
    val isPersonalRecord: Boolean = false,
    val setType: SetType = SetType.NORMAL,
    val parentSetId: Long? = null,
    val exercisePosition: Int = 0,
    val effort: Effort? = null,
    val plan: SetPlan = SetPlan.None,
    val dropPercent: Int? = null,
    val isPlanned: Boolean = false,
) {
    /** Whether this is a drop set ([SetType.DROP]). */
    val isDrop: Boolean get() = setType == SetType.DROP
}
