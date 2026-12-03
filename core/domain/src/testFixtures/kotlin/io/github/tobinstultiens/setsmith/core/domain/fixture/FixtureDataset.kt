package io.github.tobinstultiens.setsmith.core.domain.fixture

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import java.time.LocalDate

/**
 * THE fixture dataset: logged sets with expected values worked out by hand, which every later calculation (graphs,
 * statistics, ...) is tested against as well (`docs/definition-of-done.md`). Documented in
 * `docs/calculations.md`, "Fixture dataset". Use [exercises] and [sets] to fill a fake or a database; the
 * `expected...` values say what the calculations must answer. Nothing here is computed with the code under test.
 *
 * Eleven exercises, one of every type and two of weight and reps, over August to November 2026. Every set has
 * `isPersonalRecord = false`: the marks are what the calculations produce, listed in [expectedRecordSetIds].
 *
 * Set ids: 1 to 20 and 29 to 32 are the bench press, 21 to 28 the squat, and the other exercises use
 * `exerciseId * 100 + n`. The sets 29 to 32 and, for the other exercises, those dated 29 August to 1 September or 4
 * to 5 September (305 to 308, 405 to 407, 704 to 706) were added for the exercise statistics (PRG-04): they give
 * the weeks around the end of August different contents, change no record, and are described, with the expected
 * statistics of every period, in [FixtureStatistics].
 *
 * ## Bench press (id 1, weight and reps, kilograms): the story of the numbers
 *
 * | id | date | weight x reps | what it shows |
 * |---|---|---|---|
 * | 1, 2 | 08-03 | 60 x 8, 60 x 8 | a tie: the earlier set (1) holds the 8-rep record, until 6 beats it |
 * | 3, 5 | 08-03, 08-10 | 70 x 5, 70 x 5 | a tie again, beaten by 72.5 x 5 (11) |
 * | 4, 8 | 08-10, 08-24 | 80 x 3, 90 x 3 | a progression: 90 holds the 3-rep record ... |
 * | 13 | 10-05 | 90 x 4 | ... until 90 x 4 has the same weight at more reps: the 3-rep record is **faded** |
 * | 6, 18 | 08-17, 11-16 | 62.5 x 8, 62.5 x 9 | the same weight at more reps fades the 8-rep record (6) |
 * | 7, 17 | 08-17, 11-09 | 85 x 1, 85 x 1 | a tie at one rep: 7 holds the record, but 90 x 3 fades it |
 * | 9, 10 | 09-07 | 50 x 10, 50 x 10 | a deload week (and a tie) |
 * | 12 | 09-21 | 85 x 4 | a record only until 13 beats it |
 * | 14 | 10-05 | 0 x 12 | bodyweight: no weight, so in no record and no estimate |
 * | 19, 20 | 11-23, 11-30 | 70 x 16, 70 x 16 | above the default rep cap (15); 19 holds, 20 is a tie |
 * | 15, 16 | 11-02 | 40 x 20, 20 x 30 | far above the rep cap |
 *
 * Actual records (the heaviest weight per rep count, the earliest of ties; see [benchActualRecords]): 1 rep 85
 * (set 7), 3 reps 90 (8), 4 reps 90 (13), 5 reps 72.5 (11), 8 reps 62.5 (6), 9 reps 62.5 (18), 10 reps 50 (9),
 * 16 reps 70 (19), 20 reps 40 (15), 30 reps 20 (16). A record is faded when the same or more weight was lifted at
 * more reps: 1 rep (90 x 3), 3 reps (90 x 4), 8 reps (62.5 x 9), 9 reps (70 x 16) and 10 reps (70 x 16) are. The
 * trophy sets are the records that are not faded: 13, 11, 19, 15 and 16.
 *
 * Estimates (Brzycki below 10 reps, Epley from 10; kg): 90 x 4 is 90 / (1.0278 - 0.0278 x 4) = 90 / 0.9166 =
 * 98.1890, the best of the sets with at most 15 reps (90 x 3 is 95.2986, 85 x 4 is 92.7340, 62.5 x 9 is 80.3755,
 * 80 x 3 is 84.7099); 70 x 16 would give 70 x (1 + 16 / 30) = 107.33 but is above the cap. With the cap at 3 reps
 * the best is 90 x 3 = 95.30 (set 8), with the cap at 1 rep 85 x 1 (set 7, the earlier of 7 and 17).
 *
 * ## Squat (id 2, weight and reps, pounds)
 *
 * The weights were typed in pounds, so the kilograms are the 4-decimal conversions (185 lb is 83.9146 kg, 205 lb
 * 92.9864, 225 lb 102.0583, 245 lb 111.1301, 255 lb 115.6661, 135 lb 61.2350). Records in lb: 3 reps 255 (27),
 * 5 reps 225 (23, a tie with 24; faded by 225 x 6), 6 reps 225 (28), 10 reps 135 (26). Trophies: 26, 27, 28. The
 * best estimate is 255 x 3: 115.6661 / 0.9444 = 122.4758 kg, shown as 270.01 lb.
 *
 * ## The other types
 *
 * One exercise each, with a tie for the earliest to win and, for weight and time, a set without weight: the
 * single best entry in the main measure is the trophy ([expectedRecordSetIds]).
 */
object FixtureDataset {
    private const val BENCH = 1L
    private const val SQUAT = 2L
    private const val RUN = 3L
    private const val FARMER_WALK = 4L
    private const val WEIGHTED_PLANK = 5L
    private const val BROAD_JUMPS = 6L
    private const val JUMPING_JACKS = 7L
    private const val SHRUGS = 8L
    private const val PUSH_UPS = 9L
    private const val SWIM = 10L
    private const val PLANK = 11L
    private val km = DistanceUnit.KILOMETRES
    private val miles = DistanceUnit.MILES

    val benchPress = Exercise(BENCH, "Bench press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    val squat =
        Exercise(
            SQUAT,
            "Back squat",
            categoryId = 1,
            type = ExerciseType.WEIGHT_AND_REPS,
            weightUnit = ExerciseWeightUnit.POUNDS,
        )
    val run = Exercise(RUN, "Run", categoryId = 2, type = ExerciseType.DISTANCE_AND_TIME)
    val farmerWalk = Exercise(FARMER_WALK, "Farmer walk", categoryId = 1, type = ExerciseType.WEIGHT_AND_DISTANCE)
    val weightedPlank = Exercise(WEIGHTED_PLANK, "Weighted plank", categoryId = 1, type = ExerciseType.WEIGHT_AND_TIME)
    val broadJumps = Exercise(BROAD_JUMPS, "Broad jumps", categoryId = 2, type = ExerciseType.REPS_AND_DISTANCE)
    val jumpingJacks = Exercise(JUMPING_JACKS, "Jumping jacks", categoryId = 2, type = ExerciseType.REPS_AND_TIME)
    val shrugs = Exercise(SHRUGS, "Shrugs", categoryId = 1, type = ExerciseType.WEIGHT)
    val pushUps = Exercise(PUSH_UPS, "Push-ups", categoryId = 1, type = ExerciseType.REPS)
    val swim = Exercise(SWIM, "Swim", categoryId = 2, type = ExerciseType.DISTANCE)
    val plank = Exercise(PLANK, "Plank", categoryId = 1, type = ExerciseType.TIME)

    val exercises: List<Exercise> =
        listOf(
            benchPress,
            squat,
            run,
            farmerWalk,
            weightedPlank,
            broadJumps,
            jumpingJacks,
            shrugs,
            pushUps,
            swim,
            plank,
        )

    private fun date(
        month: Int,
        day: Int,
    ) = LocalDate.of(2026, month, day)

    private fun lifted(
        id: Long,
        exerciseId: Long,
        date: LocalDate,
        order: Int,
        weightKg: Double,
        reps: Int,
    ) = WorkoutSet(id = id, exerciseId = exerciseId, date = date, order = order, weightKg = weightKg, reps = reps)

    private fun other(
        id: Long,
        exerciseId: Long,
        date: LocalDate,
        weightKg: Double = 0.0,
        reps: Int = 0,
        distanceMetres: Double = 0.0,
        durationSeconds: Long = 0,
        distanceUnit: DistanceUnit = DistanceUnit.METRES,
    ) = WorkoutSet(
        id = id,
        exerciseId = exerciseId,
        date = date,
        order = 1,
        weightKg = weightKg,
        reps = reps,
        distanceMetres = distanceMetres,
        distanceUnit = distanceUnit,
        durationSeconds = durationSeconds,
    )

    /** The bench press sets, oldest first. */
    val benchSets: List<WorkoutSet> =
        listOf(
            lifted(1, BENCH, date(8, 3), 1, 60.0, 8),
            lifted(2, BENCH, date(8, 3), 2, 60.0, 8),
            lifted(3, BENCH, date(8, 3), 3, 70.0, 5),
            lifted(4, BENCH, date(8, 10), 1, 80.0, 3),
            lifted(5, BENCH, date(8, 10), 2, 70.0, 5),
            lifted(6, BENCH, date(8, 17), 1, 62.5, 8),
            lifted(7, BENCH, date(8, 17), 2, 85.0, 1),
            lifted(8, BENCH, date(8, 24), 1, 90.0, 3),
            lifted(9, BENCH, date(9, 7), 1, 50.0, 10),
            lifted(10, BENCH, date(9, 7), 2, 50.0, 10),
            lifted(11, BENCH, date(9, 14), 1, 72.5, 5),
            lifted(12, BENCH, date(9, 21), 1, 85.0, 4),
            lifted(13, BENCH, date(10, 5), 1, 90.0, 4),
            lifted(14, BENCH, date(10, 5), 2, 0.0, 12),
            lifted(15, BENCH, date(11, 2), 1, 40.0, 20),
            lifted(16, BENCH, date(11, 2), 2, 20.0, 30),
            lifted(17, BENCH, date(11, 9), 1, 85.0, 1),
            lifted(18, BENCH, date(11, 16), 1, 62.5, 9),
            lifted(19, BENCH, date(11, 23), 1, 70.0, 16),
            lifted(20, BENCH, date(11, 30), 1, 70.0, 16),
            // The week around the end of August (statistics, see the class comment): light sets that change no record.
            lifted(29, BENCH, date(8, 29), 1, 60.0, 8),
            lifted(30, BENCH, date(8, 30), 1, 55.0, 8),
            lifted(31, BENCH, date(8, 31), 1, 65.0, 5),
            lifted(32, BENCH, date(8, 31), 2, 65.0, 5),
        )

    /** The squat sets, oldest first; the weights were typed in pounds (see the class comment for the kilograms). */
    val squatSets: List<WorkoutSet> =
        listOf(
            lifted(21, SQUAT, date(8, 4), 1, 83.9146, 5),
            lifted(22, SQUAT, date(8, 4), 2, 92.9864, 5),
            lifted(23, SQUAT, date(8, 11), 1, 102.0583, 5),
            lifted(24, SQUAT, date(8, 11), 2, 102.0583, 5),
            lifted(25, SQUAT, date(8, 18), 1, 111.1301, 3),
            lifted(26, SQUAT, date(9, 1), 1, 61.235, 10),
            lifted(27, SQUAT, date(10, 6), 1, 115.6661, 3),
            lifted(28, SQUAT, date(10, 13), 1, 102.0583, 6),
        )

    /** The sets of the nine other exercises; the tie of each is a later set with the same main measure. */
    val otherSets: List<WorkoutSet> =
        listOf(
            other(301, RUN, date(8, 5), distanceMetres = 5000.0, durationSeconds = 1800),
            other(302, RUN, date(9, 2), distanceMetres = 5000.0, durationSeconds = 1700),
            other(303, RUN, date(10, 7), distanceMetres = 10000.0, durationSeconds = 4000),
            other(304, RUN, date(11, 4), distanceMetres = 10000.0, durationSeconds = 3900),
            // The week around the end of August: the units differ (m, km, mi, km), 4.5 km is the most recent.
            other(305, RUN, date(8, 30), distanceMetres = 3000.0, durationSeconds = 900, distanceUnit = km),
            other(306, RUN, date(8, 31), distanceMetres = 3218.688, durationSeconds = 1200, distanceUnit = miles),
            other(307, RUN, date(9, 4), distanceMetres = 4500.0, durationSeconds = 1500, distanceUnit = km),
            other(308, RUN, date(8, 29), distanceMetres = 1600.0, durationSeconds = 480),
            other(401, FARMER_WALK, date(8, 6), weightKg = 40.0, distanceMetres = 50.0),
            other(402, FARMER_WALK, date(9, 3), weightKg = 50.0, distanceMetres = 20.0),
            other(403, FARMER_WALK, date(10, 8), weightKg = 50.0, distanceMetres = 30.0),
            other(404, FARMER_WALK, date(11, 5), weightKg = 45.0, distanceMetres = 100.0),
            other(405, FARMER_WALK, date(8, 30), weightKg = 40.0, distanceMetres = 60.0),
            other(406, FARMER_WALK, date(8, 31), weightKg = 45.0, distanceMetres = 25.0),
            other(407, FARMER_WALK, date(9, 5), weightKg = 45.0, distanceMetres = 60.0),
            other(501, WEIGHTED_PLANK, date(8, 7), weightKg = 10.0, durationSeconds = 60),
            other(502, WEIGHTED_PLANK, date(9, 4), weightKg = 0.0, durationSeconds = 90),
            other(503, WEIGHTED_PLANK, date(10, 9), weightKg = 15.0, durationSeconds = 45),
            other(504, WEIGHTED_PLANK, date(11, 6), weightKg = 15.0, durationSeconds = 60),
            other(601, BROAD_JUMPS, date(8, 8), reps = 10, distanceMetres = 100.0),
            other(602, BROAD_JUMPS, date(9, 5), reps = 12, distanceMetres = 50.0),
            other(603, BROAD_JUMPS, date(10, 10), reps = 12, distanceMetres = 80.0),
            other(604, BROAD_JUMPS, date(11, 7), reps = 8, distanceMetres = 200.0),
            other(701, JUMPING_JACKS, date(8, 9), reps = 50, durationSeconds = 60),
            other(702, JUMPING_JACKS, date(9, 6), reps = 80, durationSeconds = 120),
            other(703, JUMPING_JACKS, date(10, 11), reps = 80, durationSeconds = 100),
            other(704, JUMPING_JACKS, date(8, 31), reps = 40, durationSeconds = 45),
            other(705, JUMPING_JACKS, date(9, 1), reps = 60, durationSeconds = 75),
            other(706, JUMPING_JACKS, date(8, 29), reps = 60, durationSeconds = 100),
            other(801, SHRUGS, date(8, 10), weightKg = 100.0),
            other(802, SHRUGS, date(9, 7), weightKg = 120.0),
            other(803, SHRUGS, date(10, 12), weightKg = 120.0),
            other(901, PUSH_UPS, date(8, 11), reps = 20),
            other(902, PUSH_UPS, date(9, 8), reps = 35),
            other(903, PUSH_UPS, date(10, 13), reps = 30),
            other(904, PUSH_UPS, date(11, 9), reps = 35),
            other(1001, SWIM, date(8, 12), distanceMetres = 400.0),
            other(1002, SWIM, date(9, 9), distanceMetres = 1500.0),
            other(1003, SWIM, date(10, 14), distanceMetres = 1000.0),
            other(1004, SWIM, date(11, 10), distanceMetres = 1500.0),
            other(1101, PLANK, date(8, 13), durationSeconds = 60),
            other(1102, PLANK, date(9, 10), durationSeconds = 120),
            other(1103, PLANK, date(10, 15), durationSeconds = 90),
            other(1104, PLANK, date(11, 11), durationSeconds = 120),
        )

    /** Every set of the dataset, of every exercise. */
    val sets: List<WorkoutSet> = benchSets + squatSets + otherSets

    /** The sets of [exercise]. */
    fun setsOf(exercise: Exercise): List<WorkoutSet> = sets.filter { it.exerciseId == exercise.id }

    /** The ids of the sets that carry the trophy, per exercise id: the answer of `PersonalRecords.recordSetIds`. */
    val expectedRecordSetIdsByExercise: Map<Long, Set<Long>> =
        mapOf(
            BENCH to setOf(11L, 13L, 15L, 16L, 19L),
            SQUAT to setOf(26L, 27L, 28L),
            RUN to setOf(303L),
            FARMER_WALK to setOf(402L),
            WEIGHTED_PLANK to setOf(503L),
            BROAD_JUMPS to setOf(602L),
            JUMPING_JACKS to setOf(702L),
            SHRUGS to setOf(802L),
            PUSH_UPS to setOf(902L),
            SWIM to setOf(1002L),
            PLANK to setOf(1102L),
        )

    /** The ids of all trophy sets of the dataset. */
    val expectedRecordSetIds: Set<Long> = expectedRecordSetIdsByExercise.values.flatten().toSet()

    /** One expected actual record: [reps], the holding set, its weight in the unit the exercise shows, and fading. */
    data class ExpectedActual(
        val reps: Int,
        val setId: Long,
        val shownWeight: Double,
        val isFaded: Boolean,
    )

    /** The actual records of the bench press over its whole history, in kilograms. */
    val benchActualRecords: List<ExpectedActual> =
        listOf(
            ExpectedActual(1, 7, 85.0, isFaded = true),
            ExpectedActual(3, 8, 90.0, isFaded = true),
            ExpectedActual(4, 13, 90.0, isFaded = false),
            ExpectedActual(5, 11, 72.5, isFaded = false),
            ExpectedActual(8, 6, 62.5, isFaded = true),
            ExpectedActual(9, 18, 62.5, isFaded = true),
            ExpectedActual(10, 9, 50.0, isFaded = true),
            ExpectedActual(16, 19, 70.0, isFaded = false),
            ExpectedActual(20, 15, 40.0, isFaded = false),
            ExpectedActual(30, 16, 20.0, isFaded = false),
        )

    /** The actual records of the squat, shown in pounds. */
    val squatActualRecords: List<ExpectedActual> =
        listOf(
            ExpectedActual(3, 27, 255.0, isFaded = false),
            ExpectedActual(5, 23, 225.0, isFaded = true),
            ExpectedActual(6, 28, 225.0, isFaded = false),
            ExpectedActual(10, 26, 135.0, isFaded = false),
        )

    /** The bench press records from 1 September to 30 September: only 09-07 to 09-21 count (sets 9 to 12). */
    val benchActualRecordsInSeptember: List<ExpectedActual> =
        listOf(
            ExpectedActual(4, 12, 85.0, isFaded = false),
            ExpectedActual(5, 11, 72.5, isFaded = false),
            ExpectedActual(10, 9, 50.0, isFaded = false),
        )

    /** The bench press records from 1 November on (sets 15 to 20). */
    val benchActualRecordsFromNovember: List<ExpectedActual> =
        listOf(
            ExpectedActual(1, 17, 85.0, isFaded = false),
            ExpectedActual(9, 18, 62.5, isFaded = true),
            ExpectedActual(16, 19, 70.0, isFaded = false),
            ExpectedActual(20, 15, 40.0, isFaded = false),
            ExpectedActual(30, 16, 20.0, isFaded = false),
        )

    /** The estimated records the bench press shows with the default cap (15): 1RM to 15RM in kg, from 98.1890. */
    val benchEstimatedKg: List<Double> =
        listOf(98.19, 95.46, 92.73, 90.0, 87.27, 84.54, 81.81, 79.08, 76.35, 73.64, 71.85, 70.13, 68.5, 66.95, 65.46)

    /** The squat's estimated records in pounds, from 122.4758 kg = 270.01 lb. */
    val squatEstimatedLb: List<Double> =
        listOf(
            270.01,
            262.51,
            255.0,
            247.49,
            239.99,
            232.48,
            224.97,
            217.47,
            209.96,
            202.51,
            197.57,
            192.87,
            188.38,
            184.1,
            180.01,
        )
}
