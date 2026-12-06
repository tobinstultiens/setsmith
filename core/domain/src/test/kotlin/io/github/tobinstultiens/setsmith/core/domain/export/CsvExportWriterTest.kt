package io.github.tobinstultiens.setsmith.core.domain.export

import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.Measurement
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class CsvExportWriterTest {
    private val squat = Exercise(id = 1, name = "Squat", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val run = Exercise(id = 2, name = "Run", categoryId = 2, type = ExerciseType.DISTANCE_AND_TIME)
    private val plank = Exercise(id = 3, name = "Plank", categoryId = 1, type = ExerciseType.TIME)
    private val categories = listOf(Category(1, "Legs", 0), Category(2, "Cardio", 0))

    private fun day(d: Int) = LocalDate.of(2026, 12, d)

    private fun weightSet(
        id: Long,
        exercise: Exercise,
        date: LocalDate,
        order: Int,
        kg: Double = 100.0,
        comment: String = "",
    ) = WorkoutSet(id, exercise.id, date, order, weightKg = kg, reps = 5, comment = comment)

    private suspend fun workouts(
        sets: List<WorkoutSet>,
        range: ExportDateRange = ExportDateRange.All,
        system: UnitSystem = UnitSystem.METRIC,
    ): Pair<Int, List<String>> {
        val writer =
            CsvExportWriter(
                FakeWorkoutRepository(sets),
                FakeExerciseRepository(listOf(squat, run, plank)),
                FakeCategoryRepository(categories),
                FakeMeasurementRepository(),
                FakeSettingsRepository(initialUnitSystem = system),
            )
        val out = StringBuilder()
        val rows = writer.writeWorkouts(range, out)
        return rows to
            out
                .toString()
                .split("\r\n")
                .also { assertEquals("", it.last()) }
                .dropLast(1)
    }

    // EFF-01 added "Effort" and "Drop Of Set" at the end.
    private val header =
        "Date,Exercise,Category,Weight,Weight Unit,Reps,Distance,Distance Unit,Time,Set Type,Comment,Effort,Drop Of Set"

    @Test
    fun `the header is exact and an empty export is a file with only the header`() =
        runTest {
            val (rows, lines) = workouts(emptyList())
            assertEquals(0, rows)
            assertEquals(listOf(header), lines)
        }

    @Test
    fun `sets are ordered by date, then workout order, then set order`() =
        runTest {
            val sets =
                listOf(
                    weightSet(1, squat, day(3), 1, comment = "d3"),
                    weightSet(2, run.copy(), day(2), 1).copy(durationSeconds = 600, distanceMetres = 1000.0),
                    weightSet(3, squat, day(2), 1, comment = "squat first set"),
                    weightSet(4, squat, day(2), 2, comment = "squat second set"),
                )
            val (rows, lines) = workouts(sets)
            assertEquals(4, rows)
            // On day 2 the run was logged first (id 2), so it leads the workout although squat's set 1 has order 1.
            assertEquals(
                listOf("Run", "Squat", "Squat", "Squat"),
                lines.drop(1).map { it.split(",")[1] },
            )
            assertEquals(
                listOf("2026-12-02", "2026-12-02", "2026-12-02", "2026-12-03"),
                lines.drop(1).map { it.take(10) },
            )
            assertEquals("squat second set", lines[3].split(",")[COMMENT])
        }

    @Test
    fun `date range is inclusive at both ends`() =
        runTest {
            val sets = (1..5).map { weightSet(it.toLong(), squat, day(it), 1, comment = "day$it") }

            suspend fun comments(range: ExportDateRange) =
                workouts(sets, range).second.drop(1).map { it.split(",")[COMMENT] }

            assertEquals(listOf("day2", "day3", "day4"), comments(ExportDateRange(day(2), day(4))))
            assertEquals(listOf("day3"), comments(ExportDateRange(day(3), day(3))))
            assertEquals(listOf("day4", "day5"), comments(ExportDateRange(start = day(4))))
            assertEquals(listOf("day1", "day2"), comments(ExportDateRange(end = day(2))))
            assertEquals(5, comments(ExportDateRange.All).size)
            assertEquals(emptyList<String>(), comments(ExportDateRange(day(6), day(9))))
            assertEquals(listOf(header), workouts(sets, ExportDateRange(day(6), day(9))).second)
            // An end before the start holds nothing.
            assertEquals(listOf(header), workouts(sets, ExportDateRange(day(4), day(2))).second)
        }

    @Test
    fun `weights follow the unit system and all four distance units keep their own unit`() =
        runTest {
            val units = DistanceUnit.entries
            val sets =
                listOf(weightSet(1, squat, day(2), 1, kg = 100.0)) +
                    units.mapIndexed { index, unit ->
                        WorkoutSet(
                            id = 10L + index,
                            exerciseId = run.id,
                            date = day(2),
                            order = index + 1,
                            distanceMetres = 1609.344,
                            distanceUnit = unit,
                            durationSeconds = 90_000L,
                        )
                    }
            val metric = workouts(sets).second.drop(1)
            assertEquals("2026-12-02,Squat,Legs,100,kg,5,,,,Normal,,,", metric[0])
            assertEquals(
                listOf(
                    "2026-12-02,Run,Cardio,,,,1609.34,m,25:00:00,Normal,,,",
                    "2026-12-02,Run,Cardio,,,,1.61,km,25:00:00,Normal,,,",
                    "2026-12-02,Run,Cardio,,,,1,mi,25:00:00,Normal,,,",
                    "2026-12-02,Run,Cardio,,,,5280,ft,25:00:00,Normal,,,",
                ),
                metric.drop(1),
            )
            val imperial = workouts(sets, system = UnitSystem.IMPERIAL).second.drop(1)
            assertEquals("2026-12-02,Squat,Legs,220.46,lb,5,,,,Normal,,,", imperial[0])
            assertEquals(metric.drop(1), imperial.drop(1))
        }

    @Test
    fun `a set's effort and the set a drop follows are written, a planned set is not`() =
        runTest {
            val sets =
                listOf(
                    weightSet(1, squat, day(2), 1).copy(effort = Effort.of(9)),
                    weightSet(2, squat, day(2), 2, kg = 70.0).copy(setType = SetType.DROP, parentSetId = 1),
                    weightSet(3, squat, day(2), 3, kg = 102.5),
                    weightSet(4, squat, day(2), 4, kg = 60.0).copy(setType = SetType.DROP, parentSetId = 3),
                    weightSet(5, squat, day(2), 5, kg = 110.0).copy(isPlanned = true),
                    weightSet(6, squat, day(3), 1, kg = 120.0).copy(isPlanned = true),
                )
            val (rows, lines) = workouts(sets)
            assertEquals(4, rows)
            assertEquals(
                listOf(
                    "2026-12-02,Squat,Legs,100,kg,5,,,,Normal,,9,",
                    "2026-12-02,Squat,Legs,70,kg,5,,,,Drop,,,1",
                    "2026-12-02,Squat,Legs,102.5,kg,5,,,,Normal,,,",
                    "2026-12-02,Squat,Legs,60,kg,5,,,,Drop,,,2",
                ),
                lines.drop(1),
            )
        }

    @Test
    fun `a zero weight on a weight and reps set is written as 0`() =
        runTest {
            val (_, lines) = workouts(listOf(weightSet(1, squat, day(2), 1, kg = 0.0)))
            assertEquals("2026-12-02,Squat,Legs,0,kg,5,,,,Normal,,,", lines[1])
        }

    @Test
    fun `text columns are neutralised and quoted, numeric columns are not touched`() =
        runTest {
            val negative = weightSet(1, squat, day(2), 1, kg = -5.0, comment = "=cmd|' /C calc'!A0, \"x\"")
            val (_, lines) = workouts(listOf(negative))
            assertEquals("2026-12-02,Squat,Legs,-5,kg,5,,,,Normal,\"'=cmd|' /C calc'!A0, \"\"x\"\"\",,", lines[1])
        }

    @Test
    fun `category name comes from the data at export time`() =
        runTest {
            val writer =
                CsvExportWriter(
                    FakeWorkoutRepository(listOf(weightSet(1, squat, day(2), 1))),
                    FakeExerciseRepository(listOf(squat)),
                    FakeCategoryRepository(listOf(Category(1, "-Renamed, \"cat\"", 0))),
                    FakeMeasurementRepository(),
                    FakeSettingsRepository(),
                )
            val out = StringBuilder()
            writer.writeWorkouts(ExportDateRange.All, out)
            assertEquals("\"'-Renamed, \"\"cat\"\"\"", out.lines()[1].split(",Squat,")[1].substringBefore(",100"))
        }

    // Body tracker

    private val weight = Measurement(1, "Body Weight", MeasurementUnit.SYSTEM_WEIGHT, position = 0)
    private val waist = Measurement(2, "Waist", MeasurementUnit.SYSTEM_LENGTH, position = 1)
    private val custom = Measurement(3, "=Steps", MeasurementUnit.CUSTOM, customUnit = "k steps", position = 2)

    private fun entry(
        id: Long,
        measurement: Measurement,
        date: LocalDate,
        hour: Int,
        minute: Int,
        value: Double,
        comment: String = "",
    ) = MeasurementEntry(
        id,
        measurement.id,
        LocalDateTime.of(date, java.time.LocalTime.of(hour, minute)),
        value,
        comment,
    )

    private suspend fun body(
        entries: List<MeasurementEntry>,
        range: ExportDateRange = ExportDateRange.All,
        system: UnitSystem = UnitSystem.METRIC,
    ): Pair<Int, List<String>> {
        val writer =
            CsvExportWriter(
                FakeWorkoutRepository(),
                FakeExerciseRepository(),
                FakeCategoryRepository(),
                FakeMeasurementRepository(listOf(weight, waist, custom), entries),
                FakeSettingsRepository(initialUnitSystem = system),
            )
        val out = StringBuilder()
        val rows = writer.writeBody(range, out)
        return rows to out.toString().split("\r\n").dropLast(1)
    }

    @Test
    fun `body file has the exact header and orders by date and time, then measurement`() =
        runTest {
            val entries =
                listOf(
                    entry(1, waist, day(2), 8, 0, 90.0),
                    entry(2, weight, day(2), 8, 0, 81.55, comment = "morning, fasted"),
                    entry(3, weight, day(1), 20, 30, 82.0),
                    entry(4, custom, day(2), 7, 5, 12.5, comment = "@home"),
                )
            val (rows, lines) = body(entries)
            assertEquals(4, rows)
            assertEquals(
                listOf(
                    "Date,Time,Measurement,Value,Unit,Comment",
                    "2026-12-01,20:30,Body Weight,82,kg,",
                    "2026-12-02,07:05,'=Steps,12.5,k steps,'@home",
                    "2026-12-02,08:00,Body Weight,81.55,kg,\"morning, fasted\"",
                    "2026-12-02,08:00,Waist,90,cm,",
                ),
                lines,
            )
        }

    @Test
    fun `body values are in the unit the app shows`() =
        runTest {
            val entries = listOf(entry(1, weight, day(2), 8, 0, 82.4), entry(2, waist, day(2), 8, 0, 100.0))
            val lines = body(entries, system = UnitSystem.IMPERIAL).second
            assertEquals("2026-12-02,08:00,Body Weight,181.66,lb,", lines[1])
            assertEquals("2026-12-02,08:00,Waist,39.37,in,", lines[2])
        }

    @Test
    fun `body range is inclusive on the day of the entry and empty gives the header`() =
        runTest {
            val entries =
                listOf(
                    entry(1, weight, day(1), 23, 59, 80.0),
                    entry(2, weight, day(2), 0, 0, 81.0),
                    entry(3, weight, day(2), 23, 59, 82.0),
                    entry(4, weight, day(3), 0, 0, 83.0),
                )
            assertEquals(2, body(entries, ExportDateRange(day(2), day(2))).first)
            assertEquals(
                listOf("Date,Time,Measurement,Value,Unit,Comment"),
                body(entries, ExportDateRange(day(9))).second,
            )
        }

    private companion object {
        /** The column of the set comment; "Effort" and "Drop Of Set" follow it since EFF-01. */
        const val COMMENT = 10
    }
}
