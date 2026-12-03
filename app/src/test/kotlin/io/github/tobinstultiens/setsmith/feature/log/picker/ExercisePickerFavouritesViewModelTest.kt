package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseFilter
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseUsage
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** Favourites and the usage line in the exercise picker (EXR-03). */
@OptIn(ExperimentalCoroutinesApi::class)
class ExercisePickerFavouritesViewModelTest {
    private val chest = Category(id = 1, name = "Chest", color = 1)
    private val legs = Category(id = 2, name = "Legs", color = 2)
    private val categories = FakeCategoryRepository(listOf(legs, chest))
    private val settings = FakeSettingsRepository()
    private val exercises =
        FakeExerciseRepository(
            listOf(
                exercise(1, "Barbell Bench Press", chest),
                exercise(2, "Dumbbell Fly", chest),
                exercise(3, "Barbell Squat", legs),
                exercise(4, "Running", legs, ExerciseType.DISTANCE_AND_TIME),
            ),
            listOf(
                // Bench: two sets on one day and one on another, two workouts; the squat one; the rest never.
                set(1, 1, "2026-03-01"),
                set(2, 1, "2026-03-01"),
                set(3, 1, "2026-03-05"),
                set(4, 3, "2026-02-10"),
            ),
        )

    private fun exercise(
        id: Long,
        name: String,
        category: Category,
        type: ExerciseType = ExerciseType.WEIGHT_AND_REPS,
    ) = Exercise(id = id, name = name, categoryId = category.id, type = type)

    private fun set(
        id: Long,
        exerciseId: Long,
        date: String,
    ) = WorkoutSet(id = id, exerciseId = exerciseId, date = LocalDate.parse(date), weightKg = 50.0, reps = 5)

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

    @Test
    fun `starring from the list shows a Favourites section by name above the categories, and unstarring removes it`() =
        runTest {
            val viewModel = viewModel()
            assertEquals(emptyList<PickerExerciseUi>(), viewModel.uiState.value.favourites)

            viewModel.onFavouriteChange(3, true)
            viewModel.onFavouriteChange(1, true)

            val state = viewModel.uiState.value
            assertEquals(PickerMode.CATEGORIES, state.mode)
            assertEquals(listOf("Barbell Bench Press", "Barbell Squat"), state.favourites.map { it.name })
            assertEquals(listOf("Chest", "Legs"), state.favourites.map { it.categoryName })
            assertTrue(state.favourites.all { it.isFavourite })
            assertEquals(listOf("Chest", "Legs"), state.categories.map { it.name })
            assertTrue(exercises.getExercise(3)!!.isFavourite)

            viewModel.onFavouriteChange(1, false)
            viewModel.onFavouriteChange(3, false)
            assertEquals(emptyList<PickerExerciseUi>(), viewModel.uiState.value.favourites)
        }

    @Test
    fun `search lists favourites first and a category shows the stars in its own order`() =
        runTest {
            exercises.setFavourite(3, true)
            val viewModel = viewModel()
            viewModel.onQueryChange("barbell")
            assertEquals(
                listOf("Barbell Squat" to true, "Barbell Bench Press" to false),
                viewModel.uiState.value.exercises
                    .map { it.name to it.isFavourite },
            )

            viewModel.onStepBack()
            viewModel.onCategoryClick(chest.id)
            viewModel.onFavouriteChange(2, true)
            // Starring does not leave the list.
            assertEquals(PickerMode.CATEGORY_EXERCISES, viewModel.uiState.value.mode)
            assertEquals(
                listOf("Barbell Bench Press" to false, "Dumbbell Fly" to true),
                viewModel.uiState.value.exercises
                    .map { it.name to it.isFavourite },
            )
        }

    @Test
    fun `choosing an exercise of one type lists only the favourites of that type`() =
        runTest {
            exercises.setFavourite(1, true)
            exercises.setFavourite(4, true)
            exercises.setFavourite(2, true)

            val state = viewModel(ExerciseFilter(type = ExerciseType.WEIGHT_AND_REPS, excludedId = 2)).uiState.value

            assertEquals(listOf("Barbell Bench Press"), state.favourites.map { it.name })
        }

    @Test
    fun `the usage line is off by default, is stored when switched on and shows workouts and the last date`() =
        runTest {
            val viewModel = viewModel()
            exercises.setFavourite(4, true)
            assertFalse(viewModel.uiState.value.showUsage)
            assertNull(
                viewModel.uiState.value.favourites
                    .single()
                    .usage,
            )
            // Nothing is counted while the line is off.
            assertEquals(0, exercises.usageQueries)

            viewModel.onShowUsageChange(true)
            assertTrue(settings.showExerciseUsage.first())
            assertTrue(viewModel.uiState.value.showUsage)
            viewModel.onQueryChange("b")
            val rows =
                viewModel.uiState.value.exercises
                    .associate { it.name to it.usage }
            assertEquals(ExerciseUsage(2, LocalDate.parse("2026-03-05")), rows["Barbell Bench Press"])
            assertEquals(ExerciseUsage(1, LocalDate.parse("2026-02-10")), rows["Barbell Squat"])
            assertNull(rows.getValue("Dumbbell Fly"))

            viewModel.onShowUsageChange(false)
            assertFalse(settings.showExerciseUsage.first())
            assertFalse(viewModel.uiState.value.showUsage)
            assertTrue(
                viewModel.uiState.value.exercises
                    .all { it.usage == null },
            )
        }
}
