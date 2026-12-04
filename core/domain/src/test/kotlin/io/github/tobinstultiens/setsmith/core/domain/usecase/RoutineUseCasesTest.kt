package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.CopyNaming
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineNameError
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineExercise
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineNameTakenException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class RoutineUseCasesTest {
    private val routines = FakeRoutineRepository()
    private val exercises =
        FakeExerciseRepository(
            listOf(2L, 4L, 7L, 9L).map { Exercise(id = it, name = "Exercise $it", categoryId = 1, type = it.type()) },
        )
    private val naming = CopyNaming { name, number -> if (number == 1) "$name (copy)" else "$name (copy $number)" }

    private suspend fun names() = routines.observeRoutines().first().map { it.routine.name }

    @Test
    fun `a new routine is stored with its name and notes trimmed`() =
        runTest {
            val result = SaveRoutineUseCase(routines)(SaveRoutineUseCase.NEW_ROUTINE, "  Push Pull ", " Week A \n")

            val id = (result as SaveRoutineResult.Saved).id
            assertEquals(Routine(id, "Push Pull", "Week A"), routines.observeRoutine(id).first())
        }

    @Test
    fun `an empty or taken name stores nothing`() =
        runTest {
            val save = SaveRoutineUseCase(routines)
            save(SaveRoutineUseCase.NEW_ROUTINE, "Full body", "")

            assertEquals(
                SaveRoutineResult.InvalidName(RoutineNameError.EMPTY),
                save(SaveRoutineUseCase.NEW_ROUTINE, "  ", "notes"),
            )
            assertEquals(
                SaveRoutineResult.InvalidName(RoutineNameError.TAKEN),
                save(SaveRoutineUseCase.NEW_ROUTINE, " FULL BODY", ""),
            )
            assertEquals(listOf("Full body"), names())
        }

    @Test
    fun `a routine is renamed and its notes changed, also to its own name in other capitals`() =
        runTest {
            val save = SaveRoutineUseCase(routines)
            val id = (save(SaveRoutineUseCase.NEW_ROUTINE, "Full body", "") as SaveRoutineResult.Saved).id

            assertEquals(SaveRoutineResult.Saved(id), save(id, "FULL BODY", "Three times a week"))
            assertEquals(Routine(id, "FULL BODY", "Three times a week"), routines.observeRoutine(id).first())
            assertEquals(SaveRoutineResult.NotFound, save(id + 100, "Other", ""))
        }

    @Test
    fun `a name taken between the check and the write is reported as taken`() =
        runTest {
            // A repository that lets a racing writer take the name just before this write.
            val racing =
                object : io.github.tobinstultiens.setsmith.core.domain.repository.RoutineRepository by routines {
                    override suspend fun addRoutine(routine: Routine): Long {
                        routines.addRoutine(Routine(name = routine.name.uppercase()))
                        return routines.addRoutine(routine)
                    }
                }

            val result = SaveRoutineUseCase(racing)(SaveRoutineUseCase.NEW_ROUTINE, "Legs", "")

            assertEquals(SaveRoutineResult.InvalidName(RoutineNameError.TAKEN), result)
            assertEquals(listOf("LEGS"), names())
        }

    @Test
    fun `a copy is complete and gets the first free copy name`() =
        runTest {
            val id = routines.addRoutine(Routine(name = "Push", notes = "Heavy"))
            routines.addRoutine(Routine(name = "Push (copy)"))
            val dayA = routines.addDay(id, "A")!!
            val dayB = routines.addDay(id, "B")!!
            routines.addExercisesToDay(dayA, listOf(3, 1, 3))
            routines.addExercisesToDay(dayB, listOf(2))

            val result = CopyRoutineUseCase(routines)(id, naming) as CopyRoutineResult.Copied

            assertEquals("Push (copy 2)", result.name)
            assertEquals(Routine(result.id, "Push (copy 2)", "Heavy"), routines.observeRoutine(result.id).first())
            val days = routines.observeDays(result.id).first()
            assertEquals(listOf("A", "B"), days.map { it.day.name })
            assertEquals(
                listOf(listOf(3L, 1L, 3L), listOf(2L)),
                days.map { day -> routines.observeDayExercises(day.day.id).first().map(RoutineExercise::exerciseId) },
            )
        }

    @Test
    fun `a copy whose name is taken at the moment of writing tries the next free name`() =
        runTest {
            val id = routines.addRoutine(Routine(name = "Push"))
            var raced = false
            val racing =
                object : io.github.tobinstultiens.setsmith.core.domain.repository.RoutineRepository by routines {
                    override suspend fun copyRoutine(
                        id: Long,
                        name: String,
                    ): Long? {
                        if (!raced) {
                            raced = true
                            routines.addRoutine(Routine(name = name))
                        }
                        return routines.copyRoutine(id, name)
                    }
                }

            val result = CopyRoutineUseCase(racing)(id, naming)

            assertEquals("Push (copy 2)", (result as CopyRoutineResult.Copied).name)
            assertEquals(setOf("Push", "Push (copy)", "Push (copy 2)"), names().toSet())
        }

    @Test
    fun `copying gives up when every attempt loses the race, and a missing routine is not found`() =
        runTest {
            val id = routines.addRoutine(Routine(name = "Push"))
            val alwaysTaken =
                object : io.github.tobinstultiens.setsmith.core.domain.repository.RoutineRepository by routines {
                    override suspend fun copyRoutine(
                        id: Long,
                        name: String,
                    ): Long? = throw RoutineNameTakenException(name)
                }

            assertEquals(CopyRoutineResult.NameTaken, CopyRoutineUseCase(alwaysTaken)(id, naming))
            assertEquals(CopyRoutineResult.NotFound, CopyRoutineUseCase(routines)(id + 50, naming))
            assertEquals(listOf("Push"), names())
        }

    @Test
    fun `days are added at the end and renamed with trimmed names, duplicates allowed, empty refused`() =
        runTest {
            val routine = routines.addRoutine(Routine(name = "Split"))
            val save = SaveRoutineDayUseCase(routines)

            val rest = (save(routine, SaveRoutineDayUseCase.NEW_DAY, " Rest ") as SaveRoutineDayResult.Saved).id
            save(routine, SaveRoutineDayUseCase.NEW_DAY, "Rest")
            assertEquals(SaveRoutineDayResult.EmptyName, save(routine, SaveRoutineDayUseCase.NEW_DAY, "   "))
            assertEquals(SaveRoutineDayResult.Saved(rest), save(routine, rest, " Legs "))
            assertEquals(SaveRoutineDayResult.EmptyName, save(routine, rest, ""))
            assertEquals(SaveRoutineDayResult.NotFound, save(routine + 99, SaveRoutineDayUseCase.NEW_DAY, "A"))
            assertEquals(SaveRoutineDayResult.NotFound, save(routine, rest + 99, "A"))

            assertEquals(listOf("Legs", "Rest"), routines.observeDays(routine).first().map { it.day.name })
        }

    @Test
    fun `add from workout appends the day's exercises in workout order, each once, after what is there`() =
        runTest {
            val date = LocalDate.of(2026, 11, 30)
            val workouts =
                FakeWorkoutRepository(
                    listOf(
                        WorkoutSet(id = 1, exerciseId = 7, date = date, order = 1, weightKg = 80.0, reps = 5),
                        WorkoutSet(id = 2, exerciseId = 4, date = date, order = 1, weightKg = 0.0, reps = 12),
                        WorkoutSet(id = 3, exerciseId = 7, date = date, order = 2, weightKg = 85.0, reps = 3),
                        WorkoutSet(id = 4, exerciseId = 9, date = date, order = 1, durationSeconds = 60),
                        WorkoutSet(id = 5, exerciseId = 2, date = date.minusDays(1), order = 1),
                    ),
                )
            val routine = routines.addRoutine(Routine(name = "Split"))
            val day = routines.addDay(routine, "A")!!
            routines.addExercisesToDay(day, listOf(4))

            val result =
                AddWorkoutToRoutineDayUseCase(
                    workouts,
                    exercises,
                    FakeSupersetRepository(workouts),
                    routines,
                )(day, date)

            assertEquals(AddWorkoutResult.Added(3), result)
            // 4 was already in the day; it is added again, the user removes what they do not want.
            val entries = routines.observeDayExercises(day).first()
            assertEquals(listOf(4L, 7L, 4L, 9L), entries.map { it.exerciseId })
            // Each added exercise brings its logged sets as fixed predefined sets, in order; the one already there
            // keeps none.
            assertEquals(
                listOf(
                    emptyList(),
                    listOf(PredefinedSetValues(80.0, 5), PredefinedSetValues(85.0, 3)),
                    listOf(PredefinedSetValues(0.0, 12)),
                    listOf(PredefinedSetValues(durationSeconds = 60)),
                ),
                entries.map { entry -> routines.observePredefinedSets(entry.id).first().map(PredefinedSet::values) },
            )
        }

    @Test
    fun `add from workout on an empty date adds nothing and on a deleted day reports it`() =
        runTest {
            val workouts = FakeWorkoutRepository()
            val routine = routines.addRoutine(Routine(name = "Split"))
            val day = routines.addDay(routine, "A")!!
            val useCase = AddWorkoutToRoutineDayUseCase(workouts, exercises, FakeSupersetRepository(workouts), routines)

            assertEquals(AddWorkoutResult.Added(0), useCase(day, LocalDate.of(2026, 1, 1)))
            assertEquals(AddWorkoutResult.DayNotFound, useCase(day + 99, LocalDate.of(2026, 1, 1)))
            assertEquals(emptyList<RoutineExercise>(), routines.observeDayExercises(day).first())
        }

    @Test
    fun `add from workout recreates the workout's supersets as routine supersets, together in the day`() =
        runTest {
            val date = LocalDate.of(2026, 11, 30)
            val workouts =
                FakeWorkoutRepository(
                    listOf(7L, 4L, 9L, 2L).mapIndexed { index, id ->
                        WorkoutSet(id = index + 1L, exerciseId = id, date = date, order = 1, weightKg = 10.0, reps = 5)
                    },
                )
            val supersets = FakeSupersetRepository(workouts)
            val red = CategoryRules.palette[0]
            supersets.createSuperset(date, listOf(7, 9), SupersetSettings("Pair", red, restAfterFullRound = true))
            val routine = routines.addRoutine(Routine(name = "Split"))
            val day = routines.addDay(routine, "A")!!
            routines.addExercisesToDay(day, listOf(2))

            AddWorkoutToRoutineDayUseCase(workouts, exercises, supersets, routines)(day, date)

            val entries = routines.observeDayExercises(day).first()
            // The superset put 9 next to 7 in the workout; the routine day follows.
            assertEquals(listOf(2L, 7L, 9L, 4L, 2L), entries.map { it.exerciseId })
            val created = routines.observeDaySupersets(day).first().single()
            assertEquals(listOf(entries[1].id, entries[2].id), created.routineExerciseIds)
            assertEquals(SupersetSettings("Pair", red, restAfterFullRound = true), created.settings)
        }
}

/** Exercise 9 of these tests is a time exercise; the others are weight and reps. */
private fun Long.type() = if (this == 9L) ExerciseType.TIME else ExerciseType.WEIGHT_AND_REPS
