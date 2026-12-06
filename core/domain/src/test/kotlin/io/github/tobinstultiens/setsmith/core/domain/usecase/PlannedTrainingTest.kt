package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress
import io.github.tobinstultiens.setsmith.core.domain.calc.DropChains
import io.github.tobinstultiens.setsmith.core.domain.calc.PlannedDropChains
import io.github.tobinstultiens.setsmith.core.domain.calc.PlannedSets
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCompletion
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCount
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeRules
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.RestTrigger
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Planned sets on the training screen and in the counts (EFF-06): where the form stands by itself, where Drop drops
 * from, how sets are counted with planned ones beside them, and ticking a planned set.
 */
class PlannedTrainingTest {
    private val day = LocalDate.of(2026, 12, 6)
    private val bench = Exercise(1, "Bench", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)

    private fun set(
        id: Long,
        order: Int,
        kg: Double = 60.0,
        planned: Boolean = false,
        parent: Long? = null,
        completed: Boolean = false,
    ) = WorkoutSet(
        id = id,
        exerciseId = bench.id,
        date = day,
        order = order,
        weightKg = kg,
        reps = 8,
        setType = if (parent != null) SetType.DROP else SetType.NORMAL,
        parentSetId = parent,
        isPlanned = planned,
        isCompleted = completed,
    )

    /** Done 1, planned 2 with a planned drop 3, planned 4. */
    private val half =
        listOf(
            set(1, 1),
            set(2, 2, planned = true),
            set(3, 3, 42.5, planned = true, parent = 2),
            set(4, 4, planned = true),
        )

    @Test
    fun `the form stands on the planned set it stood on while it is planned, else on the next one, never on a drop`() {
        assertEquals(2L, PlannedSets.formTarget(half, null)?.id)
        assertEquals(4L, PlannedSets.formTarget(half, 4)?.id)
        // The set it stood on was saved: the next planned set after it, skipping its planned drop.
        val saved = half.map { if (it.id == 2L) it.copy(isPlanned = false) else it }
        assertEquals(4L, PlannedSets.formTarget(saved, 2)?.id)
        // None left: the form adds sets.
        assertNull(PlannedSets.formTarget(half.map { it.copy(isPlanned = false) }, 4))
        assertNull(PlannedSets.formTarget(emptyList(), null))
    }

    @Test
    fun `drop with nothing selected drops from the last done set, and is off when none is done`() {
        assertEquals(1L, DropChains.dropParentFor(null, half)?.id)
        assertNull(DropChains.dropParentFor(null, half.filter { it.isPlanned }))
        // Old days without planned sets are untouched: the last set.
        assertEquals(4L, DropChains.dropParentFor(null, half.map { it.copy(isPlanned = false) })?.id)
    }

    @Test
    fun `counts name planned sets beside the done ones, a set with its drops once`() {
        val progress = SetCompletion.progress(half.map { if (it.id == 1L) it.copy(isCompleted = true) else it })

        assertEquals(CompletionProgress(completed = 1, total = 1, planned = 2), progress)
        assertEquals(2, progress.remaining)
        assertFalse(progress.isComplete)
        assertEquals(SetCount.Total(1, planned = 2), SetCount.of(progress, markSetsComplete = false))
        assertEquals(2, SetCount.of(progress, markSetsComplete = true).planned)
        // A day without planned sets counts as before.
        val old = SetCompletion.progress(listOf(set(1, 1, completed = true)))
        assertEquals(CompletionProgress(1, 1), old)
        assertTrue(old.isComplete)
        assertEquals(SetCount.Total(1), SetCount.of(old, markSetsComplete = false))
    }

    @Test
    fun `ticking a planned set makes it done with its values and ticks it, the timers react`() =
        runTest {
            val workouts = FakeWorkoutRepository()
            val automation = FakeSetAutomation()
            val complete = completeSetUseCase(workouts, automation, FakeExerciseRepository(listOf(bench)))
            val planned =
                workouts.addSet(
                    WorkoutSet(
                        exerciseId = bench.id,
                        date = day,
                        weightKg = 60.0,
                        reps = 8,
                        isPlanned = true,
                        effort = Effort.of(8),
                    ),
                )

            complete(planned.id, isCompleted = true)

            val stored = workouts.getSet(planned.id)!!
            assertFalse(stored.isPlanned)
            assertTrue(stored.isCompleted)
            assertEquals(60.0, stored.weightKg!!, 0.0)
            assertEquals(Effort.of(8), stored.effort)
            assertEquals(1, automation.saved.size)
            assertEquals(listOf(true), automation.ticked.map { it.second })

            // Unticking never makes it planned again.
            complete(planned.id, isCompleted = false)
            assertFalse(workouts.getSet(planned.id)!!.isPlanned)
            assertFalse(workouts.getSet(planned.id)!!.isCompleted)
        }

    @Test
    fun `a planned drop whose set is still planned is not ticked`() =
        runTest {
            val workouts = FakeWorkoutRepository()
            val automation = FakeSetAutomation()
            val complete = completeSetUseCase(workouts, automation, FakeExerciseRepository(listOf(bench)))
            workouts.addSetWithDrops(
                WorkoutSet(exerciseId = bench.id, date = day, weightKg = 60.0, reps = 8, isPlanned = true),
                listOf(WorkoutSet(exerciseId = bench.id, date = day, weightKg = 42.5, reps = 8, dropPercent = 70)),
            )
            val drop = workouts.allSets.first { it.parentSetId != null }

            complete(drop.id, isCompleted = true)

            assertTrue(workouts.getSet(drop.id)!!.isPlanned)
            assertFalse(workouts.getSet(drop.id)!!.isCompleted)
            assertTrue(automation.ticked.isEmpty())
        }

    @Test
    fun `ticking a planned set with planned drops on the training screen holds the rest timer until they are done`() =
        runTest {
            val workouts = FakeWorkoutRepository()
            val automation = FakeSetAutomation()
            val complete = completeSetUseCase(workouts, automation, FakeExerciseRepository(listOf(bench)))
            workouts.addSetWithDrops(
                WorkoutSet(exerciseId = bench.id, date = day, weightKg = 60.0, reps = 8, isPlanned = true),
                listOf(WorkoutSet(exerciseId = bench.id, date = day, weightKg = 30.0, reps = 8, dropPercent = 50)),
            )
            val parent = workouts.allSets.first { it.parentSetId == null }

            assertTrue(complete(parent.id, isCompleted = true, holdForPlannedDrops = true))

            assertFalse(workouts.getSet(parent.id)!!.isPlanned)
            // The save and the tick reached the automation with the rest timer held, once each.
            assertEquals(listOf(parent.id, parent.id), automation.heldRest)

            val drop = workouts.allSets.first { it.parentSetId != null }
            assertEquals(drop.id, PlannedDropChains.nextPlannedDrop(workouts.allSets, parent.id)?.id)
            finishPlannedDropsUseCase(workouts, automation)(parent.id, RestTrigger.SET_TICKED)
            assertEquals(
                listOf(parent.id to RestTrigger.SET_TICKED),
                automation.afterDrops.map {
                    it.first.id to
                        it.second
                },
            )
        }

    @Test
    fun `ticking elsewhere, or a set without planned drops, holds nothing`() =
        runTest {
            val workouts = FakeWorkoutRepository()
            val automation = FakeSetAutomation()
            val complete = completeSetUseCase(workouts, automation, FakeExerciseRepository(listOf(bench)))
            workouts.addSetWithDrops(
                WorkoutSet(exerciseId = bench.id, date = day, weightKg = 60.0, reps = 8, isPlanned = true),
                listOf(WorkoutSet(exerciseId = bench.id, date = day, weightKg = 30.0, reps = 8, dropPercent = 50)),
            )
            val single =
                workouts.addSet(
                    WorkoutSet(exerciseId = bench.id, date = day, weightKg = 60.0, reps = 8, isPlanned = true),
                )
            val parent = workouts.allSets.first { it.parentSetId == null && it.id != single.id }

            assertFalse(complete(parent.id, isCompleted = true))
            assertFalse(complete(single.id, isCompleted = true, holdForPlannedDrops = true))
            assertTrue(automation.heldRest.isEmpty())
        }

    @Test
    fun `the workout timer does not stop while a planned drop is left`() {
        val today = listOf(set(1, 1, completed = true), set(2, 2, 30.0, planned = true, parent = 1))
        val running = WorkoutTime(day, TimePoint(Instant.parse("2026-12-06T10:00:00Z"), ZoneOffset.UTC))

        assertFalse(WorkoutTimeRules.autoStops(true, true, true, day, day, today, running))
        assertTrue(WorkoutTimeRules.autoStops(true, true, true, day, day, today.take(1), running))
    }
}
