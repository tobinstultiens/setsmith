package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric.ESTIMATED_ONE_REP_MAX
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric.MAX_DISTANCE
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric.MAX_PACE
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric.MAX_REPS
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric.MAX_SPEED
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric.MAX_TIME
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric.MAX_WEIGHT
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric.REP_MAXES
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric.TOTAL_DISTANCE
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric.TOTAL_TIME
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric.WEIGHT_FOR_REPS
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric.WORKOUT_REPS
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric.WORKOUT_VOLUME
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GraphMetricTest {
    @Test
    fun `the list is exactly the metrics PRG-03 names, weight ones first`() {
        assertEquals(
            listOf(
                ESTIMATED_ONE_REP_MAX,
                MAX_WEIGHT,
                WORKOUT_VOLUME,
                WORKOUT_REPS,
                MAX_REPS,
                WEIGHT_FOR_REPS,
                REP_MAXES,
                MAX_DISTANCE,
                MAX_TIME,
                MAX_SPEED,
                MAX_PACE,
                TOTAL_DISTANCE,
                TOTAL_TIME,
            ),
            GraphMetric.entries,
        )
    }

    @Test
    fun `weight and reps get the seven weight metrics, distance and time the six others`() {
        assertEquals(
            listOf(
                ESTIMATED_ONE_REP_MAX,
                MAX_WEIGHT,
                WORKOUT_VOLUME,
                WORKOUT_REPS,
                MAX_REPS,
                WEIGHT_FOR_REPS,
                REP_MAXES,
            ),
            GraphMetric.forType(ExerciseType.WEIGHT_AND_REPS),
        )
        assertEquals(
            listOf(MAX_DISTANCE, MAX_TIME, MAX_SPEED, MAX_PACE, TOTAL_DISTANCE, TOTAL_TIME),
            GraphMetric.forType(ExerciseType.DISTANCE_AND_TIME),
        )
    }

    @Test
    fun `the other types get the metrics of the values they record`() {
        val expected =
            mapOf(
                ExerciseType.WEIGHT_AND_DISTANCE to listOf(MAX_WEIGHT, MAX_DISTANCE, TOTAL_DISTANCE),
                ExerciseType.WEIGHT_AND_TIME to listOf(MAX_WEIGHT, MAX_TIME, TOTAL_TIME),
                ExerciseType.REPS_AND_DISTANCE to listOf(WORKOUT_REPS, MAX_REPS, MAX_DISTANCE, TOTAL_DISTANCE),
                ExerciseType.REPS_AND_TIME to listOf(WORKOUT_REPS, MAX_REPS, MAX_TIME, TOTAL_TIME),
                ExerciseType.WEIGHT to listOf(MAX_WEIGHT),
                ExerciseType.REPS to listOf(WORKOUT_REPS, MAX_REPS),
                ExerciseType.DISTANCE to listOf(MAX_DISTANCE, TOTAL_DISTANCE),
                ExerciseType.TIME to listOf(MAX_TIME, TOTAL_TIME),
            )
        for ((type, metrics) in expected) assertEquals(type.name, metrics, GraphMetric.forType(type))
    }

    @Test
    fun `every metric has its own stored code, and the codes never change`() {
        assertEquals(
            listOf(
                "estimated_1rm",
                "max_weight",
                "workout_volume",
                "workout_reps",
                "max_reps",
                "weight_for_reps",
                "rep_maxes",
                "max_distance",
                "max_time",
                "max_speed",
                "max_pace",
                "total_distance",
                "total_time",
            ),
            GraphMetric.entries.map { it.code },
        )
        for (metric in GraphMetric.entries) assertEquals(metric, GraphMetric.fromCode(metric.code))
    }

    @Test
    fun `an unknown or missing stored code reads as no default graph`() {
        assertNull(GraphMetric.fromCode(null))
        assertNull(GraphMetric.fromCode(""))
        assertNull(GraphMetric.fromCode("ESTIMATED_ONE_REP_MAX"))
        assertNull(GraphMetric.fromCode("max_power"))
    }

    @Test
    fun `a type change keeps a default graph that still applies and clears one that does not`() {
        assertEquals(MAX_WEIGHT, GraphMetric.keptFor(MAX_WEIGHT, ExerciseType.WEIGHT))
        assertEquals(MAX_TIME, GraphMetric.keptFor(MAX_TIME, ExerciseType.WEIGHT_AND_TIME))
        assertNull(GraphMetric.keptFor(ESTIMATED_ONE_REP_MAX, ExerciseType.WEIGHT))
        assertNull(GraphMetric.keptFor(MAX_PACE, ExerciseType.WEIGHT_AND_REPS))
        assertNull(GraphMetric.keptFor(null, ExerciseType.WEIGHT_AND_REPS))
    }
}
