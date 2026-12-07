package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice.BARBELL
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice.BODYWEIGHT
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice.CABLE
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice.DUMBBELL
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice.KETTLEBELL
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice.MACHINE
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice.OTHER
import io.github.tobinstultiens.setsmith.core.domain.fixture.StarterLibrary
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EquipmentFilterTest {
    private val curl = exercise(1, "Dumbbell Curl", 1, Equipment.DUMBBELL)
    private val farmersWalk = exercise(2, "Farmer's Walk", 2, Equipment.DUMBBELL, Equipment.KETTLEBELL)
    private val swing = exercise(3, "Kettlebell Swing", 2, Equipment.KETTLEBELL)
    private val squat = exercise(4, "Barbell Squat", 3, Equipment.BARBELL)
    private val sledPush = exercise(5, "Sled Push", 3)
    private val pulldown = exercise(6, "Lat Pulldown", 1, Equipment.CABLE, Equipment.MACHINE)
    private val all = listOf(curl, farmersWalk, swing, squat, sledPush, pulldown)

    private fun exercise(
        id: Long,
        name: String,
        categoryId: Long,
        vararg equipment: Equipment,
    ) = Exercise(id, name, categoryId, ExerciseType.WEIGHT_AND_REPS, equipment = equipment.toSet())

    private fun names(filter: EquipmentFilter) = filter.apply(all).map { it.name }

    @Test
    fun `with nothing chosen every exercise is listed, in its order`() {
        assertTrue(EquipmentFilter.ALL.isAll)
        assertEquals(all, EquipmentFilter.ALL.apply(all))
    }

    @Test
    fun `an exercise is listed when it has any of the chosen equipment`() {
        val filter = EquipmentFilter(setOf(BARBELL, CABLE))

        assertFalse(filter.isAll)
        assertEquals(listOf("Barbell Squat", "Lat Pulldown"), names(filter))
    }

    @Test
    fun `an exercise with two kinds is listed under either, and once under both`() {
        assertEquals(listOf("Dumbbell Curl", "Farmer's Walk"), names(EquipmentFilter(setOf(DUMBBELL))))
        assertEquals(listOf("Farmer's Walk", "Kettlebell Swing"), names(EquipmentFilter(setOf(KETTLEBELL))))
        assertEquals(
            listOf("Dumbbell Curl", "Farmer's Walk", "Kettlebell Swing"),
            names(EquipmentFilter(setOf(DUMBBELL, KETTLEBELL))),
        )
    }

    @Test
    fun `Other stands for the exercises without equipment`() {
        assertEquals(listOf("Sled Push"), names(EquipmentFilter(setOf(OTHER))))
        assertEquals(listOf("Barbell Squat", "Sled Push"), names(EquipmentFilter(setOf(OTHER, BARBELL))))
        assertTrue(OTHER.matches(sledPush))
        assertFalse(OTHER.matches(curl))
    }

    @Test
    fun `a tap chooses a chip, a second tap drops it, and dropping the last one is All again`() {
        val dumbbell = EquipmentFilter.ALL.toggled(DUMBBELL)
        assertEquals(setOf(DUMBBELL), dumbbell.chosen)

        val both = dumbbell.toggled(KETTLEBELL)
        assertEquals(setOf(DUMBBELL, KETTLEBELL), both.chosen)

        assertEquals(EquipmentFilter(setOf(KETTLEBELL)), both.toggled(DUMBBELL))
        assertEquals(EquipmentFilter.ALL, both.toggled(DUMBBELL).toggled(KETTLEBELL))
    }

    @Test
    fun `each chip counts the exercises with its equipment whatever is chosen, an exercise with two kinds under both`() {
        val counts = EquipmentCounts.of(all)

        assertEquals(6, counts.all)
        assertEquals(2, counts[DUMBBELL])
        assertEquals(1, counts[BARBELL])
        assertEquals(1, counts[MACHINE])
        assertEquals(1, counts[CABLE])
        assertEquals(0, counts[BODYWEIGHT])
        assertEquals(2, counts[KETTLEBELL])
        assertEquals(1, counts[OTHER])
        // Farmer's Walk and Lat Pulldown each count twice.
        assertEquals(8, EquipmentChoice.entries.sumOf { counts[it] })
    }

    @Test
    fun `counting an empty list gives zero everywhere`() {
        val counts = EquipmentCounts.of(emptyList())

        assertEquals(0, counts.all)
        EquipmentChoice.entries.forEach { assertEquals(0, counts[it]) }
    }

    @Test
    fun `the chips count only what matches the search text`() {
        val counts = EquipmentCounts.of(ExerciseSearch.filter(all, "bell"))

        // "Dumbbell Curl", "Kettlebell Swing", "Barbell Squat"
        assertEquals(3, counts.all)
        assertEquals(1, counts[DUMBBELL])
        assertEquals(1, counts[KETTLEBELL])
        assertEquals(1, counts[BARBELL])
        assertEquals(0, counts[CABLE])
        assertEquals(0, counts[OTHER])
    }

    @Test
    fun `each category counts its exercises that match the chosen chips, and one without a match is left out`() {
        assertEquals(mapOf(1L to 2, 2L to 2, 3L to 2), EquipmentFilter.ALL.countsByCategory(all))
        assertEquals(mapOf(1L to 1, 2L to 2), EquipmentFilter(setOf(DUMBBELL, KETTLEBELL)).countsByCategory(all))
        assertEquals(mapOf(3L to 1), EquipmentFilter(setOf(OTHER)).countsByCategory(all))
    }

    @Test
    fun `in the built-in library Farmer's Walk is listed once under dumbbell and kettlebell, and the numbers add up`() {
        val library = StarterLibrary.exercises()
        val dumbbell = EquipmentFilter(setOf(DUMBBELL)).apply(library)
        val kettlebell = EquipmentFilter(setOf(KETTLEBELL)).apply(library)
        val both = EquipmentFilter(setOf(DUMBBELL, KETTLEBELL)).apply(library)
        val counts = EquipmentCounts.of(library)

        assertEquals(1, both.count { it.name == "Farmer's Walk" })
        assertEquals(counts[DUMBBELL], dumbbell.size)
        assertEquals(counts[KETTLEBELL], kettlebell.size)
        // Both together is each alone less those with both kinds.
        val withBoth = dumbbell.count { it in kettlebell }
        assertTrue("some library exercise has both", withBoth > 0)
        assertEquals(dumbbell.size + kettlebell.size - withBoth, both.size)
        assertEquals(both.size, EquipmentFilter(setOf(DUMBBELL, KETTLEBELL)).countsByCategory(library).values.sum())
        assertEquals(library.size, counts.all)
    }
}
