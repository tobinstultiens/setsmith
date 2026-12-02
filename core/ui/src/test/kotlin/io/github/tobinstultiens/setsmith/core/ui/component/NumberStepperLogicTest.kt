package io.github.tobinstultiens.setsmith.core.ui.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class NumberStepperLogicTest {
    private val english = Locale.US
    private val dutch = Locale.forLanguageTag("nl-NL")

    @Test
    fun `typed whole and decimal numbers are parsed`() {
        assertEquals(80.0, NumberStepperLogic.parse("80", english)!!, 0.0)
        assertEquals(82.5, NumberStepperLogic.parse("82.5", english)!!, 0.0)
        assertEquals(0.5, NumberStepperLogic.parse(".5", english)!!, 0.0)
    }

    @Test
    fun `empty or separator-only text is not a number`() {
        assertNull(NumberStepperLogic.parse("", english))
        assertNull(NumberStepperLogic.parse(".", english))
        assertNull(NumberStepperLogic.parse("abc", english))
    }

    @Test
    fun `typing a digit into a field showing zero replaces the zero`() {
        assertEquals("5", NumberStepperLogic.sanitize("05", english))
        assertEquals("0", NumberStepperLogic.sanitize("00", english))
        assertEquals("7.5", NumberStepperLogic.sanitize("007.5", english))
        assertEquals("0", NumberStepperLogic.sanitize("0", english))
        assertEquals("", NumberStepperLogic.sanitize("", english))
    }

    @Test
    fun `decimals starting with zero are kept`() {
        assertEquals("0.", NumberStepperLogic.sanitize("0.", english))
        assertEquals("0.5", NumberStepperLogic.sanitize("0.5", english))
        assertEquals("0.05", NumberStepperLogic.sanitize("0.05", english))
        assertEquals(".5", NumberStepperLogic.sanitize(".5", english))
        assertEquals(0.5, NumberStepperLogic.parse("0.5", english)!!, 0.0)
    }

    @Test
    fun `typing sanitizes the text to digits and one separator`() {
        assertEquals("12.5", NumberStepperLogic.sanitize("1a2.5", english))
        assertEquals("1.23", NumberStepperLogic.sanitize("1.2.3", english))
        assertEquals("5", NumberStepperLogic.sanitize("-5", english))
    }

    @Test
    fun `typing keeps at most two decimals`() {
        assertEquals("1.25", NumberStepperLogic.sanitize("1.2578", english))
    }

    @Test
    fun `decimal separator follows the locale`() {
        assertEquals("2,5", NumberStepperLogic.format(2.5, dutch))
        assertEquals("2.5", NumberStepperLogic.format(2.5, english))
        assertEquals(',', NumberStepperLogic.decimalSeparator(dutch))
    }

    @Test
    fun `typed text with either separator is shown with the locale separator and parsed`() {
        assertEquals("2,5", NumberStepperLogic.sanitize("2.5", dutch))
        assertEquals("2.5", NumberStepperLogic.sanitize("2,5", english))
        assertEquals(2.5, NumberStepperLogic.parse("2,5", dutch)!!, 0.0)
        assertEquals(2.5, NumberStepperLogic.parse("2.5", dutch)!!, 0.0)
    }

    @Test
    fun `whole numbers are formatted without a separator or trailing zeros`() {
        assertEquals("80", NumberStepperLogic.format(80.0, english))
        assertEquals("0", NumberStepperLogic.format(0.0, english))
        assertEquals("100", NumberStepperLogic.format(100.0, english))
        assertEquals("1.25", NumberStepperLogic.format(1.25, english))
    }

    @Test
    fun `stepping adds the increment`() {
        assertEquals(82.5, NumberStepperLogic.step(80.0, 2.5), 0.0)
        assertEquals(77.5, NumberStepperLogic.step(80.0, -2.5), 0.0)
    }

    @Test
    fun `stepping has no floating point drift`() {
        var value = 0.0
        repeat(10) { value = NumberStepperLogic.step(value, 0.1) }
        assertEquals(1.0, value, 0.0)
    }

    @Test
    fun `stepping never goes below zero`() {
        assertEquals(0.0, NumberStepperLogic.step(1.0, -2.5), 0.0)
        assertEquals(0.0, NumberStepperLogic.step(0.0, -1.0), 0.0)
    }
}
