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

        assertEquals(
            listOf(
                Superset(1, date, "Pair", red, jumpBetweenExercises = true, listOf(1, 2), restAfterFullRound = true),
            ),
            RoutineSupersetRules.forLog(listOf(pair, trio), logged, date),
        )
        assertEquals(emptyList<Superset>(), RoutineSupersetRules.forLog(listOf(pair, trio), mapOf(10L to 1L), date))
        assertEquals(emptyList<Superset>(), RoutineSupersetRules.forLog(listOf(pair, trio), emptyMap(), date))
        // The same exercise twice in a superset is one exercise of the workout: no superset of one.
        val twice = RoutineSuperset(3, 9, "Twice", red, listOf(20, 21))
        assertEquals(
            emptyList<Superset>(),
            RoutineSupersetRules.forLog(listOf(twice), mapOf(20L to 1L, 21L to 1L), date),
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
