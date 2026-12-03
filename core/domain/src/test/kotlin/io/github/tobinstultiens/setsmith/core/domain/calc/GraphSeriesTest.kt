package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureGraphs
import io.github.tobinstultiens.setsmith.core.domain.fixture.GraphCase
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.LocalDate

/** Every case of [FixtureGraphs] against the real fixture dataset: values, days, unit and order. */
@RunWith(Parameterized::class)
class FixtureGraphSeriesTest(
    private val case: GraphCase,
) {
    @Test
    fun `the series matches the hand worked one`() {
        val exercise = FixtureDataset.exercises.first { it.id == case.exerciseId }
        val series =
            GraphSeries.of(
                type = exercise.type,
                sets = FixtureDataset.setsOf(exercise).shuffled(java.util.Random(7)),
                metric = case.metric,
                span = case.span,
                repCount = case.repCount,
                weightSystem = case.weightSystem,
                appSystem = case.appSystem,
            )
        assertEquals(case.unit, series.unit)
        assertEquals(case.points.map { it.date }, series.points.map { it.date })
        assertEquals(case.points.map { it.value }, series.points.map { it.value })
        val expectedX = case.points.map { it.x?.toDouble() ?: it.date.toEpochDay().toDouble() }
        assertEquals(expectedX, series.points.map { it.x })
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun cases(): List<Array<Any>> = FixtureGraphs.cases.map { arrayOf(it) }
    }
}

class GraphSeriesTest {
    private val day1 = LocalDate.of(2026, 3, 1)
    private val day2 = LocalDate.of(2026, 3, 8)

    private fun series(
        type: ExerciseType,
        sets: List<WorkoutSet>,
        metric: GraphMetric,
        span: DateSpan = DateSpan.Unbounded,
        repCount: Int = 5,
        app: UnitSystem = UnitSystem.METRIC,
    ) = GraphSeries.of(type, sets, metric, span, repCount, app, app)

    private fun set(
        id: Long,
        date: LocalDate,
        order: Int = 1,
        weightKg: Double = 0.0,
        reps: Int = 0,
        metres: Double = 0.0,
        seconds: Long = 0,
        unit: DistanceUnit = DistanceUnit.METRES,
    ) = WorkoutSet(
        id = id,
        exerciseId = 1,
        date = date,
        order = order,
        weightKg = weightKg,
        reps = reps,
        distanceMetres = metres,
        durationSeconds = seconds,
        distanceUnit = unit,
    )

    @Test
    fun `a metric that does not apply to the type has no points, whatever the sets hold`() {
        val sets = listOf(set(1, day1, weightKg = 50.0, reps = 5, metres = 100.0, seconds = 60))
        for (type in ExerciseType.entries) {
            for (metric in GraphMetric.entries.filterNot { it.appliesTo(type) }) {
                assertTrue("$type $metric", series(type, sets, metric).points.isEmpty())
            }
        }
    }

    @Test
    fun `every metric of every type can be calculated for the fixture without failing`() {
        for (exercise in FixtureDataset.exercises) {
            for (metric in GraphMetric.forType(exercise.type)) {
                val result = series(exercise.type, FixtureDataset.setsOf(exercise), metric)
                assertTrue("${exercise.name} $metric", result.points.isNotEmpty())
            }
        }
    }

    @Test
    fun `zero weight sets give no estimate and no weight point`() {
        val sets = listOf(set(1, day1, weightKg = 0.0, reps = 12), set(2, day2, weightKg = 40.0, reps = 12))
        for (metric in listOf(GraphMetric.ESTIMATED_ONE_REP_MAX, GraphMetric.MAX_WEIGHT, GraphMetric.WORKOUT_VOLUME)) {
            val points = series(ExerciseType.WEIGHT_AND_REPS, sets, metric).points
            assertEquals(metric.name, listOf(day2), points.map { it.date })
        }
        assertTrue(series(ExerciseType.WEIGHT_AND_REPS, sets, GraphMetric.REP_MAXES).points.size == 1)
        // The bodyweight set still counts for reps.
        assertEquals(2, series(ExerciseType.WEIGHT_AND_REPS, sets, GraphMetric.WORKOUT_REPS).points.size)
    }

    @Test
    fun `the estimate has no rep cap`() {
        val sets = listOf(set(1, day1, weightKg = 70.0, reps = 30))
        assertEquals(
            140.0,
            series(ExerciseType.WEIGHT_AND_REPS, sets, GraphMetric.ESTIMATED_ONE_REP_MAX).points.single().value,
            0.0,
        )
    }

    @Test
    fun `a day total distance sums mixed units in metres and shows the unit of the most recent set`() {
        // 2 km in kilometres (first) then 1 mile and 500 m (second, entered in miles and metres): 2000 + 1609.344 +
        // 500 = 4109.344 m. The latest set of the day is the one in miles, so 4109.344 m = 2.553 mi.
        val sets =
            listOf(
                set(1, day1, order = 1, metres = 2000.0, unit = DistanceUnit.KILOMETRES),
                set(2, day1, order = 2, metres = 500.0, unit = DistanceUnit.METRES),
                set(3, day1, order = 3, metres = 1609.344, unit = DistanceUnit.MILES),
            )
        val total = series(ExerciseType.DISTANCE, sets, GraphMetric.TOTAL_DISTANCE)
        assertEquals(GraphUnit.MILES, total.unit)
        assertEquals(2.55, total.points.single().value, 0.0)
        val longest = series(ExerciseType.DISTANCE, sets, GraphMetric.MAX_DISTANCE)
        assertEquals(1.24, longest.points.single().value, 0.0)
    }

    @Test
    fun `the unit of a distance series is the unit of the most recent set in the range, not of the whole history`() {
        val sets =
            listOf(
                set(1, day1, metres = 1000.0, unit = DistanceUnit.KILOMETRES),
                set(2, day2, metres = 1609.344, unit = DistanceUnit.MILES),
            )
        val all = series(ExerciseType.DISTANCE, sets, GraphMetric.MAX_DISTANCE)
        assertEquals(GraphUnit.MILES, all.unit)
        assertEquals(listOf(0.62, 1.0), all.points.map { it.value })
        val first = series(ExerciseType.DISTANCE, sets, GraphMetric.MAX_DISTANCE, DateSpan(day1, day1))
        assertEquals(GraphUnit.KILOMETRES, first.unit)
        assertEquals(listOf(1.0), first.points.map { it.value })
    }

    @Test
    fun `pace is lower is better and a set without distance or time has no speed`() {
        val sets =
            listOf(
                set(1, day1, metres = 5000.0, seconds = 1500, unit = DistanceUnit.KILOMETRES),
                set(2, day1, order = 2, metres = 0.0, seconds = 600),
                set(3, day2, metres = 1000.0, seconds = 0, unit = DistanceUnit.KILOMETRES),
            )
        val pace = series(ExerciseType.DISTANCE_AND_TIME, sets, GraphMetric.MAX_PACE)
        assertTrue(pace.lowerIsBetter)
        assertEquals(listOf(300.0), pace.points.map { it.value })
        assertFalse(series(ExerciseType.DISTANCE_AND_TIME, sets, GraphMetric.MAX_SPEED).lowerIsBetter)
        assertEquals(
            listOf(12.0),
            series(ExerciseType.DISTANCE_AND_TIME, sets, GraphMetric.MAX_SPEED).points.map { it.value },
        )
    }

    @Test
    fun `the best pace of a day is its lowest and the best speed its highest`() {
        val sets =
            listOf(
                set(1, day1, metres = 1000.0, seconds = 300),
                set(2, day1, order = 2, metres = 1000.0, seconds = 240),
            )
        assertEquals(
            240.0,
            series(ExerciseType.DISTANCE_AND_TIME, sets, GraphMetric.MAX_PACE).points.single().value,
            0.0,
        )
        assertEquals(
            15.0,
            series(ExerciseType.DISTANCE_AND_TIME, sets, GraphMetric.MAX_SPEED).points.single().value,
            0.0,
        )
    }

    @Test
    fun `the span includes both edges and leaves other days out`() {
        val sets = (1..5).map { set(it.toLong(), LocalDate.of(2026, 3, it), weightKg = 10.0 * it, reps = 5) }
        val points =
            series(
                ExerciseType.WEIGHT_AND_REPS,
                sets,
                GraphMetric.MAX_WEIGHT,
                DateSpan(sets[1].date, sets[3].date),
            ).points
        assertEquals(listOf(20.0, 30.0, 40.0), points.map { it.value })
        assertTrue(
            series(
                ExerciseType.WEIGHT_AND_REPS,
                sets,
                GraphMetric.MAX_WEIGHT,
                DateSpan(sets[3].date, sets[1].date),
            ).points.isEmpty(),
        )
    }

    @Test
    fun `an empty exercise gives an empty series with the default units`() {
        val none = series(ExerciseType.DISTANCE_AND_TIME, emptyList(), GraphMetric.MAX_PACE, app = UnitSystem.IMPERIAL)
        assertTrue(none.points.isEmpty())
        assertEquals(GraphUnit.PACE_PER_MILE, none.unit)
        assertNull(none.trend)
    }

    @Test
    fun `rep maxes are drawn for 1 to 15 reps only and weight for reps takes exactly that rep count`() {
        val sets =
            listOf(
                set(1, day1, weightKg = 100.0, reps = 15),
                set(2, day1, order = 2, weightKg = 90.0, reps = 16),
                set(3, day2, weightKg = 80.0, reps = 15),
            )
        assertEquals(
            listOf(15.0),
            series(ExerciseType.WEIGHT_AND_REPS, sets, GraphMetric.REP_MAXES).points.map { it.x },
        )
        assertEquals(
            listOf(100.0, 80.0),
            series(
                ExerciseType.WEIGHT_AND_REPS,
                sets,
                GraphMetric.WEIGHT_FOR_REPS,
                repCount = 15,
            ).points.map { it.value },
        )
        assertTrue(
            series(ExerciseType.WEIGHT_AND_REPS, sets, GraphMetric.WEIGHT_FOR_REPS, repCount = 14).points.isEmpty(),
        )
    }

    @Test
    fun `the most frequent rep count starts the weight for reps graph, five without history`() {
        assertEquals(5, GraphRepCounts.default(emptyList()))
        val sets =
            listOf(8, 8, 5, 5, 3, 16, 16, 16).mapIndexed {
                i,
                reps,
                ->
                set(i.toLong(), day1, order = i + 1, weightKg = 50.0, reps = reps)
            } +
                set(99, day1, order = 99, weightKg = 0.0, reps = 12)
        // 5 and 8 both twice: the lower one; 16 is above the range and 12 has no weight.
        assertEquals(5, GraphRepCounts.default(sets))
        assertEquals(3, GraphRepCounts.default(listOf(set(1, day1, weightKg = 50.0, reps = 3))))
    }
}
