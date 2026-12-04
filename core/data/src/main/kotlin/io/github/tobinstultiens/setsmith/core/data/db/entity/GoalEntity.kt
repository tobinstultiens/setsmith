package io.github.tobinstultiens.setsmith.core.data.db.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import java.time.LocalDate

/**
 * An exercise goal (PRG-07, schema version 13): reach at least [target] in the goal type [goalType] (a code of
 * `GoalTypeCodes`) with the sets of the exercise between [startDate] and [endDate], both inclusive and either open.
 * The target is stored in kilograms, reps, metres or seconds by the goal type; the current value is computed, never
 * stored. Deleting the exercise deletes its goals through the foreign key; deleting workout history leaves them.
 */
@Entity(
    tableName = "goal",
    foreignKeys = [
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exercise_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("exercise_id")],
)
internal data class GoalEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "exercise_id")
    val exerciseId: Long,
    @ColumnInfo(name = "goal_type")
    val goalType: String,
    @ColumnInfo(name = "target")
    val target: Double,
    @ColumnInfo(name = "start_date")
    val startDate: LocalDate?,
    @ColumnInfo(name = "end_date")
    val endDate: LocalDate?,
    /** Place in the goal list; goals are listed by position, then id. */
    @ColumnInfo(name = "position")
    val position: Int,
)
