package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewExercise
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewSet
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogSet
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Planned sets, the counting rules and the plans of predefined sets (EFF-01). */
class PlannedSetsTest {
    private val day = LocalDate.of(2026, 12, 2)
    private val tenPercent = DropWeightRule { parentKg, percent -> parentKg * percent / 100 }

    private fun set(
        id: Long,
        order: Int,
        kg: Double = 100.0,
        parent: Long? = null,
        planned: Boolean = false,
        percent: Int? = null,
        date: LocalDate = day,
    ) = WorkoutSet(
        id = id,
        exerciseId = 1,
        date = date,
        order = order,
        weightKg = kg,
        reps = 5,
        setType = if (parent != null) SetType.DROP else SetType.NORMAL,
        parentSetId = parent,
        isPlanned = planned,
        dropPercent = percent,
    )

    /** Done set 1 with drop 2; planned set 3 with planned drops 4 (70%) and 5 (typed); planned set 6. */
    private val day1 =
        listOf(
            set(1, 1),
            set(2, 2, 70.0, parent = 1),
            set(3, 3, planned = true),
            set(4, 4, 70.0, parent = 3, planned = true, percent = 70),
            set(5, 5, 40.0, parent = 3, planned = true),
            set(6, 6, planned = true),
        )

    @Test
    fun `which sets count where`() {
        assertEquals(listOf(1L, 2L), SetCounting.totals(day1).map { it.id })
        assertEquals(listOf(1L), SetCounting.bests(day1).map { it.id })
        assertEquals(1, SetCounting.count(day1))
        assertEquals(listOf(1L), SetCounting.counted(day1).map { it.id })
        assertEquals(2, PlannedSets.plannedCount(day1))
        assertEquals(listOf(3L, 4L, 5L, 6L), PlannedSets.removal(day1))
        // Without drops and planned sets, every rule is every set.
        val plain = listOf(set(1, 1), set(2, 2))
        assertEquals(plain, SetCounting.totals(plain))
        assertEquals(plain, SetCounting.bests(plain))
        assertEquals(plain, SetCounting.counted(plain))
        assertEquals(2, SetCounting.count(plain))
    }

    @Test
    fun `a planned set is made done before its drops`() {
        assertNull(PlannedSets.doneRefusal(3, day1))
        assertNull(PlannedSets.doneRefusal(6, day1))
        assertEquals(DoneRefusal.PARENT_PLANNED, PlannedSets.doneRefusal(4, day1))
        assertEquals(DoneRefusal.NOT_PLANNED, PlannedSets.doneRefusal(1, day1))
        assertEquals(DoneRefusal.NOT_FOUND, PlannedSets.doneRefusal(99, day1))
        val afterHead = day1.map { if (it.id == 3L) it.copy(isPlanned = false) else it }
        assertNull(PlannedSets.doneRefusal(4, afterHead))
    }

    @Test
    fun `once a set is done its planned drops made with a percentage follow its new weight`() {
        // 70% of 110 is 77; the typed drop 5 keeps its 40.
        assertEquals(mapOf(4L to 77.0), PlannedSets.dropWeightsAfterDone(day1[2], 110.0, day1, tenPercent))
        // The same weight changes nothing; a done drop keeps its weight.
        assertEquals(emptyMap<Long, Double>(), PlannedSets.dropWeightsAfterDone(day1[2], 100.0, day1, tenPercent))
        val doneDrop = day1.map { if (it.id == 4L) it.copy(isPlanned = false) else it }
        assertEquals(emptyMap<Long, Double>(), PlannedSets.dropWeightsAfterDone(day1[2], 110.0, doneDrop, tenPercent))
    }

    @Test
    fun `the next planned set is the first after the one just saved, else the first before it`() {
        assertEquals(3L, PlannedSets.nextPlanned(day1, 1)?.id)
        assertEquals(4L, PlannedSets.nextPlanned(day1, 3)?.id)
        assertEquals(3L, PlannedSets.nextPlanned(day1, 6)?.id)
        assertEquals(3L, PlannedSets.nextPlanned(day1, null)?.id)
        assertNull(PlannedSets.nextPlanned(listOf(set(1, 1)), 1))
    }

    @Test
    fun `a predefined set's range needs its reps and is not below them`() {
        val eight = PredefinedSetValues(weightKg = 100.0, reps = 8)
        assertNull(PredefinedPlanRules.error(eight, PredefinedSetPlan(repsMax = 12)))
        assertNull(PredefinedPlanRules.error(eight, PredefinedSetPlan(repsMax = 8)))
        assertNull(PredefinedPlanRules.error(eight, PredefinedSetPlan(effort = Effort.of(8))))
        assertEquals(PlanError.RANGE_BELOW_REPS, PredefinedPlanRules.error(eight, PredefinedSetPlan(repsMax = 6)))
        assertEquals(
            PlanError.RANGE_WITHOUT_REPS,
            PredefinedPlanRules.error(PredefinedSetValues(weightKg = 100.0), PredefinedSetPlan(repsMax = 12)),
        )
        assertEquals(RepRange.of(8, 12), PredefinedPlanRules.range(eight, PredefinedSetPlan(repsMax = 12)))
    }

    @Test
    fun `a plan is stored as its type allows and follows value and type changes`() {
        val eight = PredefinedSetValues(weightKg = 100.0, reps = 8)
        val drops = PlannedDrops.of(listOf(70, 50))!!
        val plan = PredefinedSetPlan(12, Effort.of(8), drops)
        assertEquals(plan, PredefinedPlanRules.normalized(eight, plan, ExerciseType.WEIGHT_AND_REPS))
        assertEquals(
            plan.copy(repsMax = null),
            PredefinedPlanRules.normalized(eight, plan.copy(repsMax = 8), ExerciseType.WEIGHT_AND_REPS),
        )
        assertEquals(
            PredefinedSetPlan(effort = Effort.of(8)),
            PredefinedPlanRules.normalized(PredefinedSetValues(durationSeconds = 60), plan, ExerciseType.TIME),
        )
        assertEquals(
            plan.copy(drops = PlannedDrops.None),
            PredefinedPlanRules.normalized(eight, plan, ExerciseType.REPS),
        )

        assertEquals(plan, PredefinedPlanRules.afterValues(eight, plan))
        assertEquals(plan.copy(repsMax = null), PredefinedPlanRules.afterValues(eight.copy(reps = null), plan))
        assertEquals(plan.copy(repsMax = null), PredefinedPlanRules.afterValues(eight.copy(reps = 12), plan))

        assertEquals(
            plan.copy(drops = PlannedDrops.None),
            PredefinedPlanRules.afterTypeChange(plan, ExerciseType.WEIGHT_AND_REPS, ExerciseType.REPS),
        )
        assertEquals(
            plan.copy(repsMax = null),
            PredefinedPlanRules.afterTypeChange(plan, ExerciseType.WEIGHT_AND_REPS, ExerciseType.WEIGHT),
        )
    }

    @Test
    fun `a logged set copies the range and target effort, and use for all sets copies them with the reps`() {
        val source =
            PredefinedSet(1, 9, 0, PredefinedSetValues(weightKg = 100.0, reps = 8), PredefinedSetPlan(12, Effort.of(9)))
        assertEquals(
            SetPlan(RepRange.of(8, 12), Effort.of(9)),
            PredefinedPlanRules.planOf(source, ExerciseType.WEIGHT_AND_REPS),
        )
        assertEquals(SetPlan(effort = Effort.of(9)), PredefinedPlanRules.planOf(source, ExerciseType.WEIGHT))
        val target =
            PredefinedSet(
                2,
                9,
                1,
                PredefinedSetValues(weightKg = 90.0, reps = 5),
                PredefinedSetPlan(drops = PlannedDrops.of(listOf(70))!!),
            )
        assertEquals(
            target.copy(
                values = PredefinedSetValues(weightKg = 90.0, reps = 8),
                plan = PredefinedSetPlan(12, Effort.of(9), PlannedDrops.of(listOf(70))!!),
            ),
            PredefinedPlanRules.withRangeAndEffortOf(target, source),
        )
    }

    @Test
    fun `a ranged set's reps come from the last workout, else from the range's from`() {
        val past =
            listOf(set(1, 1).copy(reps = 10), set(2, 2, 70.0, parent = 1).copy(reps = 12), set(3, 3).copy(reps = 9))
        val planned =
            listOf(
                PredefinedSetValues(weightKg = 100.0, reps = 8),
                PredefinedSetValues(weightKg = 100.0, reps = 8),
                PredefinedSetValues(weightKg = 100.0, reps = 8),
            )
        val plans = listOf(PredefinedSetPlan(repsMax = 12), PredefinedSetPlan(), PredefinedSetPlan(repsMax = 12))
        // Set 2 of the last workout is set 3 (the drop is not a set of its own here); set 3 has no counterpart.
        val previous = PredefinedSetRules.previousWorkout(past, day.plusDays(1))
        assertEquals(listOf(1L, 3L), previous.map { it.id })
        assertEquals(
            listOf(10, 8, 8),
            PredefinedSetRules.resolve(planned, previous, ExerciseType.WEIGHT_AND_REPS, plans).map { it.reps },
        )
        // A planned day is never the last workout.
        val plannedLater = past + set(9, 1, date = day.plusDays(1), planned = true).copy(reps = 3)
        assertEquals(listOf(1L, 3L), PredefinedSetRules.previousWorkout(plannedLater, day.plusDays(2)).map { it.id })
    }

    @Test
    fun `log all as planned sets writes each set planned with its planned drops after it`() {
        val drops = PlannedDrops.of(listOf(50, 70))!!
        val predefined =
            listOf(
                PredefinedSet(
                    1,
                    9,
                    0,
                    PredefinedSetValues(weightKg = 100.0, reps = 8),
                    PredefinedSetPlan(12, Effort.of(8), drops),
                ),
                PredefinedSet(2, 9, 1, PredefinedSetValues(weightKg = 100.0, reps = 8)),
                PredefinedSet(
                    3,
                    9,
                    2,
                    PredefinedSetValues(weightKg = 100.0, reps = 8),
                    PredefinedSetPlan(drops = drops),
                ),
            )
        val review =
            listOf(
                LogReviewExercise(
                    9,
                    1,
                    listOf(
                        LogReviewSet(PredefinedSetValues(weightKg = 110.0, reps = 8)),
                        LogReviewSet(PredefinedSetValues(weightKg = 100.0, reps = 8), isTicked = false),
                        LogReviewSet(PredefinedSetValues(weightKg = 100.0, reps = 6)),
                    ),
                ),
            )
        val types = { _: Long -> ExerciseType.WEIGHT_AND_REPS }

        val sets = RoutineLogRules.toPlanned(review, types, { predefined }) { tenPercent }

        val range = SetPlan(RepRange.of(8, 12), Effort.of(8))
        assertEquals(
            listOf(
                RoutineLogSet(1, SetValues(weightKg = 110.0, reps = 8), range, isPlanned = true),
                RoutineLogSet(
                    1,
                    SetValues(weightKg = 77.0, reps = 8),
                    isPlanned = true,
                    parentIndex = 0,
                    dropPercent = 70,
                ),
                RoutineLogSet(
                    1,
                    SetValues(weightKg = 55.0, reps = 8),
                    isPlanned = true,
                    parentIndex = 0,
                    dropPercent = 50,
                ),
                RoutineLogSet(1, SetValues(weightKg = 100.0, reps = 6), isPlanned = true),
                RoutineLogSet(
                    1,
                    SetValues(weightKg = 70.0, reps = 6),
                    isPlanned = true,
                    parentIndex = 3,
                    dropPercent = 70,
                ),
                RoutineLogSet(
                    1,
                    SetValues(weightKg = 50.0, reps = 6),
                    isPlanned = true,
                    parentIndex = 3,
                    dropPercent = 50,
                ),
            ),
            sets,
        )
        // Done sets ("Log all" today) carry the plan, never drops.
        assertEquals(
            listOf(
                RoutineLogSet(1, SetValues(weightKg = 110.0, reps = 8), range),
                RoutineLogSet(1, SetValues(weightKg = 100.0, reps = 6)),
            ),
            RoutineLogRules.toLogWithPlans(review, types) { predefined },
        )
        // A type without weight gets no planned drops.
        val reps = { _: Long -> ExerciseType.REPS }
        assertEquals(2, RoutineLogRules.toPlanned(review, reps, { predefined }) { tenPercent }.size)
    }
}
