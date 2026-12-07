package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.DoneRefusal
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineLogReview
import io.github.tobinstultiens.setsmith.core.domain.calc.UnitConverter
import io.github.tobinstultiens.setsmith.core.domain.model.AddDropResult
import io.github.tobinstultiens.setsmith.core.domain.model.DropAmount
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.EffortEdit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewExercise
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewSet
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogResult
import io.github.tobinstultiens.setsmith.core.domain.model.SetDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.SetDoneResult
import io.github.tobinstultiens.setsmith.core.domain.model.SetOrigin
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRecordMarkRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The use cases of effort, drops and planned sets (EFF-01) on the fakes: adding a drop, saving a set with its drops
 * and effort, changing the effort with the values, a drop never holding an effort, copying chains, making a planned set done, removing planned sets, and "Log all"
 * as done sets with their plan or as planned sets with their planned drops. No screen calls them yet.
 */
class SetChainUseCasesTest {
    private val day = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(1, "Bench", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val plank = Exercise(2, "Plank", categoryId = 1, type = ExerciseType.TIME)
    private val workouts =
        FakeWorkoutRepository().also { fake ->
            fake.exerciseTypes =
                { if (it == 2L) ExerciseType.TIME else ExerciseType.WEIGHT_AND_REPS }
        }
    private val settings = FakeSettingsRepository()
    private val automation = FakeSetAutomation()
    private val rebuild =
        RebuildPersonalRecordsUseCase(FakeRecordMarkRepository(workouts) { workouts.exerciseTypes(it) })
    private val save = SaveSetUseCase(workouts, rebuild, automation)
    private val addDrop = AddDropUseCase(workouts, settings, automation)
    private val markDone = MarkPlannedSetDoneUseCase(workouts, settings, automation)

    private suspend fun logged(
        kg: Double,
        reps: Int = 5,
        date: LocalDate = day,
    ) = (save(bench, date, SetValues(weightKg = kg, reps = reps)) as SaveSetResult.Saved).set

    private fun benchDay(date: LocalDate = day) =
        workouts.allSets.filter { it.date == date && it.exerciseId == bench.id }.sortedWith(
            compareBy({ it.order }, { it.id }),
        )

    @Test
    fun `a drop by percentage takes the drop weight rule and goes after its set's drops`() =
        runTest {
            val first = logged(100.0)
            logged(102.5)

            val seventy = addDrop(bench, first.id, DropAmount.Percent(70), SetValues(reps = 6))
            val typed = addDrop(bench, first.id, DropAmount.Weight(45.0), SetValues(reps = 8))

            assertTrue(seventy is AddDropResult.Added)
            assertTrue(typed is AddDropResult.Added)
            assertEquals(listOf(100.0, 70.0, 45.0, 102.5), benchDay().map { it.weightKg })
            val drops = benchDay().filter { it.isDrop }
            assertEquals(listOf(first.id, first.id), drops.map { it.parentSetId })
            assertEquals(listOf(70, null), drops.map { it.dropPercent })
            assertEquals(listOf(6, 8), drops.map { it.reps })
            assertEquals(listOf(null, null), drops.map { it.effort })
            // A drop restarts the rest timer like any saved set.
            assertEquals((typed as AddDropResult.Added).drop to SetOrigin.LOGGED, automation.saved.last())
        }

    @Test
    fun `a drop is refused without a set, under a drop, under a planned set or with values the type refuses`() =
        runTest {
            val first = logged(100.0)
            val drop =
                (
                    addDrop(
                        bench,
                        first.id,
                        DropAmount.Percent(70),
                        SetValues(reps = 6),
                    ) as AddDropResult.Added
                ).drop
            val before = workouts.allSets

            assertEquals(AddDropResult.NoParent, addDrop(bench, 99, DropAmount.Percent(70), SetValues(reps = 6)))
            assertEquals(AddDropResult.NoParent, addDrop(bench, drop.id, DropAmount.Percent(70), SetValues(reps = 6)))
            assertEquals(AddDropResult.NoParent, addDrop(plank, first.id, DropAmount.Percent(70), SetValues(reps = 6)))
            assertTrue(addDrop(bench, first.id, DropAmount.Weight(-5.0), SetValues(reps = 6)) is AddDropResult.Invalid)
            val planned =
                workouts.addSet(
                    WorkoutSet(exerciseId = bench.id, date = day, weightKg = 100.0, reps = 5, isPlanned = true),
                )
            val beforePlanned = workouts.allSets
            assertEquals(
                AddDropResult.ParentPlanned,
                addDrop(bench, planned.id, DropAmount.Percent(70), SetValues(reps = 6)),
            )
            assertEquals(beforePlanned, workouts.allSets)
            assertEquals(before.size + 1, workouts.allSets.size)
        }

    @Test
    fun `a set is saved with its effort, plan and drops in one write, and its effort changed with its values`() =
        runTest {
            val plan = SetPlan(RepRange.of(8, 12), Effort.of(8))
            val drops =
                listOf(WorkoutSet(exerciseId = bench.id, date = day, weightKg = 70.0, reps = 6, dropPercent = 70))
            val result =
                save(
                    bench,
                    day,
                    SetValues(weightKg = 100.0, reps = 8),
                    effort = Effort.of(9),
                    plan = plan,
                    drops = drops,
                )

            val saved = (result as SaveSetResult.Saved).set
            assertEquals(listOf(saved.id, saved.id), benchDay().map { it.parentSetId ?: it.id })
            assertEquals(listOf(SetType.NORMAL, SetType.DROP), benchDay().map { it.setType })
            assertEquals(Effort.of(9), benchDay()[0].effort)
            assertEquals(plan, benchDay()[0].plan)
            assertEquals(70, benchDay()[1].dropPercent)

            val update = UpdateSetUseCase(workouts, rebuild)
            update(bench, saved.id, SetValues(weightKg = 102.5, reps = 8), EffortEdit.To(Effort.of(7)))
            // The values and the effort are one write (one transaction in Room), never two.
            assertEquals(1, workouts.valueAndEffortWrites)
            assertEquals(102.5, workouts.getSet(saved.id)?.weightKg)
            assertEquals(Effort.of(7), workouts.getSet(saved.id)?.effort)
            update(bench, saved.id, SetValues(weightKg = 105.0, reps = 8))
            assertEquals(2, workouts.valueAndEffortWrites)
            assertEquals(Effort.of(7), workouts.getSet(saved.id)?.effort)
            update(bench, saved.id, SetValues(weightKg = 102.5, reps = 8), EffortEdit.To(null))
            assertNull(workouts.getSet(saved.id)?.effort)
        }

    @Test
    fun `a drop never has an effort, however one is given to it`() =
        runTest {
            val drops =
                listOf(
                    WorkoutSet(exerciseId = bench.id, date = day, weightKg = 70.0, reps = 6, effort = Effort.of(10)),
                )
            val saved = save(bench, day, SetValues(weightKg = 100.0, reps = 8), effort = Effort.of(9), drops = drops)
            val drop = benchDay()[1]
            assertEquals(listOf(Effort.of(9), null), benchDay().map { it.effort })
            assertEquals((saved as SaveSetResult.Saved).set.id, drop.parentSetId)

            // An update of the drop with an effort keeps its values and no effort.
            UpdateSetUseCase(
                workouts,
                rebuild,
            )(bench, drop.id, SetValues(weightKg = 65.0, reps = 6), EffortEdit.To(Effort.of(10)))
            assertEquals(65.0, workouts.getSet(drop.id)?.weightKg)
            assertNull(workouts.getSet(drop.id)?.effort)
        }

    @Test
    fun `deleting a set deletes its drops and says how many`() =
        runTest {
            val first = logged(100.0)
            addDrop(bench, first.id, DropAmount.Percent(70), SetValues(reps = 6))
            addDrop(bench, first.id, DropAmount.Percent(50), SetValues(reps = 6))

            assertEquals(SetDeletion(deleted = true, drops = 2), DeleteSetUseCase(workouts, rebuild)(first.id))
            assertEquals(emptyList<WorkoutSet>(), benchDay())
        }

    @Test
    fun `copying sets copies each ticked set with its drops and counts a chain once`() =
        runTest {
            val first = logged(100.0)
            addDrop(bench, first.id, DropAmount.Percent(70), SetValues(reps = 6))
            logged(102.5)
            val target = day.plusDays(2)

            // The drop is picked on its own as well: it is copied once, with its set.
            val copied = CopySetsUseCase(save)(bench, benchDay(), target)

            assertEquals(2, copied)
            assertEquals(listOf(100.0, 70.0, 102.5), benchDay(target).map { it.weightKg })
            assertEquals(benchDay(target)[0].id, benchDay(target)[1].parentSetId)
            assertEquals(70, benchDay(target)[1].dropPercent)
        }

    @Test
    fun `a planned set is made done with values, its planned drops follow, and the marks are rebuilt`() =
        runTest {
            val head =
                workouts.addSetWithDrops(
                    WorkoutSet(exerciseId = bench.id, date = day, weightKg = 100.0, reps = 8, isPlanned = true),
                    listOf(WorkoutSet(exerciseId = bench.id, date = day, weightKg = 70.0, reps = 8, dropPercent = 70)),
                )
            val drop = benchDay()[1]

            // Values the type refuses are refused before anything is read.
            assertTrue(markDone(bench, head.id, SetValues(weightKg = 0.0, reps = 0)) is SetDoneResult.Invalid)
            assertEquals(
                SetDoneResult.Refused(DoneRefusal.PARENT_PLANNED),
                markDone(bench, drop.id, SetValues(weightKg = 70.0, reps = 8)),
            )

            // The effort from the training screen's effort row is written with the values.
            val done = markDone(bench, head.id, SetValues(weightKg = 110.0, reps = 8), EffortEdit.To(Effort.of(9)))

            assertEquals(1, (done as SetDoneResult.Done).dropsReweighed)
            assertEquals(Effort.of(9), done.set.effort)
            // 70% of 110 with the default 2.5 kg step is 77, nearest 2.5 is 77.5.
            assertEquals(listOf(110.0, 77.5), benchDay().map { it.weightKg })
            assertEquals(listOf(false, true), benchDay().map { it.isPlanned })
            assertEquals(listOf(true, false), benchDay().map { it.isPersonalRecord })
            assertEquals(done.set to SetOrigin.LOGGED, automation.saved.last())
            assertEquals(
                SetDoneResult.Refused(DoneRefusal.NOT_PLANNED),
                markDone(bench, head.id, SetValues(weightKg = 110.0, reps = 8)),
            )
            // A planned drop is made done without an effort, whatever the effort row held; Keep leaves an effort alone.
            val dropDone = markDone(bench, drop.id, SetValues(weightKg = 77.5, reps = 8), EffortEdit.To(Effort.of(10)))
            assertNull((dropDone as SetDoneResult.Done).set.effort)
            assertEquals(listOf(Effort.of(9), null), benchDay().map { it.effort })
        }

    @Test
    fun `removing planned sets removes only the day's planned sets and says how many`() =
        runTest {
            logged(90.0)
            workouts.addSetWithDrops(
                WorkoutSet(exerciseId = bench.id, date = day, weightKg = 100.0, reps = 8, isPlanned = true),
                listOf(WorkoutSet(exerciseId = bench.id, date = day, weightKg = 70.0, reps = 8, dropPercent = 70)),
            )
            workouts.addSet(
                WorkoutSet(exerciseId = bench.id, date = day.plusDays(1), weightKg = 100.0, reps = 8, isPlanned = true),
            )

            assertEquals(1, RemovePlannedSetsUseCase(workouts)(day))

            assertEquals(listOf(90.0), benchDay().map { it.weightKg })
            assertEquals(1, benchDay(day.plusDays(1)).size)
        }

    @Test
    fun `log all copies each set's plan, and as planned sets it adds their planned drops by the rule`() =
        runTest {
            val exercises = FakeExerciseRepository(listOf(bench, plank))
            val routines = FakeRoutineRepository()
            val routine = routines.addRoutine(Routine(name = "Push"))
            val dayId = routines.addDay(routine, "A")!!
            routines.addExercisesToDay(dayId, listOf(bench.id))
            val entry =
                routines
                    .observeDayExercises(dayId)
                    .first()
                    .single()
                    .id
            val setId = routines.addPredefinedSet(entry, PredefinedSetValues(weightKg = 100.0, reps = 8))!!
            routines.updatePredefinedSetPlan(
                setId,
                PredefinedSetPlan(12, Effort.of(8), PlannedDrops.of(listOf(70, 50))!!),
                bench.type,
            )
            val transfers = FakeWorkoutTransferRepository(workouts) { workouts.exerciseTypes(it) }
            // The review takes each set's plan when it opens (EFF-04).
            val review =
                RoutineLogReview.start(
                    ResolveRoutineDayUseCase(
                        routines,
                        routines,
                        exercises,
                        FakeExerciseHistoryRepository(workouts),
                    )(dayId, day),
                )
            val range = SetPlan(RepRange.of(8, 12), Effort.of(8))

            val done = LogRoutineDayUseCase(transfers, exercises)(day, review, emptyList())

            assertTrue(done is RoutineLogResult.Logged)
            assertEquals(listOf(false), benchDay().map { it.isPlanned })
            assertEquals(range, benchDay().single().plan)

            val target = day.plusDays(1)
            val planned =
                LogPlannedRoutineDayUseCase(transfers, exercises, settings)(target, review, emptyList())

            assertTrue(planned is RoutineLogResult.Logged)
            val sets = benchDay(target)
            assertEquals(listOf(100.0, 70.0, 50.0), sets.map { it.weightKg })
            assertEquals(listOf(true, true, true), sets.map { it.isPlanned })
            assertEquals(listOf(null, sets[0].id, sets[0].id), sets.map { it.parentSetId })
            assertEquals(listOf(null, 70, 50), sets.map { it.dropPercent })
            assertEquals(listOf(range, SetPlan.None, SetPlan.None), sets.map { it.plan })
            // Planned sets are no workout and hold no record.
            assertTrue(sets.none { it.isPersonalRecord })
            assertEquals(setOf(day), workouts.getWorkoutDates())
            assertEquals(setOf(day, target), workouts.getDatesWithSets())
        }

    /** Logs a day with one planned set of [kg] and planned drops of [percents] for [exercise]; the sets written. */
    private suspend fun plannedDay(
        exercise: Exercise,
        kg: Double?,
        percents: List<Int>,
    ): List<WorkoutSet> {
        val target = day.plusDays(1)
        val transfers = FakeWorkoutTransferRepository(workouts) { workouts.exerciseTypes(it) }
        val set =
            LogReviewSet(PredefinedSetValues(weightKg = kg, reps = 8), drops = PlannedDrops.of(percents)!!)
        val result =
            LogPlannedRoutineDayUseCase(transfers, FakeExerciseRepository(listOf(exercise)), settings)(
                target,
                listOf(LogReviewExercise(1, exercise.id, listOf(set))),
                emptyList(),
            )
        assertTrue(result is RoutineLogResult.Logged)
        return workouts.allSets.filter { it.date == target && it.exerciseId == exercise.id }.sortedBy { it.order }
    }

    @Test
    fun `a planned drop in lb is rounded by the rule, as it is when its set is saved unchanged`() =
        runTest {
            val pounds = bench.copy(weightUnit = ExerciseWeightUnit.POUNDS)
            // 40 kg shows as 88.18 lb; half of it is 44.09 lb, which rounds to 45 lb with the app's step of 5 lb.
            settings.setWeightIncrement(UnitSystem.IMPERIAL, 5.0)
            val sets = plannedDay(pounds, 40.0, listOf(50))
            val drop = sets[1]

            assertEquals(45.0, UnitConverter.toDisplayWeight(drop.weightKg, UnitSystem.IMPERIAL), 0.0)

            val done = markDone(pounds, sets[0].id, SetValues(weightKg = 40.0, reps = 8))
            assertTrue(done is SetDoneResult.Done)
            assertEquals(drop.weightKg, workouts.allSets.single { it.id == drop.id }.weightKg, 0.0)
        }

    @Test
    fun `a planned drop in lb takes a fractional app step too`() =
        runTest {
            val pounds = bench.copy(id = 5, weightUnit = ExerciseWeightUnit.POUNDS)
            settings.setWeightIncrement(UnitSystem.IMPERIAL, 2.5)
            // 44.09 lb is 1.59 above 42.5 and 0.91 below 45 with steps of 2.5 lb.
            val drop = plannedDay(pounds, 40.0, listOf(50))[1]

            assertEquals(45.0, UnitConverter.toDisplayWeight(drop.weightKg, UnitSystem.IMPERIAL), 0.0)
        }

    @Test
    fun `a planned drop in kg takes the whole or fractional step of the app or of the exercise`() =
        runTest {
            settings.setWeightIncrement(UnitSystem.METRIC, 2.5)
            // 70% of 87 is 60.9, nearest 2.5 is 60.
            assertEquals(60.0, plannedDay(bench, 87.0, listOf(70))[1].weightKg, 0.0)
            settings.setWeightIncrement(UnitSystem.METRIC, 5.0)
            val other = bench.copy(id = 3)
            workouts.exerciseTypes = { ExerciseType.WEIGHT_AND_REPS }
            assertEquals(60.0, plannedDay(other, 87.0, listOf(70))[1].weightKg, 0.0)
            // The exercise's own step wins over the app's: 70% of 87 is 60.9, nearest 1 is 61.
            val ownStep = bench.copy(id = 4, weightIncrementKg = 1.0)
            assertEquals(61.0, plannedDay(ownStep, 87.0, listOf(70))[1].weightKg, 0.0)
        }

    @Test
    fun `a planned drop of a set without a weight has none`() =
        runTest {
            val sets = plannedDay(bench, null, listOf(50))

            assertEquals(listOf(0.0, 0.0), sets.map { it.weightKg })
        }
}
