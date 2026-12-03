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
 * @property setType reserved for set types (EXT-01); always [SetType.NORMAL] for now.
 * @property parentSetId reserved for drop sets (EXT-02): the set this one belongs to, or null.
 * @property exercisePosition the place of the set's exercise in the order of the exercises of its date (LOG-07),
 *   the same for every set of that exercise on that date; lower comes first. It is kept by the repository
 *   (`WorkoutOrder`): adding a set ignores it, and only the writes that rearrange a day change it.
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
)
