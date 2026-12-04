package io.github.tobinstultiens.setsmith.feature.tools

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateError
import io.github.tobinstultiens.setsmith.core.domain.calc.PlateRules
import io.github.tobinstultiens.setsmith.core.domain.repository.FakePlateRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.navigation.PlatesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The plate list's state (TLS-03) with the fakes and the real plate rules. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlatesViewModelTest {
    private val settings = FakeSettingsRepository()
    private val plates = FakePlateRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        key: PlatesKey = PlatesKey(),
        savedState: SavedStateHandle = SavedStateHandle(),
    ): PlatesViewModel {
        val viewModel = PlatesViewModel(key, savedState, settings, plates)
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private fun PlatesViewModel.plate(weight: Double) = uiState.value.plates.single { it.weight == weight }

    @Test
    fun `the plates of the app's unit are listed heaviest first, or those of the unit asked for`() =
        runTest {
            assertEquals(
                DefaultPlates.kilograms.map { it.weight },
                viewModel()
                    .uiState.value.plates
                    .map { it.weight },
            )
            val pounds = viewModel(PlatesKey(UnitSystem.IMPERIAL))
            assertEquals(
                DefaultPlates.pounds.map { it.weight },
                pounds.uiState.value.plates
                    .map { it.weight },
            )

            pounds.onUnitChange(UnitSystem.METRIC)
            assertEquals(UnitSystem.METRIC, pounds.uiState.value.unit)
        }

    @Test
    fun `a plate is switched off and on`() =
        runTest {
            val viewModel = viewModel()
            val twenty = viewModel.plate(20.0)

            viewModel.onEnabledChange(twenty.id, false)
            assertFalse(viewModel.plate(20.0).isEnabled)
            viewModel.onEnabledChange(twenty.id, true)
            assertTrue(viewModel.plate(20.0).isEnabled)
        }

    @Test
    fun `a custom plate is added with a free colour, changed and deleted`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onAddClick()
            val editor = viewModel.uiState.value.editor!!
            assertNull(editor.plateId)
            assertEquals(PlateRules.palette[9], editor.color)
            assertEquals(DefaultPlates.DEFAULT_QUANTITY, editor.quantity)
            viewModel.onWeightChange(7.5)
            viewModel.onQuantityChange(2.0)
            viewModel.onEditorSave()

            assertNull(viewModel.uiState.value.editor)
            val added = viewModel.plate(7.5)
            assertEquals(2, added.quantity)
            assertFalse(added.isDefault)
            assertEquals(UnitSystem.METRIC, added.unit)
            assertEquals(5, added.position)

            viewModel.onEditClick(added.id)
            assertTrue(
                viewModel.uiState.value.editor!!
                    .canDelete,
            )
            viewModel.onWeightChange(30.0)
            viewModel.onEditorSave()
            assertEquals(added.id, viewModel.plate(30.0).id)

            viewModel.onEditClick(added.id)
            viewModel.onEditorDelete()
            assertNull(viewModel.uiState.value.editor)
            assertEquals(
                DefaultPlates.kilograms.map { it.weight },
                viewModel.uiState.value.plates
                    .map { it.weight },
            )
        }

    @Test
    fun `the editor shows why a plate is refused and stores nothing`() =
        runTest {
            val viewModel = viewModel()
            val before = plates.all

            viewModel.onAddClick()
            viewModel.onEditorSave()
            assertEquals(
                PlateError.WEIGHT_NOT_ABOVE_ZERO,
                viewModel.uiState.value.editor!!
                    .error,
            )

            viewModel.onWeightChange(20.0)
            assertNull(
                "typing clears the error",
                viewModel.uiState.value.editor!!
                    .error,
            )
            viewModel.onEditorSave()
            assertEquals(
                PlateError.DUPLICATE_WEIGHT,
                viewModel.uiState.value.editor!!
                    .error,
            )

            viewModel.onWeightChange(600.0)
            viewModel.onEditorSave()
            assertEquals(
                PlateError.WEIGHT_TOO_HIGH,
                viewModel.uiState.value.editor!!
                    .error,
            )
            assertEquals(before, plates.all)
        }

    @Test
    fun `a default plate is changed but cannot be deleted`() =
        runTest {
            val viewModel = viewModel()
            val twenty = viewModel.plate(20.0)

            viewModel.onEditClick(twenty.id)
            assertFalse(
                viewModel.uiState.value.editor!!
                    .canDelete,
            )
            viewModel.onColorChange(PlateRules.palette[11])
            viewModel.onQuantityChange(4.0)
            viewModel.onEditorSave()

            val changed = viewModel.plate(20.0)
            assertEquals(PlateRules.palette[11], changed.color)
            assertEquals(4, changed.quantity)
            assertTrue(changed.isDefault)

            viewModel.onEditClick(twenty.id)
            viewModel.onEditorDelete()
            assertNotNull(
                viewModel.uiState.value.plates
                    .singleOrNull { it.id == twenty.id },
            )
        }

    @Test
    fun `restoring the defaults asks first and replaces only the unit shown`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onAddClick()
            viewModel.onWeightChange(7.5)
            viewModel.onEditorSave()
            val pounds = plates.all.filter { it.unit == UnitSystem.IMPERIAL }

            viewModel.onRestoreClick()
            assertTrue(viewModel.uiState.value.isRestoreConfirmOpen)
            viewModel.onRestoreDismiss()
            assertEquals(12, viewModel.uiState.value.plates.size)

            viewModel.onRestoreClick()
            viewModel.onRestoreConfirm()
            assertFalse(viewModel.uiState.value.isRestoreConfirmOpen)
            assertEquals(
                DefaultPlates.kilograms.map { it.weight },
                viewModel.uiState.value.plates
                    .map { it.weight },
            )
            assertEquals(pounds, plates.all.filter { it.unit == UnitSystem.IMPERIAL })
        }

    @Test
    fun `the open editor with what was typed survives the app being killed`() =
        runTest {
            val savedState = SavedStateHandle()
            val first = viewModel(PlatesKey(UnitSystem.IMPERIAL), savedState)
            first.onAddClick()
            first.onWeightChange(3.0)

            val restored =
                viewModel(PlatesKey(), SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }))

            assertEquals(UnitSystem.IMPERIAL, restored.uiState.value.unit)
            assertEquals(
                3.0,
                restored.uiState.value.editor!!
                    .weight,
                0.0,
            )
            restored.onEditorSave()
            assertEquals(UnitSystem.IMPERIAL, plates.all.single { it.weight == 3.0 }.unit)
        }
}
