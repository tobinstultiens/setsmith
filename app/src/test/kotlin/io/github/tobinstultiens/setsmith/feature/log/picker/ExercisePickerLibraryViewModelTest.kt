package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseFilter
import io.github.tobinstultiens.setsmith.core.domain.fixture.StarterLibrary
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The picker (and the drawer's exercise list, which is the same screen and ViewModel) with the whole built-in library
 * of a new installation (LIB-01): 10 categories and 168 exercises, as `SeedTest` proves the seed stores them.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExercisePickerLibraryViewModelTest {
    private val settings = FakeSettingsRepository()
    private val categories = FakeCategoryRepository(StarterLibrary.categories())
    private val exercises = FakeExerciseRepository(StarterLibrary.exercises())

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

    private fun categoryId(name: String) = StarterLibrary.categories().single { it.name == name }.id

    @Test
    fun `the ten categories are listed alphabetically, and in the new installation's manual order by hand`() =
        runTest {
            val viewModel = viewModel()
            assertEquals(
                listOf(
                    "Abs",
                    "Back",
                    "Biceps",
                    "Cardio",
                    "Chest",
                    "Forearms",
                    "Glutes",
                    "Legs",
                    "Shoulders",
                    "Triceps",
                ),
                viewModel.uiState.value.categories
                    .map { it.name },
            )

            settings.setCategoryOrder(CategoryOrder.MANUAL)
            assertEquals(
                listOf(
                    "Abs",
                    "Back",
                    "Biceps",
                    "Cardio",
                    "Chest",
                    "Legs",
                    "Shoulders",
                    "Triceps",
                    "Forearms",
                    "Glutes",
                ),
                viewModel.uiState.value.categories
                    .map { it.name },
            )
        }

    @Test
    fun `every category lists all its exercises alphabetically, the 29 of Legs included`() =
        runTest {
            val viewModel = viewModel()
            for (category in StarterLibrary.library) {
                viewModel.onCategoryClick(categoryId(category.name))
                val listed =
                    viewModel.uiState.value.exercises
                        .map { it.name }
                assertEquals(
                    category.name,
                    category.exercises.map { it.first }.sortedWith(String.CASE_INSENSITIVE_ORDER),
                    listed,
                )
                viewModel.onStepBack()
            }
            viewModel.onCategoryClick(categoryId("Legs"))
            val legs = viewModel.uiState.value.exercises
            assertEquals(29, legs.size)
            assertEquals("Wall Sit", legs.last().name)
        }

    @Test
    fun `search finds the new names across categories, with their category`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onQueryChange("glute bri")
            assertEquals(
                listOf("Glute Bridge" to "Glutes", "Single-Leg Glute Bridge" to "Glutes"),
                viewModel.uiState.value.exercises
                    .map { it.name to it.categoryName },
            )

            viewModel.onQueryChange("farmer")
            assertEquals(
                listOf("Farmer's Walk" to "Forearms"),
                viewModel.uiState.value.exercises
                    .map { it.name to it.categoryName },
            )

            // Every dumbbell exercise of the library (33, from every category but Cardio), alphabetically.
            viewModel.onQueryChange("dumbbell")
            val dumbbell = viewModel.uiState.value.exercises
            val expected =
                StarterLibrary
                    .exercises()
                    .map { it.name }
                    .filter { it.contains("Dumbbell") }
                    .sortedWith(String.CASE_INSENSITIVE_ORDER)
            assertEquals(expected, dumbbell.map { it.name })
            assertEquals(33, dumbbell.size)
            assertEquals(
                setOf("Abs", "Back", "Biceps", "Chest", "Forearms", "Glutes", "Legs", "Shoulders", "Triceps"),
                dumbbell.mapNotNull { it.categoryName }.toSet(),
            )
        }

    @Test
    fun `replacing an exercise lists only the library's exercises of its type`() =
        runTest {
            val viewModel = viewModel(ExerciseFilter(type = ExerciseType.TIME))

            viewModel.onQueryChange("a")
            val names =
                viewModel.uiState.value.exercises
                    .map { it.name }
            assertEquals(
                StarterLibrary
                    .exercises()
                    .filter { it.type == ExerciseType.TIME && it.name.contains("a", ignoreCase = true) }
                    .map { it.name }
                    .sortedWith(String.CASE_INSENSITIVE_ORDER),
                names,
            )
            assertTrue(names.containsAll(listOf("Dead Hang", "Wall Sit", "Side Plank", "Battle Ropes")))
        }
}
