package io.github.tobinstultiens.setsmith.navigation

import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.FileUriExposedException
import android.os.TransactionTooLargeException
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeGoalRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.usecase.AddDropUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopySetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.FakeSetAutomation
import io.github.tobinstultiens.setsmith.core.domain.usecase.GetInitialSetValuesUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.MarkPlannedSetDoneUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReorderSetsUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveCategoryUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveExerciseUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.UpdateSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.completeSetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.finishPlannedDropsUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.exercises.ExerciseEditorRoute
import io.github.tobinstultiens.setsmith.feature.exercises.ExerciseEditorViewModel
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerRoute
import io.github.tobinstultiens.setsmith.feature.log.picker.ExercisePickerViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.HistoryViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingRoute
import io.github.tobinstultiens.setsmith.feature.log.training.TrainingViewModel
import io.github.tobinstultiens.setsmith.feature.log.training.openLink
import io.github.tobinstultiens.setsmith.feature.log.training.restTimerTools
import io.github.tobinstultiens.setsmith.shared.recordHistoryViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The panel's note for a stored link the link rule refuses (#73). */
private const val CANNOT_OPEN_NOTE =
    "This link cannot be opened: only complete web addresses starting with http:// or https:// can. " +
        "Use Edit to correct or remove it."

/**
 * An exercise's permanent extras end to end (EXR-03): what the editor stores is what the training screen and the
 * picker show, on the real screens with fakes behind them.
 */
@Config(qualifiers = "w400dp-h900dp")
@RunWith(RobolectricTestRunner::class)
class ExerciseExtrasFlowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val chest = Category(id = 1, name = "Chest", color = 0xFFD32F2F.toInt())
    private val legs = Category(id = 2, name = "Legs", color = 0xFF1976D2.toInt())
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val press =
        Exercise(
            id = 2,
            name = "Overhead Press",
            categoryId = 1,
            type = ExerciseType.WEIGHT_AND_REPS,
            weightUnit = ExerciseWeightUnit.POUNDS,
        )
    private val squat = Exercise(id = 3, name = "Squat", categoryId = 2, type = ExerciseType.WEIGHT_AND_REPS)
    private val categories = FakeCategoryRepository(listOf(chest, legs))

    // A metric app: the press is logged in pounds all the same.
    private val settings = FakeSettingsRepository(initialUnitSystem = UnitSystem.METRIC)
    private val workouts = FakeWorkoutRepository()
    private val exercises = FakeExerciseRepository(listOf(bench, press, squat), sharedWorkouts = workouts)

    // The four schemes the issue names (#73): never handed to the system when they are stored.
    private val badStoredLinks =
        listOf(
            "javascript:alert(document.cookie)",
            "intent://scan/#Intent;scheme=zxing;package=com.example;end",
            "content://com.android.contacts/contacts",
            "file:///sdcard/Download/video.mp4",
        )

    private fun field(label: String) = composeRule.onNode(hasSetTextAction() and hasText(label))

    /** The editor of [exercise]; saving it opens its training screen, as going back to it would. */
    private fun editThenTrain(exercise: Exercise) {
        val editor =
            ExerciseEditorViewModel(
                key = ExerciseEditorKey(exerciseId = exercise.id),
                exercises = exercises,
                orderedCategories = ObserveCategoriesInOrderUseCase(categories, settings),
                settings = settings,
                saveExercise = SaveExerciseUseCase(exercises, categories, settings, FakeGoalRepository(exercises)),
                saveCategory = SaveCategoryUseCase(categories),
                savedState = SavedStateHandle(),
            )
        val key = TrainingKey(exercise.id, "2026-12-02")
        composeRule.setContent {
            SetsmithTheme {
                var editing by remember { mutableStateOf(true) }
                if (editing) {
                    ExerciseEditorRoute(editor, onBack = { editing = false })
                } else {
                    TrainingRoute(
                        key = key,
                        recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
                        onBack = {},
                        onNavigate = {},
                        viewModel = remember { trainingViewModel(key) },
                        historyViewModel = {
                            remember {
                                HistoryViewModel(
                                    key = key,
                                    savedState = SavedStateHandle(),
                                    settings = settings,
                                    history = FakeExerciseHistoryRepository(workouts),
                                    exercises = exercises,
                                    copySets =
                                        CopySetsUseCase(
                                            SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
                                        ),
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    private fun trainingViewModel(
        key: TrainingKey,
        exercises: FakeExerciseRepository = this.exercises,
    ) = TrainingViewModel(
        key = key,
        savedState = SavedStateHandle(),
        settings = settings,
        workouts = workouts,
        exercises = exercises,
        getInitialValues = GetInitialSetValuesUseCase(workouts),
        saveSet = SaveSetUseCase(workouts, workouts.rebuildRecords(), FakeSetAutomation()),
        updateSet = UpdateSetUseCase(workouts, workouts.rebuildRecords()),
        deleteSet = DeleteSetUseCase(workouts, workouts.rebuildRecords()),
        reorderSets = ReorderSetsUseCase(workouts, workouts.rebuildRecords()),
        supersets = FakeSupersetRepository(workouts),
        completeSet = completeSetUseCase(workouts, FakeSetAutomation()),
        restTimerTools = restTimerTools(),
        addDrop = AddDropUseCase(workouts, settings, FakeSetAutomation()),
        markDone = MarkPlannedSetDoneUseCase(workouts, settings, FakeSetAutomation()),
        finishPlannedDrops = finishPlannedDropsUseCase(workouts, FakeSetAutomation()),
        history = FakeExerciseHistoryRepository(workouts),
    )

    @Test
    fun `notes and a link from the editor highlight the training screen's action and its panel opens the link`() {
        editThenTrain(bench)
        // A link that is not a web address is refused at the field and Save stays off.
        field("Link").performTextReplacement("javascript:alert(1)")
        composeRule
            .onNodeWithText("Only web addresses starting with http:// or https:// can be linked.")
            .assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Save").assertIsNotEnabled()

        field("Notes").performTextReplacement("Elbows tucked")
        field("Link").performTextReplacement("https://example.com/bench")
        composeRule.onNodeWithContentDescription("Save").performClick()

        // The training screen: the action is highlighted, and the panel opens only when tapped.
        composeRule.onNodeWithContentDescription("Notes (this exercise has notes)").assertIsDisplayed()
        composeRule.onNodeWithText("Elbows tucked").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Notes (this exercise has notes)").performClick()
        composeRule.onNodeWithText("Elbows tucked").assertIsDisplayed()
        composeRule.onNodeWithText("https://example.com/bench").assertIsDisplayed()

        // "Open link" hands the address to the system: a plain "view" of a web address, nothing fetched here.
        composeRule.onNodeWithText("Open link").performClick()
        val started = shadowOf(composeRule.activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, started.action)
        assertEquals(Uri.parse("https://example.com/bench"), started.data)
        assertTrue(started.hasCategory(Intent.CATEGORY_BROWSABLE))
        composeRule.onNodeWithText("No app on this device can open this link.").assertDoesNotExist()

        // Edit in place, with the editor's rule for the link.
        composeRule.onNodeWithText("Edit").performClick()
        field("Link").performTextReplacement("example.com")
        composeRule
            .onNodeWithText("Only web addresses starting with http:// or https:// can be linked.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Save notes").assertIsNotEnabled()
        field("Link").performTextReplacement("https://example.com/bench-2")
        field("Notes").performTextReplacement("Elbows tucked, pause")
        composeRule.onNodeWithText("Save notes").performClick()
        composeRule.onNodeWithText("Elbows tucked, pause").assertIsDisplayed()
        assertEquals(
            bench.copy(notes = "Elbows tucked, pause", link = "https://example.com/bench-2"),
            runBlocking { exercises.getExercise(bench.id) },
        )
    }

    @Test
    fun `a link typed in capitals is stored and opened with a lower-case scheme and host`() {
        editThenTrain(bench)
        field("Link").performTextReplacement("HTTPS://Example.COM/Bench?V=AbC")
        composeRule.onNodeWithContentDescription("Save").performClick()
        assertEquals("https://example.com/Bench?V=AbC", runBlocking { exercises.getExercise(bench.id) }!!.link)

        composeRule.onNodeWithContentDescription("Notes (this exercise has notes)").performClick()
        composeRule.onNodeWithText("Open link").performClick()
        val data = shadowOf(composeRule.activity).nextStartedActivity.data!!
        assertEquals("https", data.scheme)
        assertEquals("example.com", data.host)
        assertEquals("/Bench", data.path)
        assertEquals("V=AbC", data.query)
    }

    @Test
    fun `a link stored in capitals another way still opens with a lower-case scheme and host`() {
        // As a restored backup could hold it: written to the database without going through the editor.
        val stored = squat.copy(link = "HTTP://WWW.Example.COM/Squat#T=1M")
        val key = TrainingKey(squat.id, "2026-12-02")
        val viewModel = trainingViewModel(key, FakeExerciseRepository(listOf(stored), sharedWorkouts = workouts))
        composeRule.setContent {
            SetsmithTheme {
                TrainingRoute(
                    key = key,
                    recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
                    onBack = {},
                    onNavigate = {},
                    viewModel = remember { viewModel },
                    historyViewModel = { error("not shown") },
                )
            }
        }
        composeRule.onNodeWithContentDescription("Notes (this exercise has notes)").performClick()
        composeRule.onNodeWithText("Open link").performClick()
        val data = shadowOf(composeRule.activity).nextStartedActivity.data!!
        assertEquals("http", data.scheme)
        assertEquals("www.example.com", data.host)
        assertEquals("/Squat", data.path)
        assertEquals("T=1M", data.fragment)
    }

    @Test
    fun `an exercise without notes shows the plain action and an empty panel`() {
        val key = TrainingKey(squat.id, "2026-12-02")
        composeRule.setContent {
            SetsmithTheme {
                TrainingRoute(
                    key = key,
                    recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
                    onBack = {},
                    onNavigate = {},
                    viewModel = remember { trainingViewModel(key) },
                    historyViewModel = { error("not shown") },
                )
            }
        }
        composeRule.onNodeWithContentDescription("Notes (this exercise has notes)").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Notes").performClick()
        composeRule.onNodeWithText("No notes or link yet.").assertIsDisplayed()
        composeRule.onNodeWithText("Open link").assertDoesNotExist()
    }

    @Test
    fun `a link nothing can open is reported instead of crashing`() {
        val nothingOpensLinks =
            object : ContextWrapper(composeRule.activity) {
                override fun startActivity(intent: Intent?): Unit = throw ActivityNotFoundException()
            }
        assertFalse(openLink(nothingOpensLinks, "https://example.com"))
        assertTrue(openLink(composeRule.activity, "https://example.com"))
    }

    @Test
    fun `whatever starting the activity throws is reported instead of crashing`() {
        val failures =
            listOf(
                SecurityException("not exported"),
                FileUriExposedException("file:///sdcard/x exposed beyond app through Intent.getData()"),
                RuntimeException("Failure from system", TransactionTooLargeException()),
                IllegalArgumentException("unknown"),
            )
        for (failure in failures) {
            val failing =
                object : ContextWrapper(composeRule.activity) {
                    override fun startActivity(intent: Intent?): Unit = throw failure
                }
            assertFalse(failure.toString(), openLink(failing, "https://example.com/bench"))
        }
    }

    @Test
    fun `the Route's opening path starts nothing for a stored link the rule refuses`() {
        val asked = mutableListOf<Intent?>()
        val recording =
            object : ContextWrapper(composeRule.activity) {
                override fun startActivity(intent: Intent?) {
                    asked += intent
                }
            }
        val refused = badStoredLinks + listOf("data:text/html,<b>hi</b>", "/relative/path", "", "https://exa mple.com")
        for (link in refused) {
            assertFalse(link, openLink(recording, link))
            assertFalse(link, openLink(composeRule.activity, link))
        }
        assertEquals(emptyList<Intent?>(), asked)
        assertNull(shadowOf(composeRule.activity).nextStartedActivity)

        // A valid link stored in capitals still opens, with the scheme and host lower-cased.
        assertTrue(openLink(recording, "HTTPS://Example.COM/Bench"))
        assertEquals(Uri.parse("https://example.com/Bench"), asked.single()!!.data)
    }

    @Test
    fun `a stored javascript link is shown as text and cannot be opened until it is corrected`() =
        badStoredLinkIsTextUntilCorrected("javascript:alert(document.cookie)")

    @Test
    fun `a stored intent link is shown as text and cannot be opened until it is corrected`() =
        badStoredLinkIsTextUntilCorrected("intent://scan/#Intent;scheme=zxing;package=com.example;end")

    @Test
    fun `a stored content link is shown as text and cannot be opened until it is corrected`() =
        badStoredLinkIsTextUntilCorrected("content://com.android.contacts/contacts")

    @Test
    fun `a stored file link is shown as text and cannot be opened until it is corrected`() =
        badStoredLinkIsTextUntilCorrected("file:///sdcard/Download/video.mp4")

    /**
     * An exercise whose stored [link] the rule refuses, as a restored backup could hold it: the panel shows it as text
     * with the note and no "Open link", nothing is started, and "Edit" replaces it with a valid link that then opens.
     */
    private fun badStoredLinkIsTextUntilCorrected(link: String) {
        val restored = FakeExerciseRepository(listOf(squat.copy(link = link)), sharedWorkouts = workouts)
        val key = TrainingKey(squat.id, "2026-12-02")
        val viewModel = trainingViewModel(key, restored)
        composeRule.setContent {
            SetsmithTheme {
                TrainingRoute(
                    key = key,
                    recordHistoryViewModel = { remember { recordHistoryViewModel(key.exerciseId) } },
                    onBack = {},
                    onNavigate = {},
                    viewModel = remember { viewModel },
                    historyViewModel = { error("not shown") },
                )
            }
        }
        composeRule.onNodeWithContentDescription("Notes (this exercise has notes)").performClick()
        composeRule.onNodeWithText(link).assertIsDisplayed()
        composeRule.onNodeWithText(CANNOT_OPEN_NOTE).assertIsDisplayed()
        composeRule.onNodeWithText("Open link").assertDoesNotExist()
        composeRule.onNodeWithText(link).performClick()
        assertNull(shadowOf(composeRule.activity).nextStartedActivity)

        // "Edit" shows the stored text with the field's message, and a valid link replaces it.
        composeRule.onNodeWithText("Edit").performClick()
        composeRule
            .onNodeWithText("Only web addresses starting with http:// or https:// can be linked.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Save notes").assertIsNotEnabled()
        field("Link").performTextReplacement("https://example.com/squat")
        composeRule.onNodeWithText("Save notes").performClick()
        assertEquals("https://example.com/squat", runBlocking { restored.getExercise(squat.id) }!!.link)

        composeRule.onNodeWithText(CANNOT_OPEN_NOTE).assertDoesNotExist()
        composeRule.onNodeWithText("Open link").performClick()
        val started = shadowOf(composeRule.activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, started.action)
        assertEquals(Uri.parse("https://example.com/squat"), started.data)
        assertNull(shadowOf(composeRule.activity).nextStartedActivity)
    }

    @Test
    fun `an increment set in the editor of a pound exercise is what the stepper steps by`() {
        editThenTrain(press)
        // The row is in the exercise's unit, pounds, though the app is metric; no own step means the app's 5 lb.
        composeRule.onNodeWithText("App default (5 lb)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Weight step").performClick()
        composeRule
            .onNode(hasSetTextAction() and hasContentDescription("Weight step"))
            .performTextReplacement("2.5")
        composeRule.onNodeWithText("OK").performClick()
        composeRule.onNodeWithText("2.5 lb").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Save").performClick()

        composeRule.onNodeWithContentDescription("Increase Weight (lb)").performClick()
        composeRule.onNodeWithContentDescription("Weight (lb)").assertTextEquals("2.5")
        composeRule.onNodeWithContentDescription("Increase Weight (lb)").performClick()
        composeRule.onNodeWithContentDescription("Weight (lb)").assertTextEquals("5")
    }

    private fun setPicker(): ExercisePickerViewModel {
        val viewModel =
            ExercisePickerViewModel(
                SavedStateHandle(),
                ObserveCategoriesInOrderUseCase(categories, settings),
                exercises,
                settings,
            )
        composeRule.setContent {
            SetsmithTheme {
                ExercisePickerRoute(onExercisePicked = {}, onNavigate = {}, onBack = {}, viewModel = viewModel)
            }
        }
        return viewModel
    }

    @Test
    fun `a star in a category puts the exercise under Favourites and first in search`() {
        setPicker()
        composeRule.onNodeWithText("Favourites").assertDoesNotExist()

        composeRule.onNodeWithText("Legs").performClick()
        composeRule.onNodeWithContentDescription("Add Squat to favourites").performClick()
        // Still in the category, the star now filled.
        composeRule.onNodeWithContentDescription("Remove Squat from favourites").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("Favourites").assertIsDisplayed()
        composeRule.onNodeWithText("Squat").assertIsDisplayed()
        assertTrue(runBlocking { exercises.getExercise(squat.id) }!!.isFavourite)

        // Search: the favourite first, though "Bench Press" and "Overhead Press" come before it by name.
        field("Search exercises").performTextReplacement("s")
        assertEquals(
            listOf("Squat", "Bench Press", "Overhead Press"),
            inLayoutOrder(listOf("Overhead Press", "Bench Press", "Squat")),
        )
    }

    /** The texts of [candidates] in the order they are laid out from the top. */
    private fun inLayoutOrder(candidates: List<String>): List<String> =
        candidates.sortedBy {
            composeRule
                .onNodeWithText(it)
                .fetchSemanticsNode()
                .boundsInRoot.top
        }

    @Test
    fun `the usage line is switched on from the picker's menu and shows workouts and the last date`() {
        runBlocking {
            listOf("2026-11-30", "2026-11-30", "2026-12-01").forEach { date ->
                workouts.addSet(
                    WorkoutSet(
                        exerciseId = bench.id,
                        date = LocalDate.parse(date),
                        weightKg = 60.0,
                        reps = 5,
                    ),
                )
            }
        }
        setPicker()
        composeRule.onNodeWithText("Chest").performClick()
        composeRule.onNodeWithText("Never logged").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Show workout count and last use").performClick()

        composeRule.onNodeWithText("2 workouts, last", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Dec 1, 2026", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Never logged").assertIsDisplayed()
        assertTrue(runBlocking { settings.showExerciseUsage.first() })
    }
}
