package io.github.tobinstultiens.setsmith.shared

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.Duration
import java.util.Locale

/** A finished workout's length in hours and minutes in words (UI-02), and the ticking form of a running timer. */
@RunWith(RobolectricTestRunner::class)
class DurationInWordsTest {
    private val resources = RuntimeEnvironment.getApplication().resources

    private fun words(seconds: Long) = formatDurationInWords(Duration.ofSeconds(seconds), resources)

    @Test
    fun `under an hour it is minutes alone`() {
        assertEquals("0 min", words(0))
        assertEquals("0 min", words(59))
        assertEquals("1 min", words(60))
        assertEquals("52 min", words(52 * 60))
        assertEquals("59 min", words(59 * 60 + 59))
    }

    @Test
    fun `from an hour on it is hours and two digit minutes`() {
        assertEquals("1 h 00 min", words(3600))
        assertEquals("1 h 05 min", words(3600 + 5 * 60))
        assertEquals("1 h 59 min", words(3600 + 59 * 60 + 59))
        assertEquals("10 h 07 min", words(10 * 3600 + 7 * 60))
        assertEquals("25 h 30 min", words(25 * 3600 + 30 * 60))
    }

    @Test
    fun `seconds are dropped, not rounded up`() {
        assertEquals("52 min", words(52 * 60 + 59))
        assertEquals("1 h 00 min", words(3600 + 59))
    }

    @Test
    fun `a negative duration counts as zero`() {
        assertEquals("0 min", words(-30))
    }

    @Test
    fun `a running timer keeps its ticking form`() {
        assertEquals("0:52:07", formatTimerDuration(Duration.ofSeconds(52 * 60 + 7), Locale.US))
        assertEquals("1:05:00", formatTimerDuration(Duration.ofSeconds(3900), Locale.US))
    }
}
