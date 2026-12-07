package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.shared.LocalClock
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@PreviewLightDark
@Composable
private fun RestTimerPanelPreview() {
    val now = Instant.parse("2026-12-03T18:00:00Z")
    SetsmithTheme {
        CompositionLocalProvider(LocalClock provides Clock.fixed(now, ZoneOffset.UTC)) {
            Surface {
                RestTimerPanelContent(
                    RestTimerUi(timer = RestTimerState.Running(now.plusSeconds(65), 90), exerciseRestSeconds = 90),
                    RestTimerActions(),
                )
            }
        }
    }
}
