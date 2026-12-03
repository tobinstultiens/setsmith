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
 * here. The columns for predefined sets and supersets come with RTN-02 and RTN-03.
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
