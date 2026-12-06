package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.CopyPick
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

/** Drop chains (EFF-01): reading, counting, ordering and every write that has to keep a chain whole. */
class DropChainsTest {
    private val day = LocalDate.of(2026, 12, 2)
    private val other = LocalDate.of(2026, 12, 4)

    private fun set(
        id: Long,
        order: Int,
        kg: Double = 100.0,
        reps: Int = 5,
        parent: Long? = null,
        planned: Boolean = false,
        exerciseId: Long = 1,
        date: LocalDate = day,
    ) = WorkoutSet(
        id = id,
        exerciseId = exerciseId,
        date = date,
        order = order,
        weightKg = kg,
        reps = reps,
        setType = if (parent != null) SetType.DROP else SetType.NORMAL,
        parentSetId = parent,
        isPlanned = planned,
    )

    /** Set 1 with drops 2 and 3, set 4 alone, set 5 with drop 6; stored in chain order. */
    private val dayOfChains =
        listOf(
            set(1, 1),
            set(2, 2, 70.0, parent = 1),
            set(3, 3, 50.0, parent = 1),
            set(4, 4),
            set(5, 5, 102.5),
            set(6, 6, 72.5, parent = 5),
        )

    @Test
    fun `a chain is one set, a drop whose set is missing counts as its own`() {
        assertEquals(listOf(1L, 4L, 5L), DropChains.heads(dayOfChains).map { it.id })
        assertEquals(3, DropChains.count(dayOfChains))
        assertEquals(
            listOf(listOf(1L, 2L, 3L), listOf(4L), listOf(5L, 6L)),
            DropChains.chains(dayOfChains).map { chain -> chain.sets.map { it.id } },
        )
        // Without set 1 its drops have no set: each counts, and still holds no best-of value.
        val orphans = dayOfChains.drop(1)
        assertEquals(4, DropChains.count(orphans))
        assertEquals(listOf(4L, 5L), DropChains.withoutDrops(orphans).map { it.id })
        // A drop of a drop is not chained to it.
        val dropOfDrop = listOf(set(1, 1), set(2, 2, parent = 1), set(3, 3, parent = 2))
        assertEquals(listOf(1L, 3L), DropChains.heads(dropOfDrop).map { it.id })
    }

    @Test
    fun `drops follow their set in the order they were added and carry its number`() {
        val shuffled =
            listOf(dayOfChains[5], dayOfChains[3], dayOfChains[2], dayOfChains[0], dayOfChains[4], dayOfChains[1])
        assertEquals(dayOfChains, DropChains.ordered(shuffled))
        // A drop stored out of place is still read after its set.
        val outOfPlace = listOf(set(1, 1), set(4, 2), set(2, 3, parent = 1))
        assertEquals(listOf(1L, 2L, 4L), DropChains.ordered(outOfPlace).map { it.id })
        assertEquals(
            listOf(1 to 1L, 1 to 2L, 1 to 3L, 2 to 4L, 3 to 5L, 3 to 6L),
            DropChains.numbered(dayOfChains).map { it.number to it.set.id },
        )
        assertEquals(listOf(false, true, true, false, false, true), DropChains.numbered(dayOfChains).map { it.isDrop })
        // A drop whose set is missing counts as a set of its own and is not shown as a drop.
        assertEquals(listOf(false), DropChains.numbered(listOf(set(2, 1, parent = 1))).map { it.isDrop })
    }

    @Test
    fun `a drop goes with its set when sets are ticked and never without it`() {
        assertEquals(setOf(1L, 2L, 3L), DropChains.followHeads(listOf(1L), dayOfChains))
        assertEquals(emptySet<Long>(), DropChains.followHeads(listOf(2L, 3L), dayOfChains))
        assertEquals(setOf(4L, 5L, 6L), DropChains.followHeads(listOf(4L, 5L, 99L), dayOfChains))
    }

    @Test
    fun `a new drop follows the selected set, or the set of a selected drop, or the day's last set`() {
        assertEquals(1L, DropChains.dropParentFor(dayOfChains[0], dayOfChains)?.id)
        assertEquals(1L, DropChains.dropParentFor(dayOfChains[2], dayOfChains)?.id)
        assertEquals(5L, DropChains.dropParentFor(null, dayOfChains)?.id)
        assertNull(DropChains.dropParentFor(null, emptyList()))
    }

    @Test
    fun `a new drop goes after its set's last drop and the later sets move up`() {
        val placement = DropChainWrites.dropPlacement(1, dayOfChains)!!
        assertEquals(4, placement.order)
        assertEquals(mapOf(4L to 5, 5L to 6, 6L to 7), placement.renumbered)
        assertEquals(DropPlacement(7, emptyMap()), DropChainWrites.dropPlacement(5, dayOfChains))
        assertNull(DropChainWrites.dropPlacement(2, dayOfChains))
        assertNull(DropChainWrites.dropPlacement(99, dayOfChains))
    }

    @Test
    fun `a reorder moves whole chains, whatever it asks for the drops`() {
        assertEquals(
            listOf(4L, 5L, 6L, 1L, 2L, 3L),
            DropChainWrites.reorder(listOf(2L, 4L, 6L, 5L, 1L, 3L), dayOfChains),
        )
        // Ids it does not know are ignored and sets it leaves out keep their place after the others.
        assertEquals(listOf(5L, 6L, 1L, 2L, 3L, 4L), DropChainWrites.reorder(listOf(5L, 99L), dayOfChains))
    }

    @Test
    fun `deleting a set deletes its drops, deleting a drop deletes only it`() {
        assertEquals(listOf(1L, 2L, 3L), DropChainWrites.deletion(1, dayOfChains))
        assertEquals(listOf(2L), DropChainWrites.deletion(2, dayOfChains))
        assertEquals(listOf(4L), DropChainWrites.deletion(4, dayOfChains))
        assertEquals(emptyList<Long>(), DropChainWrites.deletion(99, dayOfChains))
    }

    @Test
    fun `a batch names a drop's set by its place and is linked once it has ids`() {
        val batch =
            listOf(
                set(0, 1),
                set(0, 2, parent = DropChainWrites.batchRef(0)),
                set(0, 3),
                set(0, 4, parent = DropChainWrites.batchRef(2)),
                // An existing set as parent is kept as it is.
                set(0, 5, parent = 42),
            )
        assertEquals(-1L, DropChainWrites.batchRef(0))
        assertEquals(
            listOf(null, null, null, null, 42L),
            DropChainWrites.withoutBatchRefs(batch).map { it.parentSetId },
        )
        assertEquals(
            mapOf(11L to 10L, 13L to 12L),
            DropChainWrites.batchLinks(batch, listOf(10L, 11L, 12L, 13L, 14L)),
        )
        assertThrows(IllegalArgumentException::class.java) { DropChainWrites.batchLinks(batch, listOf(1L)) }
    }

    @Test
    fun `a copy takes a ticked set with its drops, keeps their plan, percentage and state, and links them`() {
        val plan = SetPlan(RepRange.of(8, 12), Effort.of(8))
        val source =
            listOf(
                set(1, 1).copy(plan = plan, effort = Effort.of(9)),
                set(2, 2, 70.0, parent = 1).copy(dropPercent = 70),
                set(3, 3, planned = true),
                set(4, 4, 70.0, parent = 3, planned = true).copy(dropPercent = 70),
            )
        val target = listOf(set(10, 1, date = other))
        // The drop 2 is not ticked and set 1 is changed: the drop still comes along, with its own values.
        val picks = listOf(CopyPick(1, SetValues(weightKg = 97.5, reps = 5)), CopyPick(3, SetValues.of(source[2])))

        val copies = WorkoutTransfer.copies(source, picks, target, other)

        assertEquals(listOf(97.5, 70.0, 100.0, 70.0), copies.map { it.weightKg })
        assertEquals(listOf(2, 3, 4, 5), copies.map { it.order })
        assertEquals(listOf(null, -1L, null, -3L), copies.map { it.parentSetId })
        assertEquals(listOf(SetType.NORMAL, SetType.DROP, SetType.NORMAL, SetType.DROP), copies.map { it.setType })
        assertEquals(listOf(false, false, true, true), copies.map { it.isPlanned })
        assertEquals(listOf(null, 70, null, 70), copies.map { it.dropPercent })
        assertEquals(plan, copies[0].plan)
        // The effort was felt on the original day: a copy has none.
        assertEquals(listOf(null, null, null, null), copies.map { it.effort })
    }

    @Test
    fun `a partial move takes a set's drops with it and keeps every state`() {
        val fromSets = dayOfChains.map { if (it.id >= 5) it.copy(isPlanned = true) else it }
        // Keep set 1 and drop 6: drop 6 still moves with its set 5; drops 2 and 3 stay with set 1.
        val plan =
            WorkoutMove.plan(day, other, fromSets, null, emptyList(), null, kept = setOf(1L, 6L))
        assertEquals(listOf(4L, 5L, 6L), plan.moved.setIds.sorted())
        assertEquals(listOf(1L, 2L, 3L), plan.kept)
        // Counted as sets are counted: set 4; the planned chain 5 and 6 moves too but counts nowhere.
        assertEquals(1, plan.moved.setCount)
        val writes = WorkoutMoveWrites.of(fromSets, setOf(1L, 6L), emptyList(), emptyList(), emptyList())
        assertEquals(setOf(4L, 5L, 6L), writes.moves.map { it.setId }.toSet())
    }

    @Test
    fun `a type change deletes a set with its drops and counts done chains once`() {
        // To a type without weight, a set of weight and reps keeps its reps; one with only a weight is deleted.
        val sets =
            listOf(
                set(1, 1, kg = 100.0, reps = 0),
                set(2, 2, kg = 70.0, reps = 5, parent = 1),
                set(3, 3, kg = 100.0, reps = 5),
                set(4, 4, kg = 70.0, reps = 0, parent = 3),
                set(5, 5, kg = 100.0, reps = 0, planned = true),
            )
        assertEquals(
            setOf(1L, 2L, 4L, 5L),
            TypeChangeRules.deletedIds(sets, ExerciseType.WEIGHT_AND_REPS, ExerciseType.REPS),
        )
        val impact = TypeChangeRules.impact(ExerciseType.WEIGHT_AND_REPS, ExerciseType.REPS, sets)
        // Done chains: 1 (deleted) and 3 (affected, its drop 4 deleted); the planned set 5 is not counted.
        assertEquals(1, impact.deletedSets)
        assertEquals(2, impact.affectedSets)
    }
}
