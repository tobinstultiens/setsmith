package io.github.tobinstultiens.setsmith.core.data.db

import androidx.sqlite.SQLiteConnection

/**
 * The starter library as schema versions 1 to 16 seeded it, frozen for the migration tests: 8 categories,
 * alphabetical, and 46 exercises with their type codes, in the order they were inserted. Today's seed
 * (`StarterData`) has grown since (LIB-01, version 17), so a test of an older installation uses this copy.
 */
internal object FirstEditionStarterData {
    class Category(
        val name: String,
        val color: Int,
        /** Name and type code. */
        val exercises: List<Pair<String, String>>,
    )

    private const val W_R = "WEIGHT_AND_REPS"

    val categories: List<Category> =
        listOf(
            Category(
                "Abs",
                0xFFF9A825.toInt(),
                listOf(
                    "Crunch" to "REPS",
                    "Hanging Leg Raise" to "REPS",
                    "Plank" to "TIME",
                    "Cable Crunch" to W_R,
                    "Ab Wheel Rollout" to "REPS",
                    "Weighted Plank" to "WEIGHT_AND_TIME",
                ),
            ),
            Category(
                "Back",
                0xFF1E88E5.toInt(),
                listOf(
                    "Deadlift" to W_R,
                    "Pull-Up" to "REPS",
                    "Barbell Row" to W_R,
                    "Lat Pulldown" to W_R,
                    "Seated Cable Row" to W_R,
                    "One-Arm Dumbbell Row" to W_R,
                ),
            ),
            Category(
                "Biceps",
                0xFF8E24AA.toInt(),
                listOf(
                    "Barbell Curl" to W_R,
                    "Dumbbell Curl" to W_R,
                    "Hammer Curl" to W_R,
                    "Preacher Curl" to W_R,
                    "Cable Curl" to W_R,
                ),
            ),
            Category(
                "Cardio",
                0xFF43A047.toInt(),
                listOf(
                    "Running" to "DISTANCE_AND_TIME",
                    "Cycling" to "DISTANCE_AND_TIME",
                    "Rowing Machine" to "DISTANCE_AND_TIME",
                    "Walking" to "DISTANCE_AND_TIME",
                    "Swimming" to "DISTANCE_AND_TIME",
                    "Jump Rope" to "TIME",
                ),
            ),
            Category(
                "Chest",
                0xFFE53935.toInt(),
                listOf(
                    "Barbell Bench Press" to W_R,
                    "Incline Dumbbell Press" to W_R,
                    "Dumbbell Fly" to W_R,
                    "Cable Crossover" to W_R,
                    "Push-Up" to "REPS",
                ),
            ),
            Category(
                "Legs",
                0xFF6D4C41.toInt(),
                listOf(
                    "Barbell Squat" to W_R,
                    "Leg Press" to W_R,
                    "Romanian Deadlift" to W_R,
                    "Leg Extension" to W_R,
                    "Lying Leg Curl" to W_R,
                    "Standing Calf Raise" to W_R,
                    "Sled Push" to "WEIGHT_AND_DISTANCE",
                ),
            ),
            Category(
                "Shoulders",
                0xFFFB8C00.toInt(),
                listOf(
                    "Overhead Press" to W_R,
                    "Dumbbell Shoulder Press" to W_R,
                    "Lateral Raise" to W_R,
                    "Front Raise" to W_R,
                    "Reverse Fly" to W_R,
                    "Face Pull" to W_R,
                ),
            ),
            Category(
                "Triceps",
                0xFF00ACC1.toInt(),
                listOf(
                    "Close-Grip Bench Press" to W_R,
                    "Triceps Pushdown" to W_R,
                    "Overhead Triceps Extension" to W_R,
                    "Skull Crusher" to W_R,
                    "Dips" to "REPS",
                ),
            ),
        )

    /** 46. */
    val exerciseCount: Int = categories.sumOf { it.exercises.size }
}

/**
 * The starter categories and exercises with the SQL versions 1 and 2 seeded them with (categories had no
 * position yet).
 */
internal fun SQLiteConnection.insertStarterDataAsVersion1Did() {
    val insertCategory = prepare("INSERT INTO category (name, color) VALUES (?, ?)")
    val insertExercise =
        prepare("INSERT INTO exercise (category_id, name, type) SELECT MAX(id), ?, ? FROM category")
    try {
        FirstEditionStarterData.categories.forEach { category ->
            insertCategory.reset()
            insertCategory.bindText(1, category.name)
            insertCategory.bindLong(2, category.color.toLong())
            insertCategory.step()
            category.exercises.forEach { (name, type) ->
                insertExercise.reset()
                insertExercise.bindText(1, name)
                insertExercise.bindText(2, type)
                insertExercise.step()
            }
        }
    } finally {
        insertCategory.close()
        insertExercise.close()
    }
}

/**
 * The starter categories and exercises as versions 3 to 16 seeded them: as version 1 did, with each category at its
 * alphabetical position (which is its list position).
 */
internal fun SQLiteConnection.insertStarterDataAsVersion16Did() {
    val insertCategory = prepare("INSERT INTO category (name, color, position) VALUES (?, ?, ?)")
    val insertExercise =
        prepare("INSERT INTO exercise (category_id, name, type) SELECT MAX(id), ?, ? FROM category")
    try {
        FirstEditionStarterData.categories.forEachIndexed { position, category ->
            insertCategory.reset()
            insertCategory.bindText(1, category.name)
            insertCategory.bindLong(2, category.color.toLong())
            insertCategory.bindLong(index = 3, value = position.toLong())
            insertCategory.step()
            category.exercises.forEach { (name, type) ->
                insertExercise.reset()
                insertExercise.bindText(1, name)
                insertExercise.bindText(2, type)
                insertExercise.step()
            }
        }
    } finally {
        insertCategory.close()
        insertExercise.close()
    }
}
