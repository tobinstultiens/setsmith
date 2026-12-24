package io.github.tobinstultiens.setsmith.core.domain.settings

import io.github.tobinstultiens.setsmith.core.domain.calc.BarWeight
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentFilter
import io.github.tobinstultiens.setsmith.core.domain.calc.OneRepMax
import io.github.tobinstultiens.setsmith.core.domain.calc.RestTimerRules
import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** In-memory [SettingsRepository] for tests in any module. */
class FakeSettingsRepository(
    initialThemeMode: ThemeMode = ThemeMode.Default,
    initialUnitSystem: UnitSystem = UnitSystem.Default,
    initialHomeDisplayOptions: HomeDisplayOptions = HomeDisplayOptions.Default,
    initialSkipEmptyDays: Boolean = false,
    initialCategoryOrder: CategoryOrder = CategoryOrder.Default,
    initialMarkSetsComplete: Boolean = false,
    initialAutoSelectNextSet: Boolean = false,
    initialWorkoutTimerOptions: WorkoutTimerOptions = WorkoutTimerOptions.Default,
    initialRestTimerOptions: RestTimerOptions = RestTimerOptions.Default,
    initialLastRestSeconds: Long = RestTimerRules.DEFAULT_SECONDS,
) : SettingsRepository {
    private val theme = MutableStateFlow(initialThemeMode)
    private val units = MutableStateFlow(initialUnitSystem)
    private val homeOptions = MutableStateFlow(initialHomeDisplayOptions)
    private val skipEmpty = MutableStateFlow(initialSkipEmptyDays)
    private val increments = MutableStateFlow<Map<UnitSystem, Double>>(emptyMap())

    override val themeMode: Flow<ThemeMode> = theme

    override suspend fun setThemeMode(mode: ThemeMode) {
        theme.value = mode
    }

    override val unitSystem: Flow<UnitSystem> = units

    override suspend fun setUnitSystem(unitSystem: UnitSystem) {
        units.value = unitSystem
    }

    override val homeDisplayOptions: Flow<HomeDisplayOptions> = homeOptions

    override suspend fun setHomeDisplayOptions(options: HomeDisplayOptions) {
        homeOptions.value = options
    }

    override val skipEmptyDays: Flow<Boolean> = skipEmpty

    override suspend fun setSkipEmptyDays(skip: Boolean) {
        skipEmpty.value = skip
    }

    override fun weightIncrement(system: UnitSystem): Flow<Double> =
        increments.map { it[system] ?: WeightIncrement.default(system) }

    override suspend fun setWeightIncrement(
        system: UnitSystem,
        increment: Double,
    ) {
        require(increment > 0.0) { "increment must be above zero" }
        increments.update { it + (system to increment) }
    }

    private val categoryOrderState = MutableStateFlow(initialCategoryOrder)

    override val categoryOrder: Flow<CategoryOrder> = categoryOrderState

    override suspend fun setCategoryOrder(order: CategoryOrder) {
        categoryOrderState.value = order
    }

    private val weekStartChoiceState = MutableStateFlow<WeekStart?>(null)
    private val deviceWeekStartState = MutableStateFlow(WeekStart.MONDAY)

    override val weekStartChoice: Flow<WeekStart?> = weekStartChoiceState
    override val deviceWeekStart: Flow<WeekStart> = deviceWeekStartState
    override val weekStart: Flow<WeekStart> =
        combine(weekStartChoiceState, deviceWeekStartState, WeekStart::effective)

    override suspend fun setWeekStart(choice: WeekStart?) {
        weekStartChoiceState.value = choice
    }

    /** Test control: what the "phone" says the week starts on. */
    fun setDeviceWeekStart(start: WeekStart) {
        deviceWeekStartState.value = start
    }

    private val calendarOptions = MutableStateFlow(CalendarDisplayOptions.Default)

    override val calendarDisplayOptions: Flow<CalendarDisplayOptions> = calendarOptions

    override suspend fun setCalendarDisplayOptions(options: CalendarDisplayOptions) {
        calendarOptions.value = options
    }

    private val markComplete = MutableStateFlow(initialMarkSetsComplete)

    override val markSetsComplete: Flow<Boolean> = markComplete

    override suspend fun setMarkSetsComplete(enabled: Boolean) {
        markComplete.value = enabled
    }

    private val autoSelect = MutableStateFlow(initialAutoSelectNextSet)

    override val autoSelectNextSet: Flow<Boolean> = autoSelect

    override suspend fun setAutoSelectNextSet(enabled: Boolean) {
        autoSelect.value = enabled
    }

    private val trackRecords = MutableStateFlow(true)

    override val trackPersonalRecords: Flow<Boolean> = trackRecords

    override suspend fun setTrackPersonalRecords(track: Boolean) {
        trackRecords.value = track
    }

    private val repCap = MutableStateFlow(OneRepMax.DEFAULT_REP_CAP)

    override val recordRepCap: Flow<Int> = repCap

    override suspend fun setRecordRepCap(cap: Int) {
        require(cap in 1..OneRepMax.MAX_RECORD_REPS) { "cap must be from 1 to ${OneRepMax.MAX_RECORD_REPS}" }
        repCap.value = cap
    }

    private val shareOptions = MutableStateFlow(WorkoutShareOptions.Default)

    override val workoutShareOptions: Flow<WorkoutShareOptions> = shareOptions

    override suspend fun setWorkoutShareOptions(options: WorkoutShareOptions) {
        shareOptions.value = options
    }

    private val roundingState = MutableStateFlow(RoundingStep.Default)

    override val calculatorRounding: Flow<RoundingStep> = roundingState

    override suspend fun setCalculatorRounding(rounding: RoundingStep) {
        roundingState.value = rounding
    }

    private val usageState = MutableStateFlow(false)

    override val showExerciseUsage: Flow<Boolean> = usageState

    override suspend fun setShowExerciseUsage(show: Boolean) {
        usageState.value = show
    }

    private val pickerEquipmentState = MutableStateFlow(EquipmentFilter.ALL)

    override val pickerEquipment: Flow<EquipmentFilter> = pickerEquipmentState

    override suspend fun setPickerEquipment(filter: EquipmentFilter) {
        pickerEquipmentState.value = filter
    }

    private val pickerRoutine = MutableStateFlow<Long?>(null)

    override val pickerRoutineId: Flow<Long?> = pickerRoutine

    override suspend fun setPickerRoutineId(id: Long?) {
        pickerRoutine.value = id
    }

    private val graphOptionsState = MutableStateFlow(GraphOptions.Default)

    override val graphOptions: Flow<GraphOptions> = graphOptionsState

    override suspend fun setGraphOptions(options: GraphOptions) {
        graphOptionsState.value = options
    }

    private val timerOptionsState = MutableStateFlow(initialWorkoutTimerOptions)

    override val workoutTimerOptions: Flow<WorkoutTimerOptions> = timerOptionsState

    override suspend fun setWorkoutTimerOptions(options: WorkoutTimerOptions) {
        timerOptionsState.value = options
    }

    private val restOptionsState = MutableStateFlow(initialRestTimerOptions)

    override val restTimerOptions: Flow<RestTimerOptions> = restOptionsState

    override suspend fun setRestTimerOptions(options: RestTimerOptions) {
        restOptionsState.value = options
    }

    private val lastRestState = MutableStateFlow(initialLastRestSeconds)

    override val lastRestSeconds: Flow<Long> = lastRestState

    override suspend fun setLastRestSeconds(seconds: Long) {
        require(RestTimerRules.isValidDuration(seconds)) { "not a rest duration: $seconds" }
        lastRestState.value = seconds
    }

    private val keepOnState = MutableStateFlow(false)

    override val keepScreenOn: Flow<Boolean> = keepOnState

    override suspend fun setKeepScreenOn(keep: Boolean) {
        keepOnState.value = keep
    }

    private val confirmExitState = MutableStateFlow(false)

    override val confirmBeforeExit: Flow<Boolean> = confirmExitState

    override suspend fun setConfirmBeforeExit(confirm: Boolean) {
        confirmExitState.value = confirm
    }

    private val trackEffortState = MutableStateFlow(true)

    override val trackEffort: Flow<Boolean> = trackEffortState

    override suspend fun setTrackEffort(track: Boolean) {
        trackEffortState.value = track
    }

    private val dropStepsState = MutableStateFlow(DropSteps.Default)

    override val dropSteps: Flow<DropSteps> = dropStepsState

    override suspend fun setDropSteps(steps: DropSteps) {
        dropStepsState.value = steps
    }

    private val suggestNextWeightState = MutableStateFlow(true)

    override val suggestNextWeight: Flow<Boolean> = suggestNextWeightState

    override suspend fun setSuggestNextWeight(suggest: Boolean) {
        suggestNextWeightState.value = suggest
    }

    private val barWeights = MutableStateFlow<Map<UnitSystem, Double>>(emptyMap())

    override fun defaultBarWeight(system: UnitSystem): Flow<Double> =
        barWeights.map { it[system] ?: BarWeight.default(system) }

    override suspend fun setDefaultBarWeight(
        system: UnitSystem,
        weight: Double,
    ) {
        require(BarWeight.isValid(weight)) { "not a bar weight: $weight" }
        barWeights.update { it + (system to weight) }
    }

    private val lastRoutine = MutableStateFlow<Long?>(null)

    override val lastRoutineId: Flow<Long?> = lastRoutine

    override suspend fun setLastRoutineId(id: Long) {
        lastRoutine.value = id
    }
}
