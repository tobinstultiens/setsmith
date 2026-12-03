package io.github.tobinstultiens.setsmith.core.domain.fixture

import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownFigures
import io.github.tobinstultiens.setsmith.core.domain.calc.BreakdownShares
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.StatisticsPeriodKind
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutDuration
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import java.time.Duration
import java.time.LocalDate

/** An expected row of a breakdown: its figures and, when worked out, its shares in percent. */
data class ExpectedRow(
    val figures: BreakdownFigures,
    val shares: BreakdownShares? = null,
)

/**
 * One period with the breakdown it must give (PRG-06): the [total], one row per category (by category id) and, per
 * category, one row per exercise (by exercise id). [total] null means "no sets, empty state".
 */
data class BreakdownCase(
    val name: String,
    val kind: StatisticsPeriodKind,
    val day: LocalDate,
    val weekStart: WeekStart,
    val total: BreakdownFigures?,
    val categories: Map<Long, ExpectedRow> = emptyMap(),
    val exercises: Map<Long, Map<Long, ExpectedRow>> = emptyMap(),
    val custom: DateSpan = DateSpan.Unbounded,
)

/**
 * The analysis (PRG-06) of [FixtureDataset] worked out by hand; nothing here is computed by the code under test.
 * The fixture has two categories: 1 "Strength" (bench press, back squat, farmer walk, weighted plank, shrugs,
 * push-ups, plank) and 2 "Cardio" (run, broad jumps, jumping jacks, swim). A workout is a day with a set; the reps
 * are those of the exercises that record reps (bench press, squat, broad jumps, jumping jacks, push-ups) and the
 * volume is weight times reps of the bench press and the squat only; shares are percent to one decimal.
 *
 * ## The months (all categories)
 *
 * | month | workouts | sets | reps | volume kg |
 * |---|---|---|---|---|
 * | August | 17 | 33 | 270 | 6563.4783 |
 * | September | 12 | 17 | 226 | 2314.85 |
 * | October | 11 | 13 | 147 | 1319.3481 |
 * | November | 11 | 13 | 135 | 4287.5 |
 *
 * August: bench 4325 (1310 + 590 + 585 + 270 + 480 + 440 + 650) and squat 2238.4783 (884.505 + 1020.583 +
 * 333.3903) kg, 17 workouts on the 3rd to 13th, 17th, 18th, 24th and 29th to 31st. The year is 51 workouts, 76 sets,
 * 778 reps and 14485.1764 kg (bench 10675, squat 3810.1764). Strength has 37 of the 51 workouts, Cardio 20; the six
 * days that have both (29 to 31 August, 1, 4 and 5 September) are in both, which is why the shares of the workouts
 * add up to more than 100 percent.
 *
 * ## The weeks
 *
 * The week of Monday 31 August to Sunday 6 September has 7 workouts, 14 sets, 212 reps and 1262.35 kg (bench
 * 65 x 5 twice = 650, squat 61.235 x 10 = 612.35); the week with Saturday as its first day, 29 August to 4
 * September, has 7 workouts, 17 sets, 196 reps and 2182.35 kg and lies in two months.
 */
object FixtureAnalysis {
    private const val STRENGTH = 1L
    private const val CARDIO = 2L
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

    val strength = Category(id = STRENGTH, name = "Strength", color = 0xFFD32F2F.toInt())
    val cardio = Category(id = CARDIO, name = "Cardio", color = 0xFF1976D2.toInt())
    val categories: List<Category> = listOf(strength, cardio)

    /** The anchor day of the cases below: Tuesday 1 September 2026. */
    val ANCHOR: LocalDate = LocalDate.of(2026, 9, 1)

    private fun figures(
        workouts: Int,
        sets: Int,
        reps: Int,
        volumeKg: Double,
    ) = BreakdownFigures(workouts, sets, reps, volumeKg)

    private fun row(
        figures: BreakdownFigures,
        workouts: Double,
        sets: Double,
        reps: Double,
        volume: Double,
    ) = ExpectedRow(figures, BreakdownShares(workouts, sets, reps, volume))

    private fun date(
        month: Int,
        day: Int,
    ) = LocalDate.of(2026, month, day)

    /** Monday 31 August to Sunday 6 September 2026. */
    val weekMondayStart =
        BreakdownCase(
            name = "week of 31 August to 6 September, Monday start",
            kind = StatisticsPeriodKind.WEEK,
            day = ANCHOR,
            weekStart = WeekStart.MONDAY,
            total = figures(7, 14, 212, 1262.35),
            categories =
                mapOf(
                    STRENGTH to row(figures(5, 7, 20, 1262.35), 71.4, 50.0, 9.4, 100.0),
                    CARDIO to row(figures(6, 7, 192, 0.0), 85.7, 50.0, 90.6, 0.0),
                ),
            exercises =
                mapOf(
                    STRENGTH to
                        mapOf(
                            BENCH to row(figures(1, 2, 10, 650.0), 20.0, 28.6, 50.0, 51.5),
                            SQUAT to row(figures(1, 1, 10, 612.35), 20.0, 14.3, 50.0, 48.5),
                            FARMER_WALK to row(figures(3, 3, 0, 0.0), 60.0, 42.9, 0.0, 0.0),
                            WEIGHTED_PLANK to row(figures(1, 1, 0, 0.0), 20.0, 14.3, 0.0, 0.0),
                        ),
                    CARDIO to
                        mapOf(
                            RUN to row(figures(3, 3, 0, 0.0), 50.0, 42.9, 0.0, 0.0),
                            BROAD_JUMPS to row(figures(1, 1, 12, 0.0), 16.7, 14.3, 6.3, 0.0),
                            JUMPING_JACKS to row(figures(3, 3, 180, 0.0), 50.0, 42.9, 93.8, 0.0),
                        ),
                ),
        )

    /** Saturday 29 August to Friday 4 September 2026: a week in two months. */
    val weekSaturdayStart =
        BreakdownCase(
            name = "week of 29 August to 4 September, Saturday start",
            kind = StatisticsPeriodKind.WEEK,
            day = ANCHOR,
            weekStart = WeekStart.SATURDAY,
            total = figures(7, 17, 196, 2182.35),
            categories =
                mapOf(
                    STRENGTH to row(figures(6, 9, 36, 2182.35), 85.7, 52.9, 18.4, 100.0),
                    CARDIO to row(figures(6, 8, 160, 0.0), 85.7, 47.1, 81.6, 0.0),
                ),
        )

    val monthAugust =
        BreakdownCase(
            name = "August 2026",
            kind = StatisticsPeriodKind.MONTH,
            day = date(8, 15),
            weekStart = WeekStart.MONDAY,
            total = figures(17, 33, 270, 6563.4783),
            categories =
                mapOf(
                    STRENGTH to row(figures(13, 24, 110, 6563.4783), 76.5, 72.7, 40.7, 100.0),
                    CARDIO to row(figures(7, 9, 160, 0.0), 41.2, 27.3, 59.3, 0.0),
                ),
            exercises =
                mapOf(
                    STRENGTH to
                        mapOf(
                            BENCH to row(figures(7, 12, 67, 4325.0), 53.8, 50.0, 60.9, 65.9),
                            SQUAT to row(figures(3, 5, 23, 2238.4783), 23.1, 20.8, 20.9, 34.1),
                            FARMER_WALK to row(figures(3, 3, 0, 0.0), 23.1, 12.5, 0.0, 0.0),
                            WEIGHTED_PLANK to row(figures(1, 1, 0, 0.0), 7.7, 4.2, 0.0, 0.0),
                            SHRUGS to row(figures(1, 1, 0, 0.0), 7.7, 4.2, 0.0, 0.0),
                            PUSH_UPS to row(figures(1, 1, 20, 0.0), 7.7, 4.2, 18.2, 0.0),
                            PLANK to row(figures(1, 1, 0, 0.0), 7.7, 4.2, 0.0, 0.0),
                        ),
                    CARDIO to
                        mapOf(
                            RUN to ExpectedRow(figures(4, 4, 0, 0.0)),
                            BROAD_JUMPS to ExpectedRow(figures(1, 1, 10, 0.0)),
                            JUMPING_JACKS to ExpectedRow(figures(3, 3, 150, 0.0)),
                            SWIM to ExpectedRow(figures(1, 1, 0, 0.0)),
                        ),
                ),
        )

    val year2026 =
        BreakdownCase(
            name = "the year 2026",
            kind = StatisticsPeriodKind.YEAR,
            day = date(9, 1),
            weekStart = WeekStart.MONDAY,
            total = figures(51, 76, 778, 14485.1764),
            categories =
                mapOf(
                    STRENGTH to row(figures(37, 54, 366, 14485.1764), 72.5, 71.1, 47.0, 100.0),
                    CARDIO to row(figures(20, 22, 412, 0.0), 39.2, 28.9, 53.0, 0.0),
                ),
            exercises =
                mapOf(
                    STRENGTH to
                        mapOf(
                            BENCH to row(figures(16, 24, 204, 10675.0), 43.2, 44.4, 55.7, 73.7),
                            SQUAT to row(figures(6, 8, 42, 3810.1764), 16.2, 14.8, 11.5, 26.3),
                            FARMER_WALK to ExpectedRow(figures(7, 7, 0, 0.0)),
                            WEIGHTED_PLANK to ExpectedRow(figures(4, 4, 0, 0.0)),
                            SHRUGS to ExpectedRow(figures(3, 3, 0, 0.0)),
                            PUSH_UPS to ExpectedRow(figures(4, 4, 120, 0.0)),
                            PLANK to ExpectedRow(figures(4, 4, 0, 0.0)),
                        ),
                ),
        )

    /** 6 to 14 October 2026, both included: a range inside a month. */
    val customOctober =
        BreakdownCase(
            name = "custom range 6 to 14 October 2026",
            kind = StatisticsPeriodKind.CUSTOM,
            day = ANCHOR,
            weekStart = WeekStart.MONDAY,
            custom = DateSpan(date(10, 6), date(10, 14)),
            total = figures(9, 10, 131, 959.3481),
            categories =
                mapOf(
                    STRENGTH to row(figures(5, 6, 39, 959.3481), 55.6, 60.0, 29.8, 100.0),
                    CARDIO to row(figures(4, 4, 92, 0.0), 44.4, 40.0, 70.2, 0.0),
                ),
            exercises =
                mapOf(
                    STRENGTH to
                        mapOf(
                            SQUAT to row(figures(2, 2, 9, 959.3481), 40.0, 33.3, 23.1, 100.0),
                            FARMER_WALK to row(figures(1, 1, 0, 0.0), 20.0, 16.7, 0.0, 0.0),
                            WEIGHTED_PLANK to row(figures(1, 1, 0, 0.0), 20.0, 16.7, 0.0, 0.0),
                            SHRUGS to row(figures(1, 1, 0, 0.0), 20.0, 16.7, 0.0, 0.0),
                            PUSH_UPS to row(figures(1, 1, 30, 0.0), 20.0, 16.7, 76.9, 0.0),
                        ),
                    CARDIO to
                        mapOf(
                            RUN to ExpectedRow(figures(1, 1, 0, 0.0)),
                            BROAD_JUMPS to ExpectedRow(figures(1, 1, 12, 0.0)),
                            JUMPING_JACKS to ExpectedRow(figures(1, 1, 80, 0.0)),
                            SWIM to ExpectedRow(figures(1, 1, 0, 0.0)),
                        ),
                ),
        )

    /** July 2026: before the first set. */
    val monthJuly =
        BreakdownCase(
            name = "July 2026, no sets",
            kind = StatisticsPeriodKind.MONTH,
            day = date(7, 10),
            weekStart = WeekStart.MONDAY,
            total = null,
        )

    val cases: List<BreakdownCase> =
        listOf(weekMondayStart, weekSaturdayStart, monthAugust, year2026, customOctober, monthJuly)

    private val none = BreakdownFigures.Zero

    /** The figures of the twelve months of 2026, all categories, January first. */
    val months2026: List<BreakdownFigures> =
        listOf(none, none, none, none, none, none, none) +
            listOf(
                figures(17, 33, 270, 6563.4783),
                figures(12, 17, 226, 2314.85),
                figures(11, 13, 147, 1319.3481),
                figures(11, 13, 135, 4287.5),
                none,
            )

    /** The same for the category Cardio only. */
    val cardioMonths2026: List<BreakdownFigures> =
        listOf(none, none, none, none, none, none, none) +
            listOf(
                figures(7, 9, 160, 0.0),
                figures(6, 6, 152, 0.0),
                figures(4, 4, 92, 0.0),
                figures(3, 3, 8, 0.0),
                none,
            )

    /** The same for the bench press only. */
    val benchMonths2026: List<BreakdownFigures> =
        listOf(none, none, none, none, none, none, none) +
            listOf(
                figures(7, 12, 67, 4325.0),
                figures(3, 4, 29, 1702.5),
                figures(1, 2, 16, 360.0),
                figures(5, 6, 92, 4287.5),
                none,
            )

    /**
     * The weeks that have a day in August 2026 (Monday start) with the figures of their whole seven days: the first
     * week, 27 July to 2 August, has no set; the last, 31 August to 6 September, is the week of [weekMondayStart].
     */
    val augustWeeks: List<Pair<DateSpan, BreakdownFigures>> =
        listOf(
            DateSpan(LocalDate.of(2026, 7, 27), LocalDate.of(2026, 8, 2)) to none,
            DateSpan(date(8, 3), date(8, 9)) to figures(7, 10, 91, 2194.505),
            DateSpan(date(8, 10), date(8, 16)) to figures(4, 8, 38, 1610.583),
            DateSpan(date(8, 17), date(8, 23)) to figures(2, 3, 12, 918.3903),
            DateSpan(date(8, 24), date(8, 30)) to figures(3, 7, 79, 1190.0),
            DateSpan(date(8, 31), date(9, 6)) to figures(7, 14, 212, 1262.35),
        )

    /**
     * Finished workout times on five days (no time is stored in [FixtureDataset]; the days are ones it has sets
     * on): 60, 75, 45, 90 and 60 minutes, so 19800 seconds in all and an average of 3960 seconds, 66 minutes.
     */
    val durations: List<WorkoutDuration> =
        listOf(
            WorkoutDuration(date(8, 3), Duration.ofMinutes(60)),
            WorkoutDuration(date(8, 10), Duration.ofMinutes(75)),
            WorkoutDuration(date(8, 17), Duration.ofMinutes(45)),
            WorkoutDuration(date(9, 7), Duration.ofMinutes(90)),
            WorkoutDuration(date(9, 14), Duration.ofMinutes(60)),
        )

    const val DURATIONS_AVERAGE_SECONDS = 3960L
}
