package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice.BARBELL
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice.DUMBBELL
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice.KETTLEBELL
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice.OTHER
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentFilter
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseFilter
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The picker's equipment chips (EQP-03): choosing, the numbers, the remembered choice and what follows it. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExercisePickerEquipmentViewModelTest {
    private val chest = Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt())
    private val legs = Category(id = 2, name = "Legs", color = 0xFF1976D2.toInt())
    private val forearms = Category(id = 3, name = "Forearms", color = 0xFF546E7A.toInt())

    private val categories = FakeCategoryRepository(listOf(chest, legs, forearms))
    private val settings = FakeSettingsRepository()
    private val exercises =
        FakeExerciseRepository(
            listOf(
                exercise(1, "Dumbbell Bench Press", chest, Equipment.DUMBBELL, favourite = true),
                exercise(2, "Barbell Bench Press", chest, Equipment.BARBELL, favourite = true),
                exercise(3, "Cable Crossover", chest, Equipment.CABLE),
                exercise(4, "Push-Up", chest, Equipment.BODYWEIGHT, type = ExerciseType.REPS),
                exercise(5, "Goblet Squat", legs, Equipment.DUMBBELL, Equipment.KETTLEBELL),
                exercise(6, "Barbell Squat", legs, Equipment.BARBELL),
                exercise(7, "Sled Push", legs),
                exercise(8, "Farmer's Walk", forearms, Equipment.DUMBBELL, Equipment.KETTLEBELL),
                exercise(9, "Barbell Wrist Curl", forearms, Equipment.BARBELL),
            ),
        )

    private fun exercise(
        id: Long,
        name: String,
        category: Category,
        vararg equipment: Equipment,
        favourite: Boolean = false,
        type: ExerciseType = ExerciseType.WEIGHT_AND_REPS,
    ) = Exercise(
        id = id,
        name = name,
        categoryId = category.id,
        type = type,
        isFavourite = favourite,
        equipment = equipment.toSet(),
    )

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(filter: ExerciseFilter = ExerciseFilter()): ExercisePickerViewModel {
        val viewModel =
            ExercisePickerViewModel(
                SavedStateHandle(),
                ObserveCategoriesInOrderUseCase(categories, settings),
                exercises,
                settings,
                filter,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private val ExercisePickerViewModel.state get() = uiState.value

    /** The chips as "All 9" ... "Other 1", with a star after the chosen ones. */
    private fun ExercisePickerUiState.chipTexts() =
        equipmentChips.map { "${it.choice?.name ?: "ALL"} ${it.count}${if (it.isSelected) "*" else ""}" }

    private fun ExercisePickerUiState.categoryCounts() = categories.map { "${it.name} ${it.count}" }

    @Test
    fun `the chips come in order with the library's numbers, All chosen, and every category has its number`() =
        runTest {
            val state = viewModel().state

            assertEquals(
                listOf(
                    "ALL 9*",
                    "DUMBBELL 3",
                    "BARBELL 3",
                    "MACHINE 0",
                    "CABLE 1",
                    "BODYWEIGHT 1",
                    "KETTLEBELL 2",
                    "OTHER 1",
                ),
                state.chipTexts(),
            )
            assertEquals(listOf("Chest 4", "Forearms 2", "Legs 3"), state.categoryCounts())
            assertFalse(state.isEmptyForEquipment)
        }

    @Test
    fun `choosing Dumbbell lists only categories with a match, with their numbers, and keeps the chips' numbers`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEquipmentClick(DUMBBELL)

            val state = viewModel.state
            assertEquals(listOf("Chest 1", "Forearms 1", "Legs 1"), state.categoryCounts())
            assertEquals(
                listOf("ALL 9", "DUMBBELL 3*", "BARBELL 3", "MACHINE 0", "CABLE 1", "BODYWEIGHT 1", "KETTLEBELL 2"),
                state.chipTexts().dropLast(1),
            )
            assertEquals(EquipmentFilter(setOf(DUMBBELL)), settings.pickerEquipment.first())
        }

    @Test
    fun `choosing Kettlebell as well lists Farmer's Walk once and the category numbers add up`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEquipmentClick(DUMBBELL)
            viewModel.onEquipmentClick(KETTLEBELL)

            val state = viewModel.state
            assertEquals(listOf("Chest 1", "Forearms 1", "Legs 1"), state.categoryCounts())
            // Dumbbell 3 and Kettlebell 2 less the two with both: 3 exercises.
            assertEquals(3, state.categories.sumOf { it.count })

            viewModel.onCategoryClick(forearms.id)
            assertEquals(listOf("Farmer's Walk"), viewModel.state.exercises.map { it.name })
        }

    @Test
    fun `a second tap drops a chip, and All drops every chip`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEquipmentClick(DUMBBELL)
            viewModel.onEquipmentClick(BARBELL)
            viewModel.onEquipmentClick(DUMBBELL)
            assertEquals(EquipmentFilter(setOf(BARBELL)), settings.pickerEquipment.first())

            viewModel.onEquipmentClick(KETTLEBELL)
            viewModel.onEquipmentClick(null)

            assertEquals(EquipmentFilter.ALL, settings.pickerEquipment.first())
            assertTrue(
                viewModel.state.equipmentChips
                    .first()
                    .isSelected,
            )
            assertEquals(listOf("Chest 4", "Forearms 2", "Legs 3"), viewModel.state.categoryCounts())
        }

    @Test
    fun `the choice is remembered, a picker opened later starts with it`() =
        runTest {
            viewModel().onEquipmentClick(DUMBBELL)

            val later = viewModel()

            val chosen =
                later.state.equipmentChips
                    .filter { it.isSelected }
                    .map { it.choice }
            assertEquals(listOf<EquipmentChoice?>(DUMBBELL), chosen)
            assertEquals(listOf("Chest 1", "Forearms 1", "Legs 1"), later.state.categoryCounts())
        }

    @Test
    fun `favourites follow the chosen chips`() =
        runTest {
            val viewModel = viewModel()
            assertEquals(
                listOf("Barbell Bench Press", "Dumbbell Bench Press"),
                viewModel.state.favourites.map { it.name },
            )

            viewModel.onEquipmentClick(DUMBBELL)

            assertEquals(listOf("Dumbbell Bench Press"), viewModel.state.favourites.map { it.name })
        }

    @Test
    fun `search results follow the chips, and with a search text the chips count what matches the text`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEquipmentClick(BARBELL)

            viewModel.onQueryChange("squat")

            val state = viewModel.state
            assertEquals(PickerMode.SEARCH_RESULTS, state.mode)
            assertEquals(listOf("Barbell Squat"), state.exercises.map { it.name })
            assertEquals(
                listOf(
                    "ALL 2",
                    "DUMBBELL 1",
                    "BARBELL 1*",
                    "MACHINE 0",
                    "CABLE 0",
                    "BODYWEIGHT 0",
                    "KETTLEBELL 1",
                    "OTHER 0",
                ),
                state.chipTexts(),
            )
        }

    @Test
    fun `inside a category the chips have that category's numbers and only matching exercises are listed`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEquipmentClick(BARBELL)

            viewModel.onCategoryClick(legs.id)

            val state = viewModel.state
            assertEquals(PickerMode.CATEGORY_EXERCISES, state.mode)
            assertEquals(listOf("Barbell Squat"), state.exercises.map { it.name })
            assertEquals(
                listOf(
                    "ALL 3",
                    "DUMBBELL 1",
                    "BARBELL 1*",
                    "MACHINE 0",
                    "CABLE 0",
                    "BODYWEIGHT 0",
                    "KETTLEBELL 1",
                    "OTHER 1",
                ),
                state.chipTexts(),
            )
        }

    @Test
    fun `a category opened earlier that the chips leave empty says so, and All shows it again`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onCategoryClick(chest.id)

            viewModel.onEquipmentClick(KETTLEBELL)

            assertTrue(viewModel.state.isEmptyForEquipment)
            assertEquals(emptyList<PickerExerciseUi>(), viewModel.state.exercises)

            viewModel.onEquipmentClick(null)
            assertFalse(viewModel.state.isEmptyForEquipment)
            assertEquals(4, viewModel.state.exercises.size)
        }

    @Test
    fun `a search the chips leave empty says so, a search that finds nothing does not`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onEquipmentClick(OTHER)

            viewModel.onQueryChange("bench")
            assertTrue(viewModel.state.isEmptyForEquipment)

            viewModel.onQueryChange("zzz")
            assertFalse(viewModel.state.isEmptyForEquipment)
            assertEquals(emptyList<PickerExerciseUi>(), viewModel.state.exercises)
        }

    @Test
    fun `chips that leave no category and no favourite say so on the category list`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEquipmentClick(EquipmentChoice.MACHINE)

            assertEquals(emptyList<PickerCategoryUi>(), viewModel.state.categories)
            assertTrue(viewModel.state.isEmptyForEquipment)
        }

    @Test
    fun `in the picker limited to one type the chips work on what is left`() =
        runTest {
            // Replacing a weight-and-reps exercise: Push-Up (reps only) and the replaced exercise are not offered.
            val viewModel = viewModel(ExerciseFilter(type = ExerciseType.WEIGHT_AND_REPS, excludedId = 6))

            val state = viewModel.state
            assertEquals(
                listOf(
                    "ALL 7*",
                    "DUMBBELL 3",
                    "BARBELL 2",
                    "MACHINE 0",
                    "CABLE 1",
                    "BODYWEIGHT 0",
                    "KETTLEBELL 2",
                    "OTHER 1",
                ),
                state.chipTexts(),
            )
            assertEquals(listOf("Chest 3", "Forearms 2", "Legs 2"), state.categoryCounts())

            viewModel.onEquipmentClick(BARBELL)
            assertEquals(listOf("Chest 1", "Forearms 1"), viewModel.state.categoryCounts())
        }
}
