package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection

/**
 * Version 17 brings the larger built-in exercise library (LIB-01) to an installed app. No table changes: it only
 * inserts rows, once, in the transaction that also raises the version, so an interrupted upgrade leaves version 16
 * untouched.
 *
 * Names are compared as the app compares them: without surrounding whitespace and ignoring case (SQLite's `LOWER`
 * folds ASCII letters only, and every name below is ASCII).
 *
 * 1. The categories Forearms and Glutes, in that order, each unless a category of that name exists (one that does is
 *    used as it is, colour and place included). A new one goes after all others in the manual order (the highest
 *    position plus one), with a palette colour no starter category has: blue grey for Forearms, pink for Glutes.
 * 2. Every exercise of [EXERCISES], in list order, unless an exercise of that name exists in any category, into the
 *    category of the list's category name; when several categories have that name, the first in the manual order.
 *    An exercise whose category the user no longer has under that name (renamed or deleted) is skipped: no category
 *    is recreated, and nothing goes into another one.
 *
 * Nothing else is written: no existing row changes, and a new exercise gets exactly what the seed gives a starter
 * exercise (its category, name and type, every other column its default: no notes, no link, the app's unit,
 * increment, rest time and bar, no default graph, not a favourite). On a database with the untouched starter data the
 * result is, row for row and id for id, what a new installation gets from `StarterData`.
 *
 * Written out as it was at version 17 instead of reusing the seed: a later change to the seed does not change what
 * this step adds. `SetsmithDatabaseMigration16To17Test` checks it, with user data in the way.
 */
internal object Migration16To17 : Migration(startVersion = 16, endVersion = 17) {
    private const val WEIGHT_AND_REPS = "WEIGHT_AND_REPS"
    private const val WEIGHT_AND_DISTANCE = "WEIGHT_AND_DISTANCE"
    private const val WEIGHT_AND_TIME = "WEIGHT_AND_TIME"
    private const val DISTANCE_AND_TIME = "DISTANCE_AND_TIME"
    private const val REPS = "REPS"
    private const val TIME = "TIME"

    /** The categories added when missing, in this order, with their ARGB colours (blue grey, pink). */
    private val CATEGORIES =
        listOf(
            "Forearms" to -11243910,
            "Glutes" to -2614432,
        )

    /** A stored name, without surrounding spaces, tabs or line breaks, in lower case. */
    private fun normalized(column: String) = "LOWER(TRIM($column, char(32, 9, 10, 13)))"

    /** ?1 the name, ?2 the colour. */
    private val INSERT_CATEGORY =
        "INSERT INTO category (name, color, position) " +
            "SELECT ?1, ?2, (SELECT COALESCE(MAX(position), -1) + 1 FROM category) " +
            "WHERE NOT EXISTS (SELECT 1 FROM category WHERE ${normalized("category.name")} = LOWER(?1))"

    /** ?1 the category's name, ?2 the exercise's name, ?3 its type code. */
    private val INSERT_EXERCISE =
        "INSERT INTO exercise (category_id, name, type) " +
            "SELECT category.id, ?2, ?3 FROM category " +
            "WHERE ${normalized("category.name")} = LOWER(?1) " +
            "AND NOT EXISTS (SELECT 1 FROM exercise WHERE ${normalized("exercise.name")} = LOWER(?2)) " +
            "ORDER BY category.position, category.id LIMIT 1"

    /** The exercises LIB-01 adds, by category name, in the order they are inserted. */
    private val EXERCISES: List<Pair<String, List<Pair<String, String>>>> =
        listOf(
            "Abs" to
                listOf(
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
            "Back" to
                listOf(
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
            "Biceps" to
                listOf(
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
            "Cardio" to
                listOf(
                    "Treadmill Run" to DISTANCE_AND_TIME,
                    "Stationary Bike" to DISTANCE_AND_TIME,
                    "Elliptical Trainer" to DISTANCE_AND_TIME,
                    "Hiking" to DISTANCE_AND_TIME,
                    "Stair Climber" to TIME,
                    "Battle Ropes" to TIME,
                    "Burpee" to REPS,
                ),
            "Chest" to
                listOf(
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
            "Legs" to
                listOf(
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
            "Shoulders" to
                listOf(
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
            "Triceps" to
                listOf(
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
            "Forearms" to
                listOf(
                    "Dumbbell Wrist Curl" to WEIGHT_AND_REPS,
                    "Reverse Dumbbell Wrist Curl" to WEIGHT_AND_REPS,
                    "Barbell Wrist Curl" to WEIGHT_AND_REPS,
                    "Reverse Curl" to WEIGHT_AND_REPS,
                    "Farmer's Walk" to WEIGHT_AND_DISTANCE,
                    "Plate Pinch" to WEIGHT_AND_TIME,
                    "Dead Hang" to TIME,
                ),
            "Glutes" to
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
        )

    override suspend fun migrate(connection: SQLiteConnection) {
        connection.prepare(INSERT_CATEGORY).use { insert ->
            CATEGORIES.forEach { (name, color) ->
                insert.reset()
                insert.bindText(1, name)
                insert.bindLong(2, color.toLong())
                insert.step()
            }
        }
        connection.prepare(INSERT_EXERCISE).use { insert ->
            EXERCISES.forEach { (category, exercises) ->
                exercises.forEach { (name, type) ->
                    insert.reset()
                    insert.bindText(1, category)
                    insert.bindText(2, name)
                    insert.bindText(index = 3, value = type)
                    insert.step()
                }
            }
        }
    }
}
