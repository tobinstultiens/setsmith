package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** When a save or tick completes a round of a superset (TLS-01 with LOG-11), with even and uneven set counts. */
class SupersetRoundsTest {
    private val day = LocalDate.of(2026, 12, 3)
    private val curl = 1L
    private val pushdown = 2L
    private val raise = 3L
    private val arms = Superset(1, day, "Arms", 0, true, listOf(curl, pushdown), restAfterFullRound = true)
    private val trio = arms.copy(exerciseIds = listOf(curl, pushdown, raise))
    private var nextId = 1L

    private fun sets(
        exerciseId: Long,
        count: Int,
        ticked: Int = 0,
    ) = (1..count).map { WorkoutSet(id = nextId++, exerciseId = exerciseId, date = day, isCompleted = it <= ticked) }

    @Test
    fun `the round completes when every member has as many sets as the one just saved`() {
        val firstOfA = sets(curl, 1)
        assertFalse("B has no set yet", SupersetRounds.isRoundComplete(arms, firstOfA, curl, false))

        val firstOfEach = firstOfA + sets(pushdown, 1)
        assertTrue(SupersetRounds.isRoundComplete(arms, firstOfEach, pushdown, false))

        val secondOfA = firstOfEach + sets(curl, 1)
        assertFalse(SupersetRounds.isRoundComplete(arms, secondOfA, curl, false))
    }

    @Test
    fun `with uneven counts the round completes when the member with fewest sets catches up`() {
        // A has 3 sets, B 2: B's third completes the third round.
        val unevenBefore = sets(curl, 3) + sets(pushdown, 2)
        val thirdOfB = unevenBefore + sets(pushdown, 1)
        assertTrue(SupersetRounds.isRoundComplete(arms, thirdOfB, pushdown, false))

        // A's fourth set completes no round while B has 3.
        val fourthOfA = thirdOfB + sets(curl, 1)
        assertFalse(SupersetRounds.isRoundComplete(arms, fourthOfA, curl, false))

        // A member far behind: B's set while A has 5 and B now 1 completes the first round.
        val behind = sets(curl, 5) + sets(pushdown, 1)
        assertTrue(SupersetRounds.isRoundComplete(arms, behind, pushdown, false))
    }

    @Test
    fun `every member counts, not only the first and last`() {
        val twoOfThree = sets(curl, 1) + sets(raise, 1)
        assertFalse("pushdown has none", SupersetRounds.isRoundComplete(trio, twoOfThree, raise, false))
        assertTrue(SupersetRounds.isRoundComplete(trio, twoOfThree + sets(pushdown, 1), pushdown, false))
    }

    @Test
    fun `with Mark sets complete only ticked sets count`() {
        // Both have two sets, A both ticked, B one: A's second tick waits for B, ticking B's second completes round 2.
        val curls = sets(curl, 2, ticked = 2)
        val beforeTick = curls + sets(pushdown, 2, ticked = 1)
        assertFalse(SupersetRounds.isRoundComplete(arms, beforeTick, curl, true))
        val afterTick = curls + sets(pushdown, 2, ticked = 2)
        assertTrue(SupersetRounds.isRoundComplete(arms, afterTick, pushdown, true))

        val noneTicked = sets(curl, 2) + sets(pushdown, 2)
        assertFalse(SupersetRounds.isRoundComplete(arms, noneTicked, curl, true))
        assertEquals(0, SupersetRounds.doneSets(noneTicked, curl, true))
        assertEquals(2, SupersetRounds.doneSets(noneTicked, curl, false))
    }

    @Test
    fun `an exercise outside the superset completes no round of it`() {
        val all = sets(curl, 1) + sets(pushdown, 1) + sets(raise, 1)
        assertFalse(SupersetRounds.isRoundComplete(arms, all, raise, false))
    }

    @Test
    fun `sets of other exercises do not count`() {
        val withOthers = sets(curl, 2) + sets(pushdown, 1) + sets(raise, 4)
        assertFalse(SupersetRounds.isRoundComplete(arms, withOthers, curl, false))
    }
}
