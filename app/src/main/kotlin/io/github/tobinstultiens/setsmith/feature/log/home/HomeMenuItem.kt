package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.annotation.StringRes
import io.github.tobinstultiens.setsmith.R

/** The entries of the overflow menu that lead to another part of the app. */
enum class HomeMenuItem(
    @StringRes val label: Int,
) {
    Routines(R.string.destination_routines),
    BodyTracker(R.string.destination_body_tracker),
    Analysis(R.string.destination_analysis),
    Goals(R.string.destination_goals),
    Tools(R.string.destination_tools),
    Settings(R.string.destination_settings),
}
