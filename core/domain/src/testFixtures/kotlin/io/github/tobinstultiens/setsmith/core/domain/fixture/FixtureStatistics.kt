package io.github.tobinstultiens.setsmith.core.domain.fixture

import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.PaceUnit
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import java.time.LocalDate

/** An expected "max" or "best": its [value] in stored units (kg, reps, m, s, speed, pace seconds) and the set. */
data class ExpectedBest(
    val value: Double,
    val setId: Long,
)

/** The expected exercise statistics (PRG-04); a null field is one the exercise type does not record. */
data class ExpectedStatistics(
    val workouts: Int,
    val sets: Int,
    val reps: Int? = null,
    val volumeKg: Double? = null,
    val weightKg: Double? = null,
    val distanceMetres: Double? = null,
    val distanceUnit: DistanceUnit? = null,
    val durationSeconds: Long? = null,
    val maxWeight: ExpectedBest? = null,
    val maxReps: ExpectedBest? = null,
    val maxSetVolume: ExpectedBest? = null,
    val bestOneRepMax: ExpectedBest? = null,
    val maxDistance: ExpectedBest? = null,
    val maxTime: ExpectedBest? = null,
    val maxSpeed: ExpectedBest? = null,
    val bestPace: ExpectedBest? = null,
    val paceUnit: PaceUnit? = null,
)

/** One period of one exercise with the statistics it must give; [expected] null means "no sets, empty state". */
data class StatisticsCase(
    val name: String,
    val exerciseId: Long,
    val kind: StatisticsPeriodKind,
    val day: LocalDate,
    val weekStart: WeekStart,
    val expected: ExpectedStatistics?,
    val custom: DateSpan = DateSpan.Unbounded,
    val system: UnitSystem = UnitSystem.METRIC,
)

/**
 * The statistics of [FixtureDataset] worked out by hand for several periods (PRG-04); the tests of the statistics
 * compare the calculation with these. Nothing here is computed by the code under test.
 *
 * ## The week of 29 August to 6 September 2026
 *
 * The sets added at the end of August give the weeks around the month boundary different contents. The day the
 * screen is open on is [ANCHOR], Tuesday 1 September, and the week containing it is
 * - Saturday start: Saturday 29 August to Friday 4 September,
 * - Sunday start: Sunday 30 August to Saturday 5 September,
 * - Monday start: Monday 31 August to Sunday 6 September,
 *
 * so every one of them straddles August and September, and each holds a different part of the added sets:
 *
 * | date | bench press | run | farmer walk | jumping jacks |
 * |---|---|---|---|---|
 * | Sat 08-29 | 29: 60 kg x 8 | 308: 1600 m in 8:00 (m) | | 706: 60 reps in 1:40 |
 * | Sun 08-30 | 30: 55 kg x 8 | 305: 3 km in 15:00 (km) | 405: 40 kg, 60 m | |
 * | Mon 08-31 | 31, 32: 65 kg x 5 twice | 306: 2 mi in 20:00 (mi) | 406: 45 kg, 25 m | 704: 40 reps in 0:45 |
 * | Tue 09-01 | | | | 705: 60 reps in 1:15 |
 * | Wed 09-02 | | 302: 5000 m in 28:20 (m) | | |
 * | Thu 09-03 | | | 402: 50 kg, 20 m | |
 * | Fri 09-04 | | 307: 4.5 km in 25:00 (km) | | |
 * | Sat 09-05 | | | 407: 45 kg, 60 m | |
 * | Sun 09-06 | | | | 702: 80 reps in 2:00 |
 *
 * (The other sets of those exercises are outside the week; the squat's 09-01 set is the only other set that day.)
 * The added sets change no personal record and no trophy.
 *
 * Speeds and paces are measured in the unit of the period's most recent set (km here, 307 on 09-04; miles when
 * it is 306): the run's 305 is 3 km / 0.25 h = 12.00 km/h with a pace of 900 / 3 = 300 s/km, 308 is 1.6 km / (480 /
 * 3600 h) = 12.00 km/h and 480 / 1.6 = 300 s/km (a tie, the earlier 308 wins), 306 is 3.218688 km / (1/3 h) = 9.656
 * = 9.66 km/h and 1200 / 3.218688 = 372.8 = 373 s/km, 302 is 5 km / (1700 / 3600 h) = 10.588 = 10.59 km/h and
 * 1700 / 5 = 340 s/km, 307 is 4.5 km / (1500 / 3600 h) = 10.80 km/h and 1500 / 4.5 = 333.3 = 333 s/km. In miles
 * (1609.344 m): 305 is 1.864114 mi / 0.25 h = 7.456 = 7.46 mph and 900 / 1.864114 = 482.8 = 483 s/mi, 306 is
 * 2 mi / (1/3 h) = 6.00 mph and 1200 / 2 = 600 s/mi.
 */
object FixtureStatistics {
    /** The day the screen is open on in the week cases: Tuesday 1 September 2026. */
    val ANCHOR: LocalDate = LocalDate.of(2026, 9, 1)

    private infix fun Double.at(setId: Long) = ExpectedBest(this, setId)

    private infix fun Int.at(setId: Long) = ExpectedBest(toDouble(), setId)

    /**
     * Every exercise over all time, one per type (and the squat, whose kilograms are shown as pounds), sums in the
     * comments. Keyed by exercise id.
     */
    val allTime: Map<Long, ExpectedStatistics> =
        mapOf(
            // Bench press, 24 sets on 16 days. Reps: 178 in the original 20 sets + 8 + 8 + 5 + 5 = 204. Volume:
            // 480 + 480 + 350 + 240 + 350 + 500 + 85 + 270 + 500 + 500 + 362.5 + 340 + 360 + 0 + 800 + 600 + 85 +
            // 562.5 + 1120 + 1120 = 9105, plus 480 + 440 + 325 + 325 = 1570, is 10675. Max weight 90 (sets 8 and
            // 13, the earlier is 8), max reps 30 (16), max set volume 70 x 16 = 1120 (19 and 20, the earlier is 19),
            // best estimate 70 x 16 = 70 x (1 + 16 / 30) = 107.3333 (no rep cap; 19).
            1L to
                ExpectedStatistics(
                    workouts = 16,
                    sets = 24,
                    reps = 204,
                    volumeKg = 10675.0,
                    maxWeight = 90.0 at 8,
                    maxReps = 30 at 16,
                    maxSetVolume = 1120.0 at 19,
                    bestOneRepMax = 107.3333 at 19,
                ),
            // Squat (typed in pounds), 8 sets on 6 days. Reps 5+5+5+5+3+10+3+6 = 42. Volume 419.573 + 464.932 +
            // 510.2915 + 510.2915 + 333.3903 + 612.35 + 346.9983 + 612.3498 = 3810.1764 kg. Max weight 115.6661 (27),
            // max reps 10 (26), max set volume 61.235 x 10 = 612.35 (26; 28 is 612.3498), best estimate 122.4758 (27).
            2L to
                ExpectedStatistics(
                    workouts = 6,
                    sets = 8,
                    reps = 42,
                    volumeKg = 3810.1764,
                    maxWeight = 115.6661 at 27,
                    maxReps = 10 at 26,
                    maxSetVolume = 612.35 at 26,
                    bestOneRepMax = 122.4758 at 27,
                ),
            // Run, 8 sets on 8 days. Distance 5000 + 5000 + 10000 + 10000 + 1600 + 3000 + 3218.688 + 4500 =
            // 42318.688 m, in metres (the most recent set, 304, was entered in m). Time 1800 + 1700 + 4000 + 3900 +
            // 480 + 900 + 1200 + 1500 = 15480 s. Max distance 10000 (303), max time 4000 (303), max speed 12.00 km/h
            // and best pace 300 s/km (308, which ties 305).
            3L to
                ExpectedStatistics(
                    workouts = 8,
                    sets = 8,
                    distanceMetres = 42318.688,
                    distanceUnit = DistanceUnit.METRES,
                    durationSeconds = 15480,
                    maxDistance = 10000.0 at 303,
                    maxTime = 4000 at 303,
                    maxSpeed = 12.0 at 308,
                    bestPace = 300 at 308,
                    paceUnit = PaceUnit.KILOMETRE,
                ),
            // Farmer walk (weight and distance), 7 sets. Weight 40 + 50 + 50 + 45 + 40 + 45 + 45 = 315 kg, distance
            // 50 + 20 + 30 + 100 + 60 + 25 + 60 = 345 m. Max weight 50 (402 and 403, the earlier is 402), max
            // distance 100 (404).
            4L to
                ExpectedStatistics(
                    workouts = 7,
                    sets = 7,
                    weightKg = 315.0,
                    distanceMetres = 345.0,
                    distanceUnit = DistanceUnit.METRES,
                    maxWeight = 50.0 at 402,
                    maxDistance = 100.0 at 404,
                ),
            // Weighted plank (weight and time), 4 sets. Weight 10 + 0 + 15 + 15 = 40 kg, time 60 + 90 + 45 + 60 =
            // 255 s. Max weight 15 (503 and 504, the earlier is 503), max time 90 (502, a set without weight).
            5L to
                ExpectedStatistics(
                    workouts = 4,
                    sets = 4,
                    weightKg = 40.0,
                    durationSeconds = 255,
                    maxWeight = 15.0 at 503,
                    maxTime = 90 at 502,
                ),
            // Broad jumps (reps and distance), 4 sets. Reps 10 + 12 + 12 + 8 = 42, distance 100 + 50 + 80 + 200 =
            // 430 m. Max reps 12 (602 and 603, the earlier is 602), max distance 200 (604).
            6L to
                ExpectedStatistics(
                    workouts = 4,
                    sets = 4,
                    reps = 42,
                    distanceMetres = 430.0,
                    distanceUnit = DistanceUnit.METRES,
                    maxReps = 12 at 602,
                    maxDistance = 200.0 at 604,
                ),
            // Jumping jacks (reps and time), 6 sets. Reps 50 + 80 + 80 + 40 + 60 + 60 = 370, time 60 + 120 + 100 +
            // 45 + 75 + 100 = 500 s. Max reps 80 (702 and 703, the earlier is 702), max time 120 (702).
            7L to
                ExpectedStatistics(
                    workouts = 6,
                    sets = 6,
                    reps = 370,
                    durationSeconds = 500,
                    maxReps = 80 at 702,
                    maxTime = 120 at 702,
                ),
            // Shrugs (weight), 3 sets. Weight 100 + 120 + 120 = 340 kg. Max weight 120 (802 and 803, the earlier
            // is 802).
            8L to
                ExpectedStatistics(
                    workouts = 3,
                    sets = 3,
                    weightKg = 340.0,
                    maxWeight = 120.0 at 802,
                ),
            // Push-ups (reps), 4 sets. Reps 20 + 35 + 30 + 35 = 120. Max reps 35 (902 and 904, the earlier is 902).
            9L to
                ExpectedStatistics(
                    workouts = 4,
                    sets = 4,
                    reps = 120,
                    maxReps = 35 at 902,
                ),
            // Swim (distance), 4 sets. Distance 400 + 1500 + 1000 + 1500 = 4400 m. Max distance 1500 (1002 and
            // 1004, the earlier is 1002).
            10L to
                ExpectedStatistics(
                    workouts = 4,
                    sets = 4,
                    distanceMetres = 4400.0,
                    distanceUnit = DistanceUnit.METRES,
                    maxDistance = 1500.0 at 1002,
                ),
            // Plank (time), 4 sets. Time 60 + 120 + 90 + 120 = 390 s. Max time 120 (1102 and 1104, the earlier is
            // 1102).
            11L to
                ExpectedStatistics(
                    workouts = 4,
                    sets = 4,
                    durationSeconds = 390,
                    maxTime = 120 at 1102,
                ),
        )

    private fun case(
        name: String,
        exerciseId: Long,
        kind: StatisticsPeriodKind,
        day: LocalDate,
        weekStart: WeekStart,
        expected: ExpectedStatistics?,
        custom: DateSpan = DateSpan.Unbounded,
        system: UnitSystem = UnitSystem.METRIC,
    ) = StatisticsCase(name, exerciseId, kind, day, weekStart, expected, custom, system)

    private fun week(
        name: String,
        exerciseId: Long,
        weekStart: WeekStart,
        expected: ExpectedStatistics,
    ) = case(name, exerciseId, StatisticsPeriodKind.WEEK, ANCHOR, weekStart, expected)

    /** The bench press (weight and reps) in the three weeks around 1 September, by week start. */
    private val benchWeeks =
        listOf(
            // Saturday start, 29 August to 4 September: sets 29, 30, 31, 32 on 3 days. Reps 8 + 8 + 5 + 5 = 26.
            // Volume 480 + 440 + 325 + 325 = 1570. Max weight 65 (31 and 32, the earlier is 31), max reps 8 (29 and
            // 30, the earlier is 29), max set volume 480 (29), best estimate 60 x 8 = 60 / 0.8054 = 74.4971 (29).
            week(
                "bench, week from Saturday",
                1,
                WeekStart.SATURDAY,
                ExpectedStatistics(
                    workouts = 3,
                    sets = 4,
                    reps = 26,
                    volumeKg = 1570.0,
                    maxWeight = 65.0 at 31,
                    maxReps = 8 at 29,
                    maxSetVolume = 480.0 at 29,
                    bestOneRepMax = 74.4971 at 29,
                ),
            ),
            // Sunday start, 30 August to 5 September: sets 30, 31, 32 on 2 days. Reps 8 + 5 + 5 = 18. Volume
            // 440 + 325 + 325 = 1090. Max weight 65 (31), max reps 8 (30), max set volume 440 (30), best estimate
            // 65 x 5 = 65 / 0.8888 = 73.1323 (31; 55 x 8 is 68.2891).
            week(
                "bench, week from Sunday",
                1,
                WeekStart.SUNDAY,
                ExpectedStatistics(
                    workouts = 2,
                    sets = 3,
                    reps = 18,
                    volumeKg = 1090.0,
                    maxWeight = 65.0 at 31,
                    maxReps = 8 at 30,
                    maxSetVolume = 440.0 at 30,
                    bestOneRepMax = 73.1323 at 31,
                ),
            ),
            // Monday start, 31 August to 6 September: sets 31 and 32 on 1 day. Reps 10, volume 650. Everything is
            // 65 x 5: max weight, max reps, max set volume 325 and the estimate 73.1323 belong to the earlier, 31.
            week(
                "bench, week from Monday",
                1,
                WeekStart.MONDAY,
                ExpectedStatistics(
                    workouts = 1,
                    sets = 2,
                    reps = 10,
                    volumeKg = 650.0,
                    maxWeight = 65.0 at 31,
                    maxReps = 5 at 31,
                    maxSetVolume = 325.0 at 31,
                    bestOneRepMax = 73.1323 at 31,
                ),
            ),
        )

    /** The run (distance and time, mixed units) in the three weeks around 1 September. */
    private val runWeeks =
        listOf(
            // Saturday start: 308, 305, 306, 302, 307 on 5 days. Distance 1600 + 3000 + 3218.688 + 5000 + 4500 =
            // 17318.688 m, shown in km (the most recent set, 307, was entered in km). Time 480 + 900 + 1200 + 1700 +
            // 1500 = 5780 s. Max distance 5000 (302), max time 1700 (302), max speed 12.00 and best pace 300 (308
            // ties 305, the earlier wins), in km.
            week(
                "run, week from Saturday",
                3,
                WeekStart.SATURDAY,
                ExpectedStatistics(
                    workouts = 5,
                    sets = 5,
                    distanceMetres = 17318.688,
                    distanceUnit = DistanceUnit.KILOMETRES,
                    durationSeconds = 5780,
                    maxDistance = 5000.0 at 302,
                    maxTime = 1700 at 302,
                    maxSpeed = 12.0 at 308,
                    bestPace = 300 at 308,
                    paceUnit = PaceUnit.KILOMETRE,
                ),
            ),
            // Sunday start: 305, 306, 302, 307. Distance 3000 + 3218.688 + 5000 + 4500 = 15718.688 m, time 900 +
            // 1200 + 1700 + 1500 = 5300 s. Max speed 12.00 and best pace 300 now belong to 305.
            week(
                "run, week from Sunday",
                3,
                WeekStart.SUNDAY,
                ExpectedStatistics(
                    workouts = 4,
                    sets = 4,
                    distanceMetres = 15718.688,
                    distanceUnit = DistanceUnit.KILOMETRES,
                    durationSeconds = 5300,
                    maxDistance = 5000.0 at 302,
                    maxTime = 1700 at 302,
                    maxSpeed = 12.0 at 305,
                    bestPace = 300 at 305,
                    paceUnit = PaceUnit.KILOMETRE,
                ),
            ),
            // Monday start: 306, 302, 307. Distance 3218.688 + 5000 + 4500 = 12718.688 m, time 1200 + 1700 + 1500 =
            // 4400 s. Max speed 10.80 and best pace 333 belong to 307 (302 is 10.59 and 340, 306 is 9.66 and 373).
            week(
                "run, week from Monday",
                3,
                WeekStart.MONDAY,
                ExpectedStatistics(
                    workouts = 3,
                    sets = 3,
                    distanceMetres = 12718.688,
                    distanceUnit = DistanceUnit.KILOMETRES,
                    durationSeconds = 4400,
                    maxDistance = 5000.0 at 302,
                    maxTime = 1700 at 302,
                    maxSpeed = 10.8 at 307,
                    bestPace = 333 at 307,
                    paceUnit = PaceUnit.KILOMETRE,
                ),
            ),
        )

    /** The farmer walk (weight and distance) and the jumping jacks (reps and time) in the same weeks. */
    private val otherWeeks =
        listOf(
            // Farmer walk, Saturday start: 405, 406, 402. Weight 40 + 45 + 50 = 135 kg, distance 60 + 25 + 20 =
            // 105 m. Max weight 50 (402), max distance 60 (405).
            week(
                "farmer walk, week from Saturday",
                4,
                WeekStart.SATURDAY,
                ExpectedStatistics(
                    workouts = 3,
                    sets = 3,
                    weightKg = 135.0,
                    distanceMetres = 105.0,
                    distanceUnit = DistanceUnit.METRES,
                    maxWeight = 50.0 at 402,
                    maxDistance = 60.0 at 405,
                ),
            ),
            // Sunday start: 405, 406, 402, 407. Weight 40 + 45 + 50 + 45 = 180, distance 60 + 25 + 20 + 60 = 165.
            // Max distance 60: 405 and 407 tie, the earlier is 405.
            week(
                "farmer walk, week from Sunday",
                4,
                WeekStart.SUNDAY,
                ExpectedStatistics(
                    workouts = 4,
                    sets = 4,
                    weightKg = 180.0,
                    distanceMetres = 165.0,
                    distanceUnit = DistanceUnit.METRES,
                    maxWeight = 50.0 at 402,
                    maxDistance = 60.0 at 405,
                ),
            ),
            // Monday start: 406, 402, 407. Weight 45 + 50 + 45 = 140, distance 25 + 20 + 60 = 105. Max distance 60
            // is 407, since 405 is on Sunday 30 August, outside this week.
            week(
                "farmer walk, week from Monday",
                4,
                WeekStart.MONDAY,
                ExpectedStatistics(
                    workouts = 3,
                    sets = 3,
                    weightKg = 140.0,
                    distanceMetres = 105.0,
                    distanceUnit = DistanceUnit.METRES,
                    maxWeight = 50.0 at 402,
                    maxDistance = 60.0 at 407,
                ),
            ),
            // Jumping jacks, Saturday start: 706, 704, 705. Reps 60 + 40 + 60 = 160, time 100 + 45 + 75 = 220 s.
            // Max reps 60 (706 and 705, the earlier is 706), max time 100 (706).
            week(
                "jumping jacks, week from Saturday",
                7,
                WeekStart.SATURDAY,
                ExpectedStatistics(
                    workouts = 3,
                    sets = 3,
                    reps = 160,
                    durationSeconds = 220,
                    maxReps = 60 at 706,
                    maxTime = 100 at 706,
                ),
            ),
            // Sunday start: 704, 705. Reps 40 + 60 = 100, time 45 + 75 = 120 s. Max reps 60 (705), max time 75 (705).
            week(
                "jumping jacks, week from Sunday",
                7,
                WeekStart.SUNDAY,
                ExpectedStatistics(
                    workouts = 2,
                    sets = 2,
                    reps = 100,
                    durationSeconds = 120,
                    maxReps = 60 at 705,
                    maxTime = 75 at 705,
                ),
            ),
            // Monday start: 704, 705, 702 (on Sunday 6 September). Reps 40 + 60 + 80 = 180, time 45 + 75 + 120 =
            // 240 s. Max reps 80 (702), max time 120 (702).
            week(
                "jumping jacks, week from Monday",
                7,
                WeekStart.MONDAY,
                ExpectedStatistics(
                    workouts = 3,
                    sets = 3,
                    reps = 180,
                    durationSeconds = 240,
                    maxReps = 80 at 702,
                    maxTime = 120 at 702,
                ),
            ),
        )

    /** The other periods: this workout, month, year, custom ranges, an app in miles, and the empty period. */
    private val otherPeriods =
        listOf(
            // The bench press on Monday 7 September: sets 9 and 10, 50 x 10 twice. Reps 20, volume 500 + 500 = 1000,
            // everything belongs to the earlier set 9, estimate 50 x (1 + 10 / 30) = 66.6667.
            case(
                "bench, this workout",
                1,
                StatisticsPeriodKind.WORKOUT,
                LocalDate.of(2026, 9, 7),
                WeekStart.MONDAY,
                ExpectedStatistics(
                    workouts = 1,
                    sets = 2,
                    reps = 20,
                    volumeKg = 1000.0,
                    maxWeight = 50.0 at 9,
                    maxReps = 10 at 9,
                    maxSetVolume = 500.0 at 9,
                    bestOneRepMax = 66.6667 at 9,
                ),
            ),
            // The bench press has no set on Tuesday 1 September: an empty period.
            case(
                "bench, this workout without sets",
                1,
                StatisticsPeriodKind.WORKOUT,
                ANCHOR,
                WeekStart.MONDAY,
                null,
            ),
            // September: sets 9, 10, 11, 12 on 3 days. Reps 10 + 10 + 5 + 4 = 29, volume 500 + 500 + 362.5 + 340 =
            // 1702.5. Max weight 85 (12), max reps 10 (9), max set volume 500 (9), best estimate 85 x 4 =
            // 85 / 0.9166 = 92.7340 (12).
            case(
                "bench, month",
                1,
                StatisticsPeriodKind.MONTH,
                ANCHOR,
                WeekStart.MONDAY,
                ExpectedStatistics(
                    workouts = 3,
                    sets = 4,
                    reps = 29,
                    volumeKg = 1702.5,
                    maxWeight = 85.0 at 12,
                    maxReps = 10 at 9,
                    maxSetVolume = 500.0 at 9,
                    bestOneRepMax = 92.734 at 12,
                ),
            ),
            // The whole of 2026 holds every set: the same as all time.
            case(
                "bench, year",
                1,
                StatisticsPeriodKind.YEAR,
                ANCHOR,
                WeekStart.MONDAY,
                allTime.getValue(1),
            ),
            // Custom range 30 to 31 August, both ends included: sets 30, 31, 32 (29 is on the 29th, outside).
            case(
                "bench, custom range",
                1,
                StatisticsPeriodKind.CUSTOM,
                ANCHOR,
                WeekStart.MONDAY,
                ExpectedStatistics(
                    workouts = 2,
                    sets = 3,
                    reps = 18,
                    volumeKg = 1090.0,
                    maxWeight = 65.0 at 31,
                    maxReps = 8 at 30,
                    maxSetVolume = 440.0 at 30,
                    bestOneRepMax = 73.1323 at 31,
                ),
                custom = DateSpan(LocalDate.of(2026, 8, 30), LocalDate.of(2026, 8, 31)),
            ),
            // The run on Monday 31 August: set 306 alone, 2 mi = 3218.688 m in 1200 s, in miles: 6.00 mph, 600 s/mi.
            case(
                "run, this workout",
                3,
                StatisticsPeriodKind.WORKOUT,
                LocalDate.of(2026, 8, 31),
                WeekStart.MONDAY,
                ExpectedStatistics(
                    workouts = 1,
                    sets = 1,
                    distanceMetres = 3218.688,
                    distanceUnit = DistanceUnit.MILES,
                    durationSeconds = 1200,
                    maxDistance = 3218.688 at 306,
                    maxTime = 1200 at 306,
                    maxSpeed = 6.0 at 306,
                    bestPace = 600 at 306,
                    paceUnit = PaceUnit.MILE,
                ),
            ),
            // The run, custom range 30 to 31 August: 305 (3 km, km) and 306 (2 mi, mi). The most recent set, 306, was
            // entered in miles, so the distance 3000 + 3218.688 = 6218.688 m is shown in miles (3.864 mi) and both
            // sets are measured in miles: 305 is 7.46 mph and 483 s/mi, 306 is 6.00 mph and 600 s/mi. Time 2100 s.
            case(
                "run, custom range in miles",
                3,
                StatisticsPeriodKind.CUSTOM,
                ANCHOR,
                WeekStart.MONDAY,
                ExpectedStatistics(
                    workouts = 2,
                    sets = 2,
                    distanceMetres = 6218.688,
                    distanceUnit = DistanceUnit.MILES,
                    durationSeconds = 2100,
                    maxDistance = 3218.688 at 306,
                    maxTime = 1200 at 306,
                    maxSpeed = 7.46 at 305,
                    bestPace = 483 at 305,
                    paceUnit = PaceUnit.MILE,
                ),
                custom = DateSpan(LocalDate.of(2026, 8, 30), LocalDate.of(2026, 8, 31)),
            ),
            // The run in an app in miles: the last set (304) was entered in metres, so speed and pace are in miles:
            // 308 is 1.6 km = 0.994194 mi in 480 s: 0.994194 / (480 / 3600) = 7.456 = 7.46 mph and 480 / 0.994194 =
            // 482.8 = 483 s/mi, the best of the eight sets. The totals are the all-time ones.
            case(
                "run, all time in an imperial app",
                3,
                StatisticsPeriodKind.ALL_TIME,
                ANCHOR,
                WeekStart.MONDAY,
                allTime.getValue(3).copy(maxSpeed = 7.46 at 308, bestPace = 483 at 308, paceUnit = PaceUnit.MILE),
                system = UnitSystem.IMPERIAL,
            ),
            // The jumping jacks in September: 705 on 09-01 and 702 on 09-06. Reps 60 + 80 = 140, time 75 + 120 =
            // 195 s. Max reps 80 (702), max time 120 (702).
            case(
                "jumping jacks, month",
                7,
                StatisticsPeriodKind.MONTH,
                ANCHOR,
                WeekStart.SUNDAY,
                ExpectedStatistics(
                    workouts = 2,
                    sets = 2,
                    reps = 140,
                    durationSeconds = 195,
                    maxReps = 80 at 702,
                    maxTime = 120 at 702,
                ),
            ),
            // The farmer walk from 1 to 30 September: 402 (50 kg, 20 m) and 407 (45 kg, 60 m). Weight 95 kg,
            // distance 80 m. Max weight 50 (402), max distance 60 (407).
            case(
                "farmer walk, month",
                4,
                StatisticsPeriodKind.MONTH,
                ANCHOR,
                WeekStart.MONDAY,
                ExpectedStatistics(
                    workouts = 2,
                    sets = 2,
                    weightKg = 95.0,
                    distanceMetres = 80.0,
                    distanceUnit = DistanceUnit.METRES,
                    maxWeight = 50.0 at 402,
                    maxDistance = 60.0 at 407,
                ),
            ),
        )

    /** The all-time statistics as cases, one per exercise. */
    private val allTimeCases =
        allTime.map { (exerciseId, expected) ->
            val kind = StatisticsPeriodKind.ALL_TIME
            case("all time, exercise $exerciseId", exerciseId, kind, ANCHOR, WeekStart.MONDAY, expected)
        }

    /** Every case; the weeks and the other periods are for the bench press, the run, the farmer walk and more. */
    val cases: List<StatisticsCase> = allTimeCases + benchWeeks + runWeeks + otherWeeks + otherPeriods
}
