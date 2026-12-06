package io.github.tobinstultiens.setsmith.core.domain.settings

import kotlinx.coroutines.flow.Flow

/**
 * App-wide preferences. Reads that can change return a [Flow]; writes are main-safe. The picker's option is declared
 * in [PickerSettings], the share dialog's options in [WorkoutShareSettings], the Graph tab's in [GraphSettings], the
 * workout timer's in [WorkoutTimerSettings], the rest timer's in [RestTimerSettings], keep-screen-on and
 * confirm-before-exit in [BehaviourSettings], the plate calculator's default bar weight in [PlateSettings] and the
 * effort and drop set options in [EffortSettings], which keeps this interface under the detekt limit of functions per
 * interface.
 */
interface SettingsRepository :
    PickerSettings,
    WorkoutShareSettings,
    GraphSettings,
    WorkoutTimerSettings,
    RestTimerSettings,
    BehaviourSettings,
    PlateSettings,
    RoutineSettings,
    EffortSettings {
    /** The stored theme choice; [ThemeMode.Default] until one is stored. */
    val themeMode: Flow<ThemeMode>

    suspend fun setThemeMode(mode: ThemeMode)

    /** The stored unit system; [UnitSystem.Default] until one is stored. */
    val unitSystem: Flow<UnitSystem>

    suspend fun setUnitSystem(unitSystem: UnitSystem)

    /** How the home screen lists a workout; [HomeDisplayOptions.Default] until options are stored. */
    val homeDisplayOptions: Flow<HomeDisplayOptions>

    suspend fun setHomeDisplayOptions(options: HomeDisplayOptions)

    /**
     * Whether swiping or tapping the arrows on the home screen jumps over days without a workout;
     * false until stored.
     */
    val skipEmptyDays: Flow<Boolean>

    suspend fun setSkipEmptyDays(skip: Boolean)

    /**
     * The step of the weight plus and minus buttons, in the weight unit of [system];
     * [WeightIncrement.default] until one is stored. Kept per system because 2.5 kg and 2.5 lb differ.
     */
    fun weightIncrement(system: UnitSystem): Flow<Double>

    /** Stores the weight [increment] for [system]; it must be above zero. */
    suspend fun setWeightIncrement(
        system: UnitSystem,
        increment: Double,
    )

    /** How exercise categories are listed; [CategoryOrder.Default] until one is stored. */
    val categoryOrder: Flow<CategoryOrder>

    suspend fun setCategoryOrder(order: CategoryOrder)

    /** The weekday the user chose for calendar weeks; null (the default) means "Phone default". */
    val weekStartChoice: Flow<WeekStart?>

    /** What "Phone default" means now: the first day of the week of the phone's region or preference. */
    val deviceWeekStart: Flow<WeekStart>

    /**
     * The weekday calendar weeks start on: the choice, else the phone's default ([WeekStart.effective]). Every
     * week-based view takes it from here.
     */
    val weekStart: Flow<WeekStart>

    /** Stores [choice], or "Phone default" when it is null. */
    suspend fun setWeekStart(choice: WeekStart?)

    /** How the calendar looks; [CalendarDisplayOptions.Default] until options are stored. */
    val calendarDisplayOptions: Flow<CalendarDisplayOptions>

    suspend fun setCalendarDisplayOptions(options: CalendarDisplayOptions)

    /**
     * Whether set rows have a checkbox and progress is shown (LOG-09); false until stored. Turning it off only hides
     * them: the ticks stay stored.
     */
    val markSetsComplete: Flow<Boolean>

    suspend fun setMarkSetsComplete(enabled: Boolean)

    /**
     * Whether ticking a set selects the next incomplete one; false until stored. Only used while [markSetsComplete]
     * is on.
     */
    val autoSelectNextSet: Flow<Boolean>

    suspend fun setAutoSelectNextSet(enabled: Boolean)

    /** Whether trophies and the "New personal record" notice are shown (PRG-02); true until stored. */
    val trackPersonalRecords: Flow<Boolean>

    suspend fun setTrackPersonalRecords(track: Boolean)

    /**
     * The most reps a set may have to count towards the best estimated one-rep max, 1 to 15; 15 until stored.
     * A stored value outside the range is clamped into it.
     */
    val recordRepCap: Flow<Int>

    /** Stores the rep cap; it must be from 1 to 15. */
    suspend fun setRecordRepCap(cap: Int)

    /** What the results of the calculators are rounded to, shared by both (TLS-02); [RoundingStep.Default] until stored. */
    val calculatorRounding: Flow<RoundingStep>

    suspend fun setCalculatorRounding(rounding: RoundingStep)
}
