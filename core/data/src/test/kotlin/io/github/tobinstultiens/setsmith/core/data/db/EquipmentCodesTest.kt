package io.github.tobinstultiens.setsmith.core.data.db

import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class EquipmentCodesTest {
    /** Every set of kinds: the 64 subsets of the six. */
    private val everySet: List<Set<Equipment>> =
        (0 until (1 shl Equipment.entries.size)).map { bits ->
            Equipment.entries.filterIndexed { index, _ -> bits and (1 shl index) != 0 }.toSet()
        }

    @Test
    fun theCodesAreWrittenOutAndDistinct() {
        assertEquals(
            listOf("dumbbell", "barbell", "machine", "cable", "bodyweight", "kettlebell"),
            Equipment.entries.map(EquipmentCodes::of),
        )
    }

    @Test
    fun everySetIsStoredAsOneTextInTheFixedOrderAndReadBack() {
        assertEquals("", EquipmentCodes.encode(emptySet()))
        assertEquals("machine,cable", EquipmentCodes.encode(setOf(Equipment.CABLE, Equipment.MACHINE)))
        assertEquals("machine,cable", EquipmentCodes.encode(linkedSetOf(Equipment.MACHINE, Equipment.CABLE)))
        everySet.forEach { equipment ->
            val text = EquipmentCodes.encode(equipment)
            assertEquals(text, equipment, EquipmentCodes.decode(text))
            assertFalse(text, text.contains(' '))
        }
        assertEquals(64, everySet.map(EquipmentCodes::encode).toSet().size)
    }

    @Test
    fun aCodeThisVersionDoesNotKnowIsLeftOutAndRepeatsDoNotMatter() {
        assertEquals(emptySet<Equipment>(), EquipmentCodes.decode(""))
        assertEquals(setOf(Equipment.CABLE), EquipmentCodes.decode("cable,hoverboard,cable"))
        assertEquals(setOf(Equipment.CABLE, Equipment.DUMBBELL), EquipmentCodes.decode("cable,dumbbell"))
        assertEquals(emptySet<Equipment>(), EquipmentCodes.decode("Cable"))
    }
}
