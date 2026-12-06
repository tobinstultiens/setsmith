package io.github.tobinstultiens.setsmith.feature.settings

import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.HomeDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.SetsShown
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutTimerOptions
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val fixture = SettingsFixture()
    private val settings = fixture.settings

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): SettingsViewModel {
        val viewModel = fixture.viewModel()
        viewModel.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        return viewModel
    }

    @Test
    fun `every option starts at its default`() =
        runTest {
            val state = viewModel().uiState.value

            assertEquals(SettingsUiState(general = GeneralSettingsUi(phoneWeekStart = WeekStart.MONDAY)), state)
            assertEquals(ThemeMode.SYSTEM, state.general.themeMode)
            assertEquals(UnitSystem.METRIC, state.general.unitSystem)
            assertEquals(null, state.general.weekStartChoice)
            assertEquals(WeekStart.MONDAY, state.general.phoneWeekStart)
            assertEquals(2.5, state.general.weightIncrement, 0.0)
            assertEquals(false, state.general.keepScreenOn)
            assertEquals(false, state.general.confirmBeforeExit)
            assertEquals(true, state.workout.trackEffort)
        }

    @Test
    fun `the general options are stored at once`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onThemeChange(ThemeMode.DARK)
            viewModel.onWeekStartChange(WeekStart.SUNDAY)
            viewModel.onKeepScreenOnChange(true)
            viewModel.onConfirmBeforeExitChange(true)

            val general = viewModel.uiState.value.general
            assertEquals(ThemeMode.DARK, general.themeMode)
            assertEquals(WeekStart.SUNDAY, general.weekStartChoice)
            assertEquals(true, general.keepScreenOn)
            assertEquals(true, general.confirmBeforeExit)
            assertEquals(ThemeMode.DARK, settings.themeMode.first())
            assertEquals(WeekStart.SUNDAY, settings.weekStart.first())
            assertEquals(true, settings.keepScreenOn.first())
            assertEquals(true, settings.confirmBeforeExit.first())
        }

    @Test
    fun `phone default is a choice of its own that follows the phone, and can be returned to`() =
        runTest {
            val viewModel = viewModel()
            settings.setDeviceWeekStart(WeekStart.SUNDAY)
            assertEquals(WeekStart.SUNDAY, viewModel.uiState.value.general.phoneWeekStart)
            assertEquals(null, viewModel.uiState.value.general.weekStartChoice)

            viewModel.onWeekStartChange(WeekStart.FRIDAY)
            assertEquals(WeekStart.FRIDAY, viewModel.uiState.value.general.weekStartChoice)
            assertEquals(WeekStart.FRIDAY, settings.weekStart.first())

            viewModel.onWeekStartChange(null)
            assertEquals(null, viewModel.uiState.value.general.weekStartChoice)
            assertEquals(WeekStart.SUNDAY, settings.weekStart.first())
        }

    @Test
    fun `the unit choice changes the unit and the increment shown with it, and nothing else`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onWeightIncrementChange(1.25)

            viewModel.onUnitSystemChange(UnitSystem.IMPERIAL)

            // Pounds have their own increment (5 lb until set); the kilogram one is kept for the way back.
            assertEquals(UnitSystem.IMPERIAL, viewModel.uiState.value.general.unitSystem)
            assertEquals(5.0, viewModel.uiState.value.general.weightIncrement, 0.0)
            viewModel.onUnitSystemChange(UnitSystem.METRIC)
            assertEquals(1.25, viewModel.uiState.value.general.weightIncrement, 0.0)
            assertEquals(1.25, settings.weightIncrement(UnitSystem.METRIC).first(), 0.0)
        }

    @Test
    fun `a valid increment is stored for the unit shown and an invalid one is not`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onUnitSystemChange(UnitSystem.IMPERIAL)

            viewModel.onWeightIncrementChange(2.5)
            viewModel.onWeightIncrementChange(null)
            viewModel.onWeightIncrementChange(0.0)
            viewModel.onWeightIncrementChange(-5.0)
            viewModel.onWeightIncrementChange(1000.5)

            assertEquals(2.5, settings.weightIncrement(UnitSystem.IMPERIAL).first(), 0.0)
            assertEquals(2.5, settings.weightIncrement(UnitSystem.METRIC).first(), 0.0)
            assertEquals(2.5, viewModel.uiState.value.general.weightIncrement, 0.0)
        }

    @Test
    fun `the default bar weight is shown and stored for the unit shown, and an invalid one is not`() =
        runTest {
            val viewModel = viewModel()
            assertEquals(20.0, viewModel.uiState.value.general.defaultBarWeight, 0.0)

            viewModel.onDefaultBarWeightChange(15.0)
            viewModel.onUnitSystemChange(UnitSystem.IMPERIAL)
            assertEquals(45.0, viewModel.uiState.value.general.defaultBarWeight, 0.0)
            viewModel.onDefaultBarWeightChange(35.0)
            viewModel.onDefaultBarWeightChange(null)
            viewModel.onDefaultBarWeightChange(0.0)
            viewModel.onDefaultBarWeightChange(1000.5)

            assertEquals(35.0, viewModel.uiState.value.general.defaultBarWeight, 0.0)
            assertEquals(35.0, settings.defaultBarWeight(UnitSystem.IMPERIAL).first(), 0.0)
            assertEquals(15.0, settings.defaultBarWeight(UnitSystem.METRIC).first(), 0.0)
        }

    @Test
    fun `the home screen options change one at a time`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onMaxSetsChange(3)
            viewModel.onSetsShownChange(SetsShown.LAST)
            viewModel.onShowCategoryNameChange(false)

            val expected = HomeDisplayOptions(3, SetsShown.LAST, showCategoryName = false, showCategoryColor = true)
            assertEquals(expected, viewModel.uiState.value.home)
            assertEquals(expected, settings.homeDisplayOptions.first())

            viewModel.onMaxSetsChange(null)
            viewModel.onShowCategoryColorChange(false)
            assertEquals(null, settings.homeDisplayOptions.first().maxSets)
            assertEquals(false, settings.homeDisplayOptions.first().showCategoryColor)
        }

    @Test
    fun `the workout options are stored, each on its own`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onMarkSetsCompleteChange(true)
            viewModel.onAutoSelectNextSetChange(true)
            viewModel.onSkipEmptyDaysChange(true)
            viewModel.onTrackRecordsChange(false)
            viewModel.onRepCapChange(8)

            val workout = viewModel.uiState.value.workout
            assertEquals(true, workout.markSetsComplete)
            assertEquals(true, workout.autoSelectNextSet)
            assertEquals(true, workout.skipEmptyDays)
            assertEquals(false, workout.trackRecords)
            assertEquals(8, workout.repCap)
            assertEquals(8, settings.recordRepCap.first())
        }

    @Test
    fun `Track effort is on by default, and turning it off is stored and shown (EFF-02)`() =
        runTest {
            val viewModel = viewModel()
            assertEquals(true, viewModel.uiState.value.workout.trackEffort)

            viewModel.onTrackEffortChange(false)

            assertEquals(false, viewModel.uiState.value.workout.trackEffort)
            assertEquals(false, settings.trackEffort.first())

            viewModel.onTrackEffortChange(true)
            assertEquals(true, settings.trackEffort.first())
        }

    @Test
    fun `drop steps are shown and stored, and a list the rule refuses is ignored (EFF-03)`() =
        runTest {
            val viewModel = viewModel()
            assertEquals(listOf(70, 50, 30), viewModel.uiState.value.workout.dropSteps.percents)

            viewModel.onDropStepsChange(listOf(80, 60))
            assertEquals(listOf(80, 60), settings.dropSteps.first().percents)
            assertEquals(listOf(80, 60), viewModel.uiState.value.workout.dropSteps.percents)

            viewModel.onDropStepsChange(emptyList())
            viewModel.onDropStepsChange(listOf(90, 80, 70, 60, 50, 40))
            viewModel.onDropStepsChange(listOf(52))
            viewModel.onDropStepsChange(listOf(100))
            assertEquals(listOf(80, 60), settings.dropSteps.first().percents)
        }

    @Test
    fun `a rep cap outside 1 to 15 is ignored`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onRepCapChange(5)

            viewModel.onRepCapChange(0)
            viewModel.onRepCapChange(16)

            assertEquals(5, settings.recordRepCap.first())
            assertEquals(5, viewModel.uiState.value.workout.repCap)
        }

    @Test
    fun `turning a dependency off keeps the dependent choice`() =
        runTest {
            val viewModel = viewModel()
            viewModel.onMarkSetsCompleteChange(true)
            viewModel.onAutoSelectNextSetChange(true)

            viewModel.onMarkSetsCompleteChange(false)

            assertEquals(true, settings.autoSelectNextSet.first())
        }

    @Test
    fun `the picker and category options are stored`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onShowUsageChange(true)
            viewModel.onCategoryOrderChange(CategoryOrder.MANUAL)

            assertEquals(true, viewModel.uiState.value.exercises.showUsage)
            assertEquals(CategoryOrder.MANUAL, viewModel.uiState.value.exercises.categoryOrder)
            assertEquals(CategoryOrder.MANUAL, settings.categoryOrder.first())
        }

    @Test
    fun `the share options are stored one at a time`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onShareIncludeVolumeChange(true)
            assertEquals(WorkoutShareOptions(includeVolume = true), settings.workoutShareOptions.first())
            viewModel.onShareIncludeSetCountsChange(true)

            val expected = WorkoutShareOptions(includeVolume = true, includeSetCounts = true)
            assertEquals(expected, viewModel.uiState.value.share)
            assertEquals(expected, settings.workoutShareOptions.first())
        }

    @Test
    fun `share options changed in the share dialog show here`() =
        runTest {
            val viewModel = viewModel()

            // What the share dialog writes.
            settings.setWorkoutShareOptions(WorkoutShareOptions(includeVolume = true, includeSetCounts = false))

            assertEquals(true, viewModel.uiState.value.share.includeVolume)
        }
}
