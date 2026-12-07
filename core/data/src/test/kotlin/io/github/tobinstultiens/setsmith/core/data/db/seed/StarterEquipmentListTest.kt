package io.github.tobinstultiens.setsmith.core.data.db.seed

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.EquipmentCodes
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.data.db.migration.Migration17To18
import io.github.tobinstultiens.setsmith.core.data.repository.RoomCategoryRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * The equipment of the built-in library (EQP-01) is the list of issue 194, entry for entry. The list is held verbatim
 * in the test resource `eqp-01-equipment-list.md` (category headings in bold, then `- Name: Kind, Kind` lines, "Other"
 * for none); a correction of the list goes there and into `StarterData`, and this test fails until both agree.
 */
@RunWith(AndroidJUnit4::class)
class StarterEquipmentListTest {
    private data class Entry(
        val category: String,
        val name: String,
        val equipment: Set<Equipment>,
    )

    /** The issue's list, parsed. */
    private val list: List<Entry> by lazy {
        val text = checkNotNull(javaClass.getResource("/eqp-01-equipment-list.md")).readText()
        var category = ""
        buildList {
            text.lines().forEach { line ->
                when {
                    line.startsWith("**") -> {
                        category = line.trim('*')
                    }

                    line.startsWith("- ") -> {
                        val (name, kinds) = line.removePrefix("- ").split(": ")
                        add(Entry(category, name, kinds.split(", ").mapNotNull(::kind).toSet()))
                    }
                }
            }
        }
    }

    private fun kind(word: String): Equipment? =
        if (word == "Other") null else Equipment.valueOf(word.uppercase(Locale.ROOT))

    /** The seed's library, as entries. */
    private val starter: List<Entry> =
        StarterData.categories.flatMap { category ->
            category.exercises.map { Entry(category.name, it.name, it.equipment) }
        }

    @Test
    fun theListHas168EntriesInTenCategoriesAndNoNameTwice() {
        assertEquals(168, list.size)
        assertEquals(168, list.map { it.name }.toSet().size)
        assertEquals(10, list.map { it.category }.toSet().size)
        assertEquals("six entries are Other", 6, list.count { it.equipment.isEmpty() })
    }

    @Test
    fun everyStarterExerciseHasTheEquipmentOfTheList() {
        assertEquals(list.sortedBy { it.name }, starter.sortedBy { it.name })
    }

    @Test
    fun theMigrationsFrozenCopyIsTheList() {
        assertEquals(list.associate { it.name to EquipmentCodes.encode(it.equipment) }, Migration17To18.LIBRARY)
    }

    /** A new installation stores the list's equipment, and the repository reads it back with every exercise. */
    @Test
    fun aNewInstallationHasTheListsEquipment() =
        runTest {
            val database = inMemoryDatabase(seeded = true)
            try {
                val categories =
                    RoomCategoryRepository(database.categoryDao(), Dispatchers.IO)
                        .observeCategories()
                        .first()
                        .associate { it.id to it.name }
                val stored =
                    RoomExerciseRepository(database.exerciseDao(), Dispatchers.IO)
                        .observeExercises()
                        .first()
                        .map { Entry(categories.getValue(it.categoryId), it.name, it.equipment) }
                assertEquals(list.sortedBy { it.name }, stored.sortedBy { it.name })
            } finally {
                database.close()
            }
        }
}
