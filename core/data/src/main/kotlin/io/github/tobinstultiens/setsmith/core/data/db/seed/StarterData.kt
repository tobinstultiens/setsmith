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
 * The built-in exercise library: the starter categories and exercises, and the code that stores them.
 *
 * The seed runs exactly once: Room calls [SeedCallback.onCreate] only when it creates the
 * database file, inside the same exclusive transaction that creates the tables and sets the
 * schema version. Either the tables and the seed are committed together, or neither is and the
 * next open starts over. Once the database exists the callback never runs again, so categories
 * and exercises the user deletes stay deleted. Clearing the app's data removes the database, and
 * the next start is a first launch again.
 *
 * The library grows in editions. Each exercise records the schema version that added it ([StarterExercise.addedIn]):
 * the first 46 came with version 1 ([FIRST_EDITION]); the categories Forearms and Glutes and 122 more exercises came
 * with version 17 ([LIB_01_EDITION], LIB-01). An installed app gets an edition from that version's migration
 * (`Migration16To17` for LIB-01), which holds its own frozen copy of what the edition added. How to add a later
 * edition: "The built-in exercise library" in `docs/architecture.md`.
 */
internal object StarterData {
    /** The schema version of the first library: 8 categories and 46 exercises. */
    const val FIRST_EDITION = 1

    /** The schema version of LIB-01's additions: Forearms, Glutes and 122 exercises. */
    const val LIB_01_EDITION = 17

    data class StarterCategory(
        val name: String,
        val color: Int,
        val exercises: List<StarterExercise>,
    )

    data class StarterExercise(
        val name: String,
        val type: ExerciseType,
        /** The schema version whose edition of the library added it. */
        val addedIn: Int,
    )

    /**
     * Every category with all its exercises, in the order they are stored: the eight of the first edition
     * alphabetically, then Forearms and Glutes. Within a category, each edition's exercises follow the earlier ones.
     */
    val categories: List<StarterCategory> =
        listOf(
            category(
                "Abs",
                0xFFF9A825,
                edition(
                    FIRST_EDITION,
                    "Crunch" to REPS,
                    "Hanging Leg Raise" to REPS,
                    "Plank" to TIME,
                    "Cable Crunch" to WEIGHT_AND_REPS,
                    "Ab Wheel Rollout" to REPS,
                    "Weighted Plank" to WEIGHT_AND_TIME,
                ),
                edition(
                    LIB_01_EDITION,
                    "Sit-Up" to REPS,
                    "Decline Crunch" to REPS,
                    "Bicycle Crunch" to REPS,
                    "Reverse Crunch" to REPS,
                    "Lying Leg Raise" to REPS,
                    "Hanging Knee Raise" to REPS,
                    "Mountain Climber" to REPS,
                    "Dead Bug" to REPS,
                    "Russian Twist" to WEIGHT_AND_REPS,
                    "Weighted Crunch" to WEIGHT_AND_REPS,
                    "Dumbbell Side Bend" to WEIGHT_AND_REPS,
                    "Cable Woodchop" to WEIGHT_AND_REPS,
                    "Pallof Press" to WEIGHT_AND_REPS,
                    "Side Plank" to TIME,
                ),
            ),
            category(
                "Back",
                0xFF1E88E5,
                edition(
                    FIRST_EDITION,
                    "Deadlift" to WEIGHT_AND_REPS,
                    "Pull-Up" to REPS,
                    "Barbell Row" to WEIGHT_AND_REPS,
                    "Lat Pulldown" to WEIGHT_AND_REPS,
                    "Seated Cable Row" to WEIGHT_AND_REPS,
                    "One-Arm Dumbbell Row" to WEIGHT_AND_REPS,
                ),
                edition(
                    LIB_01_EDITION,
                    "Chin-Up" to REPS,
                    "Inverted Row" to REPS,
                    "Weighted Pull-Up" to WEIGHT_AND_REPS,
                    "Bent-Over Dumbbell Row" to WEIGHT_AND_REPS,
                    "Chest-Supported Dumbbell Row" to WEIGHT_AND_REPS,
                    "Renegade Row" to WEIGHT_AND_REPS,
                    "Dumbbell Deadlift" to WEIGHT_AND_REPS,
                    "Dumbbell Shrug" to WEIGHT_AND_REPS,
                    "Barbell Shrug" to WEIGHT_AND_REPS,
                    "T-Bar Row" to WEIGHT_AND_REPS,
                    "Machine Row" to WEIGHT_AND_REPS,
                    "Single-Arm Cable Row" to WEIGHT_AND_REPS,
                    "Close-Grip Lat Pulldown" to WEIGHT_AND_REPS,
                    "Straight-Arm Pulldown" to WEIGHT_AND_REPS,
                    "Rack Pull" to WEIGHT_AND_REPS,
                    "Good Morning" to WEIGHT_AND_REPS,
                    "Back Extension" to WEIGHT_AND_REPS,
                ),
            ),
            category(
                "Biceps",
                0xFF8E24AA,
                edition(
                    FIRST_EDITION,
                    "Barbell Curl" to WEIGHT_AND_REPS,
                    "Dumbbell Curl" to WEIGHT_AND_REPS,
                    "Hammer Curl" to WEIGHT_AND_REPS,
                    "Preacher Curl" to WEIGHT_AND_REPS,
                    "Cable Curl" to WEIGHT_AND_REPS,
                ),
                edition(
                    LIB_01_EDITION,
                    "Alternating Dumbbell Curl" to WEIGHT_AND_REPS,
                    "Incline Dumbbell Curl" to WEIGHT_AND_REPS,
                    "Concentration Curl" to WEIGHT_AND_REPS,
                    "Dumbbell Preacher Curl" to WEIGHT_AND_REPS,
                    "Cross-Body Hammer Curl" to WEIGHT_AND_REPS,
                    "Zottman Curl" to WEIGHT_AND_REPS,
                    "Spider Curl" to WEIGHT_AND_REPS,
                    "EZ-Bar Curl" to WEIGHT_AND_REPS,
                    "Rope Hammer Curl" to WEIGHT_AND_REPS,
                    "Machine Curl" to WEIGHT_AND_REPS,
                ),
            ),
            category(
                "Cardio",
                0xFF43A047,
                edition(
                    FIRST_EDITION,
                    "Running" to DISTANCE_AND_TIME,
                    "Cycling" to DISTANCE_AND_TIME,
                    "Rowing Machine" to DISTANCE_AND_TIME,
                    "Walking" to DISTANCE_AND_TIME,
                    "Swimming" to DISTANCE_AND_TIME,
                    "Jump Rope" to TIME,
                ),
                edition(
                    LIB_01_EDITION,
                    "Treadmill Run" to DISTANCE_AND_TIME,
                    "Stationary Bike" to DISTANCE_AND_TIME,
                    "Elliptical Trainer" to DISTANCE_AND_TIME,
                    "Hiking" to DISTANCE_AND_TIME,
                    "Stair Climber" to TIME,
                    "Battle Ropes" to TIME,
                    "Burpee" to REPS,
                ),
            ),
            category(
                "Chest",
                0xFFE53935,
                edition(
                    FIRST_EDITION,
                    "Barbell Bench Press" to WEIGHT_AND_REPS,
                    "Incline Dumbbell Press" to WEIGHT_AND_REPS,
                    "Dumbbell Fly" to WEIGHT_AND_REPS,
                    "Cable Crossover" to WEIGHT_AND_REPS,
                    "Push-Up" to REPS,
                ),
                edition(
                    LIB_01_EDITION,
                    "Dumbbell Bench Press" to WEIGHT_AND_REPS,
                    "Decline Dumbbell Press" to WEIGHT_AND_REPS,
                    "Dumbbell Floor Press" to WEIGHT_AND_REPS,
                    "Dumbbell Squeeze Press" to WEIGHT_AND_REPS,
                    "Incline Dumbbell Fly" to WEIGHT_AND_REPS,
                    "Dumbbell Pullover" to WEIGHT_AND_REPS,
                    "Incline Barbell Bench Press" to WEIGHT_AND_REPS,
                    "Decline Barbell Bench Press" to WEIGHT_AND_REPS,
                    "Smith Machine Bench Press" to WEIGHT_AND_REPS,
                    "Machine Chest Press" to WEIGHT_AND_REPS,
                    "Pec Deck" to WEIGHT_AND_REPS,
                    "Low Cable Fly" to WEIGHT_AND_REPS,
                    "Weighted Push-Up" to WEIGHT_AND_REPS,
                    "Incline Push-Up" to REPS,
                    "Decline Push-Up" to REPS,
                    "Chest Dip" to REPS,
                ),
            ),
            category(
                "Legs",
                0xFF6D4C41,
                edition(
                    FIRST_EDITION,
                    "Barbell Squat" to WEIGHT_AND_REPS,
                    "Leg Press" to WEIGHT_AND_REPS,
                    "Romanian Deadlift" to WEIGHT_AND_REPS,
                    "Leg Extension" to WEIGHT_AND_REPS,
                    "Lying Leg Curl" to WEIGHT_AND_REPS,
                    "Standing Calf Raise" to WEIGHT_AND_REPS,
                    "Sled Push" to WEIGHT_AND_DISTANCE,
                ),
                edition(
                    LIB_01_EDITION,
                    "Front Squat" to WEIGHT_AND_REPS,
                    "Goblet Squat" to WEIGHT_AND_REPS,
                    "Dumbbell Squat" to WEIGHT_AND_REPS,
                    "Bulgarian Split Squat" to WEIGHT_AND_REPS,
                    "Dumbbell Lunge" to WEIGHT_AND_REPS,
                    "Walking Lunge" to WEIGHT_AND_REPS,
                    "Reverse Lunge" to WEIGHT_AND_REPS,
                    "Dumbbell Step-Up" to WEIGHT_AND_REPS,
                    "Dumbbell Romanian Deadlift" to WEIGHT_AND_REPS,
                    "Single-Leg Romanian Deadlift" to WEIGHT_AND_REPS,
                    "Stiff-Leg Deadlift" to WEIGHT_AND_REPS,
                    "Sumo Deadlift" to WEIGHT_AND_REPS,
                    "Hack Squat" to WEIGHT_AND_REPS,
                    "Smith Machine Squat" to WEIGHT_AND_REPS,
                    "Seated Leg Curl" to WEIGHT_AND_REPS,
                    "Seated Calf Raise" to WEIGHT_AND_REPS,
                    "Dumbbell Calf Raise" to WEIGHT_AND_REPS,
                    "Hip Adduction Machine" to WEIGHT_AND_REPS,
                    "Bodyweight Squat" to REPS,
                    "Pistol Squat" to REPS,
                    "Box Jump" to REPS,
                    "Wall Sit" to TIME,
                ),
            ),
            category(
                "Shoulders",
                0xFFFB8C00,
                edition(
                    FIRST_EDITION,
                    "Overhead Press" to WEIGHT_AND_REPS,
                    "Dumbbell Shoulder Press" to WEIGHT_AND_REPS,
                    "Lateral Raise" to WEIGHT_AND_REPS,
                    "Front Raise" to WEIGHT_AND_REPS,
                    "Reverse Fly" to WEIGHT_AND_REPS,
                    "Face Pull" to WEIGHT_AND_REPS,
                ),
                edition(
                    LIB_01_EDITION,
                    "Arnold Press" to WEIGHT_AND_REPS,
                    "Push Press" to WEIGHT_AND_REPS,
                    "Machine Shoulder Press" to WEIGHT_AND_REPS,
                    "Landmine Press" to WEIGHT_AND_REPS,
                    "Cable Lateral Raise" to WEIGHT_AND_REPS,
                    "Upright Row" to WEIGHT_AND_REPS,
                    "Dumbbell Upright Row" to WEIGHT_AND_REPS,
                    "Rear Delt Machine Fly" to WEIGHT_AND_REPS,
                    "Dumbbell Y-Raise" to WEIGHT_AND_REPS,
                    "Dumbbell External Rotation" to WEIGHT_AND_REPS,
                    "Pike Push-Up" to REPS,
                    "Handstand Push-Up" to REPS,
                ),
            ),
            category(
                "Triceps",
                0xFF00ACC1,
                edition(
                    FIRST_EDITION,
                    "Close-Grip Bench Press" to WEIGHT_AND_REPS,
                    "Triceps Pushdown" to WEIGHT_AND_REPS,
                    "Overhead Triceps Extension" to WEIGHT_AND_REPS,
                    "Skull Crusher" to WEIGHT_AND_REPS,
                    "Dips" to REPS,
                ),
                edition(
                    LIB_01_EDITION,
                    "Dumbbell Triceps Kickback" to WEIGHT_AND_REPS,
                    "Dumbbell Skull Crusher" to WEIGHT_AND_REPS,
                    "Single-Arm Dumbbell Triceps Extension" to WEIGHT_AND_REPS,
                    "Rope Pushdown" to WEIGHT_AND_REPS,
                    "Overhead Cable Extension" to WEIGHT_AND_REPS,
                    "Machine Triceps Extension" to WEIGHT_AND_REPS,
                    "Weighted Dips" to WEIGHT_AND_REPS,
                    "Bench Dip" to REPS,
                    "Diamond Push-Up" to REPS,
                ),
            ),
            // Blue grey: a colour of the category palette that no other starter category has.
            category(
                "Forearms",
                0xFF546E7A,
                edition(
                    LIB_01_EDITION,
                    "Dumbbell Wrist Curl" to WEIGHT_AND_REPS,
                    "Reverse Dumbbell Wrist Curl" to WEIGHT_AND_REPS,
                    "Barbell Wrist Curl" to WEIGHT_AND_REPS,
                    "Reverse Curl" to WEIGHT_AND_REPS,
                    "Farmer's Walk" to WEIGHT_AND_DISTANCE,
                    "Plate Pinch" to WEIGHT_AND_TIME,
                    "Dead Hang" to TIME,
                ),
            ),
            // Pink: a colour of the category palette that no other starter category has.
            category(
                "Glutes",
                0xFFD81B60,
                edition(
                    LIB_01_EDITION,
                    "Hip Thrust" to WEIGHT_AND_REPS,
                    "Dumbbell Hip Thrust" to WEIGHT_AND_REPS,
                    "Glute Bridge" to WEIGHT_AND_REPS,
                    "Single-Leg Glute Bridge" to REPS,
                    "Cable Glute Kickback" to WEIGHT_AND_REPS,
                    "Cable Pull-Through" to WEIGHT_AND_REPS,
                    "Hip Abduction Machine" to WEIGHT_AND_REPS,
                    "Kettlebell Swing" to WEIGHT_AND_REPS,
                ),
            ),
        )

    /** The editions of the library, oldest first. */
    val editions: List<Int> =
        categories
            .flatMap { category -> category.exercises.map { it.addedIn } }
            .distinct()
            .sorted()

    /**
     * Inserts all starter data through [connection], into the empty tables of Room's creation transaction, in the
     * order an installation that got each later edition from its migration has them, so both end with the same rows
     * and ids:
     *
     * - The categories in list order, at the manual-order positions 0, 1, 2, ... The first eight are alphabetical
     *   (the order `Migration2To3` gave an upgraded database); Forearms and Glutes follow them, where
     *   `Migration16To17` puts new categories: after all others. Categories are listed alphabetically until the user
     *   switches to the manual order, which then starts from the alphabetical one, so these positions only show
     *   once the user orders by hand.
     * - Then the exercises edition by edition, and within an edition category by category in list order.
     */
    fun insertInto(connection: SQLiteConnection) {
        val insertCategory = connection.prepare("INSERT INTO category (name, color, position) VALUES (?, ?, ?)")
        val insertExercise =
            connection.prepare(
                "INSERT INTO exercise (category_id, name, type) SELECT id, ?, ? FROM category WHERE name = ?",
            )
        try {
            categories.forEachIndexed { position, category ->
                insertCategory.reset()
                insertCategory.bindText(1, category.name)
                insertCategory.bindLong(2, category.color.toLong())
                insertCategory.bindLong(index = 3, value = position.toLong())
                insertCategory.step()
            }
            for (edition in editions) {
                for (category in categories) {
                    category.exercises.filter { it.addedIn == edition }.forEach { exercise ->
                        insertExercise.reset()
                        insertExercise.bindText(1, exercise.name)
                        insertExercise.bindText(2, StorageCodes.of(exercise.type))
                        insertExercise.bindText(index = 3, value = category.name)
                        insertExercise.step()
                    }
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
        vararg editions: List<StarterExercise>,
    ) = StarterCategory(name = name, color = argb.toInt(), exercises = editions.toList().flatten())

    private fun edition(
        addedIn: Int,
        vararg exercises: Pair<String, ExerciseType>,
    ): List<StarterExercise> = exercises.map { (name, type) -> StarterExercise(name, type, addedIn) }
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
