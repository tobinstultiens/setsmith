package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DropStepEditingTest {
    private val default = listOf(70, 50, 30)

    @Test
    fun `a step moves by 5 between its neighbours`() {
        assertEquals(listOf(75, 50, 30), DropStepEditing.stepped(default, 0, 1))
        assertEquals(listOf(70, 55, 30), DropStepEditing.stepped(default, 1, 1))
        assertEquals(listOf(70, 50, 25), DropStepEditing.stepped(default, 2, -1))
    }

    @Test
    fun `a step never reaches its neighbour or leaves 5 to 95`() {
        assertNull(DropStepEditing.stepped(listOf(70, 65), 1, 1))
        assertNull(DropStepEditing.stepped(listOf(70, 65), 0, -1))
        assertNull(DropStepEditing.stepped(listOf(95, 50), 0, 1))
        assertNull(DropStepEditing.stepped(listOf(50, 5), 1, -1))
        assertEquals(listOf(95), DropStepEditing.stepped(listOf(90), 0, 1))
        assertEquals(listOf(5), DropStepEditing.stepped(listOf(10), 0, -1))
        assertNull(DropStepEditing.stepped(default, 3, 1))
    }

    @Test
    fun `adding takes the largest free step below the smallest`() {
        assertEquals(listOf(70, 50, 30, 25), DropStepEditing.added(default))
        assertEquals(listOf(70, 50, 30, 25, 20), DropStepEditing.added(listOf(70, 50, 30, 25)))
        // The smallest is 5 already: the largest free step between the others.
        assertEquals(listOf(95, 90, 10, 5), DropStepEditing.added(listOf(95, 10, 5)))
    }

    @Test
    fun `no sixth step`() {
        assertNull(DropStepEditing.added(listOf(90, 70, 50, 30, 10)))
    }

    @Test
    fun `removing keeps at least one step`() {
        assertEquals(listOf(70, 30), DropStepEditing.removed(default, 1))
        assertNull(DropStepEditing.removed(listOf(50), 0))
        assertNull(DropStepEditing.removed(default, 3))
    }

    @Test
    fun `every result is a list the settings accept`() {
        var steps = listOf(95)
        repeat(4) { steps = DropStepEditing.added(steps)!! }
        assertNotNull(DropSteps.of(steps))
        assertEquals(steps, DropSteps.of(steps)!!.percents)
        for (index in steps.indices) {
            for (by in listOf(-1, 1)) {
                DropStepEditing.stepped(steps, index, by)?.let { assertEquals(it, DropSteps.of(it)?.percents) }
            }
            DropStepEditing.removed(steps, index)?.let { assertEquals(it, DropSteps.of(it)?.percents) }
        }
    }
}
