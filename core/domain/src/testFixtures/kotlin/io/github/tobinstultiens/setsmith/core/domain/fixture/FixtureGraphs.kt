package io.github.tobinstultiens.setsmith.core.domain.fixture

import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.time.LocalDate

/** One expected point: the day and the value in the unit shown (rounded for display). For Rep Maxes [x] is the reps. */
data class ExpectedPoint(
    val month: Int,
    val day: Int,
    val value: Double,
    val x: Int? = null,
) {
    val date: LocalDate get() = LocalDate.of(2026, month, day)
}

/** One metric of one exercise over [span] with the series it must give (PRG-03). */
data class GraphCase(
    val name: String,
    val exerciseId: Long,
    val metric: GraphMetric,
    val unit: GraphUnit,
    val points: List<ExpectedPoint>,
    val span: DateSpan = DateSpan.Unbounded,
    val repCount: Int = 5,
    val weightSystem: UnitSystem = UnitSystem.METRIC,
    val appSystem: UnitSystem = UnitSystem.METRIC,
)

/**
 * The graph series of [FixtureDataset] worked out by hand (PRG-03), with the sums in the comments; the tests of the
 * graph calculation compare with these. Nothing here is computed by the code under test. Dates are in 2026; a day
 * appears only when one of its sets qualifies. The existing sets and expectations of the fixture are not changed.
 *
 * ## Bench press (id 1, kilograms): the sets of each day
 *
 * | day | sets (weight x reps) |
 * |---|---|
 * | 08-03 | 60x8, 60x8, 70x5 |
 * | 08-10 | 80x3, 70x5 |
 * | 08-17 | 62.5x8, 85x1 |
 * | 08-24 | 90x3 |
 * | 08-29 | 60x8 |
 * | 08-30 | 55x8 |
 * | 08-31 | 65x5, 65x5 |
 * | 09-07 | 50x10, 50x10 |
 * | 09-14 | 72.5x5 |
 * | 09-21 | 85x4 |
 * | 10-05 | 90x4, 0x12 |
 * | 11-02 | 40x20, 20x30 |
 * | 11-09 | 85x1 |
 * | 11-16 | 62.5x9 |
 * | 11-23 | 70x16 |
 * | 11-30 | 70x16 |
 *
 * Estimated 1RM per day, the best set (Brzycki below 10 reps, Epley from 10, no rep cap; 0 kg gives none):
 * 08-03 70x5 = 70 / 0.8888 = 78.76 (60x8 is only 74.50); 08-10 80x3 = 80 / 0.9444 = 84.71; 08-17 85x1 = 85 (62.5x8
 * is 77.60); 08-24 90x3 = 90 / 0.9444 = 95.30; 08-29 60x8 = 60 / 0.8054 = 74.50; 08-30 55x8 = 55 / 0.8054 = 68.29;
 * 08-31 65x5 = 65 / 0.8888 = 73.13; 09-07 50x10 = 50 x (1 + 10/30) = 66.67; 09-14 72.5x5 = 81.57; 09-21 85x4 = 85 /
 * 0.9166 = 92.73; 10-05 90x4 = 98.19 (0x12 gives none); 11-02 40x20 = 40 x (1 + 20/30) = 66.67 (20x30 is 40);
 * 11-09 85; 11-16 62.5x9 = 62.5 / 0.7776 = 80.38; 11-23 and 11-30 70x16 = 70 x (1 + 16/30) = 107.33.
 *
 * Workout volume (weight x reps summed): 08-03 480 + 480 + 350 = 1310; 08-10 240 + 350 = 590; 08-17 500 + 85 = 585;
 * 08-24 270; 08-29 480; 08-30 440; 08-31 325 + 325 = 650; 09-07 500 + 500 = 1000; 09-14 362.5; 09-21 340; 10-05 360
 * (0x12 adds nothing); 11-02 800 + 600 = 1400; 11-09 85; 11-16 562.5; 11-23 1120; 11-30 1120.
 *
 * Workout reps (summed): 21, 8, 9, 3, 8, 8, 10, 20, 5, 4, 16 (4 + the 12 of the bodyweight set), 50, 1, 9, 16, 16.
 * Max reps (best set): 8, 5, 8, 3, 8, 8, 5, 10, 5, 4, 12, 30, 1, 9, 16, 16.
 *
 * Rep Maxes over all time are the actual records of [FixtureDataset.benchActualRecords] from 1 to 15 reps (16, 20 and
 * 30 reps are not drawn): 1 rep 85 (set 7, 08-17), 3 reps 90 (set 8, 08-24), 4 reps 90 (13, 10-05), 5 reps 72.5
 * (11, 09-14), 8 reps 62.5 (6, 08-17), 9 reps 62.5 (18, 11-16), 10 reps 50 (9, 09-07).
 *
 * ## Squat (id 2, pounds): kilograms times 2.20462262185, rounded to 2 decimals
 *
 * | day | sets (kg x reps) |
 * |---|---|
 * | 08-04 | 83.9146x5 (185 lb), 92.9864x5 (205 lb) |
 * | 08-11 | 102.0583x5 twice (225 lb) |
 * | 08-18 | 111.1301x3 (245 lb) |
 * | 09-01 | 61.235x10 (135 lb) |
 * | 10-06 | 115.6661x3 (255 lb) |
 * | 10-13 | 102.0583x6 (225 lb) |
 *
 * Estimated 1RM: 08-04 92.9864 / 0.8888 = 104.6202 kg = 230.65 lb; 08-11 102.0583 / 0.8888 = 114.8271 kg = 253.15 lb;
 * 08-18 111.1301 / 0.9444 = 117.6727 kg = 259.42 lb; 09-01 61.235 x (1 + 10/30) = 81.6467 kg = 180.00 lb;
 * 10-06 115.6661 / 0.9444 = 122.4758 kg = 270.01 lb; 10-13 102.0583 / 0.8610 = 118.5346 kg = 261.32 lb.
 *
 * ## Run (id 3, distance and time)
 *
 * Eight days, one set each: 08-05 5000 m in 1800 s; 08-29 1600 m in 480 s; 08-30 3 km in 900 s (entered in km);
 * 08-31 2 mi = 3218.688 m in 1200 s (entered in mi); 09-02 5000 m in 1700 s; 09-04 4.5 km in 1500 s (km); 10-07
 * 10000 m in 4000 s; 11-04 10000 m in 3900 s. All time, the most recent set (11-04) was entered in metres, so
 * distances are in metres and, in a metric app, speed and pace in km: 08-05 5 km in 0.5 h = 10 km/h, 1800 / 5 = 360
 * s/km; 08-29 1.6 km in 480 s = 12 km/h, 300 s/km; 08-30 3 km in 0.25 h = 12, 300; 08-31 3.218688 km in 1/3 h = 9.66,
 * 1200 / 3.218688 = 372.8 = 373; 09-02 5 km in 1700 s = 10.59, 340; 09-04 4.5 km in 1500 s = 10.80, 333.3 = 333;
 * 10-07 10 km in 4000 s = 9.00, 400; 11-04 10 km in 3900 s = 9.23, 390.
 * From 29 August to 4 September the most recent set (09-04) is in km: distances 1.6, 3, 3.22 (3.218688), 5 (09-02) and 4.5 km,
 * speed 12, 12, 9.66, 10.59, 10.80 km/h and pace 300, 300, 373, 340, 333 s/km. On 5 August alone in an imperial app: 5000 m =
 * 3.106856 mi, 6.21 mph, 1800 / 3.106856 = 579.4 = 579 s/mi.
 *
 * ## The other types
 *
 * Plank (time): 08-13 60 s, 09-10 120, 10-15 90, 11-11 120. Swim (distance, metres): 400, 1500, 1000, 1500 on
 * 08-12, 09-09, 10-14, 11-10. Shrugs (weight): 100, 120, 120 on 08-10, 09-07, 10-12. Push-ups (reps): 20, 35, 30, 35
 * on 08-11, 09-08, 10-13, 11-09.
 */
object FixtureGraphs {
    private const val BENCH = 1L
    private const val SQUAT = 2L
    private const val RUN = 3L
    private const val SHRUGS = 8L
    private const val PUSH_UPS = 9L
    private const val SWIM = 10L
    private const val PLANK = 11L
    private val benchDays = listOf(8 to 3, 8 to 10, 8 to 17, 8 to 24, 8 to 29, 8 to 30, 8 to 31, 9 to 7)
    private val benchDaysRest = listOf(9 to 14, 9 to 21, 10 to 5, 11 to 2, 11 to 9, 11 to 16, 11 to 23, 11 to 30)
    private val allBenchDays = benchDays + benchDaysRest
    private val runDays = listOf(8 to 5, 8 to 29, 8 to 30, 8 to 31, 9 to 2, 9 to 4, 10 to 7, 11 to 4)
    private val squatDays = listOf(8 to 4, 8 to 11, 8 to 18, 9 to 1, 10 to 6, 10 to 13)

    private fun points(
        days: List<Pair<Int, Int>>,
        vararg values: Double,
    ): List<ExpectedPoint> {
        require(days.size == values.size) { "one value per day" }
        return days.zip(values.toList()).map { (day, value) -> ExpectedPoint(day.first, day.second, value) }
    }

    private fun bench(
        name: String,
        metric: GraphMetric,
        unit: GraphUnit,
        points: List<ExpectedPoint>,
        repCount: Int = 5,
        span: DateSpan = DateSpan.Unbounded,
        weightSystem: UnitSystem = UnitSystem.METRIC,
    ) = GraphCase(name, BENCH, metric, unit, points, span, repCount, weightSystem, weightSystem)

    private fun on(
        month: Int,
        day: Int,
    ) = LocalDate.of(2026, month, day)

    val cases: List<GraphCase> =
        listOf(
            bench(
                "bench estimated 1RM",
                GraphMetric.ESTIMATED_ONE_REP_MAX,
                GraphUnit.KILOGRAMS,
                points(
                    allBenchDays,
                    78.76,
                    84.71,
                    85.0,
                    95.3,
                    74.5,
                    68.29,
                    73.13,
                    66.67,
                    81.57,
                    92.73,
                    98.19,
                    66.67,
                    85.0,
                    80.38,
                    107.33,
                    107.33,
                ),
            ),
            bench(
                "bench max weight",
                GraphMetric.MAX_WEIGHT,
                GraphUnit.KILOGRAMS,
                points(
                    allBenchDays,
                    70.0,
                    80.0,
                    85.0,
                    90.0,
                    60.0,
                    55.0,
                    65.0,
                    50.0,
                    72.5,
                    85.0,
                    90.0,
                    40.0,
                    85.0,
                    62.5,
                    70.0,
                    70.0,
                ),
            ),
            bench(
                "bench workout volume",
                GraphMetric.WORKOUT_VOLUME,
                GraphUnit.KILOGRAMS,
                points(
                    allBenchDays,
                    1310.0,
                    590.0,
                    585.0,
                    270.0,
                    480.0,
                    440.0,
                    650.0,
                    1000.0,
                    362.5,
                    340.0,
                    360.0,
                    1400.0,
                    85.0,
                    562.5,
                    1120.0,
                    1120.0,
                ),
            ),
            bench(
                "bench workout reps",
                GraphMetric.WORKOUT_REPS,
                GraphUnit.REPS,
                points(
                    allBenchDays,
                    21.0,
                    8.0,
                    9.0,
                    3.0,
                    8.0,
                    8.0,
                    10.0,
                    20.0,
                    5.0,
                    4.0,
                    16.0,
                    50.0,
                    1.0,
                    9.0,
                    16.0,
                    16.0,
                ),
            ),
            bench(
                "bench max reps",
                GraphMetric.MAX_REPS,
                GraphUnit.REPS,
                points(
                    allBenchDays,
                    8.0,
                    5.0,
                    8.0,
                    3.0,
                    8.0,
                    8.0,
                    5.0,
                    10.0,
                    5.0,
                    4.0,
                    12.0,
                    30.0,
                    1.0,
                    9.0,
                    16.0,
                    16.0,
                ),
            ),
            bench(
                "bench weight for 5 reps",
                GraphMetric.WEIGHT_FOR_REPS,
                GraphUnit.KILOGRAMS,
                points(listOf(8 to 3, 8 to 10, 8 to 31, 9 to 14), 70.0, 70.0, 65.0, 72.5),
                repCount = 5,
            ),
            bench(
                "bench weight for 8 reps",
                GraphMetric.WEIGHT_FOR_REPS,
                GraphUnit.KILOGRAMS,
                points(listOf(8 to 3, 8 to 17, 8 to 29, 8 to 30), 60.0, 62.5, 60.0, 55.0),
                repCount = 8,
            ),
            bench(
                "bench weight for 2 reps has no point",
                GraphMetric.WEIGHT_FOR_REPS,
                GraphUnit.KILOGRAMS,
                emptyList(),
                repCount = 2,
            ),
            bench(
                "bench rep maxes over all time",
                GraphMetric.REP_MAXES,
                GraphUnit.KILOGRAMS,
                listOf(
                    ExpectedPoint(8, 17, 85.0, x = 1),
                    ExpectedPoint(8, 24, 90.0, x = 3),
                    ExpectedPoint(10, 5, 90.0, x = 4),
                    ExpectedPoint(9, 14, 72.5, x = 5),
                    ExpectedPoint(8, 17, 62.5, x = 8),
                    ExpectedPoint(11, 16, 62.5, x = 9),
                    ExpectedPoint(9, 7, 50.0, x = 10),
                ),
            ),
            bench(
                "bench rep maxes in September",
                GraphMetric.REP_MAXES,
                GraphUnit.KILOGRAMS,
                listOf(
                    ExpectedPoint(9, 21, 85.0, x = 4),
                    ExpectedPoint(9, 14, 72.5, x = 5),
                    ExpectedPoint(9, 7, 50.0, x = 10),
                ),
                span = DateSpan(on(9, 1), on(9, 30)),
            ),
            bench(
                "bench max weight in pounds in a metric app",
                GraphMetric.MAX_WEIGHT,
                GraphUnit.POUNDS,
                // 70 kg x 2.20462262185 = 154.32, 80 kg = 176.37
                points(listOf(8 to 3, 8 to 10), 154.32, 176.37),
                span = DateSpan(on(8, 3), on(8, 10)),
                weightSystem = UnitSystem.IMPERIAL,
            ),
            bench(
                "bench max weight over the last month",
                GraphMetric.MAX_WEIGHT,
                GraphUnit.KILOGRAMS,
                points(listOf(11 to 2, 11 to 9, 11 to 16, 11 to 23, 11 to 30), 40.0, 85.0, 62.5, 70.0, 70.0),
                span = DateSpan(on(10, 30), on(11, 30)),
            ),
        ) + squatCases() + runCases() + otherCases()

    private fun squat(
        name: String,
        metric: GraphMetric,
        points: List<ExpectedPoint>,
        repCount: Int = 5,
    ) = GraphCase(
        name,
        SQUAT,
        metric,
        GraphUnit.POUNDS,
        points,
        repCount = repCount,
        weightSystem = UnitSystem.IMPERIAL,
    )

    private fun squatCases() =
        listOf(
            squat(
                "squat max weight in lb",
                GraphMetric.MAX_WEIGHT,
                points(squatDays, 205.0, 225.0, 245.0, 135.0, 255.0, 225.0),
            ),
            squat(
                "squat estimated 1RM in lb",
                GraphMetric.ESTIMATED_ONE_REP_MAX,
                points(squatDays, 230.65, 253.15, 259.42, 180.0, 270.01, 261.32),
            ),
            squat(
                "squat workout volume in lb",
                GraphMetric.WORKOUT_VOLUME,
                // 08-04: (83.9146 + 92.9864) x 5 = 884.505 kg = 1950 lb; 08-11 2 x 5 x 225 = 2250; 08-18 3 x 245 = 735;
                // 09-01 10 x 135 = 1350; 10-06 3 x 255 = 765; 10-13 6 x 225 = 1350
                points(squatDays, 1950.0, 2250.0, 735.0, 1350.0, 765.0, 1350.0),
            ),
            squat(
                "squat rep maxes in lb",
                GraphMetric.REP_MAXES,
                listOf(
                    ExpectedPoint(10, 6, 255.0, x = 3),
                    ExpectedPoint(8, 11, 225.0, x = 5),
                    ExpectedPoint(10, 13, 225.0, x = 6),
                    ExpectedPoint(9, 1, 135.0, x = 10),
                ),
            ),
        )

    private fun run(
        name: String,
        metric: GraphMetric,
        unit: GraphUnit,
        points: List<ExpectedPoint>,
        span: DateSpan = DateSpan.Unbounded,
        appSystem: UnitSystem = UnitSystem.METRIC,
    ) = GraphCase(name, RUN, metric, unit, points, span, appSystem = appSystem)

    private fun runCases(): List<GraphCase> {
        val endOfAugust = DateSpan(on(8, 29), on(9, 4))
        val endOfAugustDays = listOf(8 to 29, 8 to 30, 8 to 31, 9 to 2, 9 to 4)
        val fifthOfAugust = DateSpan(on(8, 5), on(8, 5))
        val metres = points(runDays, 5000.0, 1600.0, 3000.0, 3218.69, 5000.0, 4500.0, 10000.0, 10000.0)
        return listOf(
            run("run max distance in m", GraphMetric.MAX_DISTANCE, GraphUnit.METRES, metres),
            run("run total distance in m", GraphMetric.TOTAL_DISTANCE, GraphUnit.METRES, metres),
            run(
                "run max time",
                GraphMetric.MAX_TIME,
                GraphUnit.SECONDS,
                points(runDays, 1800.0, 480.0, 900.0, 1200.0, 1700.0, 1500.0, 4000.0, 3900.0),
            ),
            run(
                "run total time",
                GraphMetric.TOTAL_TIME,
                GraphUnit.SECONDS,
                points(runDays, 1800.0, 480.0, 900.0, 1200.0, 1700.0, 1500.0, 4000.0, 3900.0),
            ),
            run(
                "run max speed",
                GraphMetric.MAX_SPEED,
                GraphUnit.KILOMETRES_PER_HOUR,
                points(runDays, 10.0, 12.0, 12.0, 9.66, 10.59, 10.8, 9.0, 9.23),
            ),
            run(
                "run max pace",
                GraphMetric.MAX_PACE,
                GraphUnit.PACE_PER_KILOMETRE,
                points(runDays, 360.0, 300.0, 300.0, 373.0, 340.0, 333.0, 400.0, 390.0),
            ),
            run(
                "run max distance at the end of August in km",
                GraphMetric.MAX_DISTANCE,
                GraphUnit.KILOMETRES,
                points(endOfAugustDays, 1.6, 3.0, 3.22, 5.0, 4.5),
                span = endOfAugust,
            ),
            run(
                "run max speed at the end of August",
                GraphMetric.MAX_SPEED,
                GraphUnit.KILOMETRES_PER_HOUR,
                points(endOfAugustDays, 12.0, 12.0, 9.66, 10.59, 10.8),
                span = endOfAugust,
            ),
            run(
                "run max pace at the end of August",
                GraphMetric.MAX_PACE,
                GraphUnit.PACE_PER_KILOMETRE,
                points(endOfAugustDays, 300.0, 300.0, 373.0, 340.0, 333.0),
                span = endOfAugust,
            ),
            run(
                "run speed in an imperial app",
                GraphMetric.MAX_SPEED,
                GraphUnit.MILES_PER_HOUR,
                points(listOf(8 to 5), 6.21),
                span = fifthOfAugust,
                appSystem = UnitSystem.IMPERIAL,
            ),
            run(
                "run pace in an imperial app",
                GraphMetric.MAX_PACE,
                GraphUnit.PACE_PER_MILE,
                points(listOf(8 to 5), 579.0),
                span = fifthOfAugust,
                appSystem = UnitSystem.IMPERIAL,
            ),
        )
    }

    private fun otherCases(): List<GraphCase> {
        val plankDays = listOf(8 to 13, 9 to 10, 10 to 15, 11 to 11)
        val swimDays = listOf(8 to 12, 9 to 9, 10 to 14, 11 to 10)
        return listOf(
            GraphCase(
                "plank max time",
                PLANK,
                GraphMetric.MAX_TIME,
                GraphUnit.SECONDS,
                points(plankDays, 60.0, 120.0, 90.0, 120.0),
            ),
            GraphCase(
                "plank total time",
                PLANK,
                GraphMetric.TOTAL_TIME,
                GraphUnit.SECONDS,
                points(plankDays, 60.0, 120.0, 90.0, 120.0),
            ),
            GraphCase(
                "swim max distance",
                SWIM,
                GraphMetric.MAX_DISTANCE,
                GraphUnit.METRES,
                points(swimDays, 400.0, 1500.0, 1000.0, 1500.0),
            ),
            GraphCase(
                "shrugs max weight",
                SHRUGS,
                GraphMetric.MAX_WEIGHT,
                GraphUnit.KILOGRAMS,
                points(listOf(8 to 10, 9 to 7, 10 to 12), 100.0, 120.0, 120.0),
            ),
            GraphCase(
                "push-ups workout reps",
                PUSH_UPS,
                GraphMetric.WORKOUT_REPS,
                GraphUnit.REPS,
                points(listOf(8 to 11, 9 to 8, 10 to 13, 11 to 9), 20.0, 35.0, 30.0, 35.0),
            ),
        )
    }
}
