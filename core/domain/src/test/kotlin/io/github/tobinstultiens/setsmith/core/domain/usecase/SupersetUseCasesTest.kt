package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTransfer
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutMoveResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTransferRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Supersets (LOG-11) through the use cases and the fakes the app's tests use: the fakes follow the same rules as the
 * database (see `core/data`'s storage tests), so these pin down the rules once more, on the cheap.
 */
class SupersetUseCasesTest {
    private val source = LocalDate.of(2026, 11, 30)
    private val target = LocalDate.of(2026, 12, 2)
    private val red = CategoryRules.palette[0]
    private val workouts = FakeWorkoutRepository()
    private val supersets = FakeSupersetRepository(workouts)
    private val transfers = FakeWorkoutTransferRepository(workouts)
    private val move = MoveWorkoutUseCase(workouts, transfers, supersets, FakeWorkoutTimeRepository(workouts))
    private val copySuperset = CopySupersetUseCase(supersets)

    private suspend fun log(
        exerciseId: Long,
        date: LocalDate = source,
        weightKg: Double = 50.0,
    ): WorkoutSet = workouts.addSet(WorkoutSet(exerciseId = exerciseId, date = date, weightKg = weightKg, reps = 5))

    private fun order(date: LocalDate) = WorkoutOrder.exerciseIds(workouts.allSets.filter { it.date == date })

    private suspend fun group(
        vararg ids: Long,
        date: LocalDate = source,
        name: String = "Superset 1",
    ): Long {
        val result = supersets.createSuperset(date, ids.toList(), SupersetSettings(name, red))
        return (result as SupersetWriteResult.Done).supersetId!!
    }

    @Test
    fun `grouping moves the members next to each other where the first one is`() =
        runTest {
            listOf(1L, 2L, 3L, 4L).forEach { log(it) }
            group(2, 4)
            assertEquals(listOf(1L, 2L, 4L, 3L), order(source))
            assertEquals(listOf(listOf(2L, 4L)), supersets.observeSupersetsOn(source).first().map { it.exerciseIds })
            // A set saved later belongs to the superset without any write to it.
            log(4)
            assertEquals(listOf(2L, 4L), workouts.supersetsOn(source).single().exerciseIds)
        }

    @Test
    fun `a superset left with fewer than two members dissolves itself on every path`() =
        runTest {
            listOf(1L, 2L, 3L).forEach { log(it) }
            // Removing a member: it stays in the day, directly after the superset.
            supersets.removeFromSuperset(group(1, 2), 1)
            assertEquals(emptyList<Superset>(), workouts.allSupersets)
            assertEquals(listOf(2L, 1L, 3L), order(source))
            // Deleting an exercise from the day.
            group(1, 2)
            workouts.deleteExercisesOn(source, listOf(2L), WorkoutExerciseRemoval(1, 1, 0))
            assertEquals(emptyList<Superset>(), workouts.allSupersets)
            // Deleting its last set.
            log(2)
            group(1, 2)
            workouts.deleteSet(workouts.allSets.single { it.exerciseId == 2L }.id)
            assertEquals(emptyList<Superset>(), workouts.allSupersets)
            // Replacing a member with the other member.
            log(2)
            group(1, 2)
            workouts.moveSetsToExercise(source, 1, 2)
            assertEquals(emptyList<Superset>(), workouts.allSupersets)
        }

    @Test
    fun `a replacement new to the day takes the replaced member's place in the superset`() =
        runTest {
            listOf(1L, 2L, 3L, 4L).forEach { log(it) }
            group(1, 2, 3)
            workouts.moveSetsToExercise(source, 2, 9)
            assertEquals(listOf(1L, 9L, 3L), workouts.supersetsOn(source).single().exerciseIds)
            assertEquals(listOf(1L, 9L, 3L, 4L), order(source))
            // A replacement already in the day keeps its own place and superset (none): the replaced one leaves.
            workouts.moveSetsToExercise(source, 9, 4)
            assertEquals(listOf(1L, 3L), workouts.supersetsOn(source).single().exerciseIds)
            // Down to one member: dissolved.
            workouts.moveSetsToExercise(source, 3, 4)
            assertEquals(emptyList<Superset>(), workouts.allSupersets)
        }

    @Test
    fun `copy recreates a superset for the copied members and move carries it as it is`() =
        runTest {
            listOf(1L, 2L, 3L).forEach { log(it) }
            val id = group(1, 3, name = "Arms")
            val seen = workouts.supersetsOn(source)
            val day = workouts.allSets.filter { it.date == source }
            val copied =
                transfers.copySets(
                    WorkoutCopyRequest(source, target, day, WorkoutTransfer.wholeDay(day), seen),
                    { _, _ -> emptySet() },
                )
            assertTrue(copied is WorkoutCopyResult.Copied)
            val onTarget = workouts.supersetsOn(target).single()
            assertTrue(onTarget.id != id)
            assertEquals(listOf("Arms", listOf(1L, 3L)), listOf(onTarget.name, onTarget.exerciseIds))

            // A stale view of the supersets is refused.
            val stale = WorkoutCopyRequest(source, target, day, WorkoutTransfer.wholeDay(day), emptyList())
            assertEquals(WorkoutCopyResult.SourceChanged, transfers.copySets(stale, { _, _ -> emptySet() }))

            val later = target.plusDays(5)
            val moved = move(move.plan(source, later))
            assertTrue(moved is WorkoutMoveResult.Moved)
            val carried = workouts.supersetsOn(later).single()
            assertEquals(listOf(id, "Arms", listOf(1L, 3L)), listOf(carried.id, carried.name, carried.exerciseIds))
            assertEquals(emptyList<Superset>(), workouts.supersetsOn(source))
        }

    @Test
    fun `a copied member already in a superset on the target day stays there`() =
        runTest {
            listOf(1L, 2L, 3L).forEach { log(it) }
            group(1, 2, 3, name = "Source")
            listOf(3L, 4L).forEach { log(it, date = target) }
            val other = group(3, 4, date = target, name = "Target")
            val day = workouts.allSets.filter { it.date == source }
            transfers.copySets(
                WorkoutCopyRequest(source, target, day, WorkoutTransfer.wholeDay(day), workouts.supersetsOn(source)),
                { _, _ -> emptySet() },
            )
            val onTarget = workouts.supersetsOn(target).associateBy { it.name }
            assertEquals(listOf(3L, 4L), onTarget.getValue("Target").exerciseIds)
            assertEquals(other, onTarget.getValue("Target").id)
            assertEquals(listOf(1L, 2L), onTarget.getValue("Source").exerciseIds)
        }

    @Test
    fun `copy superset adds the exercises and sets as a new superset, only to a later day`() =
        runTest {
            listOf(1L, 2L, 3L).forEach { log(it) }
            log(2, weightKg = 60.0)
            group(2, 3, name = "Pair")
            log(5, date = target)
            val recent = supersets.observeRecentSupersets(target, 20).first()
            assertEquals(listOf("Pair"), recent.map { it.name })

            assertEquals(
                WorkoutCopyResult.NothingToCopy,
                copySuperset(SupersetCopyRequest(recent.single(), source)),
            )
            val result = copySuperset(SupersetCopyRequest(recent.single(), target))
            assertTrue(result is WorkoutCopyResult.Copied)
            assertEquals(listOf(5L, 2L, 3L), order(target))
            assertEquals(3, workouts.allSets.count { it.date == target && it.exerciseId != 5L })
            assertEquals(listOf(listOf(2L, 3L)), workouts.supersetsOn(target).map { it.exerciseIds })

            // A superset that changed since it was listed is not copied.
            supersets.updateSuperset(recent.single().id, SupersetSettings("Renamed", red))
            assertEquals(
                WorkoutCopyResult.SourceChanged,
                copySuperset(SupersetCopyRequest(recent.single(), target.plusDays(1))),
            )
        }
}
