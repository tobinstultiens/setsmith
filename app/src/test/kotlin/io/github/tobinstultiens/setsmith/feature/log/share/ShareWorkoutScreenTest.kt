package io.github.tobinstultiens.setsmith.feature.log.share

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.BuildWorkoutShareUseCase
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.routines.copyOf
import io.github.tobinstultiens.setsmith.navigation.ShareWorkoutKey
import io.github.tobinstultiens.setsmith.shared.ShareSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * The share review (GAP-01) on a real ViewModel with fakes and a fake share sheet: the day listed ticked, unticking a
 * set and an exercise, tick-all and untick-all, Share disabled with nothing ticked and why, the text handed to the
 * share sheet, and the choice kept when the screen is made again from the saved state (rotation).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Config(qualifiers = "w360dp-h800dp-xxhdpi")
@RunWith(RobolectricTestRunner::class)
class ShareWorkoutScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val day = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat = Exercise(id = 2, name = "Squat", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val workouts =
        FakeWorkoutRepository(
            initialSets =
                listOf(
                    WorkoutSet(
                        id = 1,
                        exerciseId = 1,
                        date = day,
                        order = 1,
                        weightKg = 80.0,
                        reps = 8,
                        effort = Effort.of(8),
                    ),
                    WorkoutSet(id = 2, exerciseId = 1, date = day, order = 2, weightKg = 82.5, reps = 6),
                    WorkoutSet(
                        id = 3,
                        exerciseId = 2,
                        date = day,
                        order = 1,
                        weightKg = 100.0,
                        reps = 5,
                        exercisePosition = 1,
                    ),
                ),
        )
    private val exercises = FakeExerciseRepository(listOf(bench, squat))
    private val settings = FakeSettingsRepository()
    private val shared = mutableListOf<Pair<String, String>>()
    private val shareSheet = ShareSheet { text, title -> shared += text to title }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(savedState: SavedStateHandle = SavedStateHandle()) =
        ShareWorkoutViewModel(
            savedState,
            settings,
            workouts,
            exercises,
            BuildWorkoutShareUseCase(workouts, exercises, settings),
            ShareWorkoutKey(day.toString()),
        )

    private var current by mutableStateOf<ShareWorkoutViewModel?>(null)

    private fun show(viewModel: ShareWorkoutViewModel) {
        current = viewModel
        composeRule.setContent {
            // A new ViewModel makes a new screen, as a rotation does.
            current?.let { shown ->
                key(shown) {
                    SetsmithTheme { ShareWorkoutRoute(ShareWorkoutKey(day.toString()), onBack = {}, shareSheet, shown) }
                }
            }
        }
    }

    private fun tick(description: String) = composeRule.onNodeWithContentDescription(description, substring = true)

    @Test
    fun `the review lists the day with everything ticked and Share is enabled`() {
        show(viewModel())

        composeRule.onNodeWithText("Bench Press").assertExists()
        composeRule.onNodeWithText("Squat").assertExists()
        tick("Share Bench Press").assertIsOn()
        composeRule.onAllNodesWithContentDescription("Share set 1", substring = true).assertCountEquals(2)
        composeRule.onNodeWithText("Share").assertIsEnabled()
    }

    @Test
    fun `Share is the bottom bar button, not a top bar action, and a set row is one checkbox`() {
        show(viewModel())

        val button = composeRule.onNodeWithText("Share").getUnclippedBoundsInRoot()
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()
        assertTrue("the button is in the bottom bar", button.top > root.height / 2)
        // The row is the control: one node per set with the checkbox role, no separate box inside it.
        composeRule
            .onAllNodes(hasContentDescription("Share set", substring = true) and isToggleable())
            .assertCountEquals(3)
        composeRule.onAllNodesWithContentDescription("Share set 1", substring = true)[0].assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `sharing the whole day is two taps and hands the whole day to the share sheet`() {
        show(viewModel())

        composeRule.onNodeWithText("Share").performClick()
        composeRule.waitForIdle()

        assertEquals(1, shared.size)
        assertEquals("Share workout", shared.single().second)
        val text = shared.single().first
        assertTrue(text, "Bench Press" in text && "Squat" in text)
        assertTrue(text, "80 kg × 8" in text && "82.5 kg × 6" in text && "100 kg × 5" in text)
    }

    @Test
    fun `a set with an effort shows @8 in the tick list and in the shared text, and neither with Track effort off`() {
        show(viewModel())

        tick("Share set 1, 80 kg, 8 reps, effort 8").assertIsOn()
        composeRule.onNodeWithText("@8", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Share").performClick()
        composeRule.waitForIdle()
        assertTrue(shared.last().first, "1. 80 kg × 8 @8\n" in shared.last().first)
        assertTrue(shared.last().first, "2. 82.5 kg × 6\n" in shared.last().first)

        runBlocking { settings.setTrackEffort(false) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("@8", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("effort", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Share").performClick()
        composeRule.waitForIdle()
        assertTrue(shared.last().first, "@" !in shared.last().first)
        assertTrue(shared.last().first, "1. 80 kg × 8\n" in shared.last().first)
    }

    @Test
    fun `a planned set is listed grey without a box, is not shared, and a day of planned sets only cannot be shared`() {
        runBlocking {
            workouts.addSet(WorkoutSet(exerciseId = 1, date = day, weightKg = 85.0, reps = 5, isPlanned = true))
            workouts.addSet(WorkoutSet(exerciseId = 2, date = day, weightKg = 40.0, reps = 10, isPlanned = true))
        }
        show(viewModel())

        // Read as planned, with its number, and not a checkbox.
        composeRule.onNodeWithContentDescription("3, planned, 85 kg, 5 reps", substring = true).assertExists()
        composeRule
            .onAllNodes(hasContentDescription("Share set", substring = true) and isToggleable())
            .assertCountEquals(3)
        composeRule.onNodeWithText("Share").performClick()
        composeRule.waitForIdle()
        assertTrue(shared.last().first, "85 kg" !in shared.last().first && "40 kg" !in shared.last().first)

        // With every done set unticked, only planned sets are left: nothing to share.
        tick("Share Bench Press").performClick()
        tick("Share Squat").performClick()
        composeRule.onNodeWithText("Share").assertIsNotEnabled()
    }

    @Test
    fun `an unticked set and an unticked exercise are not in the shared text`() {
        show(viewModel())

        // Only the bench press has a set 2.
        composeRule.onNodeWithContentDescription("Share set 2", substring = true).performClick()
        composeRule.onNodeWithText("Share").performClick()
        composeRule.waitForIdle()
        val first = shared.last().first
        assertTrue(first, "80 kg × 8" in first && "100 kg × 5" in first)
        assertTrue(first, "82.5 kg × 6" !in first)

        tick("Share Squat").performClick()
        composeRule.onNodeWithText("Share").performClick()
        composeRule.waitForIdle()
        val second = shared.last().first
        assertTrue(second, "Squat" !in second && "100 kg" !in second)
        assertTrue(second, "Bench Press" in second)
    }

    @Test
    fun `an exercise box unticks all its sets, then ticks all of them again`() {
        show(viewModel())

        tick("Share Bench Press").performClick()
        tick("Share Bench Press").assertIsOff()
        composeRule.onAllNodesWithContentDescription("Share set 1", substring = true)[0].assertIsOff()

        tick("Share Bench Press").performClick()
        tick("Share Bench Press").assertIsOn()
        composeRule.onNodeWithContentDescription("Share set 2", substring = true).assertIsOn()
    }

    @Test
    fun `with nothing ticked Share is disabled and says why`() {
        show(viewModel())

        tick("Share Bench Press").performClick()
        tick("Share Squat").performClick()

        composeRule.onNodeWithText("Share").assertIsNotEnabled()
        composeRule
            .onNodeWithText("Share")
            .assert(
                SemanticsMatcher("state description says nothing is ticked") {
                    it.config.getOrNull(SemanticsProperties.StateDescription)?.contains("Nothing is ticked") == true
                },
            )
        composeRule.onNodeWithText("Share").performClick()
        composeRule.waitForIdle()
        assertTrue(shared.isEmpty())
    }

    @Test
    fun `the choice survives the screen being made again from the saved state`() {
        val savedState = SavedStateHandle()
        show(viewModel(savedState))
        composeRule.onNodeWithContentDescription("Share set 2", substring = true).performClick()
        composeRule.waitForIdle()

        // A new ViewModel on a copy of the saved state is what rotation and the app being killed come to.
        val restored = viewModel(copyOf(savedState))
        composeRule.runOnUiThread { current = restored }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Share set 2", substring = true).assertIsOff()
        composeRule.onNodeWithText("Share").performClick()
        composeRule.waitForIdle()
        assertTrue(shared.last().first, "82.5 kg × 6" !in shared.last().first)
    }
}
