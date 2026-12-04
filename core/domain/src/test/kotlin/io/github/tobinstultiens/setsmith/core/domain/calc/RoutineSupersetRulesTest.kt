package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedExercise
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogSet
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Supersets between routine days and workouts (RTN-03), and where logged sets land. */
class RoutineSupersetRulesTest {
    private val red = CategoryRules.palette[0]
    private val blue = CategoryRules.palette[4]
    private val date = LocalDate.of(2026, 8, 31)

    @Test
    fun `selection follows the workout rule with routine exercises as members`() {
        val day = listOf(1L, 2L, 3L, 4L)
        val arms = RoutineSuperset(7, 1, "Arms", red, listOf(1, 2))
        assertEquals(SupersetSelection.Create, RoutineSupersetRules.selection(listOf(3, 4), day, listOf(arms)))
        assertEquals(
            SupersetSelection.AddTo(7, listOf(3)),
            RoutineSupersetRules.selection(listOf(1, 3), day, listOf(arms)),
        )
        assertEquals(SupersetSelection.None, RoutineSupersetRules.selection(listOf(3), day, listOf(arms)))
        assertEquals(SupersetSelection.None, RoutineSupersetRules.selection(listOf(3, 9), day, listOf(arms)))
        assertEquals(arms, RoutineSupersetRules.supersetOf(listOf(arms), 2))
    }

    @Test
    fun `add from workout recreates a superset with two or more of its exercises added, without the jump option`() {
        val planned = listOf(5L, 6L, 7L, 8L).map { PlannedExercise(it, emptyList()) }
        val workout =
            listOf(
                Superset(
                    1,
                    date,
                    "Pair",
                    red,
                    jumpBetweenExercises = false,
                    exerciseIds = listOf(6, 7),
                    restAfterFullRound = true,
                ),
                // Only one of its exercises is added (9 is not): not recreated.
                Superset(2, date, "Half", blue, exerciseIds = listOf(8, 9)),
            )

        assertEquals(
            listOf(PlannedSuperset(SupersetSettings("Pair", red, restAfterFullRound = true), listOf(1, 2))),
            RoutineSupersetRules.fromWorkout(planned, workout),
        )
        assertEquals(emptyList<PlannedSuperset>(), RoutineSupersetRules.fromWorkout(planned, emptyList()))
    }

    @Test
    fun `logging recreates a routine superset with two members saved, not with one or none`() {
        val pair = RoutineSuperset(1, 9, "Pair", red, listOf(10, 11), restAfterFullRound = true)
        val trio = RoutineSuperset(2, 9, "Trio", blue, listOf(12, 13, 14))
        // Routine exercise to exercise for those that get sets: both of the pair, one of the trio.
        val logged = mapOf(10L to 1L, 11L to 2L, 12L to 3L)
        val dayOrder = listOf(10L, 11L, 12L, 13L, 14L)

        assertEquals(
            listOf(
                Superset(1, date, "Pair", red, jumpBetweenExercises = true, listOf(1, 2), restAfterFullRound = true),
            ),
            RoutineSupersetRules.forLog(listOf(pair, trio), logged, dayOrder, date),
        )
        assertEquals(
            emptyList<Superset>(),
            RoutineSupersetRules.forLog(listOf(pair, trio), mapOf(10L to 1L), dayOrder, date),
        )
        assertEquals(emptyList<Superset>(), RoutineSupersetRules.forLog(listOf(pair, trio), emptyMap(), dayOrder, date))
        // The same exercise twice in a superset is one exercise of the workout: no superset of one.
        val twice = RoutineSuperset(3, 9, "Twice", red, listOf(20, 21))
        assertEquals(
            emptyList<Superset>(),
            RoutineSupersetRules.forLog(listOf(twice), mapOf(20L to 1L, 21L to 1L), listOf(20L, 21L), date),
        )
    }

    /** Bench press (exercise 1), row (2), fly (3), curl (4) as routine exercises of one day. */
    private val bench = 1L
    private val row = 2L
    private val fly = 3L
    private val curl = 4L

    @Test
    fun `of two supersets with the same pair the first in the day order gets it, the second is not recreated`() {
        // Bench, row, bench, row: "Add from workout" twice from a day with the superset bench + row.
        val day = listOf(31L, 32L, 33L, 34L)
        val logged = mapOf(31L to bench, 32L to row, 33L to bench, 34L to row)
        val first = RoutineSuperset(5, 9, "First", red, listOf(31, 32))
        // Listed first, but later in the day: the order of the day decides, not the order of the list.
        val second = RoutineSuperset(4, 9, "Second", blue, listOf(33, 34))

        assertEquals(
            listOf(Superset(5, date, "First", red, jumpBetweenExercises = true, listOf(bench, row))),
            RoutineSupersetRules.forLog(listOf(second, first), logged, day, date),
        )
    }

    @Test
    fun `a later superset sharing one exercise keeps its other two and is recreated with them`() {
        val day = listOf(41L, 42L, 43L, 44L, 45L)
        val logged = mapOf(41L to bench, 42L to row, 43L to bench, 44L to fly, 45L to curl)
        val first = RoutineSuperset(1, 9, "First", red, listOf(41, 42))
        val second = RoutineSuperset(2, 9, "Second", blue, listOf(43, 44, 45))

        assertEquals(
            listOf(
                Superset(1, date, "First", red, jumpBetweenExercises = true, listOf(bench, row)),
                Superset(2, date, "Second", blue, jumpBetweenExercises = true, listOf(fly, curl)),
            ),
            RoutineSupersetRules.forLog(listOf(first, second), logged, day, date),
        )
    }

    @Test
    fun `a later superset sharing one exercise and left with one other is not recreated, and takes nothing`() {
        val day = listOf(51L, 52L, 53L, 54L, 55L, 56L)
        val logged = mapOf(51L to bench, 52L to row, 53L to bench, 54L to fly, 55L to fly, 56L to curl)
        val first = RoutineSuperset(1, 9, "First", red, listOf(51, 52))
        // Bench is taken: only the fly is left.
        val second = RoutineSuperset(2, 9, "Second", blue, listOf(53, 54))
        // Its fly is free, since "Second" was not recreated and so took nothing.
        val third = RoutineSuperset(3, 9, "Third", red, listOf(55, 56))

        assertEquals(
            listOf(
                Superset(1, date, "First", red, jumpBetweenExercises = true, listOf(bench, row)),
                Superset(3, date, "Third", red, jumpBetweenExercises = true, listOf(fly, curl)),
            ),
            RoutineSupersetRules.forLog(listOf(first, second, third), logged, day, date),
        )
    }

    @Test
    fun `logged sets follow the fixture day in routine order, and an exercise there gets them after its own`() {
        // 31 August 2026: the bench press (sets 31, 32), the run, the farmer walk and the jumping jacks.
        val sets = FixtureDataset.sets.filter { it.date == date }
        val positions = sets.map { it.exerciseId }.distinct()
        val day = sets.map { it.copy(exercisePosition = positions.indexOf(it.exerciseId)) }
        val squat = FixtureDataset.squat.id
        val bench = FixtureDataset.benchPress.id
        val pushUps = FixtureDataset.pushUps.id
        val logged =
            listOf(
                RoutineLogSet(squat, SetValues(weightKg = 100.0, reps = 5)),
                RoutineLogSet(bench, SetValues(weightKg = 67.5, reps = 5)),
                RoutineLogSet(squat, SetValues(weightKg = 100.0, reps = 5)),
                RoutineLogSet(pushUps, SetValues(reps = 20)),
            )

        val added = WorkoutTransfer.logged(logged, day, date)

        val last = day.maxOf { it.exercisePosition }
        val benchPosition = day.first { it.exerciseId == bench }.exercisePosition
        assertEquals(listOf(squat, bench, squat, pushUps), added.map { it.exerciseId })
        assertEquals(listOf(last + 1, benchPosition, last + 1, last + 2), added.map { it.exercisePosition })
        // The bench press goes on from its last set; the new exercises start at 1.
        assertEquals(listOf(1, 3, 2, 1), added.map { it.order })
        assertEquals(listOf(date), added.map { it.date }.distinct())
        // Not completed, no comment, no record mark, no id yet.
        added.forEach { set ->
            assertEquals(false, set.isCompleted)
            assertEquals("", set.comment)
            assertEquals(false, set.isPersonalRecord)
            assertEquals(0L, set.id)
        }
        assertEquals(SetValues(weightKg = 67.5, reps = 5), SetValues.of(added[1]))
    }
}
