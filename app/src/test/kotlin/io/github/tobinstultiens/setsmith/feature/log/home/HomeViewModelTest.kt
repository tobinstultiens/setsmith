package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.RelativeDay
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.HomeDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.SetsShown
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.MutableClock
import io.github.tobinstultiens.setsmith.navigation.HomeKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
import java.time.Duration
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val today = LocalDate.of(2026, 12, 2)
    private val chest = Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt())
    private val legs = Category(id = 2, name = "Legs", color = 0xFF1976D2.toInt())
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val unused = Exercise(id = 3, name = "Deadlift", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)

    private val clock = MutableClock("2026-12-02T23:30:00Z")
    private val settings = FakeSettingsRepository()
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, squat, unused))
    private val categories = FakeCategoryRepository(listOf(chest, legs))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        savedState: SavedStateHandle = SavedStateHandle(),
        key: HomeKey = HomeKey(),
    ): HomeViewModel {
        val viewModel =
            HomeViewModel(
                savedState,
                CurrentDate(clock),
                settings,
                workouts,
                exercises,
                categories,
                replaceExerciseIn(workouts, exercises),
                deleteExercisesIn(workouts),
                workoutTransfersIn(workouts),
                key,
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
    fun `a screen opened with a date shows it in its first state, not today`() =
        runTest {
            val target = today.minusDays(10)
            val viewModel =
                HomeViewModel(
                    SavedStateHandle(),
                    CurrentDate(clock),
                    settings,
                    workouts,
                    exercises,
                    categories,
                    replaceExerciseIn(workouts, exercises),
                    deleteExercisesIn(workouts),
                    workoutTransfersIn(workouts),
                    HomeKey(date = target.toString(), request = 1),
                )

            // Nothing has been collected yet: this is the very first state a screen would draw.
            assertEquals(target, viewModel.uiState.value.date)
            assertEquals(target, viewModel.uiState.first().date)
        }

    @Test
    fun `an opening date is applied once per request and the day navigated to is kept`() =
        runTest {
            val target = today.minusDays(10)
            val savedState = SavedStateHandle()
            val key = HomeKey(date = target.toString(), request = 1)
            val first = viewModel(savedState, key)
            first.onNextDay()

            // A rotation or a restored process builds a new ViewModel with the same key and saved state.
            val restored = viewModel(savedState, key)
            assertEquals(target.plusDays(1), restored.uiState.value.date)

            // A new request for the same date moves the screen back to it.
            val again = viewModel(savedState, key.copy(request = 2))
            assertEquals(target, again.uiState.value.date)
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

            workouts.updateSetValues(first.copy(weightKg = 85.0))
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
    fun `each exercise carries its own resolved weight unit`() =
        runTest {
            val pounds = Exercise(4, "Curl", 1, ExerciseType.WEIGHT_AND_REPS, weightUnit = ExerciseWeightUnit.POUNDS)
            val kilograms =
                Exercise(5, "Row", 1, ExerciseType.WEIGHT_AND_REPS, weightUnit = ExerciseWeightUnit.KILOGRAMS)
            exercises.addExercise(pounds)
            exercises.addExercise(kilograms)
            log(bench, 80.0, 8)
            log(pounds, 20.0, 10)
            log(kilograms, 60.0, 10)
            val viewModel = viewModel()

            fun units() =
                viewModel.uiState.value.exercises
                    .associate { it.name to it.weightUnits }
            assertEquals(
                mapOf("Bench Press" to UnitSystem.METRIC, "Curl" to UnitSystem.IMPERIAL, "Row" to UnitSystem.METRIC),
                units(),
            )

            settings.setUnitSystem(UnitSystem.IMPERIAL)

            assertEquals(
                mapOf("Bench Press" to UnitSystem.IMPERIAL, "Curl" to UnitSystem.IMPERIAL, "Row" to UnitSystem.METRIC),
                units(),
            )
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

    @Test
    fun `previous and next day move one day, also across a month and year`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onNextDay()
            assertEquals(today.plusDays(1), viewModel.uiState.value.date)
            viewModel.onPreviousDay()
            viewModel.onPreviousDay()
            assertEquals(today.minusDays(1), viewModel.uiState.value.date)

            viewModel.selectDate(LocalDate.of(2026, 12, 31))
            viewModel.onNextDay()
            assertEquals(LocalDate.of(2027, 1, 1), viewModel.uiState.value.date)
            viewModel.onPreviousDay()
            assertEquals(LocalDate.of(2026, 12, 31), viewModel.uiState.value.date)
        }

    @Test
    fun `with skip empty days off arrows ignore the days with workouts`() =
        runTest {
            log(bench, 80.0, 8, date = today.minusDays(5))
            log(bench, 80.0, 8, date = today.plusDays(5))
            val viewModel = viewModel()

            viewModel.onPreviousDay()
            assertEquals(today.minusDays(1), viewModel.uiState.value.date)
            viewModel.onNextDay()
            viewModel.onNextDay()
            assertEquals(today.plusDays(1), viewModel.uiState.value.date)
        }

    @Test
    fun `with skip empty days on arrows jump to the nearest workout day in that direction`() =
        runTest {
            settings.setSkipEmptyDays(true)
            log(bench, 80.0, 8, date = today.minusDays(5))
            log(bench, 80.0, 8, date = today.minusDays(2))
            log(bench, 80.0, 8, date = today.plusDays(4))
            val viewModel = viewModel()

            viewModel.onPreviousDay()
            assertEquals(today.minusDays(2), viewModel.uiState.value.date)
            viewModel.onPreviousDay()
            assertEquals(today.minusDays(5), viewModel.uiState.value.date)
            viewModel.onNextDay()
            assertEquals(today.minusDays(2), viewModel.uiState.value.date)
            viewModel.selectDate(today)
            viewModel.onNextDay()
            assertEquals(today.plusDays(4), viewModel.uiState.value.date)
        }

    @Test
    fun `with skip empty days on and no workout that way an arrow moves one day`() =
        runTest {
            settings.setSkipEmptyDays(true)
            log(bench, 80.0, 8, date = today.minusDays(5))
            val viewModel = viewModel()

            viewModel.onNextDay()
            assertEquals(today.plusDays(1), viewModel.uiState.value.date)

            viewModel.selectDate(today.minusDays(5))
            viewModel.onPreviousDay()
            assertEquals(today.minusDays(6), viewModel.uiState.value.date)
        }

    @Test
    fun `turning skip empty days on and off changes how the arrows behave`() =
        runTest {
            log(bench, 80.0, 8, date = today.minusDays(3))
            val viewModel = viewModel()

            settings.setSkipEmptyDays(true)
            viewModel.onPreviousDay()
            assertEquals(today.minusDays(3), viewModel.uiState.value.date)

            settings.setSkipEmptyDays(false)
            viewModel.onPreviousDay()
            assertEquals(today.minusDays(4), viewModel.uiState.value.date)
        }

    @Test
    fun `tapping the date returns to today`() =
        runTest {
            val viewModel = viewModel()
            viewModel.selectDate(today.minusDays(12))
            assertEquals(RelativeDay.OTHER, viewModel.uiState.value.relativeDay)

            viewModel.onTodayClick()

            assertEquals(today, viewModel.uiState.value.date)
            assertEquals(RelativeDay.TODAY, viewModel.uiState.value.relativeDay)
        }

    @Test
    fun `the selected day is kept in the saved state and restored from it`() =
        runTest {
            val savedState = SavedStateHandle()
            val viewModel = viewModel(savedState)
            viewModel.onPreviousDay()
            viewModel.onPreviousDay()

            // A new ViewModel with the saved state of the old one, as after the process was killed.
            val restored = viewModel(SavedStateHandle(savedState.keys().associateWith { savedState.get<Any>(it) }))

            assertEquals(today.minusDays(2), restored.uiState.value.date)
        }

    @Test
    fun `without saved state it opens today`() =
        runTest {
            assertEquals(today, viewModel(SavedStateHandle()).uiState.value.date)
        }

    @Test
    fun `after midnight the open day is no longer called today, but the selected day does not move`() =
        runTest {
            val viewModel = viewModel()
            assertEquals(RelativeDay.TODAY, viewModel.uiState.value.relativeDay)

            clock.advance(Duration.ofHours(1))
            advanceTimeBy(Duration.ofHours(1).toMillis())

            assertEquals(today, viewModel.uiState.value.date)
            assertEquals(RelativeDay.YESTERDAY, viewModel.uiState.value.relativeDay)

            viewModel.onNextDay()
            assertEquals(RelativeDay.TODAY, viewModel.uiState.value.relativeDay)
        }

    @Test
    fun `returning to the foreground on a later day updates the label, even if the timer did not run`() =
        runTest {
            val viewModel = viewModel()
            viewModel.selectDate(today.plusDays(1))
            assertEquals(RelativeDay.TOMORROW, viewModel.uiState.value.relativeDay)

            clock.advance(Duration.ofDays(1))
            viewModel.onScreenStarted()

            assertEquals(today.plusDays(1), viewModel.uiState.value.date)
            assertEquals(RelativeDay.TODAY, viewModel.uiState.value.relativeDay)
        }

    @Test
    fun `tapping the date after midnight goes to the new today`() =
        runTest {
            val viewModel = viewModel()
            clock.advance(Duration.ofHours(1))

            viewModel.onTodayClick()

            assertEquals(today.plusDays(1), viewModel.uiState.value.date)
            assertEquals(RelativeDay.TODAY, viewModel.uiState.value.relativeDay)
        }

    @Test
    fun `a day has no workout comment and no dialog until one is added`() =
        runTest {
            val state = viewModel().uiState.value

            assertNull(state.workoutComment)
            assertNull(state.commentDialog)
        }

    @Test
    fun `commenting the workout opens a dialog for the selected day and saving shows the comment`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onCommentWorkoutClick()
            assertEquals(WorkoutCommentDialogUi("", canDelete = false), viewModel.uiState.value.commentDialog)

            viewModel.onCommentSave("  Short on time\nskipped accessories ")

            assertEquals("Short on time\nskipped accessories", viewModel.uiState.value.workoutComment)
            assertNull(viewModel.uiState.value.commentDialog)
            assertEquals("Short on time\nskipped accessories", workouts.observeWorkoutComment(today).first()?.text)
        }

    @Test
    fun `the comment belongs to the day it was written on`() =
        runTest {
            log(bench, 80.0, 8)
            val viewModel = viewModel()
            viewModel.onCommentWorkoutClick()
            viewModel.onCommentSave("heavy day")

            viewModel.onNextDay()
            assertNull(viewModel.uiState.value.workoutComment)
            viewModel.onPreviousDay()

            assertEquals("heavy day", viewModel.uiState.value.workoutComment)
            assertNull(workouts.observeWorkoutComment(today.plusDays(1)).first())
        }

    @Test
    fun `a day with a comment but no sets shows the comment and is still empty`() =
        runTest {
            workouts.saveWorkoutComment(WorkoutComment(today, "rest day, walked"))

            val state = viewModel().uiState.value

            assertEquals("rest day, walked", state.workoutComment)
            assertTrue(state.isEmpty)
        }

    @Test
    fun `changing the comment fills the dialog with the stored text and replaces it`() =
        runTest {
            workouts.saveWorkoutComment(WorkoutComment(today, "short on time"))
            val viewModel = viewModel()

            viewModel.onCommentWorkoutClick()
            assertEquals(
                WorkoutCommentDialogUi("short on time", canDelete = true),
                viewModel.uiState.value.commentDialog,
            )
            viewModel.onCommentSave("felt strong")

            assertEquals("felt strong", viewModel.uiState.value.workoutComment)
        }

    @Test
    fun `saving blank text or choosing delete removes the comment`() =
        runTest {
            workouts.saveWorkoutComment(WorkoutComment(today, "short on time"))
            val viewModel = viewModel()
            viewModel.onCommentWorkoutClick()
            viewModel.onCommentSave("  \n ")
            assertNull(viewModel.uiState.value.workoutComment)
            assertNull(workouts.observeWorkoutComment(today).first())

            workouts.saveWorkoutComment(WorkoutComment(today, "again"))
            viewModel.onCommentWorkoutClick()
            viewModel.onCommentDelete()

            assertNull(viewModel.uiState.value.workoutComment)
            assertNull(workouts.observeWorkoutComment(today).first())
        }

    @Test
    fun `cancel keeps the stored comment and forgets the draft`() =
        runTest {
            workouts.saveWorkoutComment(WorkoutComment(today, "short on time"))
            val viewModel = viewModel()
            viewModel.onCommentWorkoutClick()
            viewModel.onCommentChange("something else")

            viewModel.onCommentDismiss()

            assertEquals("short on time", viewModel.uiState.value.workoutComment)
            assertNull(viewModel.uiState.value.commentDialog)
            viewModel.onCommentWorkoutClick()
            assertEquals(
                "short on time",
                viewModel.uiState.value.commentDialog
                    ?.text,
            )
        }

    @Test
    fun `the dialog, its text and the selected day survive the screen being recreated`() =
        runTest {
            val savedState = SavedStateHandle()
            val before = viewModel(savedState)
            before.selectDate(today.minusDays(3))
            before.onCommentWorkoutClick()
            before.onCommentChange("felt strong,\nslept 8 hours")

            val after = viewModel(savedState).uiState.value

            assertEquals(today.minusDays(3), after.date)
            assertEquals(WorkoutCommentDialogUi("felt strong,\nslept 8 hours", canDelete = false), after.commentDialog)
        }
}
