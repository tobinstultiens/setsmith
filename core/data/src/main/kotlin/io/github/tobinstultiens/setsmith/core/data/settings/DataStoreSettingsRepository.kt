package io.github.tobinstultiens.setsmith.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.tobinstultiens.setsmith.core.domain.calc.BarWeight
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentFilter
import io.github.tobinstultiens.setsmith.core.domain.calc.OneRepMax
import io.github.tobinstultiens.setsmith.core.domain.calc.RestTimerRules
import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarView
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.DeviceWeekStart
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.HomeDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.RecordRepCap
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import io.github.tobinstultiens.setsmith.core.domain.settings.SetsShown
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.domain.settings.WeightIncrement
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutTimerOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** Name of the settings DataStore file (`files/datastore/settings.preferences_pb`); backup and restore copy it. */
internal const val SETTINGS_STORE_NAME = "settings"

/** Stores the app preferences in a Preferences DataStore, which does its own IO off the main thread. */
internal class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>,
    private val device: DeviceWeekStart,
) : SettingsRepository {
    override val themeMode: Flow<ThemeMode> =
        dataStore.data.map { preferences ->
            // An unknown or missing value (for example written by a newer version) falls back to the default.
            ThemeMode.entries.firstOrNull { it.name == preferences[THEME_MODE] } ?: ThemeMode.Default
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME_MODE] = mode.name }
    }

    override val unitSystem: Flow<UnitSystem> =
        dataStore.data.map { preferences ->
            UnitSystem.entries.firstOrNull { it.name == preferences[UNIT_SYSTEM] } ?: UnitSystem.Default
        }

    override suspend fun setUnitSystem(unitSystem: UnitSystem) {
        dataStore.edit { it[UNIT_SYSTEM] = unitSystem.name }
    }

    override val homeDisplayOptions: Flow<HomeDisplayOptions> =
        dataStore.data.map { preferences ->
            val default = HomeDisplayOptions.Default
            HomeDisplayOptions(
                maxSets = preferences[HOME_MAX_SETS]?.takeIf { it in 1..HomeDisplayOptions.MAX_SETS_LIMIT },
                setsShown =
                    SetsShown.entries.firstOrNull { it.name == preferences[HOME_SETS_SHOWN] } ?: default.setsShown,
                showCategoryName = preferences[HOME_SHOW_CATEGORY_NAME] ?: default.showCategoryName,
                showCategoryColor = preferences[HOME_SHOW_CATEGORY_COLOR] ?: default.showCategoryColor,
            )
        }

    override suspend fun setHomeDisplayOptions(options: HomeDisplayOptions) {
        dataStore.edit {
            // No stored limit means "all sets".
            val maxSets = options.maxSets
            if (maxSets == null) it.remove(HOME_MAX_SETS) else it[HOME_MAX_SETS] = maxSets
            it[HOME_SETS_SHOWN] = options.setsShown.name
            it[HOME_SHOW_CATEGORY_NAME] = options.showCategoryName
            it[HOME_SHOW_CATEGORY_COLOR] = options.showCategoryColor
        }
    }

    override val skipEmptyDays: Flow<Boolean> =
        dataStore.data.map { preferences -> preferences[SKIP_EMPTY_DAYS] ?: false }

    override suspend fun setSkipEmptyDays(skip: Boolean) {
        dataStore.edit { it[SKIP_EMPTY_DAYS] = skip }
    }

    override fun weightIncrement(system: UnitSystem): Flow<Double> =
        dataStore.data.map { preferences ->
            // A missing or unusable value (zero, negative, not a number) falls back to the default.
            preferences[weightIncrementKey(system)]?.takeIf { it.isFinite() && it > 0.0 }
                ?: WeightIncrement.default(system)
        }

    override suspend fun setWeightIncrement(
        system: UnitSystem,
        increment: Double,
    ) {
        require(increment.isFinite() && increment > 0.0) { "increment must be above zero" }
        dataStore.edit { it[weightIncrementKey(system)] = increment }
    }

    override fun defaultBarWeight(system: UnitSystem): Flow<Double> =
        dataStore.data.map { preferences ->
            // A missing or unusable value (zero, negative, too heavy, not a number) falls back to the default.
            preferences[barWeightKey(system)]?.takeIf(BarWeight::isValid) ?: BarWeight.default(system)
        }

    override suspend fun setDefaultBarWeight(
        system: UnitSystem,
        weight: Double,
    ) {
        require(BarWeight.isValid(weight)) { "not a bar weight: $weight" }
        dataStore.edit { it[barWeightKey(system)] = weight }
    }

    override val categoryOrder: Flow<CategoryOrder> =
        dataStore.data.map { preferences ->
            CategoryOrder.entries.firstOrNull { it.name == preferences[CATEGORY_ORDER] } ?: CategoryOrder.Default
        }

    override suspend fun setCategoryOrder(order: CategoryOrder) {
        dataStore.edit { it[CATEGORY_ORDER] = order.name }
    }

    // The key is written only by an explicit choice (never by a default), so a missing or unreadable value is
    // "Phone default", and a day somebody picked, in this version or an earlier one, stays what they picked.
    override val weekStartChoice: Flow<WeekStart?> =
        dataStore.data.map { preferences -> WeekStart.entries.firstOrNull { it.name == preferences[WEEK_START] } }

    override val deviceWeekStart: Flow<WeekStart> = device.firstDay

    override val weekStart: Flow<WeekStart> = combine(weekStartChoice, deviceWeekStart, WeekStart::effective)

    override suspend fun setWeekStart(choice: WeekStart?) {
        dataStore.edit {
            if (choice == null) it.remove(WEEK_START) else it[WEEK_START] = choice.name
        }
    }

    override val calendarDisplayOptions: Flow<CalendarDisplayOptions> =
        dataStore.data.map { preferences ->
            val default = CalendarDisplayOptions.Default
            CalendarDisplayOptions(
                view = CalendarView.entries.firstOrNull { it.name == preferences[CALENDAR_VIEW] } ?: default.view,
                oneDot = preferences[CALENDAR_ONE_DOT] ?: default.oneDot,
                listShowDots = preferences[CALENDAR_LIST_DOTS] ?: default.listShowDots,
                listShowCategoryNames = preferences[CALENDAR_LIST_CATEGORY_NAMES] ?: default.listShowCategoryNames,
                listShowSets = preferences[CALENDAR_LIST_SETS] ?: default.listShowSets,
            )
        }

    override suspend fun setCalendarDisplayOptions(options: CalendarDisplayOptions) {
        dataStore.edit {
            it[CALENDAR_VIEW] = options.view.name
            it[CALENDAR_ONE_DOT] = options.oneDot
            it[CALENDAR_LIST_DOTS] = options.listShowDots
            it[CALENDAR_LIST_CATEGORY_NAMES] = options.listShowCategoryNames
            it[CALENDAR_LIST_SETS] = options.listShowSets
        }
    }

    override val markSetsComplete: Flow<Boolean> =
        dataStore.data.map { preferences -> preferences[MARK_SETS_COMPLETE] ?: false }

    override suspend fun setMarkSetsComplete(enabled: Boolean) {
        dataStore.edit { it[MARK_SETS_COMPLETE] = enabled }
    }

    override val autoSelectNextSet: Flow<Boolean> =
        dataStore.data.map { preferences -> preferences[AUTO_SELECT_NEXT_SET] ?: false }

    override suspend fun setAutoSelectNextSet(enabled: Boolean) {
        dataStore.edit { it[AUTO_SELECT_NEXT_SET] = enabled }
    }

    override val trackPersonalRecords: Flow<Boolean> =
        dataStore.data.map { preferences -> preferences[TRACK_PERSONAL_RECORDS] ?: true }

    override suspend fun setTrackPersonalRecords(track: Boolean) {
        dataStore.edit { it[TRACK_PERSONAL_RECORDS] = track }
    }

    override val recordRepCap: Flow<Int> =
        dataStore.data.map { preferences ->
            (preferences[RECORD_REP_CAP] ?: OneRepMax.DEFAULT_REP_CAP).coerceIn(RecordRepCap.MIN, RecordRepCap.MAX)
        }

    override suspend fun setRecordRepCap(cap: Int) {
        require(RecordRepCap.isValid(cap)) { "cap must be from ${RecordRepCap.MIN} to ${RecordRepCap.MAX}" }
        dataStore.edit { it[RECORD_REP_CAP] = cap }
    }

    override val calculatorRounding: Flow<RoundingStep> =
        dataStore.data.map { preferences ->
            RoundingStep.entries.firstOrNull { it.name == preferences[CALCULATOR_ROUNDING] } ?: RoundingStep.Default
        }

    override suspend fun setCalculatorRounding(rounding: RoundingStep) {
        dataStore.edit { it[CALCULATOR_ROUNDING] = rounding.name }
    }

    override val showExerciseUsage: Flow<Boolean> =
        dataStore.data.map { preferences -> preferences[SHOW_EXERCISE_USAGE] ?: false }

    override suspend fun setShowExerciseUsage(show: Boolean) {
        dataStore.edit { it[SHOW_EXERCISE_USAGE] = show }
    }

    // Stored as the chips' codes joined by commas ("dumbbell,other"), empty for "All" (PickerEquipmentCodes).
    override val pickerEquipment: Flow<EquipmentFilter> =
        dataStore.data.map { preferences -> PickerEquipmentCodes.decode(preferences[PICKER_EQUIPMENT]) }

    override suspend fun setPickerEquipment(filter: EquipmentFilter) {
        dataStore.edit { it[PICKER_EQUIPMENT] = PickerEquipmentCodes.encode(filter) }
    }

    override val pickerRoutineId: Flow<Long?> =
        dataStore.data.map { preferences -> preferences[PICKER_ROUTINE_ID] }

    override suspend fun setPickerRoutineId(id: Long?) {
        // No stored id means "All exercises".
        dataStore.edit { if (id == null) it.remove(PICKER_ROUTINE_ID) else it[PICKER_ROUTINE_ID] = id }
    }

    override val workoutShareOptions: Flow<WorkoutShareOptions> =
        dataStore.data.map { preferences ->
            val default = WorkoutShareOptions.Default
            WorkoutShareOptions(
                includeVolume = preferences[SHARE_INCLUDE_VOLUME] ?: default.includeVolume,
                includeSetCounts = preferences[SHARE_INCLUDE_SET_COUNTS] ?: default.includeSetCounts,
            )
        }

    override suspend fun setWorkoutShareOptions(options: WorkoutShareOptions) {
        dataStore.edit {
            it[SHARE_INCLUDE_VOLUME] = options.includeVolume
            it[SHARE_INCLUDE_SET_COUNTS] = options.includeSetCounts
        }
    }

    override val graphOptions: Flow<GraphOptions> =
        dataStore.data.map { preferences ->
            val default = GraphOptions.Default
            GraphOptions(
                showPoints = preferences[GRAPH_SHOW_POINTS] ?: default.showPoints,
                showTrendLine = preferences[GRAPH_SHOW_TREND_LINE] ?: default.showTrendLine,
                startAtZero = preferences[GRAPH_START_AT_ZERO] ?: default.startAtZero,
            )
        }

    override suspend fun setGraphOptions(options: GraphOptions) {
        dataStore.edit {
            it[GRAPH_SHOW_POINTS] = options.showPoints
            it[GRAPH_SHOW_TREND_LINE] = options.showTrendLine
            it[GRAPH_START_AT_ZERO] = options.startAtZero
        }
    }

    override val workoutTimerOptions: Flow<WorkoutTimerOptions> =
        dataStore.data.map { preferences ->
            val default = WorkoutTimerOptions.Default
            WorkoutTimerOptions(
                autoStart = preferences[TIMER_AUTO_START] ?: default.autoStart,
                autoStop = preferences[TIMER_AUTO_STOP] ?: default.autoStop,
            )
        }

    override suspend fun setWorkoutTimerOptions(options: WorkoutTimerOptions) {
        dataStore.edit {
            it[TIMER_AUTO_START] = options.autoStart
            it[TIMER_AUTO_STOP] = options.autoStop
        }
    }

    override val restTimerOptions: Flow<RestTimerOptions> =
        dataStore.data.map { preferences ->
            val default = RestTimerOptions.Default
            RestTimerOptions(
                autoStart = preferences[REST_AUTO_START] ?: default.autoStart,
                vibrate = preferences[REST_VIBRATE] ?: default.vibrate,
                beep = preferences[REST_BEEP] ?: default.beep,
                // A stored volume outside the range or between steps is read as the nearest one the timer offers.
                beepVolumePercent = RestTimerOptions.beepVolume(preferences[REST_BEEP_VOLUME]),
            )
        }

    override suspend fun setRestTimerOptions(options: RestTimerOptions) {
        dataStore.edit {
            it[REST_AUTO_START] = options.autoStart
            it[REST_VIBRATE] = options.vibrate
            it[REST_BEEP] = options.beep
            it[REST_BEEP_VOLUME] = RestTimerOptions.beepVolume(options.beepVolumePercent)
        }
    }

    override val lastRestSeconds: Flow<Long> =
        dataStore.data.map { preferences ->
            // A missing value, or one the timer does not accept (for example from a newer version), is the default.
            preferences[REST_LAST_SECONDS]?.takeIf(RestTimerRules::isValidDuration) ?: RestTimerRules.DEFAULT_SECONDS
        }

    override suspend fun setLastRestSeconds(seconds: Long) {
        require(RestTimerRules.isValidDuration(seconds)) { "not a rest duration: $seconds" }
        dataStore.edit { it[REST_LAST_SECONDS] = seconds }
    }

    override val keepScreenOn: Flow<Boolean> =
        dataStore.data.map { preferences -> preferences[KEEP_SCREEN_ON] ?: false }

    override suspend fun setKeepScreenOn(keep: Boolean) {
        dataStore.edit { it[KEEP_SCREEN_ON] = keep }
    }

    override val confirmBeforeExit: Flow<Boolean> =
        dataStore.data.map { preferences -> preferences[CONFIRM_BEFORE_EXIT] ?: false }

    override suspend fun setConfirmBeforeExit(confirm: Boolean) {
        dataStore.edit { it[CONFIRM_BEFORE_EXIT] = confirm }
    }

    override val trackEffort: Flow<Boolean> =
        dataStore.data.map { preferences -> preferences[TRACK_EFFORT] ?: true }

    override suspend fun setTrackEffort(track: Boolean) {
        dataStore.edit { it[TRACK_EFFORT] = track }
    }

    // Stored as text ("70,50,30"); a value the rules do not accept reads as the default (DropSteps.ofStored).
    override val dropSteps: Flow<DropSteps> =
        dataStore.data.map { preferences -> DropSteps.ofStored(preferences[DROP_STEPS]) }

    override suspend fun setDropSteps(steps: DropSteps) {
        dataStore.edit { it[DROP_STEPS] = steps.code }
    }

    override val suggestNextWeight: Flow<Boolean> =
        dataStore.data.map { preferences -> preferences[SUGGEST_NEXT_WEIGHT] ?: true }

    override suspend fun setSuggestNextWeight(suggest: Boolean) {
        dataStore.edit { it[SUGGEST_NEXT_WEIGHT] = suggest }
    }

    override val lastRoutineId: Flow<Long?> = dataStore.data.map { preferences -> preferences[LAST_ROUTINE_ID] }

    override suspend fun setLastRoutineId(id: Long) {
        dataStore.edit { it[LAST_ROUTINE_ID] = id }
    }

    private companion object {
        val LAST_ROUTINE_ID = longPreferencesKey("last_routine_id")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val TRACK_EFFORT = booleanPreferencesKey("track_effort")
        val DROP_STEPS = stringPreferencesKey("drop_steps")
        val SUGGEST_NEXT_WEIGHT = booleanPreferencesKey("suggest_next_weight")
        val CONFIRM_BEFORE_EXIT = booleanPreferencesKey("confirm_before_exit")
        val REST_AUTO_START = booleanPreferencesKey("rest_timer_auto_start")
        val REST_VIBRATE = booleanPreferencesKey("rest_timer_vibrate")
        val REST_BEEP = booleanPreferencesKey("rest_timer_beep")
        val REST_BEEP_VOLUME = intPreferencesKey("rest_timer_beep_volume")
        val REST_LAST_SECONDS = longPreferencesKey("rest_timer_last_seconds")
        val TIMER_AUTO_START = booleanPreferencesKey("timer_auto_start")
        val TIMER_AUTO_STOP = booleanPreferencesKey("timer_auto_stop")
        val GRAPH_SHOW_POINTS = booleanPreferencesKey("graph_show_points")
        val GRAPH_SHOW_TREND_LINE = booleanPreferencesKey("graph_show_trend_line")
        val GRAPH_START_AT_ZERO = booleanPreferencesKey("graph_start_at_zero")
        val SHARE_INCLUDE_VOLUME = booleanPreferencesKey("share_include_volume")
        val SHARE_INCLUDE_SET_COUNTS = booleanPreferencesKey("share_include_set_counts")
        val CALCULATOR_ROUNDING = stringPreferencesKey("calculator_rounding")
        val SHOW_EXERCISE_USAGE = booleanPreferencesKey("picker_show_usage")
        val PICKER_EQUIPMENT = stringPreferencesKey("picker_equipment")
        val PICKER_ROUTINE_ID = longPreferencesKey("picker_routine_id")
        val MARK_SETS_COMPLETE = booleanPreferencesKey("mark_sets_complete")
        val AUTO_SELECT_NEXT_SET = booleanPreferencesKey("auto_select_next_set")
        val TRACK_PERSONAL_RECORDS = booleanPreferencesKey("track_personal_records")
        val RECORD_REP_CAP = intPreferencesKey("record_rep_cap")
        val WEEK_START = stringPreferencesKey("week_start")
        val CALENDAR_VIEW = stringPreferencesKey("calendar_view")
        val CALENDAR_ONE_DOT = booleanPreferencesKey("calendar_one_dot")
        val CALENDAR_LIST_DOTS = booleanPreferencesKey("calendar_list_dots")
        val CALENDAR_LIST_CATEGORY_NAMES = booleanPreferencesKey("calendar_list_category_names")
        val CALENDAR_LIST_SETS = booleanPreferencesKey("calendar_list_sets")

        fun weightIncrementKey(system: UnitSystem) = doublePreferencesKey("weight_increment_${system.name.lowercase()}")

        fun barWeightKey(system: UnitSystem) = doublePreferencesKey("bar_weight_${system.name.lowercase()}")

        val THEME_MODE = stringPreferencesKey("theme_mode")
        val UNIT_SYSTEM = stringPreferencesKey("unit_system")
        val HOME_MAX_SETS = intPreferencesKey("home_max_sets")
        val HOME_SETS_SHOWN = stringPreferencesKey("home_sets_shown")
        val HOME_SHOW_CATEGORY_NAME = booleanPreferencesKey("home_show_category_name")
        val SKIP_EMPTY_DAYS = booleanPreferencesKey("skip_empty_days")
        val HOME_SHOW_CATEGORY_COLOR = booleanPreferencesKey("home_show_category_color")
        val CATEGORY_ORDER = stringPreferencesKey("category_order")
    }
}
