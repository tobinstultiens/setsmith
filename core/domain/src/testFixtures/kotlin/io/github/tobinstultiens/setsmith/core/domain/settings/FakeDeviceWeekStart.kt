package io.github.tobinstultiens.setsmith.core.domain.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** A [DeviceWeekStart] whose "phone default" a test sets. */
class FakeDeviceWeekStart(
    initial: WeekStart = WeekStart.MONDAY,
) : DeviceWeekStart {
    private val state = MutableStateFlow(initial)

    override val firstDay: Flow<WeekStart> = state

    fun set(start: WeekStart) {
        state.value = start
    }
}
