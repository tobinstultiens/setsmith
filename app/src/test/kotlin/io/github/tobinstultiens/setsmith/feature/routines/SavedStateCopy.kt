package io.github.tobinstultiens.setsmith.feature.routines

import androidx.lifecycle.SavedStateHandle

/** A new handle with the values of [state], as the system hands them to a ViewModel after the process was killed. */
internal fun copyOf(state: SavedStateHandle): SavedStateHandle =
    SavedStateHandle(state.keys().associateWith { state.get<Any>(it) })
