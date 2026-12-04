package io.github.tobinstultiens.setsmith.core.data.db.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import java.time.LocalDate

/**
 * A superset of one day's workout (LOG-11, added in version 8): its name, colour (ARGB) and whether saving a set
 * jumps to the next member; since version 10 also whether the rest timer (TLS-01) starts automatically only after a
 * full round ([restAfterFullRound], off by default). Its exercises are [SupersetExerciseEntity] rows. The unique index
 * on (`id`, `date`) is what the members' foreign key refers to, so a member always has its superset's date.
 */
@Entity(
    tableName = "superset",
    indices = [
        Index("date"),
        Index(value = ["id", "date"], unique = true),
    ],
)
internal data class SupersetEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "date")
    val date: LocalDate,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "color")
    val color: Int,
    @ColumnInfo(name = "jump_between_exercises", defaultValue = "1")
    val jumpBetweenExercises: Boolean,
    // Last, as `Migration9To10` appends it: a new installation and an upgraded one get the same table.
    @ColumnInfo(name = "rest_after_full_round", defaultValue = "0")
    val restAfterFullRound: Boolean = false,
)

/**
 * One exercise of a superset (LOG-11): the exercise [exerciseId] with all its sets of [date]. The row names the
 * exercise, not its sets, so a set logged later for the exercise on that day belongs to the superset as well.
 *
 * - The primary key (`date`, `exercise_id`) makes an exercise a member of at most one superset per day.
 * - The foreign key (`superset_id`, `date`) to the superset's (`id`, `date`) makes the member's day its superset's:
 *   dissolving (deleting) the superset deletes its members (CASCADE), and moving the superset to another day moves its
 *   members with it (ON UPDATE CASCADE).
 * - Deleting the exercise itself deletes its memberships (CASCADE).
 * - A member with no set left that day, and a superset with fewer than two members, are removed by the database's
 *   triggers (`Migration7To8`), whatever write caused it.
 */
@Entity(
    tableName = "superset_exercise",
    primaryKeys = ["date", "exercise_id"],
    foreignKeys = [
        ForeignKey(
            entity = SupersetEntity::class,
            parentColumns = ["id", "date"],
            childColumns = ["superset_id", "date"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exercise_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("superset_id", "date"),
        Index("exercise_id"),
    ],
)
internal data class SupersetExerciseEntity(
    @ColumnInfo(name = "superset_id")
    val supersetId: Long,
    @ColumnInfo(name = "date")
    val date: LocalDate,
    @ColumnInfo(name = "exercise_id")
    val exerciseId: Long,
)
