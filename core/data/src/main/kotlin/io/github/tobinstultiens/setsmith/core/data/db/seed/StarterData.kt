package io.github.tobinstultiens.setsmith.core.data.db.seed

import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import io.github.tobinstultiens.setsmith.core.data.db.MeasurementStorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.PlateUnitCodes
import io.github.tobinstultiens.setsmith.core.data.db.StorageCodes
import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.model.BuiltInMeasurement
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.DISTANCE_AND_TIME
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.REPS
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.TIME
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.WEIGHT_AND_DISTANCE
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.WEIGHT_AND_REPS
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.WEIGHT_AND_TIME
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit

/**
 * The starter categories and exercises, and the callback that stores them.
 *
 * The seed runs exactly once: Room calls [SeedCallback.onCreate] only when it creates the
 * database file, inside the same exclusive transaction that creates the tables and sets the
 * schema version. Either the tables and the seed are committed together, or neither is and the
 * next open starts over. Once the database exists the callback never runs again, so categories
 * and exercises the user deletes stay deleted. Clearing the app's data removes the database, and
 * the next start is a first launch again.
 */
internal object StarterData {
    data class StarterCategory(
        val name: String,
        val color: Int,
        val exercises: List<StarterExercise>,
    )

    data class StarterExercise(
        val name: String,
        val type: ExerciseType,
    )

    val categories: List<StarterCategory> =
        listOf(
            category(
                "Abs",
                0xFFF9A825,
                "Crunch" to REPS,
                "Hanging Leg Raise" to REPS,
                "Plank" to TIME,
                "Cable Crunch" to WEIGHT_AND_REPS,
                "Ab Wheel Rollout" to REPS,
                "Weighted Plank" to WEIGHT_AND_TIME,
            ),
            category(
                "Back",
                0xFF1E88E5,
                "Deadlift" to WEIGHT_AND_REPS,
                "Pull-Up" to REPS,
                "Barbell Row" to WEIGHT_AND_REPS,
                "Lat Pulldown" to WEIGHT_AND_REPS,
                "Seated Cable Row" to WEIGHT_AND_REPS,
                "One-Arm Dumbbell Row" to WEIGHT_AND_REPS,
            ),
            category(
                "Biceps",
                0xFF8E24AA,
                "Barbell Curl" to WEIGHT_AND_REPS,
                "Dumbbell Curl" to WEIGHT_AND_REPS,
                "Hammer Curl" to WEIGHT_AND_REPS,
                "Preacher Curl" to WEIGHT_AND_REPS,
                "Cable Curl" to WEIGHT_AND_REPS,
            ),
            category(
                "Cardio",
                0xFF43A047,
                "Running" to DISTANCE_AND_TIME,
                "Cycling" to DISTANCE_AND_TIME,
                "Rowing Machine" to DISTANCE_AND_TIME,
                "Walking" to DISTANCE_AND_TIME,
                "Swimming" to DISTANCE_AND_TIME,
                "Jump Rope" to TIME,
            ),
            category(
                "Chest",
                0xFFE53935,
                "Barbell Bench Press" to WEIGHT_AND_REPS,
                "Incline Dumbbell Press" to WEIGHT_AND_REPS,
                "Dumbbell Fly" to WEIGHT_AND_REPS,
                "Cable Crossover" to WEIGHT_AND_REPS,
                "Push-Up" to REPS,
            ),
            category(
                "Legs",
                0xFF6D4C41,
                "Barbell Squat" to WEIGHT_AND_REPS,
                "Leg Press" to WEIGHT_AND_REPS,
                "Romanian Deadlift" to WEIGHT_AND_REPS,
                "Leg Extension" to WEIGHT_AND_REPS,
                "Lying Leg Curl" to WEIGHT_AND_REPS,
                "Standing Calf Raise" to WEIGHT_AND_REPS,
                "Sled Push" to WEIGHT_AND_DISTANCE,
            ),
            category(
                "Shoulders",
                0xFFFB8C00,
                "Overhead Press" to WEIGHT_AND_REPS,
                "Dumbbell Shoulder Press" to WEIGHT_AND_REPS,
                "Lateral Raise" to WEIGHT_AND_REPS,
                "Front Raise" to WEIGHT_AND_REPS,
                "Reverse Fly" to WEIGHT_AND_REPS,
                "Face Pull" to WEIGHT_AND_REPS,
            ),
            category(
                "Triceps",
                0xFF00ACC1,
                "Close-Grip Bench Press" to WEIGHT_AND_REPS,
                "Triceps Pushdown" to WEIGHT_AND_REPS,
                "Overhead Triceps Extension" to WEIGHT_AND_REPS,
                "Skull Crusher" to WEIGHT_AND_REPS,
                "Dips" to REPS,
            ),
        )

    /**
     * The manual-order position of each of [categories], by list index: their alphabetical order, ignoring
     * case, with list order (that is id order) between equal names. This is the order the categories were
     * shown in before they could be ordered by hand, and the one `Migration2To3` gives an upgraded database.
     */
    val positions: List<Int> =
        categories
            .indices
            .sortedWith(compareBy<Int, String>(String.CASE_INSENSITIVE_ORDER) { categories[it].name }.thenBy { it })
            .let { sorted -> categories.indices.map { sorted.indexOf(it) } }

    /**
     * Inserts all starter data through [connection]. Runs in Room's creation transaction on empty
     * tables, so the category with the highest id is always the one inserted just before its exercises.
     */
    fun insertInto(connection: SQLiteConnection) {
        val insertCategory = connection.prepare("INSERT INTO category (name, color, position) VALUES (?, ?, ?)")
        val insertExercise =
            connection.prepare(
                "INSERT INTO exercise (category_id, name, type) SELECT MAX(id), ?, ? FROM category",
            )
        try {
            categories.forEachIndexed { index, category ->
                insertCategory.reset()
                insertCategory.bindText(1, category.name)
                insertCategory.bindLong(2, category.color.toLong())
                insertCategory.bindLong(index = 3, value = positions[index].toLong())
                insertCategory.step()

                category.exercises.forEach { exercise ->
                    insertExercise.reset()
                    insertExercise.bindText(1, exercise.name)
                    insertExercise.bindText(2, StorageCodes.of(exercise.type))
                    insertExercise.step()
                }
            }
        } finally {
            insertCategory.close()
            insertExercise.close()
        }
    }

    private fun category(
        name: String,
        argb: Long,
        vararg exercises: Pair<String, ExerciseType>,
    ) = StarterCategory(
        name = name,
        color = argb.toInt(),
        exercises = exercises.map { (exerciseName, type) -> StarterExercise(exerciseName, type) },
    )
}

/**
 * The built-in body tracker measurements, in their starting order.
 *
 * They reach every database exactly once, by one of two paths: a new installation gets them from
 * [SeedCallback] when Room creates the database at the current version, and a database created at
 * version 1 gets them from `Migration1To2`, which creates the measurement tables. Room runs exactly
 * one of the two for a given database, inside the transaction that also sets the schema version,
 * and never again afterwards. Disabling or resetting a measurement keeps its row, so nothing is
 * ever recreated; the unique `built_in` column would reject a second copy.
 */
internal object StarterMeasurements {
    data class StarterMeasurement(
        val builtIn: BuiltInMeasurement,
        val name: String,
        val unit: MeasurementUnit,
        val isEnabled: Boolean,
    )

    val measurements: List<StarterMeasurement> =
        listOf(
            StarterMeasurement(BuiltInMeasurement.BODY_WEIGHT, "Body Weight", MeasurementUnit.SYSTEM_WEIGHT, true),
            StarterMeasurement(BuiltInMeasurement.BODY_FAT, "Body Fat", MeasurementUnit.PERCENT, true),
            length(BuiltInMeasurement.NECK, "Neck"),
            length(BuiltInMeasurement.SHOULDERS, "Shoulders"),
            length(BuiltInMeasurement.CHEST, "Chest"),
            length(BuiltInMeasurement.UPPER_ARM, "Upper Arm"),
            length(BuiltInMeasurement.FOREARM, "Forearm"),
            length(BuiltInMeasurement.WAIST, "Waist"),
            length(BuiltInMeasurement.HIPS, "Hips"),
            length(BuiltInMeasurement.THIGH, "Thigh"),
            length(BuiltInMeasurement.CALF, "Calf"),
        )

    /** Inserts [measurements] through [connection], at positions 0, 1, 2, ... in list order. */
    fun insertInto(connection: SQLiteConnection) {
        val insert =
            connection.prepare(
                "INSERT INTO measurement (name, unit, custom_unit, built_in, is_enabled, position) " +
                    "VALUES (?, ?, '', ?, ?, ?)",
            )
        try {
            measurements.forEachIndexed { position, measurement ->
                insert.reset()
                val texts =
                    listOf(
                        measurement.name,
                        MeasurementStorageCodes.of(measurement.unit),
                        MeasurementStorageCodes.of(measurement.builtIn),
                    )
                texts.forEachIndexed { index, text -> insert.bindText(index + 1, text) }
                insert.bindBoolean(texts.size + 1, measurement.isEnabled)
                insert.bindLong(texts.size + 2, position.toLong())
                insert.step()
            }
        } finally {
            insert.close()
        }
    }

    private fun length(
        builtIn: BuiltInMeasurement,
        name: String,
    ) = StarterMeasurement(builtIn, name, MeasurementUnit.SYSTEM_LENGTH, isEnabled = false)
}

/**
 * The default plates of the plate calculator (TLS-03), both units, from [DefaultPlates].
 *
 * Like the built-in measurements they reach every database exactly once: a new installation gets them from
 * [SeedCallback] when Room creates the database at the current version, and a database created before version 14
 * gets them from `Migration13To14`, which creates the table. "Restore defaults" puts one unit's set back from the same
 * [DefaultPlates]. `SetsmithDatabaseMigration13To14Test` checks that the seed and the migration give the same rows.
 */
internal object StarterPlates {
    /** The parameter of the colour, the first of the whole numbers. */
    private const val FIRST_NUMBER = 3

    private fun Boolean.toInt() = if (this) 1 else 0

    /** Inserts [DefaultPlates.all] through [connection], kilograms first, each unit heaviest first. */
    fun insertInto(connection: SQLiteConnection) {
        val insert =
            connection.prepare(
                "INSERT INTO plate (weight, unit, color, quantity, is_enabled, position, is_default) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?)",
            )
        try {
            DefaultPlates.all.forEach { plate ->
                insert.reset()
                insert.bindDouble(1, plate.weight)
                insert.bindText(2, PlateUnitCodes.of(plate.unit))
                // Colour, quantity, on, position and default: whole numbers from the third parameter on.
                listOf(plate.color, plate.quantity, plate.isEnabled.toInt(), plate.position, plate.isDefault.toInt())
                    .forEachIndexed { index, value -> insert.bindLong(FIRST_NUMBER + index, value.toLong()) }
                insert.step()
            }
        } finally {
            insert.close()
        }
    }
}

/**
 * Stores [StarterData], [StarterMeasurements] and [StarterPlates] when Room creates the database; see each for why
 * this runs exactly once.
 */
internal class SeedCallback : RoomDatabase.Callback() {
    override suspend fun onCreate(connection: SQLiteConnection) {
        StarterData.insertInto(connection)
        StarterMeasurements.insertInto(connection)
        StarterPlates.insertInto(connection)
    }
}
