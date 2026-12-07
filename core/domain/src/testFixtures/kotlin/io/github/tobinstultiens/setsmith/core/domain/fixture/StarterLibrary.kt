package io.github.tobinstultiens.setsmith.core.domain.fixture

import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment.BARBELL
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment.BODYWEIGHT
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment.CABLE
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment.DUMBBELL
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment.KETTLEBELL
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment.MACHINE
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.DISTANCE_AND_TIME
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.REPS
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.TIME
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.WEIGHT_AND_DISTANCE
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.WEIGHT_AND_REPS
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.WEIGHT_AND_TIME

/**
 * The built-in exercise library a new installation has (LIB-01, schema version 17, with the equipment of EQP-01,
 * schema version 18), for tests of modules that cannot read the seed (it is internal to `:core:data`): the ten
 * categories with their colours in the manual order of a new installation, and every exercise with its type and
 * equipment. `SeedTest` in `:core:data` checks that this is exactly what the seed stores, so a change to the seed that
 * is not made here too fails there.
 *
 * [categories] and [exercises] give them as the repositories would, with ids 1, 2, 3, ... in list order (the seed's
 * own ids follow the editions of the library; no test here depends on them).
 */
object StarterLibrary {
    class StarterCategory(
        val name: String,
        val color: Int,
        val exercises: List<StarterExercise>,
    )

    /** One exercise of the library: its name, type and equipment (empty for "Other"). */
    data class StarterExercise(
        val name: String,
        val type: ExerciseType,
        val equipment: Set<Equipment>,
    )

    val library: List<StarterCategory> =
        listOf(
            StarterCategory(
                "Abs",
                0xFFF9A825.toInt(),
                listOf(
                    exercise("Crunch", REPS, BODYWEIGHT),
                    exercise("Hanging Leg Raise", REPS, BODYWEIGHT),
                    exercise("Plank", TIME, BODYWEIGHT),
                    exercise("Cable Crunch", WEIGHT_AND_REPS, CABLE),
                    exercise("Ab Wheel Rollout", REPS), // Other: none of the six.
                    exercise("Weighted Plank", WEIGHT_AND_TIME, BODYWEIGHT),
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
            StarterCategory(
                "Back",
                0xFF1E88E5.toInt(),
                listOf(
                    exercise("Deadlift", WEIGHT_AND_REPS, BARBELL),
                    exercise("Pull-Up", REPS, BODYWEIGHT),
                    exercise("Barbell Row", WEIGHT_AND_REPS, BARBELL),
                    exercise("Lat Pulldown", WEIGHT_AND_REPS, CABLE, MACHINE),
                    exercise("Seated Cable Row", WEIGHT_AND_REPS, CABLE),
                    exercise("One-Arm Dumbbell Row", WEIGHT_AND_REPS, DUMBBELL),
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
            StarterCategory(
                "Biceps",
                0xFF8E24AA.toInt(),
                listOf(
                    exercise("Barbell Curl", WEIGHT_AND_REPS, BARBELL),
                    exercise("Dumbbell Curl", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Hammer Curl", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Preacher Curl", WEIGHT_AND_REPS, BARBELL),
                    exercise("Cable Curl", WEIGHT_AND_REPS, CABLE),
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
            StarterCategory(
                "Cardio",
                0xFF43A047.toInt(),
                listOf(
                    exercise("Running", DISTANCE_AND_TIME, BODYWEIGHT),
                    exercise("Cycling", DISTANCE_AND_TIME), // Other: none of the six.
                    exercise("Rowing Machine", DISTANCE_AND_TIME, MACHINE),
                    exercise("Walking", DISTANCE_AND_TIME, BODYWEIGHT),
                    exercise("Swimming", DISTANCE_AND_TIME, BODYWEIGHT),
                    exercise("Jump Rope", TIME), // Other: none of the six.
                    exercise("Treadmill Run", DISTANCE_AND_TIME, MACHINE),
                    exercise("Stationary Bike", DISTANCE_AND_TIME, MACHINE),
                    exercise("Elliptical Trainer", DISTANCE_AND_TIME, MACHINE),
                    exercise("Hiking", DISTANCE_AND_TIME, BODYWEIGHT),
                    exercise("Stair Climber", TIME, MACHINE),
                    exercise("Battle Ropes", TIME), // Other: none of the six.
                    exercise("Burpee", REPS, BODYWEIGHT),
                ),
            ),
            StarterCategory(
                "Chest",
                0xFFE53935.toInt(),
                listOf(
                    exercise("Barbell Bench Press", WEIGHT_AND_REPS, BARBELL),
                    exercise("Incline Dumbbell Press", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Dumbbell Fly", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Cable Crossover", WEIGHT_AND_REPS, CABLE),
                    exercise("Push-Up", REPS, BODYWEIGHT),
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
            StarterCategory(
                "Legs",
                0xFF6D4C41.toInt(),
                listOf(
                    exercise("Barbell Squat", WEIGHT_AND_REPS, BARBELL),
                    exercise("Leg Press", WEIGHT_AND_REPS, MACHINE),
                    exercise("Romanian Deadlift", WEIGHT_AND_REPS, BARBELL),
                    exercise("Leg Extension", WEIGHT_AND_REPS, MACHINE),
                    exercise("Lying Leg Curl", WEIGHT_AND_REPS, MACHINE),
                    exercise("Standing Calf Raise", WEIGHT_AND_REPS, MACHINE, BODYWEIGHT),
                    exercise("Sled Push", WEIGHT_AND_DISTANCE), // Other: none of the six.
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
            StarterCategory(
                "Shoulders",
                0xFFFB8C00.toInt(),
                listOf(
                    exercise("Overhead Press", WEIGHT_AND_REPS, BARBELL),
                    exercise("Dumbbell Shoulder Press", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Lateral Raise", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Front Raise", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Reverse Fly", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Face Pull", WEIGHT_AND_REPS, CABLE),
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
            StarterCategory(
                "Triceps",
                0xFF00ACC1.toInt(),
                listOf(
                    exercise("Close-Grip Bench Press", WEIGHT_AND_REPS, BARBELL),
                    exercise("Triceps Pushdown", WEIGHT_AND_REPS, CABLE),
                    exercise("Overhead Triceps Extension", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Skull Crusher", WEIGHT_AND_REPS, BARBELL),
                    exercise("Dips", REPS, BODYWEIGHT),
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
            StarterCategory(
                "Forearms",
                0xFF546E7A.toInt(),
                listOf(
                    exercise("Dumbbell Wrist Curl", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Reverse Dumbbell Wrist Curl", WEIGHT_AND_REPS, DUMBBELL),
                    exercise("Barbell Wrist Curl", WEIGHT_AND_REPS, BARBELL),
                    exercise("Reverse Curl", WEIGHT_AND_REPS, BARBELL),
                    exercise("Farmer's Walk", WEIGHT_AND_DISTANCE, DUMBBELL, KETTLEBELL),
                    exercise("Plate Pinch", WEIGHT_AND_TIME), // Other: none of the six.
                    exercise("Dead Hang", TIME, BODYWEIGHT),
                ),
            ),
            StarterCategory(
                "Glutes",
                0xFFD81B60.toInt(),
                listOf(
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

    /** The categories with ids 1, 2, 3, ... and the manual-order positions 0, 1, 2, ... of a new installation. */
    fun categories(): List<Category> =
        library.mapIndexed { index, category ->
            Category(id = index + 1L, name = category.name, color = category.color, position = index)
        }

    /** Every exercise, with ids 1, 2, 3, ... category by category, in the category of [categories]. */
    fun exercises(): List<Exercise> {
        var nextId = 1L
        return library.flatMapIndexed { index, category ->
            category.exercises.map { (name, type, equipment) ->
                Exercise(id = nextId++, name = name, categoryId = index + 1L, type = type, equipment = equipment)
            }
        }
    }

    private fun exercise(
        name: String,
        type: ExerciseType,
        vararg equipment: Equipment,
    ) = StarterExercise(name, type, equipment.toSet())
}
