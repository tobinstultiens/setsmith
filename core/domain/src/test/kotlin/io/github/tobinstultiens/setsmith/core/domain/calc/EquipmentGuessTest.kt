package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment.BARBELL
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment.CABLE
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment.DUMBBELL
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment.KETTLEBELL
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment.MACHINE
import org.junit.Assert.assertEquals
import org.junit.Test

class EquipmentGuessTest {
    @Test
    fun `each word gives its kind`() {
        val expected =
            mapOf(
                "Dumbbell Hold" to setOf(DUMBBELL),
                "Barbell Hold" to setOf(BARBELL),
                "EZ-Bar Hold" to setOf(BARBELL),
                "EZ Bar Hold" to setOf(BARBELL),
                "Kettlebell Halo" to setOf(KETTLEBELL),
                "Cable Hold" to setOf(CABLE),
                "Machine Hold" to setOf(MACHINE),
                "Smith Hold" to setOf(MACHINE),
            )
        expected.forEach { (name, equipment) -> assertEquals(name, equipment, EquipmentGuess.fromName(name)) }
    }

    @Test
    fun `any letter case, anywhere in the name, between any separators`() {
        assertEquals(setOf(DUMBBELL), EquipmentGuess.fromName("DUMBBELL"))
        assertEquals(setOf(DUMBBELL), EquipmentGuess.fromName("single-arm dUmBbElL row"))
        assertEquals(setOf(CABLE), EquipmentGuess.fromName("Woodchop (cable)"))
        assertEquals(setOf(KETTLEBELL), EquipmentGuess.fromName("Turkish get-up, kettlebell"))
        assertEquals(setOf(BARBELL), EquipmentGuess.fromName("Curl/ez-bar"))
        assertEquals(setOf(BARBELL), EquipmentGuess.fromName("  ez bar  "))
    }

    @Test
    fun `several words give several, in the order of the kinds`() {
        val machineSmith = EquipmentGuess.fromName("My Machine Smith Thing")
        assertEquals(setOf(MACHINE), machineSmith)
        val several = EquipmentGuess.fromName("Kettlebell or Dumbbell Cable Barbell Machine")
        assertEquals(listOf(DUMBBELL, BARBELL, MACHINE, CABLE, KETTLEBELL), several.toList())
        assertEquals(setOf(BARBELL), EquipmentGuess.fromName("Barbell EZ-Bar Curl"))
    }

    @Test
    fun `only whole words count`() {
        listOf(
            "Dumbbells Press",
            "Cables",
            "Machined Row",
            "Smithy Press",
            "Barbells",
            "Kettlebells",
            "Dumbbell2 Press",
            "XCable",
            "EZBar Curl",
            "EZ-Barbell",
            "ez  bar",
            "lazy bar",
        ).forEach { name ->
            val expected = if (name == "EZ-Barbell") setOf(BARBELL) else emptySet()
            assertEquals(name, expected, EquipmentGuess.fromName(name))
        }
    }

    @Test
    fun `a name that names no equipment gives none, also for bodyweight words`() {
        listOf("Stretching", "Push-Up", "Bodyweight Squat", "", "   ", "Rope", "Plate Pinch").forEach { name ->
            assertEquals(name, emptySet<Equipment>(), EquipmentGuess.fromName(name))
        }
    }

    @Test
    fun `letters outside ASCII count as letters next to a word`() {
        assertEquals(emptySet<Equipment>(), EquipmentGuess.fromName("Cableé"))
        assertEquals(setOf(CABLE), EquipmentGuess.fromName("Übung Cable"))
    }
}
