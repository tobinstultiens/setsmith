package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.LocalDate

/**
 * What changing the type removes, for all 90 ordered pairs of different types. The expected values are worked
 * out here from the type's flags with plain set arithmetic, independently of [TypeChangeRules].
 */
@RunWith(Parameterized::class)
class TypeChangeRulesTest(
    private val from: ExerciseType,
    private val to: ExerciseType,
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0} to {1}")
        fun pairs(): List<Array<ExerciseType>> =
            ExerciseType.entries.flatMap { from ->
                ExerciseType.entries.filter { it != from }.map { to -> arrayOf(from, to) }
            }

        private fun recorded(type: ExerciseType): Set<SetField> =
            buildSet {
                if (type.hasWeight) add(SetField.WEIGHT)
                if (type.hasReps) add(SetField.REPS)
                if (type.hasDistance) add(SetField.DISTANCE)
                if (type.hasTime) add(SetField.TIME)
            }

        /** A set with a value above zero in exactly [fields]. */
        private fun setWith(fields: Set<SetField>) =
            SetValues(
                weightKg = if (SetField.WEIGHT in fields) 82.5 else 0.0,
                reps = if (SetField.REPS in fields) 8 else 0,
                distanceMetres = if (SetField.DISTANCE in fields) 5000.0 else 0.0,
                distanceUnit = if (SetField.DISTANCE in fields) DistanceUnit.KILOMETRES else DistanceUnit.METRES,
                durationSeconds = if (SetField.TIME in fields) 1500 else 0,
            )

        private fun <T> Set<T>.nonEmptySubsets(): List<Set<T>> {
            val items = toList()
            return (1 until (1 shl items.size)).map { mask ->
                items.filterIndexed { index, _ -> mask and (1 shl index) != 0 }.toSet()
            }
        }
    }

    private val removed = recorded(from) - recorded(to)

    /** Every way a set of [from] can be filled: each non-empty combination of the fields it records. */
    private val history = recorded(from).nonEmptySubsets().map { it to setWith(it) }

    @Test
    fun `there are 90 ordered pairs`() {
        assertEquals(90, pairs().size)
    }

    @Test
    fun `the removed fields are those the old type records and the new one does not`() {
        assertEquals(removed, TypeChangeRules.removedFields(from, to).toSet())
        assertEquals(SetField.entries.filter { it in removed }, TypeChangeRules.removedFields(from, to))
        assertEquals(removed.toList().sorted(), TypeChangeImpact(from, to, 0, 0).removedFields)
    }

    @Test
    fun `a set is affected exactly when it has a value in a removed field`() {
        for ((filled, values) in history) {
            assertEquals("$filled", filled.any { it in removed }, TypeChangeRules.isAffected(values, from, to))
        }
    }

    @Test
    fun `a set is deleted exactly when every value it has is removed`() {
        for ((filled, values) in history) {
            assertEquals("$filled", filled.all { it in removed }, TypeChangeRules.isDeleted(values, from, to))
        }
    }

    @Test
    fun `a set that is kept loses the removed values and keeps the others, and new fields start empty`() {
        for ((filled, values) in history.filterNot { TypeChangeRules.isDeleted(it.second, from, to) }) {
            val after = values.forType(to)
            val left = SetField.entries.filter { field -> after.has(field) }.toSet()
            assertEquals("$filled", filled - removed, left)
            assertTrue("$filled keeps a value", SetValidation.validate(to, after.asSet()) == null)
        }
    }

    @Test
    fun `the impact counts affected and deleted sets, and the comments that go with deleted sets`() {
        // Every other set has a comment.
        val sets = history.mapIndexed { index, (_, values) -> values.asSet(if (index % 2 == 0) "note $index" else "") }

        val impact = TypeChangeRules.impact(from, to, sets)

        assertEquals(from, impact.from)
        assertEquals(to, impact.to)
        assertEquals(history.count { (filled, _) -> filled.any { it in removed } }, impact.affectedSets)
        assertEquals(history.count { (filled, _) -> filled.all { it in removed } }, impact.deletedSets)
        assertEquals(
            history.filterIndexed { index, (filled, _) -> index % 2 == 0 && filled.all { it in removed } }.size,
            impact.deletedComments,
        )
        assertEquals(impact.affectedSets > 0, impact.needsConfirmation)
        assertEquals(removed.isNotEmpty(), impact.needsConfirmation)
    }

    @Test
    fun `sets that are already empty are never counted`() {
        val impact = TypeChangeRules.impact(from, to, listOf(SetValues.Empty.asSet("empty but commented")))

        assertEquals(TypeChangeImpact(from, to, affectedSets = 0, deletedSets = 0), impact)
        assertFalse(impact.needsConfirmation)
    }

    private fun SetValues.has(field: SetField): Boolean =
        when (field) {
            SetField.WEIGHT -> weightKg > 0.0
            SetField.REPS -> reps > 0
            SetField.DISTANCE -> distanceMetres > 0.0
            SetField.TIME -> durationSeconds > 0
        }

    /**
     * Goals (PRG-07): a goal of every type on the exercise; those the new type cannot have are deleted and counted,
     * and deleting one asks for confirmation even when no set loses anything. Worked out from the type's flags.
     */
    @Test
    fun `goals the new type cannot have are counted and need confirmation`() {
        val allowedAfter =
            buildSet {
                if (to.hasWeight) add(GoalType.MAX_WEIGHT)
                if (to.hasWeight && to.hasReps) {
                    addAll(listOf(GoalType.ESTIMATED_ONE_REP_MAX, GoalType.MAX_SET_VOLUME, GoalType.WORKOUT_VOLUME))
                }
                if (to.hasReps) add(GoalType.WORKOUT_REPS)
                if (to.hasDistance) add(GoalType.MAX_WORKOUT_DISTANCE)
                if (to.hasTime) add(GoalType.MAX_WORKOUT_TIME)
            }
        val goals = GoalType.forType(from)
        val impact = TypeChangeRules.impact(from, to, history = emptyList(), goalTypes = goals)
        val deleted = goals.count { it !in allowedAfter }
        assertEquals(deleted, impact.deletedGoals)
        assertEquals(deleted > 0, impact.needsConfirmation)
        goals.forEach { assertEquals(it.name, it !in allowedAfter, TypeChangeRules.isGoalDeleted(it, to)) }
        // Without goals nothing about goals is asked.
        assertEquals(0, TypeChangeRules.impact(from, to, emptyList()).deletedGoals)
        // A max weight goal survives every change between two types that record a weight.
        if (from.hasWeight && to.hasWeight) assertFalse(TypeChangeRules.isGoalDeleted(GoalType.MAX_WEIGHT, to))
    }
}

private fun SetValues.asSet(comment: String = "") =
    WorkoutSet(
        exerciseId = 1,
        date = LocalDate.of(2026, 1, 15),
        weightKg = weightKg,
        reps = reps,
        distanceMetres = distanceMetres,
        durationSeconds = durationSeconds,
        comment = comment,
    )

/** Hand-picked examples of the rule, readable without the set arithmetic. */
class TypeChangeExamplesTest {
    private val heavy = SetValues(weightKg = 100.0, reps = 5).asSet("easy")
    private val bodyweight = SetValues(weightKg = 0.0, reps = 12).asSet()
    private val loadedOnly = SetValues(weightKg = 20.0, reps = 0).asSet("isometric hold")

    @Test
    fun `weight and reps to reps removes the weight and deletes sets that only had a weight, with their comment`() {
        val impact =
            TypeChangeRules.impact(
                ExerciseType.WEIGHT_AND_REPS,
                ExerciseType.REPS,
                listOf(heavy, bodyweight, loadedOnly),
            )

        assertEquals(listOf(SetField.WEIGHT), impact.removedFields)
        assertEquals(2, impact.affectedSets)
        assertEquals(1, impact.deletedSets)
        assertEquals(1, impact.deletedComments)
    }

    @Test
    fun `weight and reps to distance and time removes both and deletes every set`() {
        val impact =
            TypeChangeRules.impact(
                ExerciseType.WEIGHT_AND_REPS,
                ExerciseType.DISTANCE_AND_TIME,
                listOf(heavy, bodyweight),
            )

        assertEquals(listOf(SetField.WEIGHT, SetField.REPS), impact.removedFields)
        assertEquals(TypeChangeImpact(ExerciseType.WEIGHT_AND_REPS, ExerciseType.DISTANCE_AND_TIME, 2, 2, 1), impact)
    }

    @Test
    fun `adding a field removes nothing`() {
        val impact = TypeChangeRules.impact(ExerciseType.WEIGHT, ExerciseType.WEIGHT_AND_REPS, listOf(heavy))

        assertEquals(emptyList<SetField>(), impact.removedFields)
        assertFalse(impact.needsConfirmation)
    }
}
