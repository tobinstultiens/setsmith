package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.test.core.app.ApplicationProvider
import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphSeries
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.unitLabels
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.util.Locale

/** The line under an exercise graph (UI-06b): the value with the set behind it, or the day's number of sets. */
@RunWith(RobolectricTestRunner::class)
class GraphPointLineTextTest {
    private val resources = ApplicationProvider.getApplicationContext<android.content.Context>().resources
    private val formatter = GraphFormatter(resources, Locale.US)
    private val day = LocalDate.of(2026, 12, 2)

    private fun set(
        id: Long,
        order: Int,
        weightKg: Double = 0.0,
        reps: Int = 0,
        metres: Double = 0.0,
        seconds: Long = 0,
    ) = WorkoutSet(
        id = id,
        exerciseId = 1,
        date = day,
        order = order,
        weightKg = weightKg,
        reps = reps,
        distanceMetres = metres,
        durationSeconds = seconds,
    )

    private fun line(
        type: ExerciseType,
        sets: List<WorkoutSet>,
        metric: GraphMetric,
        system: UnitSystem = UnitSystem.METRIC,
    ): Pair<String, String> {
        val series = GraphSeries.of(type, sets, metric, DateSpan.Unbounded, 5, system, system)
        val setFormatter = SetFormatter(system, Locale.US, unitLabels(resources))
        val state = formatter.pointLine(series, series.points.single(), 0, 5) { setFormatter.format(it, type) }
        return state.value to state.openDescription
    }

    private val bench = listOf(set(1, 1, weightKg = 50.0, reps = 5), set(2, 2, weightKg = 67.5, reps = 5))

    @Test
    fun `estimated 1RM shows the set it came from, in kilograms`() {
        val (value, description) = line(ExerciseType.WEIGHT_AND_REPS, bench, GraphMetric.ESTIMATED_ONE_REP_MAX)

        assertEquals("75.95 kg (67.5 kg × 5)", value)
        assertEquals("75.95 kg, from the set 67.5 kg × 5, on Dec 2, 2026. Opens that day", description)
    }

    @Test
    fun `the set is shown in pounds when the unit is pounds`() {
        val (value, _) = line(ExerciseType.WEIGHT_AND_REPS, bench, GraphMetric.MAX_WEIGHT, UnitSystem.IMPERIAL)

        assertEquals("148.81 lb (148.81 lb × 5)", value)
    }

    @Test
    fun `volume shows the number of sets of the day instead of its name`() {
        val (value, description) = line(ExerciseType.WEIGHT_AND_REPS, bench, GraphMetric.WORKOUT_VOLUME)

        assertEquals("587.5 kg (2 sets)", value)
        assertEquals("587.5 kg, from 2 sets, on Dec 2, 2026. Opens that day", description)
    }

    @Test
    fun `one set is singular, in pounds too`() {
        val one = listOf(set(1, 1, weightKg = 100.0, reps = 3))

        assertEquals("300 kg (1 set)", line(ExerciseType.WEIGHT_AND_REPS, one, GraphMetric.WORKOUT_VOLUME).first)
        assertEquals(
            "661.39 lb (1 set)",
            line(ExerciseType.WEIGHT_AND_REPS, one, GraphMetric.WORKOUT_VOLUME, UnitSystem.IMPERIAL).first,
        )
    }

    @Test
    fun `a distance and time exercise shows the set with a dot between distance and time`() {
        val run = listOf(set(1, 1, metres = 5000.0, seconds = 1500), set(2, 2, metres = 3000.0, seconds = 1000))

        assertEquals(
            "5000 m (5000 m · 25:00)",
            line(ExerciseType.DISTANCE_AND_TIME, run, GraphMetric.MAX_DISTANCE).first,
        )
        assertEquals("25:00 (5000 m · 25:00)", line(ExerciseType.DISTANCE_AND_TIME, run, GraphMetric.MAX_TIME).first)
        assertEquals("8000 m (2 sets)", line(ExerciseType.DISTANCE_AND_TIME, run, GraphMetric.TOTAL_DISTANCE).first)
    }

    @Test
    fun `a time exercise shows the time of the set`() {
        val plank = listOf(set(1, 1, seconds = 60), set(2, 2, seconds = 95))

        assertEquals("1:35 (1:35)", line(ExerciseType.TIME, plank, GraphMetric.MAX_TIME).first)
        assertEquals("2:35 (2 sets)", line(ExerciseType.TIME, plank, GraphMetric.TOTAL_TIME).first)
    }

    @Test
    fun `rep maxes keep naming the rep count`() {
        val sets = listOf(set(1, 1, weightKg = 90.0, reps = 3))
        val (value, _) = line(ExerciseType.WEIGHT_AND_REPS, sets, GraphMetric.REP_MAXES)

        assertEquals("90 kg (3 reps)", value)
    }
}
