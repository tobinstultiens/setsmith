package io.github.tobinstultiens.setsmith.feature.settings

import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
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

            assertEquals(SettingsUiState(), state)
            assertEquals(ThemeMode.SYSTEM, state.general.themeMode)
            assertEquals(UnitSystem.METRIC, state.general.unitSystem)
            assertEquals(WeekStart.MONDAY, state.general.weekStart)
            assertEquals(2.5, state.general.weightIncrement, 0.0)
            assertEquals(false, state.general.keepScreenOn)
            assertEquals(false, state.general.confirmBeforeExit)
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
            assertEquals(WeekStart.SUNDAY, general.weekStart)
            assertEquals(true, general.keepScreenOn)
            assertEquals(true, general.confirmBeforeExit)
            assertEquals(ThemeMode.DARK, settings.themeMode.first())
            assertEquals(WeekStart.SUNDAY, settings.weekStart.first())
            assertEquals(true, settings.keepScreenOn.first())
            assertEquals(true, settings.confirmBeforeExit.first())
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
            viewModel.onTimerAutoStartChange(true)
            viewModel.onTimerAutoStopChange(true)
            viewModel.onTrackRecordsChange(false)
            viewModel.onRepCapChange(8)

            val workout = viewModel.uiState.value.workout
            assertEquals(true, workout.markSetsComplete)
            assertEquals(true, workout.autoSelectNextSet)
            assertEquals(true, workout.skipEmptyDays)
            assertEquals(WorkoutTimerOptions(autoStart = true, autoStop = true), workout.timer)
            assertEquals(false, workout.trackRecords)
            assertEquals(8, workout.repCap)
            assertEquals(8, settings.recordRepCap.first())
            assertEquals(WorkoutTimerOptions(true, true), settings.workoutTimerOptions.first())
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
            viewModel.onTimerAutoStopChange(true)

            viewModel.onMarkSetsCompleteChange(false)

            assertEquals(true, settings.autoSelectNextSet.first())
            assertEquals(true, settings.workoutTimerOptions.first().autoStop)
        }

    @Test
    fun `the rest timer options are stored and the volume is stored`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onRestAutoStartChange(true)
            viewModel.onRestVibrateChange(false)
            viewModel.onRestBeepChange(false)
            viewModel.onRestBeepVolumeChange(40)

            val expected = RestTimerOptions(autoStart = true, vibrate = false, beep = false, beepVolumePercent = 40)
            assertEquals(expected, viewModel.uiState.value.restTimer)
            assertEquals(expected, settings.restTimerOptions.first())
        }

    @Test
    fun `an option changed somewhere else shows without reloading`() =
        runTest {
            val viewModel = viewModel()

            // What the rest timer panel and the workout timer's menu write.
            settings.setRestTimerOptions(RestTimerOptions(autoStart = true, vibrate = true, beep = true, 60))
            settings.setWorkoutTimerOptions(WorkoutTimerOptions(autoStart = true))

            assertEquals(true, viewModel.uiState.value.restTimer.autoStart)
            assertEquals(60, viewModel.uiState.value.restTimer.beepVolumePercent)
            assertEquals(true, viewModel.uiState.value.workout.timer.autoStart)
        }

    @Test
    fun `the calendar, picker and category options are stored`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onCalendarOneDotChange(true)
            viewModel.onCalendarListDotsChange(false)
            viewModel.onCalendarListCategoryNamesChange(false)
            viewModel.onCalendarListSetsChange(false)
            viewModel.onShowUsageChange(true)
            viewModel.onCategoryOrderChange(CategoryOrder.MANUAL)

            val expected =
                CalendarDisplayOptions(
                    oneDot = true,
                    listShowDots = false,
                    listShowCategoryNames = false,
                    listShowSets = false,
                )
            assertEquals(expected, viewModel.uiState.value.calendar)
            assertEquals(true, viewModel.uiState.value.exercises.showUsage)
            assertEquals(CategoryOrder.MANUAL, viewModel.uiState.value.exercises.categoryOrder)
            assertEquals(CategoryOrder.MANUAL, settings.categoryOrder.first())
        }

    @Test
    fun `the graph options are stored one at a time`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onGraphShowPointsChange(false)
            viewModel.onGraphShowTrendLineChange(true)
            viewModel.onGraphStartAtZeroChange(true)

            val expected = GraphOptions(showPoints = false, showTrendLine = true, startAtZero = true)
            assertEquals(expected, viewModel.uiState.value.exercises.graph)
            assertEquals(expected, settings.graphOptions.first())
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
    fun `graph and share options changed in the graph tab or the share dialog show here`() =
        runTest {
            val viewModel = viewModel()

            // What the Graph tab and the share dialog write.
            settings.setGraphOptions(GraphOptions(showPoints = true, showTrendLine = true, startAtZero = false))
            settings.setWorkoutShareOptions(WorkoutShareOptions(includeVolume = true, includeSetCounts = false))

            assertEquals(true, viewModel.uiState.value.exercises.graph.showTrendLine)
            assertEquals(true, viewModel.uiState.value.share.includeVolume)
        }
}
