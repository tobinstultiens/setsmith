package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureGraphs
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The set (or set count) behind each point of an exercise graph (UI-06b), and the tie rule. */
class GraphPointSourceTest {
    private val day = LocalDate.of(2026, 3, 1)
    private val other = LocalDate.of(2026, 3, 8)

    private fun set(
        id: Long,
        date: LocalDate = day,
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

    private fun source(
        type: ExerciseType,
        sets: List<WorkoutSet>,
        metric: GraphMetric,
        repCount: Int = 5,
    ): List<GraphPointSource?> =
        GraphSeries
            .of(type, sets, metric, DateSpan.Unbounded, repCount, UnitSystem.METRIC, UnitSystem.METRIC)
            .points
            .map { it.source }

    private fun idOf(source: GraphPointSource?): Long = (source as GraphPointSource.SingleSet).set.id

    private val bench =
        listOf(
            set(1, order = 1, weightKg = 60.0, reps = 10),
            set(2, order = 2, weightKg = 80.0, reps = 3),
            set(3, order = 3, weightKg = 70.0, reps = 5),
            set(4, order = 4, weightKg = 80.0, reps = 3),
        )

    @Test
    fun `estimated 1RM comes from the set with the best estimate, the earliest of equal ones`() {
        // 80 x 3 is the best estimate; sets 2 and 4 are equal, so the earlier position (2) is the source.
        val shuffled = bench.reversed()
        assertEquals(
            listOf(2L),
            source(ExerciseType.WEIGHT_AND_REPS, shuffled, GraphMetric.ESTIMATED_ONE_REP_MAX).map(::idOf),
        )
    }

    @Test
    fun `max weight takes the heaviest set and of tied sets the earliest, as the top set of the day does`() {
        val ids = source(ExerciseType.WEIGHT_AND_REPS, bench.reversed(), GraphMetric.MAX_WEIGHT).map(::idOf)
        assertEquals(listOf(2L), ids)
        assertEquals(PersonalRecords.topSet(ExerciseType.WEIGHT_AND_REPS, bench)?.id, ids.single())
    }

    @Test
    fun `ties on the same position fall back to the lower id`() {
        val sets = listOf(set(9, order = 1, weightKg = 50.0, reps = 5), set(4, order = 1, weightKg = 50.0, reps = 5))
        assertEquals(listOf(4L), source(ExerciseType.WEIGHT_AND_REPS, sets, GraphMetric.MAX_WEIGHT).map(::idOf))
    }

    @Test
    fun `max reps and weight for reps name their set`() {
        assertEquals(
            listOf(1L),
            source(ExerciseType.WEIGHT_AND_REPS, bench, GraphMetric.MAX_REPS).map(::idOf),
        )
        // Exactly 3 reps: sets 2 and 4 at 80 kg, the earlier is the source; the 5 rep set is not a candidate.
        assertEquals(
            listOf(2L),
            source(ExerciseType.WEIGHT_AND_REPS, bench, GraphMetric.WEIGHT_FOR_REPS, repCount = 3).map(::idOf),
        )
        assertEquals(
            listOf(3L),
            source(ExerciseType.WEIGHT_AND_REPS, bench, GraphMetric.WEIGHT_FOR_REPS, repCount = 5).map(::idOf),
        )
    }

    @Test
    fun `totals over the day carry the number of sets of the day`() {
        val oneDay = bench + set(5, date = other, weightKg = 100.0, reps = 1)
        for (metric in listOf(GraphMetric.WORKOUT_VOLUME, GraphMetric.WORKOUT_REPS)) {
            assertEquals(
                metric.name,
                listOf(GraphPointSource.DaySets(4), GraphPointSource.DaySets(1)),
                source(ExerciseType.WEIGHT_AND_REPS, oneDay, metric),
            )
        }
    }

    @Test
    fun `distance and time metrics`() {
        val sets =
            listOf(
                set(1, order = 1, metres = 5000.0, seconds = 1500), // 12 km/h, pace 5:00
                set(2, order = 2, metres = 3000.0, seconds = 1500), // slower
                set(3, order = 3, metres = 5000.0, seconds = 1500), // ties set 1
                set(4, order = 4, metres = 5000.0, seconds = 1000), // fastest, also the longest distance together
                set(5, order = 5, metres = 1000.0, seconds = 2400), // longest time
            )
        val type = ExerciseType.DISTANCE_AND_TIME
        assertEquals(listOf(1L), source(type, sets, GraphMetric.MAX_DISTANCE).map(::idOf))
        assertEquals(listOf(5L), source(type, sets, GraphMetric.MAX_TIME).map(::idOf))
        assertEquals(listOf(4L), source(type, sets, GraphMetric.MAX_SPEED).map(::idOf))
        assertEquals(listOf(4L), source(type, sets, GraphMetric.MAX_PACE).map(::idOf))
        assertEquals(listOf(GraphPointSource.DaySets(5)), source(type, sets, GraphMetric.TOTAL_DISTANCE))
        assertEquals(listOf(GraphPointSource.DaySets(5)), source(type, sets, GraphMetric.TOTAL_TIME))
    }

    @Test
    fun `equal paces pick the earliest set`() {
        val sets =
            listOf(set(7, order = 2, metres = 1000.0, seconds = 300), set(8, order = 1, metres = 1000.0, seconds = 300))
        assertEquals(listOf(8L), source(ExerciseType.DISTANCE_AND_TIME, sets, GraphMetric.MAX_PACE).map(::idOf))
    }

    @Test
    fun `a day with one set names that set, for each exercise type with single set metrics`() {
        val only = set(1, weightKg = 40.0, reps = 5, metres = 800.0, seconds = 200)
        for (type in ExerciseType.entries) {
            for (metric in GraphMetric.forType(type).filterNot { it == GraphMetric.REP_MAXES }) {
                val source = source(type, listOf(only), metric).single()
                if (source is GraphPointSource.SingleSet) {
                    assertEquals("$type $metric", 1L, source.set.id)
                } else {
                    assertEquals("$type $metric", GraphPointSource.DaySets(1), source)
                }
            }
        }
    }

    @Test
    fun `rep maxes name the record set`() {
        val points =
            GraphSeries
                .of(
                    ExerciseType.WEIGHT_AND_REPS,
                    bench,
                    GraphMetric.REP_MAXES,
                    DateSpan.Unbounded,
                    5,
                    UnitSystem.METRIC,
                    UnitSystem.METRIC,
                ).points
        assertEquals(listOf(2L, 3L, 1L), points.map { idOf(it.source) })
    }

    @Test
    fun `a metric that does not apply has no points and so no source`() {
        assertTrue(source(ExerciseType.REPS, bench, GraphMetric.MAX_WEIGHT).isEmpty())
        assertNull(GraphPoint(1.0, 1.0, day).source)
    }

    @Test
    fun `every fixture series keeps its values, and each point has a source from its own day`() {
        for (case in FixtureGraphs.cases) {
            val exercise = FixtureDataset.exercises.first { it.id == case.exerciseId }
            val sets = FixtureDataset.setsOf(exercise)
            val series =
                GraphSeries.of(
                    exercise.type,
                    sets,
                    case.metric,
                    case.span,
                    case.repCount,
                    case.weightSystem,
                    case.appSystem,
                )
            assertEquals("$case", case.points.map { it.value }, series.points.map { it.value })
            for (point in series.points) {
                when (val source = point.source) {
                    is GraphPointSource.SingleSet -> {
                        assertEquals("$case", point.date, source.set.date)
                    }

                    is GraphPointSource.DaySets -> {
                        val inDay = case.span.filter(sets).count { it.date == point.date }
                        assertEquals("$case", inDay, source.count)
                    }

                    null -> {
                        error("$case has a point without a source")
                    }
                }
            }
        }
    }
}
