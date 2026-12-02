package io.github.tobinstultiens.setsmith.feature.log.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The home shell: a top bar with the date, calendar and add-exercise actions and an overflow menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onCalendarClick: () -> Unit,
    onAddExerciseClick: () -> Unit,
    onMenuItemClick: (HomeMenuItem) -> Unit,
    onThemeClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val dateText = state.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(dateText) },
                actions = {
                    IconButton(onClick = onCalendarClick) {
                        Icon(SetsmithIcons.Calendar, contentDescription = stringResource(R.string.action_calendar))
                    }
                    IconButton(onClick = onAddExerciseClick) {
                        Icon(SetsmithIcons.Add, contentDescription = stringResource(R.string.action_add_exercise))
                    }
                    OverflowMenu(
                        themeMode = state.themeMode,
                        onMenuItemClick = onMenuItemClick,
                        onThemeClick = onThemeClick,
                    )
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.home_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OverflowMenu(
    themeMode: ThemeMode,
    onMenuItemClick: (HomeMenuItem) -> Unit,
    onThemeClick: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(SetsmithIcons.MoreVert, contentDescription = stringResource(R.string.action_more_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (item in HomeMenuItem.entries) {
                DropdownMenuItem(
                    text = { Text(stringResource(item.label)) },
                    onClick = {
                        expanded = false
                        onMenuItemClick(item)
                    },
                )
            }
            HorizontalDivider()
            // Stays open so the choice can be cycled and seen; replaced by the settings screen later.
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_theme, stringResource(themeMode.label()))) },
                onClick = onThemeClick,
            )
        }
    }
}

@StringRes
private fun ThemeMode.label(): Int =
    when (this) {
        ThemeMode.SYSTEM -> R.string.theme_system
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
    }

@PreviewLightDark
@Composable
private fun HomeScreenPreview() {
    SetsmithTheme {
        HomeScreen(
            state = HomeUiState(date = LocalDate.of(2026, 12, 2)),
            onCalendarClick = {},
            onAddExerciseClick = {},
            onMenuItemClick = {},
            onThemeClick = {},
        )
    }
}
