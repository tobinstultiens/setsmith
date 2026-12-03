package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The smaller rules of an exercise's permanent extras (EXR-03): rest time, favourites, the notes highlight. */
class ExerciseExtrasRulesTest {
    private fun exercise(
        id: Long,
        name: String,
        isFavourite: Boolean = false,
    ) = Exercise(id = id, name = name, categoryId = 1, type = ExerciseType.REPS, isFavourite = isFavourite)

    @Test
    fun `a rest time up to 30 minutes is accepted and zero means the app's default`() {
        assertEquals(1800L, RestTime.MAX_SECONDS)
        assertEquals(null, RestTime.error(0))
        assertEquals(null, RestTime.error(90))
        assertEquals(null, RestTime.error(1800))
        assertEquals(RestTimeError.TOO_LONG, RestTime.error(1801))
        assertEquals(null, RestTime.toStored(0))
        assertEquals(90L, RestTime.toStored(90))
    }

    @Test
    fun `favourites are listed by name ignoring case`() {
        val all =
            listOf(
                exercise(1, "squat", isFavourite = true),
                exercise(2, "Bench Press"),
                exercise(3, "Arnold Press", isFavourite = true),
                exercise(4, "Deadlift", isFavourite = true),
            )

        assertEquals(listOf(3L, 4L, 1L), ExerciseFavourites.favourites(all).map { it.id })
        assertEquals(emptyList<Exercise>(), ExerciseFavourites.favourites(listOf(exercise(5, "Row"))))
    }

    @Test
    fun `favourites come first and both groups keep their order`() {
        val results =
            listOf(
                exercise(1, "Arnold Press"),
                exercise(2, "Bench Press", isFavourite = true),
                exercise(3, "Leg Press"),
                exercise(4, "Overhead Press", isFavourite = true),
            )

        assertEquals(listOf(2L, 4L, 1L, 3L), ExerciseFavourites.favouritesFirst(results).map { it.id })
    }

    @Test
    fun `the notes action is highlighted for notes or a link`() {
        val plain = exercise(1, "Row")
        assertFalse(plain.hasNotesOrLink)
        assertTrue(plain.copy(notes = "Elbows in").hasNotesOrLink)
        assertTrue(plain.copy(link = "https://example.com").hasNotesOrLink)
    }
}
