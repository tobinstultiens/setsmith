package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DistanceUnitMemoryTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val workouts = FakeWorkoutRepository()
    private val initialValues = GetInitialSetValuesUseCase(workouts)

    private suspend fun log(
        exerciseId: Long,
        date: LocalDate,
        unit: DistanceUnit,
    ) = workouts.addSet(
        WorkoutSet(exerciseId = exerciseId, date = date, distanceMetres = 1609.344, distanceUnit = unit),
    )

    @Test
    fun `the unit offered first is that of the most recently logged set of the exercise`() =
        runTest {
            log(1, today.minusDays(9), DistanceUnit.FEET)
            log(1, today.minusDays(2), DistanceUnit.KILOMETRES)
            log(1, today.minusDays(2), DistanceUnit.MILES)
            log(2, today.minusDays(1), DistanceUnit.METRES)

            assertEquals(DistanceUnit.MILES, initialValues(1, today, UnitSystem.METRIC).distanceUnit)
            assertEquals(DistanceUnit.METRES, initialValues(2, today, UnitSystem.METRIC).distanceUnit)
        }

    @Test
    fun `an exercise without history gets kilometres in metric and miles in imperial`() =
        runTest {
            log(2, today.minusDays(1), DistanceUnit.FEET)

            assertEquals(DistanceUnit.KILOMETRES, initialValues(1, today, UnitSystem.METRIC).distanceUnit)
            assertEquals(DistanceUnit.MILES, initialValues(1, today, UnitSystem.IMPERIAL).distanceUnit)
        }

    @Test
    fun `the unit of a set logged today wins over earlier workouts`() =
        runTest {
            log(1, today.minusDays(2), DistanceUnit.KILOMETRES)
            log(1, today, DistanceUnit.FEET)

            assertEquals(DistanceUnit.FEET, initialValues(1, today, UnitSystem.METRIC).distanceUnit)
        }
}
