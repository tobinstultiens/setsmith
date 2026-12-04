package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType.ESTIMATED_ONE_REP_MAX
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType.MAX_SET_VOLUME
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType.MAX_WEIGHT
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType.MAX_WORKOUT_DISTANCE
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType.MAX_WORKOUT_TIME
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType.WORKOUT_REPS
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType.WORKOUT_VOLUME
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GoalRulesTest {
    private val today = LocalDate.of(2026, 12, 4)

    @Test
    fun `the goal types follow what the exercise type records`() {
        val expected =
            mapOf(
                ExerciseType.WEIGHT_AND_REPS to
                    listOf(ESTIMATED_ONE_REP_MAX, MAX_WEIGHT, MAX_SET_VOLUME, WORKOUT_VOLUME, WORKOUT_REPS),
                ExerciseType.DISTANCE_AND_TIME to listOf(MAX_WORKOUT_DISTANCE, MAX_WORKOUT_TIME),
                ExerciseType.WEIGHT_AND_DISTANCE to listOf(MAX_WEIGHT, MAX_WORKOUT_DISTANCE),
                ExerciseType.WEIGHT_AND_TIME to listOf(MAX_WEIGHT, MAX_WORKOUT_TIME),
                ExerciseType.REPS_AND_DISTANCE to listOf(WORKOUT_REPS, MAX_WORKOUT_DISTANCE),
                ExerciseType.REPS_AND_TIME to listOf(WORKOUT_REPS, MAX_WORKOUT_TIME),
                ExerciseType.WEIGHT to listOf(MAX_WEIGHT),
                ExerciseType.REPS to listOf(WORKOUT_REPS),
                ExerciseType.DISTANCE to listOf(MAX_WORKOUT_DISTANCE),
                ExerciseType.TIME to listOf(MAX_WORKOUT_TIME),
            )
        assertEquals(ExerciseType.entries.toSet(), expected.keys)
        for ((type, types) in expected) {
            assertEquals(type.name, types, GoalType.forType(type))
            GoalType.entries.forEach { assertEquals("$type $it", it in types, it.appliesTo(type)) }
            // Max weight is offered exactly where the max weight graph metric is: every type that records a weight.
            assertEquals(type.name, GraphMetric.MAX_WEIGHT.appliesTo(type), MAX_WEIGHT in types)
        }
    }

    @Test
    fun `set-based and workout-based types and what they measure`() {
        assertEquals(
            listOf(ESTIMATED_ONE_REP_MAX, MAX_WEIGHT, MAX_SET_VOLUME),
            GoalType.entries.filterNot { it.isPerWorkout },
        )
        assertEquals(
            mapOf(
                ESTIMATED_ONE_REP_MAX to GoalMeasure.WEIGHT,
                MAX_WEIGHT to GoalMeasure.WEIGHT,
                MAX_SET_VOLUME to GoalMeasure.WEIGHT,
                WORKOUT_VOLUME to GoalMeasure.WEIGHT,
                WORKOUT_REPS to GoalMeasure.REPS,
                MAX_WORKOUT_DISTANCE to GoalMeasure.DISTANCE,
                MAX_WORKOUT_TIME to GoalMeasure.TIME,
            ),
            GoalType.entries.associateWith { it.measure },
        )
    }

    @Test
    fun `the target must be above zero and the end not before the start`() {
        assertEquals(GoalError.TARGET_NOT_ABOVE_ZERO, GoalRules.targetError(null))
        assertEquals(GoalError.TARGET_NOT_ABOVE_ZERO, GoalRules.targetError(0.0))
        assertEquals(GoalError.TARGET_NOT_ABOVE_ZERO, GoalRules.targetError(-5.0))
        assertNull(GoalRules.targetError(0.01))
        assertNull(GoalRules.datesError(null, null))
        assertNull(GoalRules.datesError(today, null))
        assertNull(GoalRules.datesError(null, today))
        assertNull(GoalRules.datesError(today, today))
        assertEquals(GoalError.END_BEFORE_START, GoalRules.datesError(today, today.minusDays(1)))
    }

    @Test
    fun `a goal is valid for its exercise only when its type applies and no field has an error`() {
        val goal = Goal(exerciseId = 1, type = MAX_WEIGHT, target = 100.0, start = today, end = today)
        assertTrue(GoalRules.isValid(goal, ExerciseType.WEIGHT_AND_REPS))
        assertTrue(GoalRules.isValid(goal, ExerciseType.WEIGHT))
        assertFalse(GoalRules.isValid(goal.copy(type = MAX_SET_VOLUME), ExerciseType.WEIGHT))
        assertFalse(GoalRules.isValid(goal, ExerciseType.DISTANCE_AND_TIME))
        assertFalse(GoalRules.isValid(goal.copy(target = 0.0), ExerciseType.WEIGHT_AND_REPS))
        assertFalse(GoalRules.isValid(goal.copy(end = today.minusDays(1)), ExerciseType.WEIGHT_AND_REPS))
    }

    @Test
    fun `progress is current over target as shown, rounded down, the bar capped at 100 percent`() {
        val half = GoalRules.progress(50.0, 100.0, null, null, today)
        assertEquals(listOf(50, 0.5, false, GoalState.IN_PROGRESS), half.summary())
        // 0.29 x 100 is 28.999... in floating point; the percentage is worked out in decimals.
        assertEquals(29, GoalRules.progress(0.29, 1.0, null, null, today).percent)
        // Just below the target is 99, never 100.
        assertEquals(
            listOf(99, 0.99, false, GoalState.IN_PROGRESS),
            GoalRules.progress(98.18, 98.19, null, null, today).summary(),
        )
        assertEquals(
            listOf(100, 1.0, true, GoalState.REACHED),
            GoalRules.progress(98.19, 98.19, null, null, today).summary(),
        )
        assertEquals(
            listOf(125, 1.0, true, GoalState.REACHED),
            GoalRules.progress(125.0, 100.0, null, null, today).summary(),
        )
        // No current value: progress 0.
        assertEquals(
            listOf(0, 0.0, false, GoalState.IN_PROGRESS),
            GoalRules.progress(null, 100.0, null, null, today).summary(),
        )
    }

    @Test
    fun `the bench press's best estimate reaches a target of 98_19 kg as shown and is 45 percent of 216_47 lb`() {
        val goal = Goal(exerciseId = 1, type = ESTIMATED_ONE_REP_MAX, target = 98.19)
        val current = GoalValues.current(goal, ExerciseType.WEIGHT_AND_REPS, FixtureDataset.sets, 15)!!.value
        // 98.1890 kg is below 98.19 kg by a ten-thousandth, but both show as 98.19: reached.
        val shown = GoalUnits.toShown(current, GoalMeasure.WEIGHT, UnitSystem.METRIC, DistanceUnit.KILOMETRES)
        assertEquals(98.19, shown, 0.0)
        assertTrue(GoalRules.progress(shown, 98.19, null, null, today).isReached)
        // In pounds 98.1890 kg shows as 216.47 lb; a 480 lb target is 45 percent.
        val inPounds = GoalUnits.toShown(current, GoalMeasure.WEIGHT, UnitSystem.IMPERIAL, DistanceUnit.MILES)
        assertEquals(216.47, inPounds, 0.0)
        assertEquals(45, GoalRules.progress(inPounds, 480.0, null, null, today).percent)
    }

    @Test
    fun `the states are not started, in progress, ended, and reached also after the end`() {
        val tomorrow = today.plusDays(1)
        val yesterday = today.minusDays(1)
        assertEquals(GoalState.NOT_STARTED, GoalRules.state(false, tomorrow, null, today))
        assertEquals(GoalState.IN_PROGRESS, GoalRules.state(false, today, today, today))
        assertEquals(GoalState.IN_PROGRESS, GoalRules.state(false, null, null, today))
        assertEquals(GoalState.ENDED, GoalRules.state(false, null, yesterday, today))
        assertEquals(GoalState.ENDED, GoalRules.state(false, yesterday.minusDays(5), yesterday, today))
        assertEquals(GoalState.REACHED, GoalRules.state(true, null, yesterday, today))
        assertEquals(GoalState.REACHED, GoalRules.state(true, null, null, today))
        // Sets logged ahead of time can reach a goal that has not started yet: reached wins.
        assertEquals(GoalState.REACHED, GoalRules.state(true, tomorrow, null, today))
        assertEquals(GoalState.ENDED, GoalRules.progress(null, 10.0, null, yesterday, today).state)
        assertEquals(GoalState.NOT_STARTED, GoalRules.progress(null, 10.0, tomorrow, null, today).state)
    }

    @Test
    fun `targets are entered in the exercise's unit and stored in kilograms, metres and seconds`() {
        // 225 lb is stored as 102.0583 kg and shows as 225 lb again.
        val pounds = GoalUnits.toStored(225.0, GoalMeasure.WEIGHT, UnitSystem.IMPERIAL, DistanceUnit.KILOMETRES)
        assertEquals(102.0583, pounds, 0.0)
        assertEquals(
            225.0,
            GoalUnits.toShown(pounds, GoalMeasure.WEIGHT, UnitSystem.IMPERIAL, DistanceUnit.KILOMETRES),
            0.0,
        )
        assertEquals(100.0, GoalUnits.toStored(100.0, GoalMeasure.WEIGHT, UnitSystem.METRIC, DistanceUnit.MILES), 0.0)
        // 5 miles is 8046.72 m; 10 km 10000 m.
        val miles = GoalUnits.toStored(5.0, GoalMeasure.DISTANCE, UnitSystem.METRIC, DistanceUnit.MILES)
        assertEquals(8046.72, miles, 0.0)
        assertEquals(5.0, GoalUnits.toShown(miles, GoalMeasure.DISTANCE, UnitSystem.METRIC, DistanceUnit.MILES), 0.0)
        assertEquals(
            10000.0,
            GoalUnits.toStored(10.0, GoalMeasure.DISTANCE, UnitSystem.IMPERIAL, DistanceUnit.KILOMETRES),
            0.0,
        )
        // Reps and seconds are whole numbers.
        assertEquals(12.0, GoalUnits.toStored(11.6, GoalMeasure.REPS, UnitSystem.METRIC, DistanceUnit.METRES), 0.0)
        assertEquals(3723.0, GoalUnits.toStored(3723.0, GoalMeasure.TIME, UnitSystem.METRIC, DistanceUnit.METRES), 0.0)
        assertEquals(50.0, GoalUnits.toShown(50.0, GoalMeasure.REPS, UnitSystem.IMPERIAL, DistanceUnit.MILES), 0.0)
        // Every pounds value with two decimals up to 1000 comes back as typed.
        for (hundredths in 1..100_000) {
            val typed = hundredths / 100.0
            val stored = GoalUnits.toStored(typed, GoalMeasure.WEIGHT, UnitSystem.IMPERIAL, DistanceUnit.METRES)
            assertEquals(
                typed,
                GoalUnits.toShown(stored, GoalMeasure.WEIGHT, UnitSystem.IMPERIAL, DistanceUnit.METRES),
                0.0,
            )
        }
    }

    @Test
    fun `the distance unit is the unit of the exercise's latest set, or the app's default without sets`() {
        val run = FixtureDataset.setsOf(FixtureDataset.run)
        // The latest run (304, 11-04) was entered in metres.
        assertEquals(DistanceUnit.METRES, GoalUnits.distanceUnit(run, UnitSystem.IMPERIAL))
        // Up to 09-04 the latest is 307, in kilometres.
        val early = run.filter { it.date <= LocalDate.of(2026, 9, 4) }
        assertEquals(DistanceUnit.KILOMETRES, GoalUnits.distanceUnit(early, UnitSystem.IMPERIAL))
        assertEquals(DistanceUnit.KILOMETRES, GoalUnits.distanceUnit(emptyList(), UnitSystem.METRIC))
        assertEquals(DistanceUnit.MILES, GoalUnits.distanceUnit(emptyList(), UnitSystem.IMPERIAL))
        // Within a day the higher position is the later set.
        val day = LocalDate.of(2026, 3, 1)
        val sameDay =
            listOf(
                WorkoutSet(id = 9, exerciseId = 3, date = day, order = 2, distanceUnit = DistanceUnit.FEET),
                WorkoutSet(id = 8, exerciseId = 3, date = day, order = 1, distanceUnit = DistanceUnit.MILES),
            )
        assertEquals(DistanceUnit.FEET, GoalUnits.distanceUnit(sameDay, UnitSystem.METRIC))
    }

    private fun GoalProgress.summary(): List<Any> = listOf(percent, barFraction, isReached, state)
}
