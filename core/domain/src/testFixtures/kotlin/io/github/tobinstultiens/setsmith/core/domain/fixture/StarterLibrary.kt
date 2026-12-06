package io.github.tobinstultiens.setsmith.core.domain.fixture

import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.DISTANCE_AND_TIME
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.REPS
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.TIME
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.WEIGHT_AND_DISTANCE
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.WEIGHT_AND_REPS
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType.WEIGHT_AND_TIME

/**
 * The built-in exercise library a new installation has (LIB-01, schema version 17), for tests of modules that cannot
 * read the seed (it is internal to `:core:data`): the ten categories with their colours in the manual order of a new
 * installation, and every exercise with its type. `SeedTest` in `:core:data` checks that this is exactly what the
 * seed stores, so a change to the seed that is not made here too fails there.
 *
 * [categories] and [exercises] give them as the repositories would, with ids 1, 2, 3, ... in list order (the seed's
 * own ids follow the editions of the library; no test here depends on them).
 */
object StarterLibrary {
    class StarterCategory(
        val name: String,
        val color: Int,
        val exercises: List<Pair<String, ExerciseType>>,
    )

    val library: List<StarterCategory> =
        listOf(
            StarterCategory(
                "Abs",
                0xFFF9A825.toInt(),
                listOf(
                    "Crunch" to REPS,
                    "Hanging Leg Raise" to REPS,
                    "Plank" to TIME,
                    "Cable Crunch" to WEIGHT_AND_REPS,
                    "Ab Wheel Rollout" to REPS,
                    "Weighted Plank" to WEIGHT_AND_TIME,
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
            StarterCategory(
                "Back",
                0xFF1E88E5.toInt(),
                listOf(
                    "Deadlift" to WEIGHT_AND_REPS,
                    "Pull-Up" to REPS,
                    "Barbell Row" to WEIGHT_AND_REPS,
                    "Lat Pulldown" to WEIGHT_AND_REPS,
                    "Seated Cable Row" to WEIGHT_AND_REPS,
                    "One-Arm Dumbbell Row" to WEIGHT_AND_REPS,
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
            StarterCategory(
                "Biceps",
                0xFF8E24AA.toInt(),
                listOf(
                    "Barbell Curl" to WEIGHT_AND_REPS,
                    "Dumbbell Curl" to WEIGHT_AND_REPS,
                    "Hammer Curl" to WEIGHT_AND_REPS,
                    "Preacher Curl" to WEIGHT_AND_REPS,
                    "Cable Curl" to WEIGHT_AND_REPS,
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
            StarterCategory(
                "Cardio",
                0xFF43A047.toInt(),
                listOf(
                    "Running" to DISTANCE_AND_TIME,
                    "Cycling" to DISTANCE_AND_TIME,
                    "Rowing Machine" to DISTANCE_AND_TIME,
                    "Walking" to DISTANCE_AND_TIME,
                    "Swimming" to DISTANCE_AND_TIME,
                    "Jump Rope" to TIME,
                    "Treadmill Run" to DISTANCE_AND_TIME,
                    "Stationary Bike" to DISTANCE_AND_TIME,
                    "Elliptical Trainer" to DISTANCE_AND_TIME,
                    "Hiking" to DISTANCE_AND_TIME,
                    "Stair Climber" to TIME,
                    "Battle Ropes" to TIME,
                    "Burpee" to REPS,
                ),
            ),
            StarterCategory(
                "Chest",
                0xFFE53935.toInt(),
                listOf(
                    "Barbell Bench Press" to WEIGHT_AND_REPS,
                    "Incline Dumbbell Press" to WEIGHT_AND_REPS,
                    "Dumbbell Fly" to WEIGHT_AND_REPS,
                    "Cable Crossover" to WEIGHT_AND_REPS,
                    "Push-Up" to REPS,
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
            StarterCategory(
                "Legs",
                0xFF6D4C41.toInt(),
                listOf(
                    "Barbell Squat" to WEIGHT_AND_REPS,
                    "Leg Press" to WEIGHT_AND_REPS,
                    "Romanian Deadlift" to WEIGHT_AND_REPS,
                    "Leg Extension" to WEIGHT_AND_REPS,
                    "Lying Leg Curl" to WEIGHT_AND_REPS,
                    "Standing Calf Raise" to WEIGHT_AND_REPS,
                    "Sled Push" to WEIGHT_AND_DISTANCE,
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
            StarterCategory(
                "Shoulders",
                0xFFFB8C00.toInt(),
                listOf(
                    "Overhead Press" to WEIGHT_AND_REPS,
                    "Dumbbell Shoulder Press" to WEIGHT_AND_REPS,
                    "Lateral Raise" to WEIGHT_AND_REPS,
                    "Front Raise" to WEIGHT_AND_REPS,
                    "Reverse Fly" to WEIGHT_AND_REPS,
                    "Face Pull" to WEIGHT_AND_REPS,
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
            StarterCategory(
                "Triceps",
                0xFF00ACC1.toInt(),
                listOf(
                    "Close-Grip Bench Press" to WEIGHT_AND_REPS,
                    "Triceps Pushdown" to WEIGHT_AND_REPS,
                    "Overhead Triceps Extension" to WEIGHT_AND_REPS,
                    "Skull Crusher" to WEIGHT_AND_REPS,
                    "Dips" to REPS,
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
            StarterCategory(
                "Forearms",
                0xFF546E7A.toInt(),
                listOf(
                    "Dumbbell Wrist Curl" to WEIGHT_AND_REPS,
                    "Reverse Dumbbell Wrist Curl" to WEIGHT_AND_REPS,
                    "Barbell Wrist Curl" to WEIGHT_AND_REPS,
                    "Reverse Curl" to WEIGHT_AND_REPS,
                    "Farmer's Walk" to WEIGHT_AND_DISTANCE,
                    "Plate Pinch" to WEIGHT_AND_TIME,
                    "Dead Hang" to TIME,
                ),
            ),
            StarterCategory(
                "Glutes",
                0xFFD81B60.toInt(),
                listOf(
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

    /** The categories with ids 1, 2, 3, ... and the manual-order positions 0, 1, 2, ... of a new installation. */
    fun categories(): List<Category> =
        library.mapIndexed { index, category ->
            Category(id = index + 1L, name = category.name, color = category.color, position = index)
        }

    /** Every exercise, with ids 1, 2, 3, ... category by category, in the category of [categories]. */
    fun exercises(): List<Exercise> {
        var nextId = 1L
        return library.flatMapIndexed { index, category ->
            category.exercises.map { (name, type) ->
                Exercise(id = nextId++, name = name, categoryId = index + 1L, type = type)
            }
        }
    }
}
