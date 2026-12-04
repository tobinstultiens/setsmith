package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeCategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeMeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDate
import io.github.tobinstultiens.setsmith.core.domain.time.CurrentDateTime
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.feature.log.home.HomeRoute
import io.github.tobinstultiens.setsmith.feature.log.home.HomeViewModel
import io.github.tobinstultiens.setsmith.feature.log.home.deleteExercisesIn
import io.github.tobinstultiens.setsmith.feature.log.home.replaceExerciseIn
import io.github.tobinstultiens.setsmith.feature.log.home.workoutTransfersIn
import io.github.tobinstultiens.setsmith.navigation.BodyHistoryKey
import io.github.tobinstultiens.setsmith.navigation.MeasurementEntryKey
import io.github.tobinstultiens.setsmith.navigation.MeasurementGraphKey
import io.github.tobinstultiens.setsmith.navigation.MeasurementHistoryKey
import io.github.tobinstultiens.setsmith.navigation.SetsmithNavDisplay
import java.time.Clock

/**
 * The body tracker's real entries, with ViewModels built from fakes instead of Hilt. The last graph ViewModel made is
 * kept in [graph], so a test can read the points it draws.
 */
class FakeBodyTrackerViewModels(
    private val repository: FakeMeasurementRepository,
    private val settings: FakeSettingsRepository,
    private val clock: Clock,
) : BodyTrackerViewModels {
    lateinit var graph: MeasurementGraphViewModel
        private set

    private val history = FakeMeasurementHistoryRepository(repository)

    @Composable
    override fun tracker() = viewModel { BodyTrackerViewModel(repository, settings) }

    @Composable
    override fun history(key: MeasurementHistoryKey) =
        viewModel { MeasurementHistoryViewModel(key.measurementId, repository, settings) }

    @Composable
    override fun entryEditor(key: MeasurementEntryKey) =
        viewModel {
            EntryEditorViewModel(key, repository, settings, createSavedStateHandle(), CurrentDateTime(clock))
        }

    @Composable
    override fun manage() = viewModel { ManageMeasurementsViewModel(repository, settings) }

    @Composable
    override fun graph(key: MeasurementGraphKey) =
        viewModel {
            MeasurementGraphViewModel(key.measurementId, repository, settings, createSavedStateHandle(), clock)
        }.also { graph = it }

    @Composable
    override fun combinedHistory(key: BodyHistoryKey) =
        viewModel { BodyHistoryViewModel(key, repository, history, settings, createSavedStateHandle()) }
}

/** Shows the app's navigation on the home screen and opens the body tracker from its menu. */
fun ComposeContentTestRule.openBodyTrackerFromHomeMenu(
    viewModels: FakeBodyTrackerViewModels,
    settings: FakeSettingsRepository,
    clock: Clock,
) {
    val home =
        HomeViewModel(
            SavedStateHandle(),
            CurrentDate(clock),
            settings,
            FakeWorkoutRepository(),
            FakeExerciseRepository(),
            FakeCategoryRepository(),
            replaceExerciseIn(),
            deleteExercisesIn(),
            workoutTransfersIn(),
        )
    setContent {
        SetsmithTheme {
            SetsmithNavDisplay(
                home = { _, onNavigate -> HomeRoute(onNavigate = onNavigate, viewModel = home) },
                bodyTracker = viewModels,
            )
        }
    }
    onNodeWithContentDescription("More options").performClick()
    onNodeWithText("Body tracker").performClick()
    onNodeWithText("Body tracker").assertIsDisplayed()
}
