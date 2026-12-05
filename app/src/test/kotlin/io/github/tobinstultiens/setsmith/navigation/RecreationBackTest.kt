package io.github.tobinstultiens.setsmith.navigation

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

private fun homeViewModel(): HomeViewModel {
    val workouts = FakeWorkoutRepository()
    val exercises = FakeExerciseRepository()
    return HomeViewModel(
        SavedStateHandle(),
        CurrentDate(fixedClock("2026-12-02T12:00:00Z")),
        FakeSettingsRepository(),
        workouts,
        exercises,
        FakeCategoryRepository(),
        replaceExerciseIn(workouts, exercises),
        deleteExercisesIn(workouts),
        workoutTransfersIn(workouts),
    )
}

/** The activity of these tests: it hosts the real shell with stand-in screens, so a test can recreate it. */
class NavHostTestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SetsmithNavDisplay(
                home = {
                    _,
                    onNavigate,
                    ->
                    HomeRoute(onNavigate = onNavigate, viewModel = remember { homeViewModel() })
                },
                goals = { onNavigate, _, _ -> Button({ onNavigate(SettingsKey) }) { Text("goals: open settings") } },
                settings = { _, _ -> Text("settings") },
                analysis = { onBack -> PlaceholderScreen("Analysis screen", onBack) },
                calendar = { _, _, _, _, onBack -> PlaceholderScreen("Calendar screen", onBack) },
            )
        }
    }
}

/** One Back press after the activity was recreated closes one screen, as before (#151). */
@RunWith(RobolectricTestRunner::class)
class RecreationBackTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    private fun launch(): ActivityScenario<NavHostTestActivity> {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val component = ComponentName(application, NavHostTestActivity::class.java)
        shadowOf(application.packageManager).addActivityIfNotPresent(component)
        return ActivityScenario.launch(Intent().setComponent(component))
    }

    private fun openDrawer() {
        composeRule.onNodeWithContentDescription("Open navigation").performClick()
    }

    private fun openFromDrawer(label: String) {
        openDrawer()
        composeRule.onNodeWithText(label).performScrollTo().performClick()
    }

    private fun ActivityScenario<NavHostTestActivity>.pressBack() {
        onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    @Test
    fun `a stack of three after a recreation loses one screen per back press`() {
        val scenario = launch()
        openFromDrawer("Goals")
        composeRule.onNodeWithText("goals: open settings").performClick()
        composeRule.onNodeWithText("settings").assertIsDisplayed()

        scenario.recreate()
        composeRule.onNodeWithText("settings").assertIsDisplayed()
        scenario.pressBack()
        composeRule.onNodeWithText("goals: open settings").assertIsDisplayed()
        scenario.pressBack()
        composeRule.onNodeWithText("Today").assertIsDisplayed()
    }

    @Test
    fun `back right after a recreation, then the calendar from the drawer`() {
        val scenario = launch()
        openFromDrawer("Analysis")
        composeRule.onNodeWithText("Analysis screen").assertIsDisplayed()

        scenario.recreate()
        scenario.pressBack()
        composeRule.onNodeWithText("Today").assertIsDisplayed()
        openFromDrawer("Calendar")
        composeRule.onNodeWithText("Calendar screen").assertIsDisplayed()
    }
}
