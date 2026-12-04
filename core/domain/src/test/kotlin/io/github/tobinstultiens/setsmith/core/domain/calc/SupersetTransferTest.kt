package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SupersetTransferTest {
    private val source = LocalDate.of(2026, 11, 30)
    private val target = LocalDate.of(2026, 12, 2)

    private fun superset(
        id: Long,
        vararg members: Long,
        date: LocalDate = source,
        name: String = "Superset 1",
    ) = Superset(id, date, name, 1, true, members.toList())

    @Test
    fun `a superset whose members all arrive lands whole`() {
        val incoming = listOf(superset(1, 1, 2, 3))
        assertEquals(
            listOf(CarriedSuperset(incoming[0], listOf(1L, 2L, 3L))),
            SupersetTransfer.carried(incoming, setOf(1L, 2L, 3L), emptyList()),
        )
    }

    @Test
    fun `a copy keeps only the copied members, and only with two or more of them`() {
        val incoming = listOf(superset(1, 1, 2, 3), superset(2, 4, 5))
        assertEquals(
            listOf(CarriedSuperset(incoming[0], listOf(1L, 3L))),
            SupersetTransfer.carried(incoming, setOf(1L, 3L, 4L), emptyList()),
        )
    }

    @Test
    fun `a member already in a superset on the target day stays there`() {
        val incoming = listOf(superset(1, 1, 2, 3), superset(2, 4, 5))
        val onTarget = listOf(superset(9, 3, 4, date = target, name = "Other"))
        // 3 and 4 stay in "Other"; superset 1 lands with 1 and 2; superset 2 keeps only 5 and is not created.
        assertEquals(
            listOf(CarriedSuperset(incoming[0], listOf(1L, 2L))),
            SupersetTransfer.carried(incoming, setOf(1L, 2L, 3L, 4L, 5L), onTarget),
        )
    }

    @Test
    fun `an exercise in two incoming supersets is carried in the first only`() {
        // Not from one workout day, where an exercise is in one superset at most, but no caller can write it twice.
        val incoming = listOf(superset(1, 1, 2), superset(2, 1, 2), superset(3, 2, 3, 4))
        assertEquals(
            listOf(CarriedSuperset(incoming[0], listOf(1L, 2L)), CarriedSuperset(incoming[2], listOf(3L, 4L))),
            SupersetTransfer.carried(incoming, setOf(1L, 2L, 3L, 4L), emptyList()),
        )
    }

    @Test
    fun `a same name on the target day is allowed`() {
        val incoming = listOf(superset(1, 1, 2))
        val onTarget = listOf(superset(9, 3, 4, date = target))
        assertEquals(1, SupersetTransfer.carried(incoming, setOf(1L, 2L), onTarget).size)
    }

    @Test
    fun `any change to a superset is noticed by the changed-source guards`() {
        val seen = listOf(superset(1, 1, 2), superset(2, 3, 4))
        assertTrue(SupersetTransfer.isUnchanged(seen, seen.reversed()))
        assertFalse(SupersetTransfer.isUnchanged(seen, listOf(seen[0])))
        assertFalse(SupersetTransfer.isUnchanged(seen, listOf(seen[0].copy(name = "Arms"), seen[1])))
        assertFalse(SupersetTransfer.isUnchanged(seen, listOf(seen[0].copy(color = 2), seen[1])))
        assertFalse(SupersetTransfer.isUnchanged(seen, listOf(seen[0].copy(jumpBetweenExercises = false), seen[1])))
        assertFalse(SupersetTransfer.isUnchanged(seen, listOf(seen[0].copy(restAfterFullRound = true), seen[1])))
        assertFalse(SupersetTransfer.isUnchanged(seen, listOf(seen[0].copy(exerciseIds = listOf(2, 1)), seen[1])))
        assertFalse(SupersetTransfer.isUnchanged(seen, listOf(seen[0].copy(exerciseIds = listOf(1, 2, 5)), seen[1])))
        // Names that would run into the separators are still told apart.
        assertNotEquals(
            SupersetTransfer.fingerprint(listOf(superset(1, 1, 2, name = "a|b"))),
            SupersetTransfer.fingerprint(listOf(superset(1, 1, 2, name = "a"))),
        )
    }

    @Test
    fun `a move plan notices a changed superset on either day`() {
        val set = WorkoutSet(id = 1, exerciseId = 1, date = source, order = 1, weightKg = 50.0, reps = 5)
        val other = set.copy(id = 2, exerciseId = 2)
        val seen =
            WorkoutMove.plan(
                source,
                target,
                listOf(set, other),
                null,
                emptyList(),
                null,
                listOf(superset(1, 1, 2)),
            )
        val renamed =
            WorkoutMove.plan(
                source,
                target,
                listOf(set, other),
                null,
                emptyList(),
                null,
                listOf(superset(1, 1, 2, name = "Arms")),
            )
        val dissolved = WorkoutMove.plan(source, target, listOf(set, other), null, emptyList(), null)
        assertNotEquals(seen, renamed)
        assertNotEquals(seen, dissolved)
        val targetChanged =
            WorkoutMove.plan(
                source,
                target,
                listOf(set, other),
                null,
                emptyList(),
                null,
                listOf(superset(1, 1, 2)),
                listOf(superset(5, 7, 8, date = target)),
            )
        assertNotEquals(seen, targetChanged)
    }
}
