package io.github.tobinstultiens.setsmith.feature.progress.calendar

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarView
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.navigation.CalendarKey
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
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** The supersets (LOG-11) in the day panel of the calendar: shown there, not in the list view. */
@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModelSupersetTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val blue = 0xFF1E88E5.toInt()
    private val chest = Category(id = 1, name = "Chest", color = 0xFFE53935.toInt())
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val fly = Exercise(id = 2, name = "Fly", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val dips = Exercise(id = 3, name = "Dips", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)

    private val clock = MutableClock("2026-12-02T12:00:00Z")
    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val supersets = FakeSupersetRepository(workouts)
    private val exercises = FakeExerciseRepository(listOf(bench, fly, dips))
    private val categories = FakeCategoryRepository(listOf(chest))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): CalendarViewModel {
        val viewModel =
            CalendarViewModel(
                CalendarKey(),
                SavedStateHandle(),
                CurrentDate(clock),
                settings,
                workouts,
                workouts,
                exercises,
                ObserveCategoriesInOrderUseCase(categories, settings),
                supersets,
                FakeWorkoutTimeRepository(workouts),
            )
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    private suspend fun log(vararg logged: Exercise) =
        logged.forEach { workouts.addSet(WorkoutSet(exerciseId = it.id, date = today, weightKg = 50.0, reps = 8)) }

    @Test
    fun `the panel marks the members of a superset, next to each other, and follows its dissolving`() =
        runTest {
            log(bench, fly, dips)
            supersets.createSuperset(today, listOf(bench.id, dips.id), SupersetSettings("Push", blue))
            val viewModel = viewModel()
            viewModel.onDayClick(today)

            val panel = viewModel.uiState.value.panel!!
            assertEquals(listOf("Bench Press", "Dips", "Fly"), panel.exercises.map { it.name })
            assertEquals(listOf("Push", "Push", null), panel.exercises.map { it.superset?.name })
            assertEquals(
                listOf(bench.id, dips.id),
                panel.exercises
                    .first()
                    .superset!!
                    .exerciseIds,
            )
            assertEquals(
                blue,
                panel.exercises
                    .first()
                    .superset!!
                    .color,
            )

            supersets.dissolveSuperset(
                panel.exercises
                    .first()
                    .superset!!
                    .id,
            )

            assertEquals(
                listOf(null, null, null),
                viewModel.uiState.value.panel!!
                    .exercises
                    .map { it.superset },
            )
        }

    @Test
    fun `the list view shows no supersets`() =
        runTest {
            log(bench, fly)
            supersets.createSuperset(today, listOf(bench.id, fly.id), SupersetSettings("Pair", blue))
            val viewModel = viewModel()
            viewModel.onViewChange(CalendarView.LIST)

            val entry =
                viewModel.uiState.value.entries
                    .single()

            assertEquals(listOf(null, null), entry.exercises.map { it.superset })
        }
}
