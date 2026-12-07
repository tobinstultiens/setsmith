package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import java.util.Locale

/**
 * Version 18 gives every exercise the equipment it can be done with (EQP-01), in the transaction that also raises the
 * version, so an interrupted upgrade leaves version 17 untouched:
 *
 * 1. The column `exercise.equipment`: the codes of the set, joined by commas in the order of [ORDER], empty for none
 *    ("Other"). Every exercise starts with none.
 * 2. Every exercise whose name is exactly a name of the built-in library ([LIBRARY]: same letters, same case, no
 *    extra spaces) gets that exercise's equipment, whichever category it is in.
 * 3. Every other exercise (one of the user's own, or a library exercise the user renamed) gets the guess from its name
 *    ([guess]); a name that names no equipment keeps none.
 *
 * Nothing else is written: no other column, no other table, no row added or deleted, so a library exercise the user
 * deleted stays deleted. On a database with the untouched starter data the result is, row for row, what a new
 * installation gets from `StarterData`.
 *
 * Written out as it was at version 18 instead of reusing the seed, `EquipmentCodes` or `EquipmentGuess`: a later change
 * to them does not change what this step writes. `SetsmithDatabaseMigration17To18Test` checks that [LIBRARY] is the
 * seed's equipment and [guess] gives what `EquipmentGuess` gives, on a list of names.
 */
internal object Migration17To18 : Migration(startVersion = 17, endVersion = 18) {
    /** The codes, in the order a stored text lists them. */
    private val ORDER = listOf("dumbbell", "barbell", "machine", "cable", "bodyweight", "kettlebell")

    /** Before and after a whole word: no letter and no digit. */
    private const val NOT_IN_WORD = "[\\p{L}\\p{N}]"

    /** The words of the guess, in lower case, with the code each gives. */
    private val WORDS: List<Pair<Regex, String>> =
        listOf(
            "dumbbell" to "dumbbell",
            "barbell" to "barbell",
            "ez[- ]bar" to "barbell",
            "kettlebell" to "kettlebell",
            "cable" to "cable",
            "machine" to "machine",
            "smith" to "machine",
        ).map { (word, code) -> Regex("(?<!$NOT_IN_WORD)(?:$word)(?!$NOT_IN_WORD)") to code }

    /** The equipment of every exercise of the built-in library at version 18, by name, as stored. */
    internal val LIBRARY: Map<String, String> =
        mapOf(
            // Abs
            "Crunch" to "bodyweight",
            "Hanging Leg Raise" to "bodyweight",
            "Plank" to "bodyweight",
            "Cable Crunch" to "cable",
            "Ab Wheel Rollout" to "",
            "Weighted Plank" to "bodyweight",
            "Sit-Up" to "bodyweight",
            "Decline Crunch" to "bodyweight",
            "Bicycle Crunch" to "bodyweight",
            "Reverse Crunch" to "bodyweight",
            "Lying Leg Raise" to "bodyweight",
            "Hanging Knee Raise" to "bodyweight",
            "Mountain Climber" to "bodyweight",
            "Dead Bug" to "bodyweight",
            "Russian Twist" to "bodyweight",
            "Weighted Crunch" to "bodyweight",
            "Dumbbell Side Bend" to "dumbbell",
            "Cable Woodchop" to "cable",
            "Pallof Press" to "cable",
            "Side Plank" to "bodyweight",
            // Back
            "Deadlift" to "barbell",
            "Pull-Up" to "bodyweight",
            "Barbell Row" to "barbell",
            "Lat Pulldown" to "machine,cable",
            "Seated Cable Row" to "cable",
            "One-Arm Dumbbell Row" to "dumbbell",
            "Chin-Up" to "bodyweight",
            "Inverted Row" to "bodyweight",
            "Weighted Pull-Up" to "bodyweight",
            "Bent-Over Dumbbell Row" to "dumbbell",
            "Chest-Supported Dumbbell Row" to "dumbbell",
            "Renegade Row" to "dumbbell,kettlebell",
            "Dumbbell Deadlift" to "dumbbell",
            "Dumbbell Shrug" to "dumbbell",
            "Barbell Shrug" to "barbell",
            "T-Bar Row" to "barbell,machine",
            "Machine Row" to "machine",
            "Single-Arm Cable Row" to "cable",
            "Close-Grip Lat Pulldown" to "machine,cable",
            "Straight-Arm Pulldown" to "cable",
            "Rack Pull" to "barbell",
            "Good Morning" to "barbell",
            "Back Extension" to "machine,bodyweight",
            // Biceps
            "Barbell Curl" to "barbell",
            "Dumbbell Curl" to "dumbbell",
            "Hammer Curl" to "dumbbell",
            "Preacher Curl" to "barbell",
            "Cable Curl" to "cable",
            "Alternating Dumbbell Curl" to "dumbbell",
            "Incline Dumbbell Curl" to "dumbbell",
            "Concentration Curl" to "dumbbell",
            "Dumbbell Preacher Curl" to "dumbbell",
            "Cross-Body Hammer Curl" to "dumbbell",
            "Zottman Curl" to "dumbbell",
            "Spider Curl" to "dumbbell,barbell",
            "EZ-Bar Curl" to "barbell",
            "Rope Hammer Curl" to "cable",
            "Machine Curl" to "machine",
            // Cardio
            "Running" to "bodyweight",
            "Cycling" to "",
            "Rowing Machine" to "machine",
            "Walking" to "bodyweight",
            "Swimming" to "bodyweight",
            "Jump Rope" to "",
            "Treadmill Run" to "machine",
            "Stationary Bike" to "machine",
            "Elliptical Trainer" to "machine",
            "Hiking" to "bodyweight",
            "Stair Climber" to "machine",
            "Battle Ropes" to "",
            "Burpee" to "bodyweight",
            // Chest
            "Barbell Bench Press" to "barbell",
            "Incline Dumbbell Press" to "dumbbell",
            "Dumbbell Fly" to "dumbbell",
            "Cable Crossover" to "cable",
            "Push-Up" to "bodyweight",
            "Dumbbell Bench Press" to "dumbbell",
            "Decline Dumbbell Press" to "dumbbell",
            "Dumbbell Floor Press" to "dumbbell",
            "Dumbbell Squeeze Press" to "dumbbell",
            "Incline Dumbbell Fly" to "dumbbell",
            "Dumbbell Pullover" to "dumbbell",
            "Incline Barbell Bench Press" to "barbell",
            "Decline Barbell Bench Press" to "barbell",
            "Smith Machine Bench Press" to "machine",
            "Machine Chest Press" to "machine",
            "Pec Deck" to "machine",
            "Low Cable Fly" to "cable",
            "Weighted Push-Up" to "bodyweight",
            "Incline Push-Up" to "bodyweight",
            "Decline Push-Up" to "bodyweight",
            "Chest Dip" to "bodyweight",
            // Forearms
            "Dumbbell Wrist Curl" to "dumbbell",
            "Reverse Dumbbell Wrist Curl" to "dumbbell",
            "Barbell Wrist Curl" to "barbell",
            "Reverse Curl" to "barbell",
            "Farmer's Walk" to "dumbbell,kettlebell",
            "Plate Pinch" to "",
            "Dead Hang" to "bodyweight",
            // Glutes
            "Hip Thrust" to "barbell",
            "Dumbbell Hip Thrust" to "dumbbell",
            "Glute Bridge" to "bodyweight",
            "Single-Leg Glute Bridge" to "bodyweight",
            "Cable Glute Kickback" to "cable",
            "Cable Pull-Through" to "cable",
            "Hip Abduction Machine" to "machine",
            "Kettlebell Swing" to "kettlebell",
            // Legs
            "Barbell Squat" to "barbell",
            "Leg Press" to "machine",
            "Romanian Deadlift" to "barbell",
            "Leg Extension" to "machine",
            "Lying Leg Curl" to "machine",
            "Standing Calf Raise" to "machine,bodyweight",
            "Sled Push" to "",
            "Front Squat" to "barbell",
            "Goblet Squat" to "dumbbell,kettlebell",
            "Dumbbell Squat" to "dumbbell",
            "Bulgarian Split Squat" to "dumbbell,bodyweight",
            "Dumbbell Lunge" to "dumbbell",
            "Walking Lunge" to "dumbbell,bodyweight",
            "Reverse Lunge" to "dumbbell,bodyweight",
            "Dumbbell Step-Up" to "dumbbell",
            "Dumbbell Romanian Deadlift" to "dumbbell",
            "Single-Leg Romanian Deadlift" to "dumbbell,kettlebell",
            "Stiff-Leg Deadlift" to "barbell",
            "Sumo Deadlift" to "barbell",
            "Hack Squat" to "machine",
            "Smith Machine Squat" to "machine",
            "Seated Leg Curl" to "machine",
            "Seated Calf Raise" to "machine",
            "Dumbbell Calf Raise" to "dumbbell",
            "Hip Adduction Machine" to "machine",
            "Bodyweight Squat" to "bodyweight",
            "Pistol Squat" to "bodyweight",
            "Box Jump" to "bodyweight",
            "Wall Sit" to "bodyweight",
            // Shoulders
            "Overhead Press" to "barbell",
            "Dumbbell Shoulder Press" to "dumbbell",
            "Lateral Raise" to "dumbbell",
            "Front Raise" to "dumbbell",
            "Reverse Fly" to "dumbbell",
            "Face Pull" to "cable",
            "Arnold Press" to "dumbbell",
            "Push Press" to "barbell",
            "Machine Shoulder Press" to "machine",
            "Landmine Press" to "barbell",
            "Cable Lateral Raise" to "cable",
            "Upright Row" to "barbell",
            "Dumbbell Upright Row" to "dumbbell",
            "Rear Delt Machine Fly" to "machine",
            "Dumbbell Y-Raise" to "dumbbell",
            "Dumbbell External Rotation" to "dumbbell",
            "Pike Push-Up" to "bodyweight",
            "Handstand Push-Up" to "bodyweight",
            // Triceps
            "Close-Grip Bench Press" to "barbell",
            "Triceps Pushdown" to "cable",
            "Overhead Triceps Extension" to "dumbbell",
            "Skull Crusher" to "barbell",
            "Dips" to "bodyweight",
            "Dumbbell Triceps Kickback" to "dumbbell",
            "Dumbbell Skull Crusher" to "dumbbell",
            "Single-Arm Dumbbell Triceps Extension" to "dumbbell",
            "Rope Pushdown" to "cable",
            "Overhead Cable Extension" to "cable",
            "Machine Triceps Extension" to "machine",
            "Weighted Dips" to "bodyweight",
            "Bench Dip" to "bodyweight",
            "Diamond Push-Up" to "bodyweight",
        )

    /**
     * The guess from a [name] that is not in [LIBRARY], as stored: in any letter case, the whole word "dumbbell" gives
     * dumbbell, "barbell", "ez-bar" or "ez bar" barbell, "kettlebell" kettlebell, "cable" cable, "machine" or "smith"
     * machine; several words give several, none gives the empty text. A whole word has no letter or digit right before
     * or after it.
     */
    internal fun guess(name: String): String {
        val lower = name.lowercase(Locale.ROOT)
        val codes = WORDS.filter { (word, _) -> word.containsMatchIn(lower) }.map { it.second }.toSet()
        return ORDER.filter { it in codes }.joinToString(",")
    }

    /** What step 2 or 3 stores for an exercise named [name]. */
    internal fun equipmentOf(name: String): String = LIBRARY[name] ?: guess(name)

    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `exercise` ADD COLUMN `equipment` TEXT NOT NULL DEFAULT ''")
        // Read every exercise first, then write: no statement reads the table while it is being changed.
        val exercises =
            connection.prepare("SELECT id, name FROM exercise ORDER BY id").use { select ->
                buildList { while (select.step()) add(select.getLong(0) to select.getText(1)) }
            }
        connection.prepare("UPDATE exercise SET equipment = ?1 WHERE id = ?2").use { update ->
            exercises.forEach { (id, name) ->
                val equipment = equipmentOf(name)
                if (equipment.isNotEmpty()) {
                    update.reset()
                    update.bindText(1, equipment)
                    update.bindLong(2, id)
                    update.step()
                }
            }
        }
    }
}
