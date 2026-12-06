package io.github.tobinstultiens.setsmith.core.data.db.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/** A routine (RTN-01, added in version 5). Its name is unique ignoring case; the DAO checks that when it writes. */
@Entity(tableName = "routine")
internal data class RoutineEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    /** Free text; empty when the routine has none. */
    @ColumnInfo(name = "notes", defaultValue = "")
    val notes: String = "",
)

/** One day of a routine, in the routine's order (version 5). Deleting the routine deletes its days. */
@Entity(
    tableName = "routine_day",
    foreignKeys = [
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routine_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("routine_id", "position")],
)
internal data class RoutineDayEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "routine_id")
    val routineId: Long,
    @ColumnInfo(name = "name")
    val name: String,
    /** Place among the days of the routine; days are listed by position, then id. */
    @ColumnInfo(name = "position")
    val position: Int,
)

/**
 * One exercise in a routine day, in the day's order (version 5). The same exercise may be in a day more than once
 * and in several days. Deleting the day or the exercise deletes the row; the exercise itself is never deleted from
 * here. Its predefined sets (RTN-02) are rows of [PredefinedSetEntity]; supersets come with RTN-03.
 */
@Entity(
    tableName = "routine_exercise",
    foreignKeys = [
        ForeignKey(
            entity = RoutineDayEntity::class,
            parentColumns = ["id"],
            childColumns = ["routine_day_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exercise_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("routine_day_id", "position"), Index("exercise_id")],
)
internal data class RoutineExerciseEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "routine_day_id")
    val dayId: Long,
    @ColumnInfo(name = "exercise_id")
    val exerciseId: Long,
    /** Place among the exercises of the day; they are listed by position, then id. */
    @ColumnInfo(name = "position")
    val position: Int,
)

/**
 * One predefined set of a routine exercise (RTN-02, added in version 11), in the routine exercise's order. Each value
 * column is NULL when the field is blank ("use what I did last time") and otherwise holds the fixed value in the
 * units of `workout_set`: kilograms, metres (with the unit it was entered in, NULL with the distance) and seconds.
 * Only the columns of the exercise's type are ever set. Deleting the routine exercise (and so its day, its routine or
 * the exercise) deletes the row.
 *
 * Added in version 16 (EFF-01), its plan besides the values: [repsMax] (the "to" of a rep range whose "from" is
 * [reps]; NULL for no range), the target [effort] (6 to 10 or NULL) and the planned [drops] (percentages largest first,
 * as text such as `70,50,30`; NULL for none). Stored values the rules do not accept read as nothing planned.
 */
@Entity(
    tableName = "predefined_set",
    foreignKeys = [
        ForeignKey(
            entity = RoutineExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["routine_exercise_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("routine_exercise_id", "position")],
)
internal data class PredefinedSetEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "routine_exercise_id")
    val routineExerciseId: Long,
    /** Place among the sets of the routine exercise; they are listed by position, then id. */
    @ColumnInfo(name = "position")
    val position: Int,
    @ColumnInfo(name = "weight_kg")
    val weightKg: Double?,
    @ColumnInfo(name = "reps")
    val reps: Int?,
    @ColumnInfo(name = "distance_m")
    val distanceMetres: Double?,
    @ColumnInfo(name = "distance_unit")
    val distanceUnit: String?,
    @ColumnInfo(name = "duration_s")
    val durationSeconds: Long?,
    @ColumnInfo(name = "reps_max")
    val repsMax: Int? = null,
    @ColumnInfo(name = "effort")
    val effort: Int? = null,
    @ColumnInfo(name = "drops")
    val drops: String? = null,
)

/**
 * A superset of a routine day (RTN-03, added in version 12): its name, colour (ARGB) and whether the rest timer
 * starts only after a full round, as for a workout's superset ([SupersetEntity]). A routine superset has no "jump"
 * option: logging it makes a workout superset that jumps. Its exercises are [RoutineSupersetExerciseEntity] rows.
 * Deleting the day (and so its routine) deletes it.
 */
@Entity(
    tableName = "routine_superset",
    foreignKeys = [
        ForeignKey(
            entity = RoutineDayEntity::class,
            parentColumns = ["id"],
            childColumns = ["routine_day_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("routine_day_id")],
)
internal data class RoutineSupersetEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "routine_day_id")
    val dayId: Long,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "color")
    val color: Int,
    @ColumnInfo(name = "rest_after_full_round", defaultValue = "0")
    val restAfterFullRound: Boolean = false,
)

/**
 * One exercise of a routine superset (RTN-03, added in version 12): the routine exercise [routineExerciseId], a member
 * of at most one superset (the primary key). Dissolving (deleting) the superset and deleting the routine exercise
 * delete the row (CASCADE). A routine exercise moved to another day leaves its superset, and a superset left with
 * fewer than two members is removed, by the database's triggers (`Migration11To12`), whatever write caused it.
 */
@Entity(
    tableName = "routine_superset_exercise",
    foreignKeys = [
        ForeignKey(
            entity = RoutineSupersetEntity::class,
            parentColumns = ["id"],
            childColumns = ["superset_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = RoutineExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["routine_exercise_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("superset_id")],
)
internal data class RoutineSupersetExerciseEntity(
    @PrimaryKey
    @ColumnInfo(name = "routine_exercise_id")
    val routineExerciseId: Long,
    @ColumnInfo(name = "superset_id")
    val supersetId: Long,
)
