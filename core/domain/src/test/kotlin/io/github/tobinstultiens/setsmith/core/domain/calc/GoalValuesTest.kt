package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureGoals
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class GoalValuesTest {
    private fun check(case: FixtureGoals.Case) {
        val current = GoalValues.current(case.goal, case.exercise.type, FixtureDataset.sets, case.repCap)
        if (case.value == null) {
            assertNull(case.name, current)
            return
        }
        requireNotNull(current) { "${case.name}: no current value" }
        assertEquals(case.name, case.value, current.value, DELTA)
        when (val source = current.source) {
            is GoalSource.OneSet -> {
                assertEquals(case.name, case.setId, source.set.id)
                assertNull(case.name, case.day)
            }

            is GoalSource.OneDay -> {
                assertEquals(case.name, case.day, source.date)
                assertEquals(case.name, case.daySetIds, source.sets.map { it.id })
                assertNull(case.name, case.setId)
            }
        }
    }

    @Test
    fun `every goal type of the bench press over all time matches the hand-worked values`() =
        FixtureGoals.benchAllTime.forEach(::check)

    @Test
    fun `only sets inside the window count, both ends included and an open end open`() =
        FixtureGoals.benchWindows.forEach(::check)

    @Test
    fun `a squat logged in pounds is calculated on the stored kilograms`() = FixtureGoals.squat.forEach(::check)

    @Test
    fun `the distance, time and reps goals of the other types match the hand-worked values`() =
        FixtureGoals.others.forEach(::check)

    @Test
    fun `max weight of a type without reps counts every set with a weight, as the records do`() {
        FixtureGoals.maxWeightWithoutReps.forEach(::check)
        for (exercise in listOf(FixtureDataset.shrugs, FixtureDataset.farmerWalk, FixtureDataset.weightedPlank)) {
            val goal = Goal(exerciseId = exercise.id, type = GoalType.MAX_WEIGHT, target = 1.0)
            val current = GoalValues.current(goal, exercise.type, FixtureDataset.sets, 15)!!
            val records = PersonalRecords.recordSetIds(exercise.type, FixtureDataset.setsOf(exercise))
            assertEquals(exercise.name, records, setOf((current.source as GoalSource.OneSet).set.id))
        }
    }

    @Test
    fun `the order of the sets does not matter`() {
        for (case in FixtureGoals.all) {
            val forward = GoalValues.current(case.goal, case.exercise.type, FixtureDataset.sets, case.repCap)
            val backward =
                GoalValues.current(case.goal, case.exercise.type, FixtureDataset.sets.reversed(), case.repCap)
            assertEquals(case.name, forward, backward)
        }
    }

    @Test
    fun `the estimated 1RM is exactly the records screen's best estimate, rep cap included`() {
        for (cap in 1..15) {
            val goal = Goal(exerciseId = 1, type = GoalType.ESTIMATED_ONE_REP_MAX, target = 1.0)
            val current = GoalValues.current(goal, ExerciseType.WEIGHT_AND_REPS, FixtureDataset.sets, cap)
            val records = PersonalRecords.estimatedRecords(FixtureDataset.benchSets, cap)
            assertEquals("cap $cap", records?.oneRepMaxKg, current?.value)
            assertEquals("cap $cap", records?.source?.id, (current?.source as GoalSource.OneSet).set.id)
        }
    }

    @Test
    fun `a day's total sums every set of that day and ties go to the earliest day`() {
        val sets =
            listOf(
                run(1, day(2), 3000.0, 900, order = 1),
                run(2, day(2), 2000.0, 600, order = 2),
                run(3, day(1), 5000.0, 1500),
                run(4, day(3), 4999.0, 1600),
            )
        val distance =
            GoalValues.current(
                goal(GoalType.MAX_WORKOUT_DISTANCE),
                ExerciseType.DISTANCE_AND_TIME,
                sets,
                15,
            )!!
        // Day 1 (5000) and day 2 (3000 + 2000) tie: day 1 is earlier.
        assertEquals(5000.0, distance.value, DELTA)
        assertEquals(GoalSource.OneDay(day(1), listOf(sets[2])), distance.source)
        val time = GoalValues.current(goal(GoalType.MAX_WORKOUT_TIME), ExerciseType.DISTANCE_AND_TIME, sets, 15)!!
        assertEquals(1600.0, time.value, DELTA)
        // The day's sets come in set order.
        val later =
            GoalValues.current(
                goal(GoalType.MAX_WORKOUT_DISTANCE, start = day(2)),
                ExerciseType.DISTANCE_AND_TIME,
                sets.reversed(),
                15,
            )!!
        assertEquals(GoalSource.OneDay(day(2), listOf(sets[0], sets[1])), later.source)
    }

    @Test
    fun `for weight and reps a set without reps is no max weight and values of zero count for nothing`() {
        val sets =
            listOf(
                lifted(1, day(1), 120.0, 0),
                lifted(2, day(1), 100.0, 1),
                lifted(3, day(2), 0.0, 20),
            )
        val maxWeight = GoalValues.current(goal(GoalType.MAX_WEIGHT), ExerciseType.WEIGHT_AND_REPS, sets, 15)!!
        assertEquals(100.0, maxWeight.value, DELTA)
        // Only bodyweight sets on day 2: no volume at all there.
        val volume =
            GoalValues.current(
                goal(GoalType.WORKOUT_VOLUME, start = day(2)),
                ExerciseType.WEIGHT_AND_REPS,
                sets,
                15,
            )
        assertNull(volume)
        val reps =
            GoalValues.current(
                goal(GoalType.WORKOUT_REPS, start = day(2)),
                ExerciseType.WEIGHT_AND_REPS,
                sets,
                15,
            )!!
        assertEquals(20.0, reps.value, DELTA)
    }

    @Test
    fun `other exercises' sets and a goal type the exercise cannot have give nothing`() {
        val sets = listOf(lifted(1, day(1), 100.0, 5))
        assertNull(
            GoalValues.current(goal(GoalType.MAX_WEIGHT).copy(exerciseId = 2), ExerciseType.WEIGHT_AND_REPS, sets, 15),
        )
        assertNull(GoalValues.current(goal(GoalType.WORKOUT_VOLUME), ExerciseType.WEIGHT, sets, 15))
        assertNull(GoalValues.current(goal(GoalType.MAX_WEIGHT), ExerciseType.DISTANCE_AND_TIME, sets, 15))
    }

    private fun day(n: Int) = LocalDate.of(2026, 3, n)

    private fun goal(
        type: GoalType,
        start: LocalDate? = null,
    ) = Goal(exerciseId = 1, type = type, target = 1.0, start = start)

    private fun lifted(
        id: Long,
        date: LocalDate,
        weightKg: Double,
        reps: Int,
    ) = WorkoutSet(id = id, exerciseId = 1, date = date, order = id.toInt(), weightKg = weightKg, reps = reps)

    private fun run(
        id: Long,
        date: LocalDate,
        metres: Double,
        seconds: Long,
        order: Int = 1,
    ) = WorkoutSet(
        id = id,
        exerciseId = 1,
        date = date,
        order = order,
        distanceMetres = metres,
        durationSeconds = seconds,
    )

    private companion object {
        const val DELTA = 1e-4
    }
}
