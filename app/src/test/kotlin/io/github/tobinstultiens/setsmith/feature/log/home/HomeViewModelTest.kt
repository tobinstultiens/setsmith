package io.github.tobinstultiens.setsmith.feature.log.home

import io.github.tobinstultiens.setsmith.core.domain.calc.RelativeDay
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.HomeDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.SetsShown
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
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

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val chest = Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt())
    private val legs = Category(id = 2, name = "Legs", color = 0xFF1976D2.toInt())
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val unused = Exercise(id = 3, name = "Deadlift", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)

    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, squat, unused))
    private val categories = FakeCategoryRepository(listOf(chest, legs))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): HomeViewModel {
        val viewModel =
            HomeViewModel(
                CurrentDate(fixedClock("2026-12-02T23:30:00Z")),
                settings,
                workouts,
                exercises,
                categories,
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun log(
        exercise: Exercise,
        weightKg: Double,
        reps: Int,
        date: LocalDate = today,
    ) = workouts.addSet(WorkoutSet(exerciseId = exercise.id, date = date, weightKg = weightKg, reps = reps))

    @Test
    fun `opens on today from the injected clock`() =
        runTest {
            val state = viewModel().uiState.value

            assertEquals(today, state.date)
            assertEquals(RelativeDay.TODAY, state.relativeDay)
        }

    @Test
    fun `a day without sets is an empty state, not a loading one`() =
        runTest {
            val state = viewModel().uiState.value

            assertFalse(state.isLoading)
            assertTrue(state.isEmpty)
        }

    @Test
    fun `an exercise without sets that day does not appear, and sets of other days are ignored`() =
        runTest {
            log(bench, 80.0, 8)
            log(squat, 100.0, 5, date = today.minusDays(1))

            val state = viewModel().uiState.value

            assertEquals(listOf("Bench Press"), state.exercises.map { it.name })
        }

    @Test
    fun `exercises keep the workout order and sets their own order, not alphabetical order`() =
        runTest {
            log(squat, 100.0, 5)
            log(bench, 80.0, 8)
            log(squat, 105.0, 3)

            val exercises = viewModel().uiState.value.exercises

            assertEquals(listOf("Squat", "Bench Press"), exercises.map { it.name })
            assertEquals(listOf(100.0, 105.0), exercises[0].sets.map { it.set.weightKg })
            assertEquals(listOf(1, 2), exercises[0].sets.map { it.number })
        }

    @Test
    fun `category name and colour are shown by default and can each be hidden`() =
        runTest {
            log(bench, 80.0, 8)
            val viewModel = viewModel()
            assertEquals(
                "Chest",
                viewModel.uiState.value.exercises
                    .single()
                    .categoryName,
            )
            assertEquals(
                chest.color,
                viewModel.uiState.value.exercises
                    .single()
                    .categoryColor,
            )

            settings.setHomeDisplayOptions(HomeDisplayOptions(showCategoryName = false))
            assertNull(
                viewModel.uiState.value.exercises
                    .single()
                    .categoryName,
            )
            assertEquals(
                chest.color,
                viewModel.uiState.value.exercises
                    .single()
                    .categoryColor,
            )

            settings.setHomeDisplayOptions(HomeDisplayOptions(showCategoryColor = false))
            assertEquals(
                "Chest",
                viewModel.uiState.value.exercises
                    .single()
                    .categoryName,
            )
            assertNull(
                viewModel.uiState.value.exercises
                    .single()
                    .categoryColor,
            )
        }

    @Test
    fun `the set limit and first or last choice are applied`() =
        runTest {
            repeat(5) { log(bench, 60.0 + it, 8) }
            val viewModel = viewModel()

            fun numbers() =
                viewModel.uiState.value.exercises
                    .single()
                    .sets
                    .map { it.number }
            assertEquals(listOf(1, 2, 3, 4, 5), numbers())

            settings.setHomeDisplayOptions(HomeDisplayOptions(maxSets = 2, setsShown = SetsShown.FIRST))
            assertEquals(listOf(1, 2), numbers())

            settings.setHomeDisplayOptions(HomeDisplayOptions(maxSets = 2, setsShown = SetsShown.LAST))
            assertEquals(listOf(4, 5), numbers())

            settings.setHomeDisplayOptions(HomeDisplayOptions(maxSets = null, setsShown = SetsShown.LAST))
            assertEquals(listOf(1, 2, 3, 4, 5), numbers())
        }

    @Test
    fun `the list updates when a set is added, changed and removed`() =
        runTest {
            val viewModel = viewModel()
            assertTrue(viewModel.uiState.value.isEmpty)

            val first = log(bench, 80.0, 8)
            assertEquals(
                listOf(80.0),
                viewModel.uiState.value.exercises
                    .single()
                    .sets
                    .map { it.set.weightKg },
            )

            log(bench, 82.5, 6)
            assertEquals(
                2,
                viewModel.uiState.value.exercises
                    .single()
                    .sets.size,
            )

            workouts.updateSet(first.copy(weightKg = 85.0))
            assertEquals(
                85.0,
                viewModel.uiState.value.exercises
                    .single()
                    .sets
                    .first()
                    .set.weightKg,
                0.0,
            )

            workouts.deleteSet(first.id)
            assertEquals(
                1,
                viewModel.uiState.value.exercises
                    .single()
                    .sets.size,
            )
        }

    @Test
    fun `the last set of an exercise removed makes the exercise disappear`() =
        runTest {
            val only = log(bench, 80.0, 8)
            val viewModel = viewModel()

            workouts.deleteSet(only.id)

            assertTrue(viewModel.uiState.value.isEmpty)
        }

    @Test
    fun `state carries the stored unit system`() =
        runTest {
            val viewModel = viewModel()
            assertEquals(UnitSystem.METRIC, viewModel.uiState.value.unitSystem)

            settings.setUnitSystem(UnitSystem.IMPERIAL)

            assertEquals(UnitSystem.IMPERIAL, viewModel.uiState.value.unitSystem)
        }

    @Test
    fun `selecting another date shows that day, named relative to today`() =
        runTest {
            log(bench, 80.0, 8)
            log(squat, 100.0, 5, date = today.minusDays(1))
            val viewModel = viewModel()

            viewModel.selectDate(today.minusDays(1))
            assertEquals(RelativeDay.YESTERDAY, viewModel.uiState.value.relativeDay)
            assertEquals(
                listOf("Squat"),
                viewModel.uiState.value.exercises
                    .map { it.name },
            )

            viewModel.selectDate(today.plusDays(1))
            assertEquals(RelativeDay.TOMORROW, viewModel.uiState.value.relativeDay)
            assertTrue(viewModel.uiState.value.isEmpty)

            viewModel.selectDate(today.minusDays(7))
            assertEquals(RelativeDay.OTHER, viewModel.uiState.value.relativeDay)
        }

    @Test
    fun `state follows the stored theme`() =
        runTest {
            val viewModel = viewModel()

            settings.setThemeMode(ThemeMode.DARK)

            assertEquals(ThemeMode.DARK, viewModel.uiState.value.themeMode)
        }

    @Test
    fun `theme click cycles system, light, dark and around`() =
        runTest {
            val viewModel = viewModel()
            val seen = mutableListOf(viewModel.uiState.value.themeMode)

            repeat(3) {
                viewModel.onThemeClick()
                seen += viewModel.uiState.value.themeMode
            }

            assertEquals(listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM), seen)
            assertEquals(ThemeMode.SYSTEM, settings.themeMode.first())
        }
}
