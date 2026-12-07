package io.github.tobinstultiens.setsmith.navigation

import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddDropUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.MarkPlannedSetDoneUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.RebuildPersonalRecordsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.completeSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.finishPlannedDropsUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerRoute
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.openExerciseList
import io.github.tobinstultiens.setsmith.feature.log.training.restTimerTools
import io.github.tobinstultiens.setsmith.shared.recordHistoryViewModel
import io.github.tobinstultiens.setsmith.shared.workoutExerciseDragHandleTag
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * Reordering, replacing and deleting exercises and sets of a day (LOG-07) through the real home screen, training
 * screen and exercise picker, on fakes.
 */
@OptIn(ExperimentalTestApi::class)
@Config(qualifiers = "w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class WorkoutOrderFlowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val day = LocalDate.of(2026, 12, 2)
    private val yesterday = day.minusDays(1)
    private val chest = Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt(), position = 0)
    private val legs = Category(id = 2, name = "Legs", color = 0xFF6D4C41.toInt(), position = 1)
    private val cardio = Category(id = 3, name = "Cardio", color = 0xFF1976D2.toInt(), position = 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val incline = Exercise(id = 2, name = "Incline Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 3, name = "Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val run = Exercise(id = 4, name = "Run", categoryId = 3, type = ExerciseType.DISTANCE_AND_TIME)
    private val settings = FakeSettingsRepository(initialMarkSetsComplete = true)
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, incline, squat, run))
    private val categories = FakeCategoryRepository(listOf(chest, legs, cardio))

    private fun log(
        exercise: Exercise,
        weightKg: Double,
        date: LocalDate = day,
        comment: String = "",
        completed: Boolean = false,
    ) = runBlocking {
        workouts.addSet(
            WorkoutSet(
                exerciseId = exercise.id,
                date = date,
                weightKg = weightKg,
                reps = 5,
                comment = comment,
                isCompleted = completed,
            ),
        )
    }

    private fun trainingViewModel(
        key: TrainingKey,
        rebuild: RebuildPersonalRecordsUseCase,
    ) = TrainingViewModel(
        key = key,
        savedState = SavedStateHandle(),
        settings = settings,
        workouts = workouts,
        exercises = exercises,
        getInitialValues = GetInitialSetValuesUseCase(workouts),
        saveSet = SaveSetUseCase(workouts, rebuild, FakeSetAutomation()),
        updateSet = UpdateSetUseCase(workouts, rebuild),
        deleteSet = DeleteSetUseCase(workouts, rebuild),
        reorderSets = ReorderSetsUseCase(workouts, rebuild),
        supersets = FakeSupersetRepository(workouts),
        completeSet = completeSetUseCase(workouts, FakeSetAutomation()),
        restTimerTools = restTimerTools(),
        addDrop = AddDropUseCase(workouts, settings, FakeSetAutomation()),
        markDone = MarkPlannedSetDoneUseCase(workouts, settings, FakeSetAutomation()),
        finishPlannedDrops = finishPlannedDropsUseCase(workouts, FakeSetAutomation()),
        history = FakeExerciseHistoryRepository(workouts),
    )

    private fun setContent() {
        val home =
            HomeViewModel(
                SavedStateHandle(),
                CurrentDate(fixedClock("2026-12-02T12:00:00Z")),
                settings,
                workouts,
                exercises,
                categories,
                replaceExerciseIn(workouts, exercises),
                deleteExercisesIn(workouts),
                workoutTransfersIn(workouts),
            )
        val rebuild = workouts.rebuildRecords()
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { key, onNavigate -> HomeRoute(onNavigate = onNavigate, key = key, viewModel = home) },
                    trainingViewModel = { key -> remember(key) { trainingViewModel(key, rebuild) } },
                    recordHistoryViewModel = { key -> remember(key) { recordHistoryViewModel(key.exerciseId) } },
                    // The real picker, limited as the key says, as the app's own wiring does.
                    exercisePicker = { key, onPicked, onBack, onNavigate ->
                        ExercisePickerRoute(
                            onExercisePicked = onPicked,
                            onNavigate = onNavigate,
                            onBack = onBack,
                            viewModel =
                                viewModel(key = key.toString()) {
                                    ExercisePickerViewModel(
                                        createSavedStateHandle(),
                                        ObserveCategoriesInOrderUseCase(categories, settings),
                                        exercises,
                                        settings,
                                        key.filter,
                                    )
                                },
                        )
                    },
                )
            }
        }
    }

    private fun dialogButton(text: String) = composeRule.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    /** Drags the row whose handle is [handle] to where the handle [target] is, up or down. */
    private fun dragTo(
        handle: SemanticsNodeInteraction,
        target: SemanticsNodeInteraction,
    ) {
        val distance = target.fetchSemanticsNode().boundsInRoot.top - handle.fetchSemanticsNode().boundsInRoot.top
        handle.performTouchInput {
            down(center)
            val direction = if (distance < 0) -1 else 1
            val step = (distance + direction * viewConfiguration.touchSlop) / 20
            repeat(20) { moveBy(Offset(0f, step)) }
            up()
        }
        composeRule.waitForIdle()
    }

    /** Presses and holds the set row [row], drags it to where the row [target] is, and lets go. */
    private fun dragSetTo(
        row: SemanticsNodeInteraction,
        target: SemanticsNodeInteraction,
    ) {
        val distance = target.fetchSemanticsNode().boundsInRoot.top - row.fetchSemanticsNode().boundsInRoot.top
        row.performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            val direction = if (distance < 0) -1 else 1
            val step = (distance + direction * viewConfiguration.touchSlop) / 20
            repeat(20) { moveBy(Offset(0f, step)) }
            up()
        }
        composeRule.waitForIdle()
    }

    private fun setIds(
        exercise: Exercise,
        date: LocalDate = day,
    ) = runBlocking { workouts.observeSetsOn(date, exercise.id).first().map { it.id } }

    private fun dayOrder(date: LocalDate = day): List<Long> {
        // A move reads the day's supersets before it writes; let it finish.
        composeRule.waitForIdle()
        return runBlocking { WorkoutOrder.exerciseIds(workouts.observeSetsOn(date).first()) }
    }

    /** The exercise names on the home screen, top to bottom. */
    private fun homeOrder(vararg names: String): List<String> =
        names.sortedBy {
            composeRule
                .onNodeWithText(it)
                .fetchSemanticsNode()
                .boundsInRoot.top
        }

    @Test
    fun `sets are dragged into a new order on the Track tab and renumbered, with comments and ticks staying`() {
        val first = log(bench, 60.0, comment = "Warm-up", completed = true)
        val second = log(bench, 70.0)
        val third = log(bench, 80.0)
        setContent()
        composeRule.onNodeWithText("Bench Press").performClick()

        // No reorder mode: the checkbox and the comment marker stay, and pressing and holding a row drags it.
        composeRule.onNodeWithContentDescription("Mark set 1 complete").assertIsDisplayed()
        composeRule.onNodeWithText("Reorder").assertDoesNotExist()

        dragSetTo(
            composeRule.onNodeWithContentDescription("3, 80 kg, 5 reps"),
            composeRule.onNodeWithContentDescription("1, 60 kg, 5 reps, Warm-up"),
        )
        assertEquals(listOf(third.id, first.id, second.id), setIds(bench))
        composeRule.onNodeWithContentDescription("1, 80 kg, 5 reps", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("2, 60 kg, 5 reps, Warm-up", substring = true).assertIsDisplayed()

        // TalkBack: the same moves as actions of the row.
        composeRule
            .onNodeWithContentDescription("1, 80 kg, 5 reps", substring = true)
            .performCustomAccessibilityActionWithLabel("Move set 1 down")
        assertEquals(listOf(first.id, third.id, second.id), setIds(bench))

        // The tick stayed with its set, now first again.
        composeRule.onNodeWithContentDescription("Mark set 1 complete").assertIsOn()
        composeRule.onNodeWithContentDescription("1, 60 kg, 5 reps, Warm-up", substring = true).assertIsDisplayed()
    }

    @Test
    fun `exercises are dragged in the Exercises panel, a tap still switches, and the home screen follows`() {
        log(squat, 100.0)
        log(bench, 80.0)
        log(incline, 30.0)
        setContent()
        assertEquals(
            listOf("Squat", "Bench Press", "Incline Press"),
            homeOrder("Bench Press", "Incline Press", "Squat"),
        )
        composeRule.onNodeWithText("Bench Press").performClick()

        composeRule.openExerciseList()
        dragTo(
            composeRule.onNodeWithTag(workoutExerciseDragHandleTag(incline.id), useUnmergedTree = true),
            composeRule.onNodeWithTag(workoutExerciseDragHandleTag(squat.id), useUnmergedTree = true),
        )
        assertEquals(listOf(incline.id, squat.id, bench.id), dayOrder())

        // A tap on a row still switches to that exercise.
        composeRule.onNode(hasText("Squat") and hasClickAction()).performClick()
        composeRule.onNodeWithContentDescription("1, 100 kg, 5 reps", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Reorder").assertDoesNotExist() // One set: nothing to reorder.

        // The switch replaced the bench press's screen (LOG-11), so one Back leaves training.
        composeRule.onNodeWithContentDescription("Back").performClick()
        assertEquals(
            listOf("Incline Press", "Squat", "Bench Press"),
            homeOrder("Bench Press", "Incline Press", "Squat"),
        )
    }

    @Test
    fun `a long press selects, taps select more, reorder stores the order and close leaves selection mode`() {
        log(squat, 100.0)
        log(bench, 80.0)
        log(incline, 30.0)
        setContent()

        composeRule.onNodeWithText("Squat").performTouchInput { longClick() }
        composeRule.onNodeWithText("1 selected").assertIsDisplayed()
        composeRule.onNodeWithText("Incline Press").performClick()
        composeRule.onNodeWithText("2 selected").assertIsDisplayed()
        composeRule.onNodeWithText("Replace").assertIsNotEnabled()

        composeRule.onNodeWithText("Reorder").performClick()
        composeRule.onNodeWithText("Order of the workout").assertIsDisplayed()
        dragTo(
            composeRule.onNodeWithTag(workoutExerciseDragHandleTag(bench.id), useUnmergedTree = true),
            composeRule.onNodeWithTag(workoutExerciseDragHandleTag(squat.id), useUnmergedTree = true),
        )
        assertEquals(listOf(bench.id, squat.id, incline.id), dayOrder())
        composeRule
            .onNode(hasText("Incline Press") and hasClickAction().not())
            .performCustomAccessibilityActionWithLabel("Move Incline Press up")
        assertEquals(listOf(bench.id, incline.id, squat.id), dayOrder())
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNodeWithText("2 selected").assertIsDisplayed()
        assertEquals(
            listOf("Bench Press", "Incline Press", "Squat"),
            homeOrder("Bench Press", "Incline Press", "Squat"),
        )

        // Close: the usual top bar, and a tap opens the exercise again.
        composeRule.onNodeWithContentDescription("Close selection").performClick()
        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("Squat").performClick()
        composeRule.onNodeWithText("Reorder").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("1, 100 kg, 5 reps", substring = true).assertIsDisplayed()
    }

    @Test
    fun `replace offers only exercises of the same type and moves this day's sets with comments and ticks`() {
        val paused = log(bench, 80.0, comment = "Paused")
        val ticked = log(bench, 82.5, completed = true)
        log(squat, 100.0)
        val earlier = log(bench, 75.0, date = yesterday)
        setContent()

        composeRule.onNodeWithText("Bench Press").performTouchInput { longClick() }
        composeRule.onNodeWithText("Replace").performClick()
        composeRule.onNodeWithText("Choose exercise").assertIsDisplayed()
        composeRule.onNodeWithText("Only exercises of the same type are shown.").assertIsDisplayed()

        // Running is another type and the bench press is the one being replaced: neither is offered.
        composeRule.onNodeWithText("Cardio").performClick()
        composeRule.onNodeWithText("No exercises in this category.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Chest").performClick()
        composeRule.onNodeWithText("Bench Press").assertDoesNotExist()
        composeRule.onNodeWithText("Incline Press").performClick()

        // Back home: the incline press in the bench press's place, selection mode over.
        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("Bench Press").assertDoesNotExist()
        assertEquals(listOf("Incline Press", "Squat"), homeOrder("Squat", "Incline Press"))
        val moved = runBlocking { workouts.observeSetsOn(day, incline.id).first() }
        assertEquals(listOf(paused.id, ticked.id), moved.map { it.id })
        assertEquals(listOf("Paused", ""), moved.map { it.comment })
        assertEquals(listOf(false, true), moved.map { it.isCompleted })
        assertEquals("other days are untouched", listOf(earlier.id), setIds(bench, yesterday))
    }

    @Test
    fun `delete states the counts, can be cancelled, and removes only this day's sets of the selected exercises`() {
        log(squat, 100.0, comment = "Belt")
        log(squat, 105.0)
        log(bench, 80.0)
        log(incline, 30.0)
        val earlier = log(squat, 95.0, date = yesterday)
        runBlocking { workouts.saveWorkoutComment(WorkoutComment(day, "Good session")) }
        setContent()

        composeRule.onNodeWithText("Squat").performTouchInput { longClick() }
        composeRule.onNodeWithText("Bench Press").performClick()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule
            .onNodeWithText("2 exercises with 3 sets of this day will be deleted", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("The comment on 1 of them is deleted with it", substring = true).assertIsDisplayed()

        dialogButton("Cancel").performClick()
        composeRule.onNodeWithText("2 selected").assertIsDisplayed()
        assertEquals(listOf(squat.id, bench.id, incline.id), dayOrder())

        composeRule.onNodeWithText("Delete").performClick()
        dialogButton("Delete").performClick()

        composeRule.onNodeWithText("Today").assertIsDisplayed()
        composeRule.onNodeWithText("Squat").assertDoesNotExist()
        composeRule.onNodeWithText("Good session").assertIsDisplayed()
        assertEquals(listOf(incline.id), dayOrder())
        assertEquals(listOf(earlier.id), setIds(squat, yesterday))
        assertTrue(runBlocking { workouts.observeWorkoutComment(day).first() } != null)
    }
}
