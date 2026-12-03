package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.CopyPick
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** What a copy carries and where copied and moved sets land in the target day (LOG-08). */
class WorkoutTransferTest {
    private val source = LocalDate.of(2026, 11, 30)
    private val target = LocalDate.of(2026, 12, 2)

    private fun set(
        id: Long,
        exerciseId: Long,
        order: Int,
        position: Int,
        date: LocalDate = source,
        weightKg: Double = 80.0,
    ) = WorkoutSet(
        id = id,
        exerciseId = exerciseId,
        date = date,
        order = order,
        weightKg = weightKg,
        reps = 5,
        exercisePosition = position,
    )

    @Test
    fun `a copy is a new set with the source's values and set type, not completed, without comment, mark or link`() {
        val original =
            WorkoutSet(
                id = 7,
                exerciseId = 3,
                date = source,
                order = 2,
                weightKg = 102.0583,
                reps = 6,
                distanceMetres = 1609.344,
                durationSeconds = 754,
                distanceUnit = DistanceUnit.MILES,
                comment = "Belt on",
                isCompleted = true,
                isPersonalRecord = true,
                parentSetId = 6,
                exercisePosition = 4,
            )

        val copy =
            WorkoutTransfer.copies(
                listOf(original),
                WorkoutTransfer.wholeDay(listOf(original)),
                emptyList(),
                target,
            )

        assertEquals(
            listOf(
                WorkoutSet(
                    id = 0,
                    exerciseId = 3,
                    date = target,
                    order = 1,
                    weightKg = 102.0583,
                    reps = 6,
                    distanceMetres = 1609.344,
                    durationSeconds = 754,
                    distanceUnit = DistanceUnit.MILES,
                    comment = "",
                    isCompleted = false,
                    isPersonalRecord = false,
                    setType = original.setType,
                    parentSetId = null,
                    exercisePosition = 0,
                ),
            ),
            copy,
        )
        // Bit for bit, not just equal within a tolerance.
        assertEquals(original.weightKg.toRawBits(), copy.single().weightKg.toRawBits())
        assertEquals(original.distanceMetres.toRawBits(), copy.single().distanceMetres.toRawBits())
    }

    @Test
    fun `a pick carries the values it was given, only picked sets are copied, and unknown picks are ignored`() {
        val day = listOf(set(1, 3, 1, 0), set(2, 3, 2, 0), set(3, 4, 1, 1))
        val picks = listOf(CopyPick(2, SetValues(weightKg = 90.0, reps = 3)), CopyPick(99, SetValues(reps = 1)))

        val copies = WorkoutTransfer.copies(day, picks, emptyList(), target)

        assertEquals(1, copies.size)
        assertEquals(90.0, copies.single().weightKg, 0.0)
        assertEquals(3, copies.single().reps)
        assertEquals(1, copies.single().order)
    }

    @Test
    fun `new exercises go after the target's exercises in their source order, numbered from 1`() {
        // Source order: exercise 4 (position 0), then 3 (position 1); stored out of order on purpose.
        val day = listOf(set(1, 3, 1, 1), set(2, 4, 1, 0), set(3, 3, 2, 1), set(4, 4, 2, 0))
        val targetDay = listOf(set(10, 8, 1, 0, target), set(11, 9, 1, 2, target))

        val copies = WorkoutTransfer.copies(day, WorkoutTransfer.wholeDay(day), targetDay, target)

        assertEquals(listOf(4L, 4L, 3L, 3L), copies.map { it.exerciseId })
        assertEquals(listOf(1, 2, 1, 2), copies.map { it.order })
        assertEquals("after the highest position 2", listOf(3, 3, 4, 4), copies.map { it.exercisePosition })
    }

    @Test
    fun `an exercise already on the target day keeps its place and its copies follow its own sets`() {
        val day = listOf(set(1, 3, 1, 0), set(2, 3, 2, 0))
        val targetDay = listOf(set(10, 5, 1, 0, target), set(11, 3, 1, 1, target), set(12, 3, 4, 1, target))

        val copies = WorkoutTransfer.copies(day, WorkoutTransfer.wholeDay(day), targetDay, target)

        assertEquals(listOf(5, 6), copies.map { it.order })
        assertEquals(listOf(1, 1), copies.map { it.exercisePosition })
    }

    @Test
    fun `several exercises present and several new land by the same rule`() {
        // Source: 3 (pos 0), 4 (pos 1), 5 (pos 2), 6 (pos 3). Target has 5 at 0 and 3 at 1.
        val day =
            listOf(
                set(1, 3, 1, 0),
                set(2, 4, 1, 1),
                set(3, 5, 1, 2),
                set(4, 5, 2, 2),
                set(5, 6, 1, 3),
                set(6, 3, 2, 0),
            )
        val targetDay = listOf(set(10, 5, 1, 0, target), set(11, 3, 1, 1, target), set(12, 3, 2, 1, target))

        val copies = WorkoutTransfer.copies(day, WorkoutTransfer.wholeDay(day), targetDay, target)

        assertEquals(listOf(3L, 3L, 4L, 5L, 5L, 6L), copies.map { it.exerciseId })
        assertEquals(listOf(3, 4, 1, 2, 3, 1), copies.map { it.order })
        assertEquals(listOf(1, 1, 2, 0, 0, 3), copies.map { it.exercisePosition })
        // Read back in workout order, the target day is: its own 5 and 3 first, then the new 4 and 6.
        val stored = copies.mapIndexed { index, copy -> copy.copy(id = 100L + index) }
        assertEquals(listOf(5L, 3L, 4L, 6L), WorkoutOrder.exerciseIds(targetDay + stored))
    }

    @Test
    fun `copies follow the source day's order, not the order the picks were given in`() {
        val day = listOf(set(1, 3, 2, 1), set(2, 3, 1, 1), set(3, 4, 1, 0))
        val picks = listOf(1L, 2L, 3L).map { CopyPick(it, SetValues(weightKg = it.toDouble(), reps = 1)) }

        val copies = WorkoutTransfer.copies(day, picks.reversed(), emptyList(), target)

        assertEquals(listOf(3.0, 2.0, 1.0), copies.map { it.weightKg })
    }

    @Test
    fun `the previous workout is the latest day with sets strictly before the date`() {
        val dates = listOf(LocalDate.of(2026, 11, 20), source, target, LocalDate.of(2026, 12, 5))

        assertEquals(source, WorkoutTransfer.previousWorkoutDate(dates, target))
        assertEquals(target, WorkoutTransfer.previousWorkoutDate(dates, LocalDate.of(2026, 12, 4)))
        assertEquals(LocalDate.of(2026, 12, 5), WorkoutTransfer.previousWorkoutDate(dates, LocalDate.of(2027, 1, 1)))
        assertNull(WorkoutTransfer.previousWorkoutDate(dates, LocalDate.of(2026, 11, 20)))
        assertNull(WorkoutTransfer.previousWorkoutDate(emptyList(), target))
    }

    @Test
    fun `the source counts as unchanged unless a set was added, deleted, reordered or changed in a copied value`() {
        val day = listOf(set(1, 3, 1, 0), set(2, 3, 2, 0))

        assertTrue(WorkoutTransfer.sourceIsUnchanged(day, day.reversed()))
        assertTrue(
            "ticks, comments and marks are not copied",
            WorkoutTransfer.sourceIsUnchanged(
                day,
                day.map { it.copy(isCompleted = true, comment = "x", isPersonalRecord = true) },
            ),
        )
        assertFalse(WorkoutTransfer.sourceIsUnchanged(day, day + set(3, 3, 3, 0)))
        assertFalse(WorkoutTransfer.sourceIsUnchanged(day, day.take(1)))
        assertFalse(WorkoutTransfer.sourceIsUnchanged(day, listOf(day[0].copy(order = 3), day[1])))
        assertFalse(WorkoutTransfer.sourceIsUnchanged(day, listOf(day[0], day[1].copy(weightKg = 82.5))))
    }

    @Test
    fun `landings of an empty incoming list are empty`() {
        assertEquals(emptyList<SetLanding>(), WorkoutTransfer.landings(emptyList(), listOf(set(1, 3, 1, 0))))
    }
}
