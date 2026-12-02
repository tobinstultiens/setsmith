package io.github.tobinstultiens.setsmith.feature.log.home

import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import java.time.LocalDate

/** What the home screen shows: the day in the top bar and the theme choice listed in the overflow menu. */
data class HomeUiState(
    val date: LocalDate,
    val themeMode: ThemeMode = ThemeMode.Default,
)
