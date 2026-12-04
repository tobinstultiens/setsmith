package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateRules
import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [PlateRepository] for tests. Keeps the contracts of the real one: both default sets to start with (ids
 * 1, 2, ... in seed order), [PlateRules] checked on every write, each unit heaviest first with its positions
 * renumbered, default plates not deleted, and "restore defaults" replacing one unit's plates.
 */
class FakePlateRepository(
    initial: List<Plate> = DefaultPlates.all,
) : PlateRepository {
    private var nextId = 1L
    private val plates = MutableStateFlow(initial.map { it.copy(id = if (it.id == 0L) nextId++ else it.id) })

    init {
        nextId = (plates.value.maxOfOrNull { it.id } ?: 0L) + 1
    }

    /** Every stored plate, each unit heaviest first. */
    val all: List<Plate> get() = plates.value.ordered()

    /** How many writes stored something. */
    var writes = 0
        private set

    override fun observePlates(): Flow<List<Plate>> = plates.map { it.ordered() }

    override suspend fun addPlate(plate: Plate): Long? {
        val stored = PlateRules.normalized(plate.copy(id = 0, isDefault = false))
        if (PlateRules.error(stored, plates.value) != null) return null
        val id = nextId++
        plates.update { renumbered(it + stored.copy(id = id), plate.unit) }
        writes++
        return id
    }

    override suspend fun updatePlate(plate: Plate): Boolean {
        val current = plates.value.firstOrNull { it.id == plate.id } ?: return false
        val stored =
            PlateRules.normalized(
                plate.copy(unit = current.unit, isDefault = current.isDefault, position = current.position),
            )
        if (PlateRules.error(stored, plates.value, currentColor = current.color) != null) return false
        plates.update { all -> renumbered(all.map { if (it.id == plate.id) stored else it }, current.unit) }
        writes++
        return true
    }

    override suspend fun deletePlate(id: Long): Boolean {
        val current = plates.value.firstOrNull { it.id == id } ?: return false
        if (current.isDefault) return false
        plates.update { all -> renumbered(all.filterNot { it.id == id }, current.unit) }
        writes++
        return true
    }

    override suspend fun restoreDefaults(unit: UnitSystem) {
        plates.update { all ->
            all.filterNot { it.unit == unit } + DefaultPlates.platesOf(unit).map { it.copy(id = nextId++) }
        }
        writes++
    }

    private fun renumbered(
        all: List<Plate>,
        unit: UnitSystem,
    ): List<Plate> {
        val positions = PlateRules.listed(all, unit).mapIndexed { position, plate -> plate.id to position }.toMap()
        return all.map { plate -> positions[plate.id]?.let { plate.copy(position = it) } ?: plate }
    }

    private fun List<Plate>.ordered(): List<Plate> = sortedWith(compareBy({ it.unit }, { it.position }, { it.id }))
}
