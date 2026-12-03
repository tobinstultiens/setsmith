package io.github.tobinstultiens.setsmith.core.domain.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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

    private val weekStartState = MutableStateFlow(WeekStart.Default)

    override val weekStart: Flow<WeekStart> = weekStartState

    override suspend fun setWeekStart(weekStart: WeekStart) {
        weekStartState.value = weekStart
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
}
