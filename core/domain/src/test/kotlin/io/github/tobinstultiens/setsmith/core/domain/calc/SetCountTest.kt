package io.github.tobinstultiens.setsmith.core.domain.calc

import org.junit.Assert.assertEquals
import org.junit.Test

class SetCountTest {
    @Test
    fun `without mark sets complete the count is the total, whatever is ticked`() {
        assertEquals(SetCount.Total(0), SetCount.of(CompletionProgress(0, 0), markSetsComplete = false))
        assertEquals(SetCount.Total(1), SetCount.of(CompletionProgress(0, 1), markSetsComplete = false))
        assertEquals(SetCount.Total(3), SetCount.of(CompletionProgress(2, 3), markSetsComplete = false))
    }

    @Test
    fun `with mark sets complete the count is completed of total`() {
        val progress = CompletionProgress(2, 3)
        assertEquals(SetCount.CompletedOfTotal(progress), SetCount.of(progress, markSetsComplete = true))
        assertEquals(
            SetCount.CompletedOfTotal(CompletionProgress(0, 0)),
            SetCount.of(CompletionProgress(0, 0), markSetsComplete = true),
        )
    }
}
