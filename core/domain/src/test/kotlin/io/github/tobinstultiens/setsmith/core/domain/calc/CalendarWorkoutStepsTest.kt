package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** The nearest workout day, against the fixture dataset (workouts from 3 August to 30 November 2026). */
class CalendarWorkoutStepsTest {
    private val categories = listOf(Category(1, "Strength", 1), Category(2, "Cardio", 2))
    private val days =
        WorkoutDays.build(FixtureDataset.sets, FixtureDataset.exercises.associateBy { it.id }, categories)

    private fun date(
        month: Int,
        day: Int,
    ) = LocalDate.of(2026, month, day)

    private fun step(
        from: LocalDate,
        direction: DayDirection,
        filter: CalendarFilter = CalendarFilter(),
        from2: Collection<WorkoutDay> = days,
    ) = CalendarWorkoutSteps.nearest(from2, filter, from, direction) { UnitSystem.METRIC }

    @Test
    fun `without a filter it is the nearest day with any set`() {
        // Nothing was logged from 14 to 16 August or from 25 to 28 August.
        assertEquals(date(8, 17), step(date(8, 13), DayDirection.FORWARD))
        assertEquals(date(8, 13), step(date(8, 17), DayDirection.BACKWARD))
        assertEquals(date(8, 29), step(date(8, 24), DayDirection.FORWARD))
        assertEquals(date(8, 24), step(date(8, 29), DayDirection.BACKWARD))
    }

    @Test
    fun `it starts from a day that has no workout`() {
        assertEquals(date(8, 17), step(date(8, 15), DayDirection.FORWARD))
        assertEquals(date(8, 13), step(date(8, 15), DayDirection.BACKWARD))
    }

    @Test
    fun `the day itself is never the answer`() {
        assertEquals(date(8, 4), step(date(8, 3), DayDirection.FORWARD))
        assertEquals(date(8, 3), step(date(8, 4), DayDirection.BACKWARD))
    }

    @Test
    fun `at the ends there is none`() {
        assertNull(step(date(8, 3), DayDirection.BACKWARD))
        assertNull(step(date(11, 30), DayDirection.FORWARD))
        assertNull(step(date(1, 1), DayDirection.BACKWARD))
        assertNull(step(date(12, 31), DayDirection.FORWARD))
        assertEquals(date(8, 3), step(date(1, 1), DayDirection.FORWARD))
        assertEquals(date(11, 30), step(date(12, 31), DayDirection.BACKWARD))
    }

    @Test
    fun `no workouts at all has no target`() {
        assertNull(step(date(10, 1), DayDirection.FORWARD, from2 = emptyList()))
        assertNull(step(date(10, 1), DayDirection.BACKWARD, from2 = emptyList()))
    }

    @Test
    fun `an exercise filter skips the days without that exercise`() {
        val bench = CalendarFilter(exerciseId = FixtureDataset.benchPress.id)

        assertEquals(date(10, 5), step(date(9, 21), DayDirection.FORWARD, bench))
        assertEquals(date(9, 14), step(date(9, 21), DayDirection.BACKWARD, bench))
        // From a day that has no bench press at all.
        assertEquals(date(8, 10), step(date(8, 9), DayDirection.FORWARD, bench))
        assertEquals(date(8, 3), step(date(8, 9), DayDirection.BACKWARD, bench))
    }

    @Test
    fun `a filter finds a day far away and none beyond the last one that matches`() {
        val bench = CalendarFilter(exerciseId = FixtureDataset.benchPress.id)

        assertNull(step(date(8, 3), DayDirection.BACKWARD, bench))
        assertNull(step(date(11, 30), DayDirection.FORWARD, bench))
        // The squat was last trained on 13 October.
        val squat = CalendarFilter(exerciseId = FixtureDataset.squat.id)
        assertEquals(date(10, 13), step(date(11, 30), DayDirection.BACKWARD, squat))
        assertNull(step(date(10, 13), DayDirection.FORWARD, squat))
    }

    @Test
    fun `the weight and reps criteria apply to the day's sets`() {
        // Squat sets with at least 6 reps: 10 reps on 09-01 and 6 reps on 10-13.
        val squat = CalendarFilter(exerciseId = FixtureDataset.squat.id, minReps = 6)

        assertEquals(date(10, 13), step(date(10, 6), DayDirection.FORWARD, squat))
        assertEquals(date(9, 1), step(date(10, 6), DayDirection.BACKWARD, squat))
        assertNull(step(date(9, 1), DayDirection.BACKWARD, squat))
    }

    @Test
    fun `a category filter keeps the days that trained the category`() {
        val cardio = CalendarFilter(categoryIds = setOf(2))

        // Broad jumps on 09-05, jumping jacks on 09-06, a swim on 09-09.
        assertEquals(date(9, 9), step(date(9, 6), DayDirection.FORWARD, cardio))
        assertEquals(date(9, 5), step(date(9, 6), DayDirection.BACKWARD, cardio))
    }

    @Test
    fun `category and exercise filters combine`() {
        val run = CalendarFilter(categoryIds = setOf(2), exerciseId = FixtureDataset.run.id)

        // The run was logged on 08-31, 09-02 and 09-04, and on the 29th and 30th of August.
        assertEquals(date(9, 4), step(date(9, 2), DayDirection.FORWARD, run))
        assertEquals(date(8, 31), step(date(9, 2), DayDirection.BACKWARD, run))
        // The days of the categories that never trained the run are skipped.
        assertEquals(date(11, 4), step(date(10, 7), DayDirection.FORWARD, run))
    }

    @Test
    fun `a filter nothing passes has no target in either direction`() {
        val none = CalendarFilter(exerciseId = FixtureDataset.benchPress.id, minWeightKg = 500.0)

        assertNull(step(date(9, 21), DayDirection.FORWARD, none))
        assertNull(step(date(9, 21), DayDirection.BACKWARD, none))
    }
}
