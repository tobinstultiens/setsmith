package io.github.tobinstultiens.setsmith.core.data.db.seed

import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import io.github.tobinstultiens.setsmith.core.data.db.EquipmentCodes
import io.github.tobinstultiens.setsmith.core.data.db.MeasurementStorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.PlateUnitCodes
import io.github.tobinstultiens.setsmith.core.data.db.StorageCodes
import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.model.BuiltInMeasurement
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment.BARBELL
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment.BODYWEIGHT
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment.CABLE
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment.DUMBBELL
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment.KETTLEBELL
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment.MACHINE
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
 *
 * Each exercise also lists the equipment it can be done with ([StarterExercise.equipment], EQP-01), on its own line of
 * the list; none is "Other". A new installation stores it with the exercise. An installed app got it with version 18
 * from `Migration17To18`, which holds a frozen copy of every exercise's equipment by name.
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
        /** What it can be done with (EQP-01, schema version 18); empty for "Other". */
        val equipment: Set<Equipment>,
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
                    exercise("Crunch", REPS, BODYWEIGHT),
                    exercise("Hanging Leg Raise", REPS, BODYWEIGHT),
                    exercise("Plank", TIME, BODYWEIGHT),
                    exercise("Cable Crunch", WEIGHT_AND_REPS, CABLE),
                    exercise("Ab Wheel Rollout", REPS), // Other: none of the six.
                    exercise("Weighted Plank", WEIGHT_AND_TIME, BODYWEIGHT),
                ),
                edition(
                    LIB_01_EDITION,
                    exercise("Sit-Up", REPS, BODYWEIGHT),
                    exercise("Decline Crunch", REPS, BODYWEIGHT),
                    exercise("Bicycle Crunch", REPS, BODYWEIGHT),
                    exercise("Reverse Crunch", REPS, BODYWEIGHT),
                    exercise("Lying Leg Raise", REPS, BODYWEIGHT),
                    exercise("Hanging Knee Raise", REPS, BODYWEIGHT),
                    exercise("Mountain Climber", REPS, BODYWEIGHT),
                    exercise("Dead Bug", REPS, BODYWEIGHT),
                    exercise("Russian Twist", WEIGHT_AND_REPS, BODYWEIGHT),
                    exercise("Weighted Crunch", WEIGHT_AND_REPS, BODYWEIGHT),
                    exercise("Dumbbell Side Bend", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Cable Woodchop", WEIGHT_AND_REPS, CABLE),
                    exercise("Pallof Press", WEIGHT_AND_REPS, CABLE),
                    exercise("Side Plank", TIME, BODYWEIGHT),
                ),
            ),
            category(
                "Back",
                0xFF1E88E5,
                edition(
                    FIRST_EDITION,
                    exercise("Deadlift", WEIGHT_AND_REPS, BARBELL),
                    exercise("Pull-Up", REPS, BODYWEIGHT),
                    exercise("Barbell Row", WEIGHT_AND_REPS, BARBELL),
                    exercise("Lat Pulldown", WEIGHT_AND_REPS, CABLE, MACHINE),
                    exercise("Seated Cable Row", WEIGHT_AND_REPS, CABLE),
                    exercise("One-Arm Dumbbell Row", WEIGHT_AND_REPS, DUMBBELL),
                ),
                edition(
                    LIB_01_EDITION,
                    exercise("Chin-Up", REPS, BODYWEIGHT),
                    exercise("Inverted Row", REPS, BODYWEIGHT),
                    exercise("Weighted Pull-Up", WEIGHT_AND_REPS, BODYWEIGHT),
                    exercise("Bent-Over Dumbbell Row", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Chest-Supported Dumbbell Row", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Renegade Row", WEIGHT_AND_REPS, DUMBBELL, KETTLEBELL),
                    exercise("Dumbbell Deadlift", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Dumbbell Shrug", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Barbell Shrug", WEIGHT_AND_REPS, BARBELL),
                    exercise("T-Bar Row", WEIGHT_AND_REPS, BARBELL, MACHINE),
                    exercise("Machine Row", WEIGHT_AND_REPS, MACHINE),
                    exercise("Single-Arm Cable Row", WEIGHT_AND_REPS, CABLE),
                    exercise("Close-Grip Lat Pulldown", WEIGHT_AND_REPS, CABLE, MACHINE),
                    exercise("Straight-Arm Pulldown", WEIGHT_AND_REPS, CABLE),
                    exercise("Rack Pull", WEIGHT_AND_REPS, BARBELL),
                    exercise("Good Morning", WEIGHT_AND_REPS, BARBELL),
                    exercise("Back Extension", WEIGHT_AND_REPS, BODYWEIGHT, MACHINE),
                ),
            ),
            category(
                "Biceps",
                0xFF8E24AA,
                edition(
                    FIRST_EDITION,
                    exercise("Barbell Curl", WEIGHT_AND_REPS, BARBELL),
                    exercise("Dumbbell Curl", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Hammer Curl", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Preacher Curl", WEIGHT_AND_REPS, BARBELL),
                    exercise("Cable Curl", WEIGHT_AND_REPS, CABLE),
                ),
                edition(
                    LIB_01_EDITION,
                    exercise("Alternating Dumbbell Curl", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Incline Dumbbell Curl", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Concentration Curl", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Dumbbell Preacher Curl", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Cross-Body Hammer Curl", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Zottman Curl", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Spider Curl", WEIGHT_AND_REPS, BARBELL, DUMBBELL),
                    exercise("EZ-Bar Curl", WEIGHT_AND_REPS, BARBELL),
                    exercise("Rope Hammer Curl", WEIGHT_AND_REPS, CABLE),
                    exercise("Machine Curl", WEIGHT_AND_REPS, MACHINE),
                ),
            ),
            category(
                "Cardio",
                0xFF43A047,
                edition(
                    FIRST_EDITION,
                    exercise("Running", DISTANCE_AND_TIME, BODYWEIGHT),
                    exercise("Cycling", DISTANCE_AND_TIME), // Other: none of the six.
                    exercise("Rowing Machine", DISTANCE_AND_TIME, MACHINE),
                    exercise("Walking", DISTANCE_AND_TIME, BODYWEIGHT),
                    exercise("Swimming", DISTANCE_AND_TIME, BODYWEIGHT),
                    exercise("Jump Rope", TIME), // Other: none of the six.
                ),
                edition(
                    LIB_01_EDITION,
                    exercise("Treadmill Run", DISTANCE_AND_TIME, MACHINE),
                    exercise("Stationary Bike", DISTANCE_AND_TIME, MACHINE),
                    exercise("Elliptical Trainer", DISTANCE_AND_TIME, MACHINE),
                    exercise("Hiking", DISTANCE_AND_TIME, BODYWEIGHT),
                    exercise("Stair Climber", TIME, MACHINE),
                    exercise("Battle Ropes", TIME), // Other: none of the six.
                    exercise("Burpee", REPS, BODYWEIGHT),
                ),
            ),
            category(
                "Chest",
                0xFFE53935,
                edition(
                    FIRST_EDITION,
                    exercise("Barbell Bench Press", WEIGHT_AND_REPS, BARBELL),
                    exercise("Incline Dumbbell Press", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Dumbbell Fly", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Cable Crossover", WEIGHT_AND_REPS, CABLE),
                    exercise("Push-Up", REPS, BODYWEIGHT),
                ),
                edition(
                    LIB_01_EDITION,
                    exercise("Dumbbell Bench Press", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Decline Dumbbell Press", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Dumbbell Floor Press", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Dumbbell Squeeze Press", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Incline Dumbbell Fly", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Dumbbell Pullover", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Incline Barbell Bench Press", WEIGHT_AND_REPS, BARBELL),
                    exercise("Decline Barbell Bench Press", WEIGHT_AND_REPS, BARBELL),
                    exercise("Smith Machine Bench Press", WEIGHT_AND_REPS, MACHINE),
                    exercise("Machine Chest Press", WEIGHT_AND_REPS, MACHINE),
                    exercise("Pec Deck", WEIGHT_AND_REPS, MACHINE),
                    exercise("Low Cable Fly", WEIGHT_AND_REPS, CABLE),
                    exercise("Weighted Push-Up", WEIGHT_AND_REPS, BODYWEIGHT),
                    exercise("Incline Push-Up", REPS, BODYWEIGHT),
                    exercise("Decline Push-Up", REPS, BODYWEIGHT),
                    exercise("Chest Dip", REPS, BODYWEIGHT),
                ),
            ),
            category(
                "Legs",
                0xFF6D4C41,
                edition(
                    FIRST_EDITION,
                    exercise("Barbell Squat", WEIGHT_AND_REPS, BARBELL),
                    exercise("Leg Press", WEIGHT_AND_REPS, MACHINE),
                    exercise("Romanian Deadlift", WEIGHT_AND_REPS, BARBELL),
                    exercise("Leg Extension", WEIGHT_AND_REPS, MACHINE),
                    exercise("Lying Leg Curl", WEIGHT_AND_REPS, MACHINE),
                    exercise("Standing Calf Raise", WEIGHT_AND_REPS, MACHINE, BODYWEIGHT),
                    exercise("Sled Push", WEIGHT_AND_DISTANCE), // Other: none of the six.
                ),
                edition(
                    LIB_01_EDITION,
                    exercise("Front Squat", WEIGHT_AND_REPS, BARBELL),
                    exercise("Goblet Squat", WEIGHT_AND_REPS, DUMBBELL, KETTLEBELL),
                    exercise("Dumbbell Squat", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Bulgarian Split Squat", WEIGHT_AND_REPS, DUMBBELL, BODYWEIGHT),
                    exercise("Dumbbell Lunge", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Walking Lunge", WEIGHT_AND_REPS, BODYWEIGHT, DUMBBELL),
                    exercise("Reverse Lunge", WEIGHT_AND_REPS, BODYWEIGHT, DUMBBELL),
                    exercise("Dumbbell Step-Up", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Dumbbell Romanian Deadlift", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Single-Leg Romanian Deadlift", WEIGHT_AND_REPS, DUMBBELL, KETTLEBELL),
                    exercise("Stiff-Leg Deadlift", WEIGHT_AND_REPS, BARBELL),
                    exercise("Sumo Deadlift", WEIGHT_AND_REPS, BARBELL),
                    exercise("Hack Squat", WEIGHT_AND_REPS, MACHINE),
                    exercise("Smith Machine Squat", WEIGHT_AND_REPS, MACHINE),
                    exercise("Seated Leg Curl", WEIGHT_AND_REPS, MACHINE),
                    exercise("Seated Calf Raise", WEIGHT_AND_REPS, MACHINE),
                    exercise("Dumbbell Calf Raise", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Hip Adduction Machine", WEIGHT_AND_REPS, MACHINE),
                    exercise("Bodyweight Squat", REPS, BODYWEIGHT),
                    exercise("Pistol Squat", REPS, BODYWEIGHT),
                    exercise("Box Jump", REPS, BODYWEIGHT),
                    exercise("Wall Sit", TIME, BODYWEIGHT),
                ),
            ),
            category(
                "Shoulders",
                0xFFFB8C00,
                edition(
                    FIRST_EDITION,
                    exercise("Overhead Press", WEIGHT_AND_REPS, BARBELL),
                    exercise("Dumbbell Shoulder Press", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Lateral Raise", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Front Raise", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Reverse Fly", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Face Pull", WEIGHT_AND_REPS, CABLE),
                ),
                edition(
                    LIB_01_EDITION,
                    exercise("Arnold Press", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Push Press", WEIGHT_AND_REPS, BARBELL),
                    exercise("Machine Shoulder Press", WEIGHT_AND_REPS, MACHINE),
                    exercise("Landmine Press", WEIGHT_AND_REPS, BARBELL),
                    exercise("Cable Lateral Raise", WEIGHT_AND_REPS, CABLE),
                    exercise("Upright Row", WEIGHT_AND_REPS, BARBELL),
                    exercise("Dumbbell Upright Row", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Rear Delt Machine Fly", WEIGHT_AND_REPS, MACHINE),
                    exercise("Dumbbell Y-Raise", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Dumbbell External Rotation", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Pike Push-Up", REPS, BODYWEIGHT),
                    exercise("Handstand Push-Up", REPS, BODYWEIGHT),
                ),
            ),
            category(
                "Triceps",
                0xFF00ACC1,
                edition(
                    FIRST_EDITION,
                    exercise("Close-Grip Bench Press", WEIGHT_AND_REPS, BARBELL),
                    exercise("Triceps Pushdown", WEIGHT_AND_REPS, CABLE),
                    exercise("Overhead Triceps Extension", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Skull Crusher", WEIGHT_AND_REPS, BARBELL),
                    exercise("Dips", REPS, BODYWEIGHT),
                ),
                edition(
                    LIB_01_EDITION,
                    exercise("Dumbbell Triceps Kickback", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Dumbbell Skull Crusher", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Single-Arm Dumbbell Triceps Extension", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Rope Pushdown", WEIGHT_AND_REPS, CABLE),
                    exercise("Overhead Cable Extension", WEIGHT_AND_REPS, CABLE),
                    exercise("Machine Triceps Extension", WEIGHT_AND_REPS, MACHINE),
                    exercise("Weighted Dips", WEIGHT_AND_REPS, BODYWEIGHT),
                    exercise("Bench Dip", REPS, BODYWEIGHT),
                    exercise("Diamond Push-Up", REPS, BODYWEIGHT),
                ),
            ),
            // Blue grey: a colour of the category palette that no other starter category has.
            category(
                "Forearms",
                0xFF546E7A,
                edition(
                    LIB_01_EDITION,
                    exercise("Dumbbell Wrist Curl", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Reverse Dumbbell Wrist Curl", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Barbell Wrist Curl", WEIGHT_AND_REPS, BARBELL),
                    exercise("Reverse Curl", WEIGHT_AND_REPS, BARBELL),
                    exercise("Farmer's Walk", WEIGHT_AND_DISTANCE, DUMBBELL, KETTLEBELL),
                    exercise("Plate Pinch", WEIGHT_AND_TIME), // Other: none of the six.
                    exercise("Dead Hang", TIME, BODYWEIGHT),
                ),
            ),
            // Pink: a colour of the category palette that no other starter category has.
            category(
                "Glutes",
                0xFFD81B60,
                edition(
                    LIB_01_EDITION,
                    exercise("Hip Thrust", WEIGHT_AND_REPS, BARBELL),
                    exercise("Dumbbell Hip Thrust", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Glute Bridge", WEIGHT_AND_REPS, BODYWEIGHT),
                    exercise("Single-Leg Glute Bridge", REPS, BODYWEIGHT),
                    exercise("Cable Glute Kickback", WEIGHT_AND_REPS, CABLE),
                    exercise("Cable Pull-Through", WEIGHT_AND_REPS, CABLE),
                    exercise("Hip Abduction Machine", WEIGHT_AND_REPS, MACHINE),
                    exercise("Kettlebell Swing", WEIGHT_AND_REPS, KETTLEBELL),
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
     * - Then the exercises edition by edition, and within an edition category by category in list order, each with
     *   its equipment ([EquipmentCodes]), which an upgraded installation gets from `Migration17To18`.
     */
    fun insertInto(connection: SQLiteConnection) {
        connection.prepare("INSERT INTO category (name, color, position) VALUES (?, ?, ?)").use { insert ->
            categories.forEachIndexed { position, category ->
                insert.reset()
                insert.bindText(1, category.name)
                insert.bindLong(2, category.color.toLong())
                insert.bindLong(index = 3, value = position.toLong())
                insert.step()
            }
        }
        val inInsertOrder =
            editions.flatMap { edition ->
                categories.flatMap { category ->
                    category.exercises.filter { it.addedIn == edition }.map { category.name to it }
                }
            }
        connection
            .prepare(
                "INSERT INTO exercise (category_id, name, type, equipment) " +
                    "SELECT id, ?, ?, ? FROM category WHERE name = ?",
            ).use { insert ->
                inInsertOrder.forEach { (category, exercise) ->
                    insert.reset()
                    insert.bindText(1, exercise.name)
                    insert.bindText(2, StorageCodes.of(exercise.type))
                    insert.bindText(index = 3, value = EquipmentCodes.encode(exercise.equipment))
                    insert.bindText(index = 4, value = category)
                    insert.step()
                }
            }
    }

    private fun category(
        name: String,
        argb: Long,
        vararg editions: List<StarterExercise>,
    ) = StarterCategory(name = name, color = argb.toInt(), exercises = editions.toList().flatten())

    private fun edition(
        addedIn: Int,
        vararg exercises: Listed,
    ): List<StarterExercise> =
        exercises.map { listed -> StarterExercise(listed.name, listed.type, addedIn, listed.equipment) }

    /** One exercise of the list: its name, its type and the equipment it can be done with (none for "Other"). */
    private fun exercise(
        name: String,
        type: ExerciseType,
        vararg equipment: Equipment,
    ) = Listed(name, type, equipment.toSet())

    private class Listed(
        val name: String,
        val type: ExerciseType,
        val equipment: Set<Equipment>,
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
