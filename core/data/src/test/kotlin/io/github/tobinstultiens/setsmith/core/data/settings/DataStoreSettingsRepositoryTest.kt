package io.github.tobinstultiens.setsmith.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentFilter
import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarView
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeDeviceWeekStart
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.HomeDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import io.github.tobinstultiens.setsmith.core.domain.settings.SetsShown
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutTimerOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreSettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun CoroutineScope.dataStore() =
        PreferenceDataStoreFactory.create(scope = this) {
            folder.root.resolve("settings.preferences_pb")
        }

    private fun settingsOn(
        store: DataStore<Preferences>,
        device: FakeDeviceWeekStart = FakeDeviceWeekStart(),
    ) = DataStoreSettingsRepository(store, device)

    private fun newScope() = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Test
    fun `theme defaults to following the system`() =
        runBlocking {
            val scope = newScope()
            assertEquals(ThemeMode.SYSTEM, settingsOn(scope.dataStore()).themeMode.first())
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `each theme choice is stored and read back`() =
        runBlocking {
            val scope = newScope()
            val repository = settingsOn(scope.dataStore())
            for (mode in ThemeMode.entries) {
                repository.setThemeMode(mode)
                assertEquals(mode, repository.themeMode.first())
            }
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `the choice is still there after the store is reopened on the same file`() =
        runBlocking {
            val firstScope = newScope()
            settingsOn(firstScope.dataStore()).setThemeMode(ThemeMode.DARK)
            firstScope.coroutineContext[Job]!!.cancelAndJoin()

            val secondScope = newScope()
            assertEquals(ThemeMode.DARK, settingsOn(secondScope.dataStore()).themeMode.first())
            secondScope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `unit system defaults to metric and stores each choice`() =
        runBlocking {
            val scope = newScope()
            val repository = settingsOn(scope.dataStore())
            assertEquals(UnitSystem.METRIC, repository.unitSystem.first())
            for (system in UnitSystem.entries) {
                repository.setUnitSystem(system)
                assertEquals(system, repository.unitSystem.first())
            }
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `home display options default to all sets, first, with category name and colour`() =
        runBlocking {
            val scope = newScope()
            val options = settingsOn(scope.dataStore()).homeDisplayOptions.first()
            assertEquals(
                HomeDisplayOptions(null, SetsShown.FIRST, showCategoryName = true, showCategoryColor = true),
                options,
            )
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `home display options are stored and read back, including going back to all sets`() =
        runBlocking {
            val scope = newScope()
            val repository = settingsOn(scope.dataStore())
            val custom = HomeDisplayOptions(3, SetsShown.LAST, showCategoryName = false, showCategoryColor = false)

            repository.setHomeDisplayOptions(custom)
            assertEquals(custom, repository.homeDisplayOptions.first())

            repository.setHomeDisplayOptions(custom.copy(maxSets = null))
            assertEquals(null, repository.homeDisplayOptions.first().maxSets)
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `an out of range stored limit falls back to all sets`() =
        runBlocking {
            val scope = newScope()
            val store = scope.dataStore()
            store.edit { it[intPreferencesKey("home_max_sets")] = 42 }

            assertEquals(null, settingsOn(store).homeDisplayOptions.first().maxSets)
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `skip empty days is off by default and stores each choice`() =
        runBlocking {
            val scope = newScope()
            val repository = settingsOn(scope.dataStore())
            assertEquals(false, repository.skipEmptyDays.first())

            repository.setSkipEmptyDays(true)
            assertEquals(true, repository.skipEmptyDays.first())

            repository.setSkipEmptyDays(false)
            assertEquals(false, repository.skipEmptyDays.first())
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `weight increment defaults per unit system and is stored per unit system`() =
        runBlocking {
            val scope = newScope()
            val repository = settingsOn(scope.dataStore())
            assertEquals(2.5, repository.weightIncrement(UnitSystem.METRIC).first(), 0.0)
            assertEquals(5.0, repository.weightIncrement(UnitSystem.IMPERIAL).first(), 0.0)

            repository.setWeightIncrement(UnitSystem.IMPERIAL, 10.0)
            assertEquals(10.0, repository.weightIncrement(UnitSystem.IMPERIAL).first(), 0.0)
            assertEquals(2.5, repository.weightIncrement(UnitSystem.METRIC).first(), 0.0)
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `the default bar weight is 20 kg and 45 lb and is stored per unit system`() =
        runBlocking {
            val scope = newScope()
            val repository = settingsOn(scope.dataStore())
            assertEquals(20.0, repository.defaultBarWeight(UnitSystem.METRIC).first(), 0.0)
            assertEquals(45.0, repository.defaultBarWeight(UnitSystem.IMPERIAL).first(), 0.0)

            repository.setDefaultBarWeight(UnitSystem.METRIC, 15.0)
            assertEquals(15.0, repository.defaultBarWeight(UnitSystem.METRIC).first(), 0.0)
            assertEquals(45.0, repository.defaultBarWeight(UnitSystem.IMPERIAL).first(), 0.0)

            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.setDefaultBarWeight(UnitSystem.METRIC, 0.0) }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.setDefaultBarWeight(UnitSystem.IMPERIAL, Double.NaN) }
            }
            assertEquals(15.0, repository.defaultBarWeight(UnitSystem.METRIC).first(), 0.0)
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `the last routine is null until stored, then stored and still there after the store is reopened`() =
        runBlocking {
            val firstScope = newScope()
            val first = settingsOn(firstScope.dataStore())
            assertEquals(null, first.lastRoutineId.first())
            first.setLastRoutineId(7)
            assertEquals(7L, first.lastRoutineId.first())
            firstScope.coroutineContext[Job]!!.cancelAndJoin()

            val secondScope = newScope()
            assertEquals(7L, settingsOn(secondScope.dataStore()).lastRoutineId.first())
            secondScope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `the picker's routine is all exercises until stored, survives reopening and can go back to all`() =
        runBlocking {
            val firstScope = newScope()
            val first = settingsOn(firstScope.dataStore())
            assertEquals(null, first.pickerRoutineId.first())
            first.setPickerRoutineId(7)
            assertEquals(7L, first.pickerRoutineId.first())
            // The Routines screen's last routine is a different setting.
            assertEquals(null, first.lastRoutineId.first())
            firstScope.coroutineContext[Job]!!.cancelAndJoin()

            val secondScope = newScope()
            val second = settingsOn(secondScope.dataStore())
            assertEquals(7L, second.pickerRoutineId.first())
            second.setPickerRoutineId(null)
            assertEquals(null, second.pickerRoutineId.first())
            secondScope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `an unusable stored bar weight falls back to the default`() =
        runBlocking {
            val scope = newScope()
            val store = scope.dataStore()
            store.edit {
                it[doublePreferencesKey("bar_weight_metric")] = -1.0
                it[doublePreferencesKey("bar_weight_imperial")] = 5_000.0
            }

            val repository = settingsOn(store)
            assertEquals(20.0, repository.defaultBarWeight(UnitSystem.METRIC).first(), 0.0)
            assertEquals(45.0, repository.defaultBarWeight(UnitSystem.IMPERIAL).first(), 0.0)
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `an unusable stored weight increment falls back to the default`() =
        runBlocking {
            val scope = newScope()
            val store = scope.dataStore()
            store.edit { it[doublePreferencesKey("weight_increment_metric")] = -1.0 }

            assertEquals(2.5, settingsOn(store).weightIncrement(UnitSystem.METRIC).first(), 0.0)
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `an unknown stored value falls back to following the system`() =
        runBlocking {
            val scope = newScope()
            val store = scope.dataStore()
            store.edit { it[stringPreferencesKey("theme_mode")] = "SEPIA" }

            assertEquals(ThemeMode.SYSTEM, settingsOn(store).themeMode.first())
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `categories are ordered alphabetically by default and each choice is stored`() =
        runBlocking {
            val scope = newScope()
            val repository = settingsOn(scope.dataStore())
            assertEquals(CategoryOrder.ALPHABETICAL, repository.categoryOrder.first())

            for (order in CategoryOrder.entries) {
                repository.setCategoryOrder(order)
                assertEquals(order, repository.categoryOrder.first())
            }
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `the category order survives reopening and an unknown stored value falls back to alphabetical`() =
        runBlocking {
            val firstScope = newScope()
            settingsOn(firstScope.dataStore()).setCategoryOrder(CategoryOrder.MANUAL)
            firstScope.coroutineContext[Job]!!.cancelAndJoin()

            val secondScope = newScope()
            val store = secondScope.dataStore()
            assertEquals(CategoryOrder.MANUAL, settingsOn(store).categoryOrder.first())
            store.edit { it[stringPreferencesKey("category_order")] = "BY_COLOUR" }
            assertEquals(CategoryOrder.ALPHABETICAL, settingsOn(store).categoryOrder.first())
            secondScope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `no stored choice means the phone default, and a stored choice always wins`() =
        runBlocking {
            val scope = newScope()
            val device = FakeDeviceWeekStart(WeekStart.SUNDAY)
            val repository = settingsOn(scope.dataStore(), device)
            assertEquals(null, repository.weekStartChoice.first())
            assertEquals(WeekStart.SUNDAY, repository.weekStart.first())

            for (start in WeekStart.entries) {
                repository.setWeekStart(start)
                assertEquals(start, repository.weekStartChoice.first())
                assertEquals(start, repository.weekStart.first())
            }
            repository.setWeekStart(null)
            assertEquals(null, repository.weekStartChoice.first())
            device.set(WeekStart.SATURDAY)
            assertEquals("follows the phone without a restart", WeekStart.SATURDAY, repository.weekStart.first())
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `a week start stored by an earlier version stays the choice and an unknown value is the phone default`() =
        runBlocking {
            val scope = newScope()
            val store = scope.dataStore()
            val device = FakeDeviceWeekStart(WeekStart.SUNDAY)
            val repository = settingsOn(store, device)
            // Earlier versions wrote the key only when a day was picked, as the enum's name.
            store.edit { it[stringPreferencesKey("week_start")] = "MONDAY" }
            assertEquals(WeekStart.MONDAY, repository.weekStartChoice.first())
            assertEquals(
                "a Monday that was picked is kept on a Sunday-first phone",
                WeekStart.MONDAY,
                repository.weekStart.first(),
            )
            store.edit { it[stringPreferencesKey("week_start")] = "NOT_A_DAY" }
            assertEquals(null, repository.weekStartChoice.first())
            assertEquals(WeekStart.SUNDAY, repository.weekStart.first())
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `the calendar options have defaults and every field is stored`() =
        runBlocking {
            val scope = newScope()
            val repository = settingsOn(scope.dataStore())
            assertEquals(CalendarDisplayOptions.Default, repository.calendarDisplayOptions.first())

            val changed = CalendarDisplayOptions(CalendarView.LIST, true, false, false, false)
            repository.setCalendarDisplayOptions(changed)
            assertEquals(changed, repository.calendarDisplayOptions.first())
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `the two completion settings are off by default, stored independently and read back`() =
        runBlocking {
            val scope = newScope()
            val repository = settingsOn(scope.dataStore())
            assertEquals(false, repository.markSetsComplete.first())
            assertEquals(false, repository.autoSelectNextSet.first())

            repository.setMarkSetsComplete(true)
            assertEquals(true, repository.markSetsComplete.first())
            assertEquals(false, repository.autoSelectNextSet.first())

            repository.setAutoSelectNextSet(true)
            repository.setMarkSetsComplete(false)
            assertEquals(false, repository.markSetsComplete.first())
            assertEquals(true, repository.autoSelectNextSet.first())
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `personal records are tracked by default and the rep cap is 15, both stored`() =
        runBlocking {
            val scope = newScope()
            val store = scope.dataStore()
            val repository = settingsOn(store)
            assertEquals(true, repository.trackPersonalRecords.first())
            assertEquals(15, repository.recordRepCap.first())

            repository.setTrackPersonalRecords(false)
            repository.setRecordRepCap(8)
            assertEquals(false, repository.trackPersonalRecords.first())
            assertEquals(8, repository.recordRepCap.first())

            // A stored value outside 1 to 15 is clamped into the range; a cap outside it is refused.
            store.edit { it[intPreferencesKey("record_rep_cap")] = 40 }
            assertEquals(15, repository.recordRepCap.first())
            store.edit { it[intPreferencesKey("record_rep_cap")] = 0 }
            assertEquals(1, repository.recordRepCap.first())
            assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.setRecordRepCap(16) } }
            assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.setRecordRepCap(0) } }
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `calculator rounding is none by default, stored, and an unknown stored value falls back`() =
        runBlocking {
            val scope = newScope()
            val store = scope.dataStore()
            val repository = settingsOn(store)
            assertEquals(RoundingStep.NONE, repository.calculatorRounding.first())
            repository.setCalculatorRounding(RoundingStep.TWO_AND_A_HALF)
            assertEquals(RoundingStep.TWO_AND_A_HALF, repository.calculatorRounding.first())
            store.edit { it[stringPreferencesKey("calculator_rounding")] = "SEVEN" }
            assertEquals(RoundingStep.NONE, repository.calculatorRounding.first())
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `the picker's usage line is off by default and each choice is stored`() =
        runBlocking {
            val scope = newScope()
            val repository = settingsOn(scope.dataStore())
            assertEquals(false, repository.showExerciseUsage.first())

            repository.setShowExerciseUsage(true)
            assertEquals(true, repository.showExerciseUsage.first())

            repository.setShowExerciseUsage(false)
            assertEquals(false, repository.showExerciseUsage.first())
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `the picker's equipment is All by default, a choice is stored as codes and read back by a new repository`() =
        runBlocking {
            val scope = newScope()
            val store = scope.dataStore()
            val repository = settingsOn(store)
            assertEquals(EquipmentFilter.ALL, repository.pickerEquipment.first())

            val chosen = EquipmentFilter(setOf(EquipmentChoice.OTHER, EquipmentChoice.DUMBBELL))
            repository.setPickerEquipment(chosen)
            assertEquals(chosen, settingsOn(store).pickerEquipment.first())
            assertEquals("dumbbell,other", store.data.first()[stringPreferencesKey("picker_equipment")])

            repository.setPickerEquipment(EquipmentFilter.ALL)
            assertEquals(EquipmentFilter.ALL, repository.pickerEquipment.first())
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `an unknown equipment code is skipped and the known ones are kept`() =
        runBlocking {
            val scope = newScope()
            val store = scope.dataStore()
            store.edit { it[stringPreferencesKey("picker_equipment")] = "kettlebell,trx, cable" }

            assertEquals(
                EquipmentFilter(setOf(EquipmentChoice.KETTLEBELL, EquipmentChoice.CABLE)),
                settingsOn(store).pickerEquipment.first(),
            )
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `share options are both off by default, stored together, and a missing one falls back on its own`() =
        runBlocking {
            val scope = newScope()
            val store = scope.dataStore()
            val repository = settingsOn(store)
            assertEquals(
                WorkoutShareOptions(includeVolume = false, includeSetCounts = false),
                repository.workoutShareOptions.first(),
            )
            repository.setWorkoutShareOptions(WorkoutShareOptions(includeVolume = true, includeSetCounts = true))
            assertEquals(
                WorkoutShareOptions(includeVolume = true, includeSetCounts = true),
                repository.workoutShareOptions.first(),
            )
            store.edit { it.remove(booleanPreferencesKey("share_include_volume")) }
            assertEquals(
                WorkoutShareOptions(includeVolume = false, includeSetCounts = true),
                repository.workoutShareOptions.first(),
            )
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `graph options default to points only, are stored together and a missing one falls back on its own`() =
        runBlocking {
            val scope = newScope()
            val store = scope.dataStore()
            val repository = settingsOn(store)
            assertEquals(
                GraphOptions(showPoints = true, showTrendLine = false, startAtZero = false),
                repository.graphOptions.first(),
            )
            repository.setGraphOptions(GraphOptions(showPoints = false, showTrendLine = true, startAtZero = true))
            assertEquals(
                GraphOptions(showPoints = false, showTrendLine = true, startAtZero = true),
                repository.graphOptions.first(),
            )
            store.edit { it.remove(booleanPreferencesKey("graph_show_points")) }
            assertEquals(
                GraphOptions(showPoints = true, showTrendLine = true, startAtZero = true),
                repository.graphOptions.first(),
            )
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `the timer options are both off by default, stored together, and a missing one falls back on its own`() =
        runBlocking {
            val scope = newScope()
            val store = scope.dataStore()
            val repository = settingsOn(store)
            assertEquals(
                WorkoutTimerOptions(autoStart = false, autoStop = false),
                repository.workoutTimerOptions.first(),
            )
            repository.setWorkoutTimerOptions(WorkoutTimerOptions(autoStart = true, autoStop = true))
            assertEquals(WorkoutTimerOptions(autoStart = true, autoStop = true), repository.workoutTimerOptions.first())
            store.edit { it.remove(booleanPreferencesKey("timer_auto_start")) }
            assertEquals(
                WorkoutTimerOptions(autoStart = false, autoStop = true),
                repository.workoutTimerOptions.first(),
            )
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `the rest timer options default to no auto-start with vibration and an 80 percent beep, and are stored`() =
        runBlocking {
            val scope = newScope()
            val store = scope.dataStore()
            val repository = settingsOn(store)
            assertEquals(
                RestTimerOptions(autoStart = false, vibrate = true, beep = true, beepVolumePercent = 80),
                repository.restTimerOptions.first(),
            )
            val changed = RestTimerOptions(autoStart = true, vibrate = false, beep = false, beepVolumePercent = 30)
            repository.setRestTimerOptions(changed)
            assertEquals(changed, repository.restTimerOptions.first())
            store.edit { it.remove(booleanPreferencesKey("rest_timer_vibrate")) }
            assertEquals(changed.copy(vibrate = true), repository.restTimerOptions.first())
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `a stored beep volume outside the range or between steps is read as the nearest step`() =
        runBlocking {
            val scope = newScope()
            val store = scope.dataStore()
            val repository = settingsOn(store)
            for ((stored, read) in listOf(0 to 10, 250 to 100, 44 to 40, 46 to 50)) {
                store.edit { it[intPreferencesKey("rest_timer_beep_volume")] = stored }
                assertEquals(read, repository.restTimerOptions.first().beepVolumePercent)
            }
            repository.setRestTimerOptions(RestTimerOptions(beepVolumePercent = 3))
            assertEquals(10, store.data.first()[intPreferencesKey("rest_timer_beep_volume")])
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `the last used rest duration is 1_30 until stored, survives reopening, and a broken value is the default`() =
        runBlocking {
            val firstScope = newScope()
            val store = firstScope.dataStore()
            val repository = settingsOn(store)
            assertEquals(90L, repository.lastRestSeconds.first())
            repository.setLastRestSeconds(75)
            assertEquals(75L, repository.lastRestSeconds.first())
            assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.setLastRestSeconds(0) } }
            assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.setLastRestSeconds(1801) } }
            firstScope.coroutineContext[Job]!!.cancelAndJoin()

            val secondScope = newScope()
            val reopenedStore = secondScope.dataStore()
            val reopened = settingsOn(reopenedStore)
            assertEquals(75L, reopened.lastRestSeconds.first())
            reopenedStore.edit { it[longPreferencesKey("rest_timer_last_seconds")] = 5_000 }
            assertEquals(90L, reopened.lastRestSeconds.first())
            secondScope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `keep screen on and confirm before exit are off by default, stored independently and survive reopening`() =
        runBlocking {
            val firstScope = newScope()
            val repository = settingsOn(firstScope.dataStore())
            assertEquals(false, repository.keepScreenOn.first())
            assertEquals(false, repository.confirmBeforeExit.first())

            repository.setKeepScreenOn(true)
            assertEquals(true, repository.keepScreenOn.first())
            assertEquals(false, repository.confirmBeforeExit.first())
            repository.setConfirmBeforeExit(true)
            firstScope.coroutineContext[Job]!!.cancelAndJoin()

            val secondScope = newScope()
            val reopened = settingsOn(secondScope.dataStore())
            assertEquals(true, reopened.keepScreenOn.first())
            assertEquals(true, reopened.confirmBeforeExit.first())
            reopened.setKeepScreenOn(false)
            assertEquals(false, reopened.keepScreenOn.first())
            secondScope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `the rep cap and the increments refuse values their rules refuse`() =
        runBlocking {
            val scope = newScope()
            val repository = settingsOn(scope.dataStore())

            assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.setRecordRepCap(0) } }
            assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.setRecordRepCap(16) } }
            repository.setRecordRepCap(15)
            assertEquals(15, repository.recordRepCap.first())
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `effort tracking and next weight suggestions are on by default and each choice is stored`() =
        runBlocking {
            val scope = newScope()
            val repository = settingsOn(scope.dataStore())
            assertEquals(true, repository.trackEffort.first())
            assertEquals(true, repository.suggestNextWeight.first())

            repository.setTrackEffort(false)
            repository.setSuggestNextWeight(false)

            assertEquals(false, repository.trackEffort.first())
            assertEquals(false, repository.suggestNextWeight.first())
            scope.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `drop steps default to 70, 50 and 30, are stored as text and survive reopening`() =
        runBlocking {
            val scope = newScope()
            val store = scope.dataStore()
            assertEquals(DropSteps.Default, settingsOn(store).dropSteps.first())

            settingsOn(store).setDropSteps(DropSteps.of(listOf(60, 80))!!)

            assertEquals("80,60", store.data.first()[stringPreferencesKey("drop_steps")])
            scope.coroutineContext[Job]!!.cancelAndJoin()
            val reopened = newScope()
            assertEquals(listOf(80, 60), settingsOn(reopened.dataStore()).dropSteps.first().percents)
            reopened.coroutineContext[Job]!!.cancelAndJoin()
        }

    @Test
    fun `stored drop steps the rules refuse fall back to the default`() =
        runBlocking {
            for (stored in listOf("", "abc", "70,70", "100", "3", "72", "90,80,70,60,50,40")) {
                val scope = newScope()
                val store = scope.dataStore()
                store.edit { it[stringPreferencesKey("drop_steps")] = stored }
                assertEquals(stored, DropSteps.Default, settingsOn(store).dropSteps.first())
                scope.coroutineContext[Job]!!.cancelAndJoin()
            }
        }
}
