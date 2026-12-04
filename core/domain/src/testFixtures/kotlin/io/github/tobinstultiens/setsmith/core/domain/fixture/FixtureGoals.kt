package io.github.tobinstultiens.setsmith.core.domain.fixture

import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import java.time.LocalDate

/**
 * The expected current values of exercise goals (PRG-07) on [FixtureDataset], worked out by hand from the sets listed
 * there; nothing here is computed by the code under test. It adds no set.
 *
 * Bench press (kg), every set as weight x reps and its weight x reps:
 *
 * | date | sets (id: weight x reps = volume) | day volume | day reps |
 * |---|---|---|---|
 * | 08-03 | 1: 60 x 8 = 480, 2: 60 x 8 = 480, 3: 70 x 5 = 350 | 1310 | 21 |
 * | 08-10 | 4: 80 x 3 = 240, 5: 70 x 5 = 350 | 590 | 8 |
 * | 08-17 | 6: 62.5 x 8 = 500, 7: 85 x 1 = 85 | 585 | 9 |
 * | 08-24 | 8: 90 x 3 = 270 | 270 | 3 |
 * | 08-29, 08-30 | 29: 60 x 8 = 480; 30: 55 x 8 = 440 | 480; 440 | 8; 8 |
 * | 08-31 | 31: 65 x 5 = 325, 32: 65 x 5 = 325 | 650 | 10 |
 * | 09-07 | 9: 50 x 10 = 500, 10: 50 x 10 = 500 | 1000 | 20 |
 * | 09-14, 09-21 | 11: 72.5 x 5 = 362.5; 12: 85 x 4 = 340 | 362.5; 340 | 5; 4 |
 * | 10-05 | 13: 90 x 4 = 360, 14: 0 x 12 = 0 | 360 | 16 |
 * | 11-02 | 15: 40 x 20 = 800, 16: 20 x 30 = 600 | 1400 | 50 |
 * | 11-09, 11-16 | 17: 85 x 1 = 85; 18: 62.5 x 9 = 562.5 | 85; 562.5 | 1; 9 |
 * | 11-23, 11-30 | 19: 70 x 16 = 1120; 20: 70 x 16 = 1120 | 1120; 1120 | 16; 16 |
 *
 * Estimates (Brzycki below 10 reps, Epley from 10): 90 x 4 = 90 / 0.9166 = 98.1890, 90 x 3 = 90 / 0.9444 = 95.2986,
 * 85 x 4 = 92.7340, 85 x 1 = 85, 80 x 3 = 84.7099, 72.5 x 5 = 72.5 / 0.8888 = 81.5707, 62.5 x 9 = 80.3755, 60 x 8 =
 * 74.4972, 50 x 10 = 50 x 4 / 3 = 66.6667; 70 x 16, 40 x 20 and 20 x 30 are above the default rep cap of 15.
 *
 * Squat (typed in pounds): the heaviest set is 255 lb (27, 115.6661 kg); the best estimate 255 x 3 = 122.4758 kg
 * (270.01 lb); the best day 08-11, 2 x 225 lb x 5 = 1020.583 kg (2250.00 lb); the largest set volume 135 lb x 10 =
 * 612.35 kg (26), just above 225 lb x 6 = 612.3498 kg (28).
 *
 * The other exercises have one set a day, so a day's total is that set: run 10 km on 10-07 and 11-04 (10-07 is
 * earlier) and 4000 s on 10-07; farmer walk 100 m on 11-05; weighted plank 90 s on 09-04; broad jumps 12 reps on
 * 09-05 and 10-10 (09-05) and 200 m on 11-07; jumping jacks 80 reps on 09-06 and 10-11 (09-06) and 120 s on 09-06;
 * push-ups 35 on 09-08 and 11-09 (09-08); swim 1500 m on 09-09 and 11-10 (09-09); plank 120 s on 09-10 and 11-11
 * (09-10).
 *
 * Max weight of the types that record a weight but no reps, where every set with a weight counts:
 * shrugs (weight only) 100 kg (801, 08-10), 120 kg (802, 09-07), 120 kg (803, 10-12): 802, the earlier of the tie;
 * from 10-01 only 803. Farmer walk (weight and distance) 40 (401), 50 (402, 09-03), 50 (403, 10-08), 45 (404),
 * 40 (405), 45 (406), 45 (407): 402; from 10-01 to 11-30 403. Weighted plank (weight and time) 10 (501), 0 (502),
 * 15 (503, 10-09), 15 (504, 11-06): 503; 502 alone (09-04, no weight) gives nothing. These are also the record sets
 * of `FixtureDataset.expectedRecordSetIds`.
 */
object FixtureGoals {
    /**
     * One goal and what its current value must be: [value] in stored units (kilograms, reps, metres, seconds), and
     * either the set [setId] behind it (a set-based type) or the day [day] with its sets [daySetIds] in set order (a
     * workout-based type). All null when the goal has no current value. [repCap] is the estimated 1RM's setting.
     */
    data class Case(
        val name: String,
        val exercise: Exercise,
        val goal: Goal,
        val value: Double?,
        val setId: Long? = null,
        val day: LocalDate? = null,
        val daySetIds: List<Long> = emptyList(),
        val repCap: Int = 15,
    )

    private fun date(
        month: Int,
        day: Int,
    ) = LocalDate.of(2026, month, day)

    private val bench = FixtureDataset.benchPress

    private fun bench(
        type: GoalType,
        start: LocalDate? = null,
        end: LocalDate? = null,
    ) = Goal(exerciseId = bench.id, type = type, target = 1.0, start = start, end = end)

    private fun goal(
        exercise: Exercise,
        type: GoalType,
    ) = Goal(exerciseId = exercise.id, type = type, target = 1.0)

    /** Every goal type of the bench press over its whole history. */
    val benchAllTime: List<Case> =
        listOf(
            Case("bench 1RM", bench, bench(GoalType.ESTIMATED_ONE_REP_MAX), 90 / 0.9166, setId = 13),
            // 90 x 3 (8, 08-24) and 90 x 4 (13, 10-05) tie: the earlier set wins.
            Case("bench max weight", bench, bench(GoalType.MAX_WEIGHT), 90.0, setId = 8),
            // 70 x 16 on 11-23 (19) and 11-30 (20) tie at 1120.
            Case("bench set volume", bench, bench(GoalType.MAX_SET_VOLUME), 1120.0, setId = 19),
            Case(
                "bench workout volume",
                bench,
                bench(GoalType.WORKOUT_VOLUME),
                1400.0,
                day = date(11, 2),
                daySetIds = listOf(15, 16),
            ),
            Case(
                "bench workout reps",
                bench,
                bench(GoalType.WORKOUT_REPS),
                50.0,
                day = date(11, 2),
                daySetIds = listOf(15, 16),
            ),
            // With the cap at 3 reps only 85 x 1, 80 x 3 and 90 x 3 count: 90 x 3 = 95.2986.
            Case("bench 1RM cap 3", bench, bench(GoalType.ESTIMATED_ONE_REP_MAX), 90 / 0.9444, setId = 8, repCap = 3),
        )

    /** The bench press over windows: September only, both ends on a record day, a window between them, open ends. */
    val benchWindows: List<Case> =
        listOf(
            // September: sets 9 to 12. 85 x 4 = 92.7340 is the best estimate and the heaviest weight.
            Case(
                "september 1RM",
                bench,
                bench(GoalType.ESTIMATED_ONE_REP_MAX, date(9, 1), date(9, 30)),
                85 / 0.9166,
                setId = 12,
            ),
            Case("september max weight", bench, bench(GoalType.MAX_WEIGHT, date(9, 1), date(9, 30)), 85.0, setId = 12),
            Case(
                "september set volume",
                bench,
                bench(GoalType.MAX_SET_VOLUME, date(9, 1), date(9, 30)),
                500.0,
                setId = 9,
            ),
            Case(
                "september workout volume",
                bench,
                bench(GoalType.WORKOUT_VOLUME, date(9, 1), date(9, 30)),
                1000.0,
                day = date(9, 7),
                daySetIds = listOf(9, 10),
            ),
            // Both ends are days with a 90 kg set: both count (inclusive), the earlier (8, on the start day) wins.
            Case(
                "inclusive max weight",
                bench,
                bench(GoalType.MAX_WEIGHT, date(8, 24), date(10, 5)),
                90.0,
                setId = 8,
            ),
            // 90 x 4 (13) is on the end day and still counts.
            Case(
                "inclusive 1RM",
                bench,
                bench(GoalType.ESTIMATED_ONE_REP_MAX, date(8, 24), date(10, 5)),
                90 / 0.9166,
                setId = 13,
            ),
            // One day inside each end leaves both 90 kg sets out: 85 x 4 (12, 09-21) is the best that is left.
            Case(
                "window without the best set",
                bench,
                bench(GoalType.MAX_WEIGHT, date(8, 25), date(10, 4)),
                85.0,
                setId = 12,
            ),
            // No start: up to 08-17, sets 1 to 7. 85 x 1 = 85 beats 80 x 3 = 84.7099; 08-03 has 1310.
            Case("open start 1RM", bench, bench(GoalType.ESTIMATED_ONE_REP_MAX, end = date(8, 17)), 85.0, setId = 7),
            Case(
                "open start workout volume",
                bench,
                bench(GoalType.WORKOUT_VOLUME, end = date(8, 17)),
                1310.0,
                day = date(8, 3),
                daySetIds = listOf(1, 2, 3),
            ),
            // No end: from 11-01, sets 15 to 20. Only 85 x 1 (17) and 62.5 x 9 (18) are within the rep cap.
            Case("open end 1RM", bench, bench(GoalType.ESTIMATED_ONE_REP_MAX, start = date(11, 1)), 85.0, setId = 17),
            Case("open end max weight", bench, bench(GoalType.MAX_WEIGHT, start = date(11, 1)), 85.0, setId = 17),
            // December has no set: no current value.
            Case("no sets 1RM", bench, bench(GoalType.ESTIMATED_ONE_REP_MAX, date(12, 1), date(12, 31)), null),
            Case("no sets workout reps", bench, bench(GoalType.WORKOUT_REPS, date(12, 1), date(12, 31)), null),
            // 10-05 alone: 90 x 4 and the bodyweight 0 x 12, whose 12 reps count towards the day's reps only.
            Case(
                "bodyweight day reps",
                bench,
                bench(GoalType.WORKOUT_REPS, date(10, 5), date(10, 5)),
                16.0,
                day = date(10, 5),
                daySetIds = listOf(13, 14),
            ),
            Case(
                "bodyweight day volume",
                bench,
                bench(GoalType.WORKOUT_VOLUME, date(10, 5), date(10, 5)),
                360.0,
                day = date(10, 5),
                daySetIds = listOf(13, 14),
            ),
        )

    /** The squat, logged in pounds; the values are in kilograms. */
    val squat: List<Case> =
        FixtureDataset.squat.let { squat ->
            listOf(
                Case("squat 1RM", squat, goal(squat, GoalType.ESTIMATED_ONE_REP_MAX), 115.6661 / 0.9444, setId = 27),
                Case("squat max weight", squat, goal(squat, GoalType.MAX_WEIGHT), 115.6661, setId = 27),
                Case("squat set volume", squat, goal(squat, GoalType.MAX_SET_VOLUME), 612.35, setId = 26),
                Case(
                    "squat workout volume",
                    squat,
                    goal(squat, GoalType.WORKOUT_VOLUME),
                    1020.583,
                    day = date(8, 11),
                    daySetIds = listOf(23, 24),
                ),
            )
        }

    /** The distance, time and reps goals of the other types, over all time. */
    val others: List<Case> =
        with(FixtureDataset) {
            listOf(
                Case(
                    "run distance",
                    run,
                    goal(run, GoalType.MAX_WORKOUT_DISTANCE),
                    10000.0,
                    day = date(10, 7),
                    daySetIds = listOf(303),
                ),
                Case(
                    "run time",
                    run,
                    goal(run, GoalType.MAX_WORKOUT_TIME),
                    4000.0,
                    day = date(10, 7),
                    daySetIds = listOf(303),
                ),
                Case(
                    "farmer walk distance",
                    farmerWalk,
                    goal(farmerWalk, GoalType.MAX_WORKOUT_DISTANCE),
                    100.0,
                    day = date(11, 5),
                    daySetIds = listOf(404),
                ),
                Case(
                    "weighted plank time",
                    weightedPlank,
                    goal(weightedPlank, GoalType.MAX_WORKOUT_TIME),
                    90.0,
                    day = date(9, 4),
                    daySetIds = listOf(502),
                ),
                Case(
                    "broad jumps reps",
                    broadJumps,
                    goal(broadJumps, GoalType.WORKOUT_REPS),
                    12.0,
                    day = date(9, 5),
                    daySetIds = listOf(602),
                ),
                Case(
                    "broad jumps distance",
                    broadJumps,
                    goal(broadJumps, GoalType.MAX_WORKOUT_DISTANCE),
                    200.0,
                    day = date(11, 7),
                    daySetIds = listOf(604),
                ),
                Case(
                    "jumping jacks reps",
                    jumpingJacks,
                    goal(jumpingJacks, GoalType.WORKOUT_REPS),
                    80.0,
                    day = date(9, 6),
                    daySetIds = listOf(702),
                ),
                Case(
                    "jumping jacks time",
                    jumpingJacks,
                    goal(jumpingJacks, GoalType.MAX_WORKOUT_TIME),
                    120.0,
                    day = date(9, 6),
                    daySetIds = listOf(702),
                ),
                Case(
                    "push-ups reps",
                    pushUps,
                    goal(pushUps, GoalType.WORKOUT_REPS),
                    35.0,
                    day = date(9, 8),
                    daySetIds = listOf(902),
                ),
                Case(
                    "swim distance",
                    swim,
                    goal(swim, GoalType.MAX_WORKOUT_DISTANCE),
                    1500.0,
                    day = date(9, 9),
                    daySetIds = listOf(1002),
                ),
                Case(
                    "plank time",
                    plank,
                    goal(plank, GoalType.MAX_WORKOUT_TIME),
                    120.0,
                    day = date(9, 10),
                    daySetIds = listOf(1102),
                ),
            )
        }

    /** Max weight of the types with a weight but no reps; see the class comment. */
    val maxWeightWithoutReps: List<Case> =
        with(FixtureDataset) {
            listOf(
                Case("shrugs max weight", shrugs, goal(shrugs, GoalType.MAX_WEIGHT), 120.0, setId = 802),
                Case(
                    "shrugs max weight from october",
                    shrugs,
                    goal(shrugs, GoalType.MAX_WEIGHT).copy(start = date(10, 1)),
                    120.0,
                    setId = 803,
                ),
                Case("farmer walk max weight", farmerWalk, goal(farmerWalk, GoalType.MAX_WEIGHT), 50.0, setId = 402),
                Case(
                    "farmer walk max weight october and november",
                    farmerWalk,
                    goal(farmerWalk, GoalType.MAX_WEIGHT).copy(start = date(10, 1), end = date(11, 30)),
                    50.0,
                    setId = 403,
                ),
                Case(
                    "weighted plank max weight",
                    weightedPlank,
                    goal(weightedPlank, GoalType.MAX_WEIGHT),
                    15.0,
                    setId = 503,
                ),
                Case(
                    "weighted plank without weight",
                    weightedPlank,
                    goal(weightedPlank, GoalType.MAX_WEIGHT).copy(start = date(9, 4), end = date(9, 4)),
                    null,
                ),
            )
        }

    /** Every case. */
    val all: List<Case> = benchAllTime + benchWindows + squat + others + maxWeightWithoutReps
}
