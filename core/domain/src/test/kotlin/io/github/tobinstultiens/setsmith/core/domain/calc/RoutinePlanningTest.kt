package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewExercise
import io.github.tobinstultiens.setsmith.core.domain.model.LogReviewSet
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.model.ResolvedRoutineExercise
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineExercise
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineLogSet
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Planning a routine's set (EFF-04): the range input, the summary, the Drops row and what logging the day makes. */
class RoutinePlanningTest {
    private val day = LocalDate.of(2026, 12, 6)

    @Test
    fun `raising from pulls to up and lowering to pulls from down`() {
        val range = RepRangeEntry(8, 12)

        assertEquals(RepRangeEntry(9, 12), RepRangeEdits.stepFrom(range, 1))
        // "From" reaches "to": the same number twice is one number.
        assertEquals(RepRangeEntry(12, null), RepRangeEdits.from(range, 12))
        assertEquals(RepRangeEntry(13, null), RepRangeEdits.from(range, 13))
        assertEquals(RepRangeEntry(13, null), RepRangeEdits.stepFrom(RepRangeEntry(12, null), 1))
        // Raising "to" of a single number makes a range.
        assertEquals(RepRangeEntry(12, 13), RepRangeEdits.stepTo(RepRangeEntry(12, null), 1))
        assertEquals(RepRangeEntry(8, 11), RepRangeEdits.stepTo(range, -1))
        // Lowering "to" below "from" pulls "from" down with it.
        assertEquals(RepRangeEntry(7, null), RepRangeEdits.stepTo(RepRangeEntry(8, null), -1))
        assertEquals(RepRangeEntry(8, null), RepRangeEdits.stepTo(RepRangeEntry(8, 9), -1))
        // Never below zero.
        assertEquals(RepRangeEntry(0, null), RepRangeEdits.stepFrom(RepRangeEntry(0, null), -1))
    }

    @Test
    fun `a blank from has no range and a typed to is normalised when stored`() {
        assertEquals(RepRangeEntry(null, null), RepRangeEdits.from(RepRangeEntry(8, 12), null))
        assertEquals(RepRangeEntry(1, null), RepRangeEdits.stepFrom(RepRangeEntry(null, null), 1))
        assertEquals(RepRangeEntry(10, null), RepRangeEdits.typedTo(RepRangeEntry(null, null), 10))
        // While typing "12" into "to" the first digit stands below "from" without pulling it down...
        val typing = RepRangeEdits.typedTo(RepRangeEntry(8, null), 1)
        assertEquals(RepRangeEntry(8, 1), typing)
        assertEquals(RepRangeEntry(8, 12), RepRangeEdits.typedTo(typing, 12))
        // ...and a "to" left below "from" pulls it down when stored; an empty "to" is one number.
        assertEquals(RepRangeEntry(1, null), RepRangeEdits.normalized(typing))
        assertEquals(RepRangeEntry(8, null), RepRangeEdits.typedTo(RepRangeEntry(8, 12), null))
        assertEquals(RepRange.of(8, 12), RepRangeEntry(8, 12).range)
        assertEquals(8, RepRangeEntry(8, null).shownTo)
    }

    @Test
    fun `the drops row offers every step and keeps a stale percentage until it is turned off`() {
        val steps = DropSteps.of(listOf(70, 50, 30))!!
        val planned = PlannedDrops.of(listOf(50, 45))!!

        assertEquals(listOf(70, 50, 45, 30), DropToggleRules.dropOptions(steps, planned))
        val without = DropToggleRules.toggledDrop(planned, 45)
        assertEquals(listOf(50), without.percents)
        assertEquals(listOf(70, 50, 30), DropToggleRules.dropOptions(steps, without))
        // Any number can be on; stored largest first.
        assertEquals(listOf(70, 50), DropToggleRules.toggledDrop(without, 70).percents)
        assertTrue(DropToggleRules.toggledDrop(PlannedDrops.of(listOf(50))!!, 50).isEmpty)
    }

    @Test
    fun `the summary has only what the type and the setting show`() {
        val values = PredefinedSetValues(reps = 8)
        val plan = PredefinedSetPlan(12, Effort.of(8), PlannedDrops.of(listOf(50, 70))!!)
        val set = PredefinedSet(1, 1, 0, values, plan)

        assertEquals(
            PlanSummary(values, RepRange.of(8, 12), Effort.of(8), listOf(70, 50)),
            PredefinedPlanRules.summary(set, ExerciseType.WEIGHT_AND_REPS, showEffort = true),
        )
        // "Track effort" off hides the target; a type without weight has no drops, one without reps no range.
        assertEquals(
            PlanSummary(values, RepRange.of(8, 12), null, emptyList()),
            PredefinedPlanRules.summary(set, ExerciseType.REPS, showEffort = false),
        )
        assertEquals(
            PlanSummary(PredefinedSetValues(), null, Effort.of(8), listOf(70, 50)),
            PredefinedPlanRules.summary(set, ExerciseType.WEIGHT, showEffort = true),
        )
    }

    @Test
    fun `use for all sets copies the reps and the effort, never the drops or the weight`() {
        val source = PredefinedSet(1, 1, 0, PredefinedSetValues(reps = 8), PredefinedSetPlan(12, Effort.of(8)))
        val drops = PlannedDrops.of(listOf(50))!!
        val target =
            PredefinedSet(2, 1, 1, PredefinedSetValues(weightKg = 60.0, reps = 5), PredefinedSetPlan(drops = drops))

        assertEquals(
            PredefinedSet(
                2,
                1,
                1,
                PredefinedSetValues(weightKg = 60.0, reps = 8),
                PredefinedSetPlan(12, Effort.of(8), drops),
            ),
            PredefinedPlanRules.withRangeAndEffortOf(target, source),
        )
    }

    private fun resolved(vararg sets: PredefinedSet) =
        ResolvedRoutineExercise(
            routineExercise = RoutineExercise(id = 9, dayId = 1, exerciseId = 1),
            exercise = Exercise(id = 1, name = "Lat Pulldown", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS),
            sets = sets.map { it.values },
            plans = sets.map { PredefinedPlanRules.planOf(it, ExerciseType.WEIGHT_AND_REPS) },
            drops = sets.map { it.plan.drops },
        )

    @Test
    fun `the review carries each set's plan and logging makes planned drops in kg`() {
        val plan = PredefinedSetPlan(12, Effort.of(8), PlannedDrops.of(listOf(70, 50))!!)
        val review =
            RoutineLogReview.start(
                listOf(
                    resolved(
                        PredefinedSet(1, 9, 0, PredefinedSetValues(weightKg = 60.0, reps = 8), plan),
                        PredefinedSet(2, 9, 1, PredefinedSetValues(reps = 8), PredefinedSetPlan(drops = plan.drops)),
                    ),
                ),
            )
        val range = SetPlan(RepRange.of(8, 12), Effort.of(8))
        assertEquals(
            LogReviewSet(PredefinedSetValues(weightKg = 60.0, reps = 8), plan = range, drops = plan.drops),
            review[0].sets[0],
        )

        val kilograms = DropWeightRule { kg, percent -> DropWeight.kilograms(kg, percent, 2.5, UnitSystem.METRIC) }
        val logged = RoutineLogRules.toPlanned(review, { ExerciseType.WEIGHT_AND_REPS }) { kilograms }
        assertEquals(
            listOf(
                RoutineLogSet(1, SetValues(weightKg = 60.0, reps = 8), range, isPlanned = true),
                RoutineLogSet(
                    1,
                    SetValues(weightKg = 42.5, reps = 8),
                    isPlanned = true,
                    parentIndex = 0,
                    dropPercent = 70,
                ),
                RoutineLogSet(
                    1,
                    SetValues(weightKg = 30.0, reps = 8),
                    isPlanned = true,
                    parentIndex = 0,
                    dropPercent = 50,
                ),
                // A set without a weight gets drops without one.
                RoutineLogSet(1, SetValues(weightKg = 0.0, reps = 8), isPlanned = true),
                RoutineLogSet(
                    1,
                    SetValues(weightKg = 0.0, reps = 8),
                    isPlanned = true,
                    parentIndex = 3,
                    dropPercent = 70,
                ),
                RoutineLogSet(
                    1,
                    SetValues(weightKg = 0.0, reps = 8),
                    isPlanned = true,
                    parentIndex = 3,
                    dropPercent = 50,
                ),
            ),
            logged,
        )
    }

    @Test
    fun `logging makes planned drops in pounds by the pound step`() {
        // 70% of 135 lb is 94.5, rounded to the 5 lb step: 95 lb, stored so it shows exactly 95.
        val lb = DropWeightRule { kg, percent -> DropWeight.kilograms(kg, percent, 5.0, UnitSystem.IMPERIAL) }
        val pounds = UnitConverter.toStoredKilograms(135.0, UnitSystem.IMPERIAL)
        val set =
            LogReviewSet(
                PredefinedSetValues(pounds, 8),
                plan = SetPlan(RepRange.of(8, 12), Effort.of(8)),
                drops = PlannedDrops.of(listOf(70, 50))!!,
            )
        val inLb =
            RoutineLogRules.toPlanned(listOf(LogReviewExercise(9, 1, listOf(set))), { ExerciseType.WEIGHT_AND_REPS }) {
                lb
            }
        assertEquals(
            listOf(95.0, 65.0),
            inLb.drop(1).map { UnitConverter.toDisplayWeight(it.values.weightKg, UnitSystem.IMPERIAL) },
        )
    }

    private fun set(
        id: Long,
        order: Int,
        parent: Long? = null,
        planned: Boolean = false,
        kg: Double = 60.0,
        comment: String = "",
        plan: SetPlan = SetPlan.None,
    ) = WorkoutSet(
        id = id,
        exerciseId = 1,
        date = day,
        order = order,
        weightKg = kg,
        reps = 10,
        comment = comment,
        setType = if (parent != null) SetType.DROP else SetType.NORMAL,
        parentSetId = parent,
        isPlanned = planned,
        plan = plan,
    )

    @Test
    fun `a planned set shows its range and a planned drop no reps until done`() {
        val range = SetPlan(RepRange.of(8, 12), Effort.of(8))
        val type = ExerciseType.WEIGHT_AND_REPS

        assertEquals(
            SetColumns(SetColumnValue.Weight(60.0), SetColumnValue.RepRange(8, 12)),
            SetColumns.of(set(1, 1, planned = true, plan = range), type),
        )
        // Done, it shows the reps it was done with.
        assertEquals(SetColumnValue.Reps(10), SetColumns.of(set(1, 1, plan = range), type).second)
        assertEquals(
            SetColumns(SetColumnValue.Weight(30.0), SetColumnValue.Blank(SetValueKind.REPS)),
            SetColumns.of(set(2, 2, parent = 1, planned = true, kg = 30.0), type),
        )
        // A planned drop of a set without a weight shows none.
        assertEquals(
            SetColumnValue.Blank(SetValueKind.WEIGHT),
            SetColumns.of(set(2, 2, parent = 1, planned = true, kg = 0.0), type).first,
        )
    }

    @Test
    fun `the form takes the planned drops of a saved set one after the other`() {
        val sets =
            listOf(
                set(1, 1),
                set(2, 2, parent = 1, planned = true, kg = 42.5),
                set(3, 3, parent = 1, planned = true, kg = 30.0),
                set(4, 4, planned = true),
                set(5, 5, parent = 4, planned = true),
            )

        assertEquals(2L, PlannedDropChains.nextPlannedDrop(sets, 1)?.id)
        assertEquals(3L, PlannedDropChains.nextPlannedDrop(sets, 2)?.id)
        val oneDone = sets.map { if (it.id == 2L) it.copy(isPlanned = false) else it }
        assertEquals(3L, PlannedDropChains.nextPlannedDrop(oneDone, 2)?.id)
        assertNull(PlannedDropChains.nextPlannedDrop(oneDone.map { it.copy(isPlanned = false) }, 3))
        // A planned set's drops wait for it.
        assertNull(PlannedDropChains.nextPlannedDrop(sets, 4))
        assertTrue(PlannedDropChains.hasPlannedDrops(sets, 4))
        assertFalse(PlannedDropChains.hasPlannedDrops(sets.filter { it.id != 5L }, 4))
        // Counts: a planned chain once.
        assertEquals(2, PlannedSets.plannedCount(sets.filter { it.id >= 4L } + set(6, 6, planned = true)))
    }

    @Test
    fun `deleting history counts the comment of a planned drop under a done set`() {
        val sets =
            listOf(
                set(1, 1, comment = "Heavy"),
                set(2, 2, parent = 1, planned = true, comment = "Skipped"),
                set(3, 3, planned = true, comment = "Not yet"),
            )
        val all = HistoryCoverage(from = null, to = null, exerciseId = null, includesWorkoutComments = true)

        assertEquals(
            HistoryCounts(sets = 1, setsWithComments = 2, emptiedDays = 0, workoutComments = 0, workoutTimes = 0),
            all.counts(sets, emptyList()),
        )
    }

    @Test
    fun `a distance plan keeps its unit in the summary`() {
        val values = PredefinedSetValues(distanceMetres = 5000.0, distanceUnit = DistanceUnit.KILOMETRES)
        assertEquals(
            values,
            PredefinedPlanRules
                .summary(values, null, null, PlannedDrops.None, ExerciseType.DISTANCE, showEffort = true)
                .values,
        )
    }

    @Test
    fun `a new set from the plan form gets no effort target while Track effort is off`() {
        val plan = PredefinedSetPlan(12, Effort.of(8), PlannedDrops.of(listOf(70))!!)

        assertEquals(plan, PredefinedPlanRules.forNewSet(plan, trackEffort = true))
        assertEquals(plan.copy(effort = null), PredefinedPlanRules.forNewSet(plan, trackEffort = false))
    }
}
