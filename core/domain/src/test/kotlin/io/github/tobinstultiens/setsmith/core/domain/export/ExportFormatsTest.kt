package io.github.tobinstultiens.setsmith.core.domain.export

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

class ExportFormatsTest {
    private val savedLocale = Locale.getDefault()

    @After
    fun restoreLocale() = Locale.setDefault(savedLocale)

    @Test
    fun `numbers have no trailing zeros and a decimal point`() {
        assertEquals("81.5", ExportFormats.number(81.5, 2))
        assertEquals("80", ExportFormats.number(80.0, 2))
        assertEquals("0", ExportFormats.number(0.0, 2))
        assertEquals("0", ExportFormats.number(-0.001, 2))
        assertEquals("1234567.89", ExportFormats.number(1234567.891, 2))
        assertEquals("0.13", ExportFormats.number(0.125, 2))
    }

    @Test
    fun `time of a set is h mm ss and hours pass 24`() {
        assertEquals("0:00:00", ExportFormats.duration(0))
        assertEquals("0:00:59", ExportFormats.duration(59))
        assertEquals("1:02:05", ExportFormats.duration(3725))
        assertEquals("26:05:09", ExportFormats.duration(26 * 3600L + 5 * 60 + 9))
        assertEquals("999:59:59", ExportFormats.duration(999 * 3600L + 3599))
    }

    @Test
    fun `time of a body entry is HH mm`() {
        assertEquals("07:05", ExportFormats.clock(LocalTime.of(7, 5)))
        assertEquals("00:00", ExportFormats.clock(LocalTime.MIDNIGHT))
        assertEquals("23:59", ExportFormats.clock(LocalTime.of(23, 59, 59)))
    }

    @Test
    fun `dates are ISO`() {
        assertEquals("2026-12-02", ExportFormats.date(LocalDate.of(2026, 12, 2)))
    }

    @Test
    fun `set type is its name as text`() {
        assertEquals(
            "Normal",
            ExportFormats.setType(io.github.tobinstultiens.setsmith.core.domain.model.SetType.NORMAL),
        )
    }

    @Test
    fun `a decimal comma locale with non-Latin digits changes nothing in the file`() {
        val locales =
            listOf(
                Locale.GERMANY,
                Locale.forLanguageTag("ar-EG-u-nu-arab"),
                Locale.forLanguageTag("fa-IR"),
                Locale.forLanguageTag("hi-IN-u-nu-deva"),
            )
        val exercise = Exercise(id = 1, name = "Run", categoryId = 1, type = ExerciseType.WEIGHT_AND_DISTANCE)
        val set =
            WorkoutSet(
                exerciseId = 1,
                date = LocalDate.of(2026, 12, 2),
                weightKg = 81.5,
                distanceMetres = 5250.0,
                distanceUnit = DistanceUnit.KILOMETRES,
            )
        val expected = listOf("2026-12-02", "Run", "Cat", "81.5", "kg", "", "5.25", "km", "", "Normal", "", "", "")
        locales.forEach { locale ->
            Locale.setDefault(locale)
            // The precondition: this locale really would write these numbers differently.
            assertNotEquals("1.5", NumberFormat.getInstance().format(1.5))
            assertEquals(expected, WorkoutLayout.row(set, exercise, "Cat", UnitSystem.METRIC))
            assertEquals("07:05", ExportFormats.clock(LocalTime.of(7, 5)))
            assertEquals("1:02:05", ExportFormats.duration(3725))
            assertEquals("2026-12-02", ExportFormats.date(LocalDate.of(2026, 12, 2)))
            assertEquals("12345.5", ExportFormats.number(12345.5, 2))
        }
    }
}
