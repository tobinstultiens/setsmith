package io.github.tobinstultiens.setsmith.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddDropUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyWorkoutUseCase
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
import io.github.tobinstultiens.setsmith.feature.log.copy.CopyWorkoutRoute
import io.github.tobinstultiens.setsmith.feature.log.copy.CopyWorkoutViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.copySupersetEntryTag
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.feature.log.move.MoveWorkoutRoute
import io.github.tobinstultiens.setsmith.feature.log.move.MoveWorkoutViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.GraphViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingRoute
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.openExerciseList
import io.github.tobinstultiens.setsmith.feature.log.training.restTimerTools
import io.github.tobinstultiens.setsmith.feature.progress.calendar.CalendarRoute
import io.github.tobinstultiens.setsmith.feature.progress.calendar.CalendarViewModel
import io.github.tobinstultiens.setsmith.shared.SUPERSET_NAME_FIELD_TAG
import io.github.tobinstultiens.setsmith.shared.recordHistoryViewModel
import io.github.tobinstultiens.setsmith.shared.supersetBarTag
import io.github.tobinstultiens.setsmith.shared.supersetDragHandleTag
import io.github.tobinstultiens.setsmith.shared.supersetHeaderTag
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
 * Supersets (LOG-11) end to end in the app's navigation with the real home screen, training screen, calendar and
 * copy screen on shared fakes: grouping and seeing the bar and name on home and in the "Exercises" sheet, following
 * the jump round and round and leaving training with one Back, the editor down to the superset dissolving itself,
 * "Copy superset", and copying and moving a workout with a superset.
 */
@Config(qualifiers = "w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class SupersetFlowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val clock = fixedClock("2026-12-02T12:00:00Z")
    private val today = LocalDate.of(2026, 12, 2)
    private val source = LocalDate.of(2026, 11, 30)
    private val tomorrow = today.plusDays(1)
    private val settings = FakeSettingsRepository()
    private val categories =
        FakeCategoryRepository(listOf(Category(id = 1, name = "Strength", color = 0, position = 0)))
    private val squat = Exercise(id = 1, name = "Squat", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val bench = Exercise(id = 2, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val row = Exercise(id = 3, name = "Row", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val curl = Exercise(id = 4, name = "Curl", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val all = listOf(squat, bench, row, curl)
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(all, sharedWorkouts = workouts)
    private val typeOf = { id: Long -> all.firstOrNull { it.id == id }?.type }
    private val supersets = FakeSupersetRepository(workouts, typeOf)
    private val transfers = FakeWorkoutTransferRepository(workouts, typeOf)

    private fun log(
        exercise: Exercise,
        weightKg: Double,
        date: LocalDate = today,
    ) = runBlocking {
        workouts.addSet(WorkoutSet(exerciseId = exercise.id, date = date, weightKg = weightKg, reps = 5))
    }

    private fun group(
        vararg members: Exercise,
        name: String = "Trio",
        date: LocalDate = today,
    ): Long =
        runBlocking {
            supersets.createSuperset(date, members.map { it.id }, SupersetSettings(name, CategoryRules.palette[4]))
            workouts.allSupersets.last().id
        }

    /** The Graph tab's ViewModel of each training screen opened, by its exercise. */
    private val graphs = mutableMapOf<Long, GraphViewModel>()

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
        supersets = supersets,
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
                CurrentDate(clock),
                settings,
                workouts,
                exercises,
                categories,
                replaceExerciseIn(workouts, exercises),
                deleteExercisesIn(workouts),
                workoutTransfersIn(workouts, exercises, transfers, supersets),
            )
        val rebuild = workouts.rebuildRecords()
        composeRule.setContent {
            SetsmithTheme {
                SetsmithNavDisplay(
                    home = { key, onNavigate -> HomeRoute(onNavigate = onNavigate, key = key, viewModel = home) },
                    training = { key, onBack, onNavigate ->
                        TrainingRoute(
                            key = key,
                            recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
                            onBack = onBack,
                            onNavigate = onNavigate,
                            viewModel = remember(key) { trainingViewModel(key, rebuild) },
                            graphViewModel = {
                                remember(key) {
                                    GraphViewModel(key, SavedStateHandle(), settings, exercises, clock).also {
                                        graphs[key.exerciseId] = it
                                    }
                                }
                            },
                        )
                    },
                    calendar = {
                        key,
                        onGoToDay,
                        onPicked,
                        _,
                        onBack,
                        ->
                        TestCalendar(key, onGoToDay, onPicked, onBack)
                    },
                    copyWorkout = { key, onBack -> TestCopy(key, onBack) },
                    moveWorkout = { key, onBack, onNavigate, onMove -> TestMove(key, onBack, onNavigate, onMove) },
                )
            }
        }
    }

    @Composable
    private fun TestCalendar(
        key: CalendarKey,
        onGoToDay: (String) -> Unit,
        onPicked: (String) -> Unit,
        onBack: () -> Unit,
    ) = CalendarRoute(
        key,
        onGoToDay,
        onPicked,
        {},
        onBack,
        viewModel(key = key.toString()) {
            CalendarViewModel(
                key,
                createSavedStateHandle(),
                CurrentDate(clock),
                settings,
                workouts,
                workouts,
                exercises,
                ObserveCategoriesInOrderUseCase(categories, settings),
                supersets,
                FakeWorkoutTimeRepository(workouts),
            )
        },
    )

    @Composable
    private fun TestMove(
        key: MoveWorkoutKey,
        onBack: () -> Unit,
        onNavigate: (NavKey) -> Unit,
        onMove: (MoveRequest) -> Unit,
    ) = MoveWorkoutRoute(
        key = key,
        onBack = onBack,
        onNavigate = onNavigate,
        onMove = onMove,
        viewModel =
            viewModel(key = key.toString()) {
                MoveWorkoutViewModel(
                    createSavedStateHandle(),
                    settings,
                    workouts,
                    exercises,
                    FakeWorkoutTimeRepository(workouts),
                    key,
                )
            },
    )

    @Composable
    private fun TestCopy(
        key: CopyWorkoutKey,
        onBack: () -> Unit,
    ) = CopyWorkoutRoute(
        key = key,
        onBack = onBack,
        viewModel =
            viewModel(key = key.toString()) {
                CopyWorkoutViewModel(
                    createSavedStateHandle(),
                    settings,
                    workouts,
                    exercises,
                    supersets,
                    CopyWorkoutUseCase(transfers, exercises),
                    key,
                )
            },
    )

    private fun menu(item: String) {
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText(item).performClick()
    }

    private fun dialog(text: String): SemanticsNodeInteraction =
        composeRule.onNode(hasText(text, substring = true) and hasAnyAncestor(isDialog()))

    /** Taps [date] in the calendar in pick mode, which opens on the selected day's month. */
    private fun pick(date: LocalDate) {
        composeRule.onNodeWithText("Pick a date").assertIsDisplayed()
        if (composeRule.onAllNodesWithTag("calendar-day-$date").fetchSemanticsNodes().isEmpty()) {
            composeRule.onNodeWithContentDescription("Previous month").performClick()
        }
        composeRule.onNodeWithTag("calendar-day-$date").performClick()
    }

    /** Runs [action] and checks that the snackbar with [text] shows, holding the clock so it does not time out. */
    private fun assertSnackbar(
        text: String,
        action: () -> Unit,
    ) {
        composeRule.mainClock.autoAdvance = false
        action()
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNodeWithText(text).assertIsDisplayed()
        composeRule.mainClock.autoAdvance = true
    }

    /** The superset name row, as TalkBack reads it: "Superset Trio, 3 exercises". */
    private fun header(
        name: String,
        count: Int,
    ) = composeRule.onNodeWithContentDescription("Superset $name, $count exercises")

    private fun dayOrder(date: LocalDate = today): List<Long> {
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

    private fun save() {
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()
    }

    private fun assertTraining(exercise: Exercise) {
        composeRule.onNodeWithText(exercise.name).assertIsDisplayed()
        all.filter { it != exercise }.forEach { composeRule.onNodeWithText(it.name).assertDoesNotExist() }
    }

    @Test
    fun `two exercises are grouped and show the bar and the name on home and in the exercises sheet`() {
        log(squat, 100.0)
        log(bench, 80.0)
        log(row, 60.0)
        setContent()

        composeRule.onNodeWithText("Squat").performTouchInput { longClick() }
        composeRule.onNodeWithText("Row").performClick()
        composeRule
            .onNodeWithText("Superset groups two or more exercises that are in no superset", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("Superset").performClick()

        dialog("New superset").assertIsDisplayed()
        composeRule.onNodeWithTag(SUPERSET_NAME_FIELD_TAG).assertTextContains("Superset 1")
        composeRule.onNodeWithContentDescription("Cyan").performClick()
        dialog("Create").performClick()

        // Home: the name above the first member, the bar beside both, the members next to each other.
        header("Superset 1", 2).assertIsDisplayed()
        composeRule.onNodeWithTag(supersetBarTag(squat.id)).assertIsDisplayed()
        composeRule.onNodeWithTag(supersetBarTag(row.id)).assertIsDisplayed()
        composeRule.onAllNodesWithTag(supersetBarTag(bench.id)).fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
        composeRule.onNode(hasStateDescription("In superset Superset 1") and hasText("Squat")).assertExists()
        assertEquals(listOf("Squat", "Row", "Bench Press"), homeOrder("Bench Press", "Row", "Squat"))
        assertEquals(listOf(squat.id, row.id, bench.id), dayOrder())
        val stored = workouts.allSupersets.single()
        assertEquals(CategoryRules.palette[5], stored.color)

        // The sheet: the same block with its own handle.
        composeRule.onNodeWithText("Bench Press").performClick()
        composeRule.openExerciseList()
        header("Superset 1", 2).assertIsDisplayed()
        composeRule.onNodeWithTag(supersetDragHandleTag(stored.id), useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag(supersetBarTag(row.id)).assertIsDisplayed()
        composeRule.onNode(hasStateDescription("In superset Superset 1") and hasText("Row")).assertExists()
    }

    @Test
    fun `saving follows the jump round and round, a record notice comes along, and one back leaves training`() {
        log(squat, 100.0)
        log(bench, 80.0)
        log(row, 60.0)
        group(squat, bench, row)
        setContent()

        composeRule.onNodeWithText("Squat").performClick()
        assertTraining(squat)
        // A heavier squat is a record: its notice is still seen, on the bench press the jump goes to.
        composeRule.onNodeWithContentDescription("Increase Weight (kg)").performClick()
        assertSnackbar("New personal record: Squat") { composeRule.onNodeWithText("Save").performClick() }
        assertTraining(bench)
        repeat(3) { round ->
            if (round > 0) {
                save()
                assertTraining(bench)
            }
            save()
            assertTraining(row)
            save()
            assertTraining(squat)
        }
        assertEquals(listOf(4, 4, 4), listOf(squat, bench, row).map { setsOf(it).size })

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Today").assertIsDisplayed()

        // The jump switched off in the editor: saving stays on the exercise.
        header("Trio", 3).performClick()
        dialog("Jump between exercises").performClick()
        dialog("Save").performClick()
        assertTrue(!workouts.allSupersets.single().jumpBetweenExercises)
        composeRule.onNodeWithText("Bench Press").performClick()
        save()
        assertTraining(bench)
        assertEquals(5, setsOf(bench).size)
    }

    @Test
    fun `after a jump or a switch from the sheet the graph tab shows the new exercise`() {
        log(squat, 100.0)
        log(bench, 80.0)
        log(row, 60.0)
        group(squat, bench)
        setContent()

        composeRule.onNodeWithText("Squat").performClick()
        assertGraphOf(squat)

        // The jump replaces the screen: the bench press's own Graph tab, not the squat's.
        composeRule.onNodeWithText("Track").performClick()
        save()
        assertTraining(bench)
        assertGraphOf(bench)

        // So does a switch from the "Exercises" sheet.
        composeRule.openExerciseList()
        composeRule.onNode(hasText("Row") and hasClickAction()).performClick()
        assertTraining(row)
        assertGraphOf(row)

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Today").assertIsDisplayed()
    }

    private fun assertGraphOf(exercise: Exercise) {
        composeRule.onNodeWithText("Graph").performClick()
        composeRule.waitForIdle()
        val graph = graphs.getValue(exercise.id).uiState.value
        assertEquals(exercise.name, graph.exerciseName)
        assertTrue(graph.hasSets)
    }

    private fun setsOf(exercise: Exercise) =
        workouts.allSets.filter { it.exerciseId == exercise.id && it.date == today }

    @Test
    fun `the editor renames and recolours, and removing members ends with the superset dissolving itself`() {
        log(squat, 100.0)
        log(bench, 80.0)
        log(row, 60.0)
        log(curl, 20.0)
        group(squat, bench, row)
        setContent()

        header("Trio", 3).performClick()
        dialog("Edit superset").assertIsDisplayed()
        composeRule.onNodeWithTag(SUPERSET_NAME_FIELD_TAG).performTextReplacement("Legs and back")
        composeRule.onNodeWithContentDescription("Green").performClick()
        dialog("Save").performClick()
        header("Legs and back", 3).assertIsDisplayed()
        assertEquals(CategoryRules.palette[6], workouts.allSupersets.single().color)

        header("Legs and back", 3).performClick()
        composeRule.onNodeWithContentDescription("Remove Squat from the superset").performClick()
        header("Legs and back", 2).assertIsDisplayed()
        assertEquals(listOf(bench.id, row.id, squat.id, curl.id), dayOrder())
        composeRule.onAllNodesWithTag(supersetBarTag(squat.id)).fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }

        composeRule.onNodeWithContentDescription("Remove Row from the superset").performClick()
        // Fewer than two members: the superset is gone, and so are its editor and its marks on home.
        dialog("Edit superset").assertDoesNotExist()
        composeRule.onNodeWithTag(supersetHeaderTag(workouts.allSupersets.firstOrNull()?.id ?: 1)).assertDoesNotExist()
        assertTrue(workouts.allSupersets.isEmpty())
        assertEquals(listOf(bench.id, row.id, squat.id, curl.id), dayOrder())
        assertEquals(listOf("Bench Press", "Row", "Squat", "Curl"), homeOrder("Curl", "Squat", "Row", "Bench Press"))
    }

    @Test
    fun `copy superset adds a superset of a recent workout with its sets to the day`() {
        log(row, 55.0, date = source)
        log(curl, 18.0, date = source)
        log(curl, 19.0, date = source)
        group(row, curl, name = "Pull pair", date = source)
        log(squat, 100.0)
        setContent()

        menu("Copy superset")
        dialog("Pull pair").assertIsDisplayed()
        dialog("Row, Curl").assertIsDisplayed()
        dialog("Nov 30, 2026").assertIsDisplayed()
        assertSnackbar("Superset copied with 3 sets") {
            composeRule.onNodeWithTag(copySupersetEntryTag(workouts.allSupersets.single().id)).performClick()
        }

        header("Pull pair", 2).assertIsDisplayed()
        assertEquals(listOf(squat.id, row.id, curl.id), dayOrder())
        val copied = workouts.supersetsOn(today).single()
        assertEquals(listOf(row.id, curl.id), copied.exerciseIds)
        assertEquals(listOf(55.0, 18.0, 19.0), setsOf(row).map { it.weightKg } + setsOf(curl).map { it.weightKg })
    }

    @Test
    fun `copy workout and move workout keep the superset`() {
        log(bench, 80.0, date = source)
        log(row, 60.0, date = source)
        log(curl, 20.0, date = source)
        group(bench, row, name = "Push pull", date = source)
        setContent()

        menu("Copy workout")
        pick(source)
        composeRule.onNodeWithText("Copy 3 sets").performClick()
        composeRule.onNodeWithText("Today").assertIsDisplayed()
        header("Push pull", 2).assertIsDisplayed()
        val copied = workouts.supersetsOn(today).single()
        assertEquals(listOf(bench.id, row.id), copied.exerciseIds)
        assertEquals("the source keeps its own", 1, workouts.supersetsOn(source).size)

        menu("Move workout")
        // GAP-02: the review lists the day, everything ticked; the date is the next step.
        composeRule.onNodeWithText("Choose date").performClick()
        pick(tomorrow)
        composeRule.waitForIdle()
        header("Push pull", 2).assertIsDisplayed()
        assertTrue(workouts.supersetsOn(today).isEmpty())
        val moved = workouts.supersetsOn(tomorrow).single()
        assertEquals("moved as it was", copied.copy(date = tomorrow), moved)
    }
}
