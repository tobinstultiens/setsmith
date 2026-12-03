package io.github.tobinstultiens.setsmith.shared

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.CompletionProgress

/** The ticked and total sets of an exercise in the dense style of the log ("2/3"); TalkBack reads "2 of 3 sets done". */
@Composable
fun ProgressCount(
    progress: CompletionProgress,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.progress_count_description, progress.completed, progress.total)
    Text(
        text = stringResource(R.string.progress_count, progress.completed, progress.total),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.semantics { contentDescription = description },
    )
}
