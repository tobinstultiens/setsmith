package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import io.github.tobinstultiens.setsmith.shared.SetFormatter
import io.github.tobinstultiens.setsmith.shared.unitLabels

/** Test tag of the Drop pop-up. */
internal const val DROP_SHEET_TAG = "drop-sheet"

/**
 * What the Drop button, its pop-up and the drop state do (EFF-03): [onDropClick] opens the pop-up, [onDismiss] closes
 * it, [onStepSelect] chooses a step (its percentage), [onNotADrop] leaves the drop state.
 */
data class TrainingDropActions(
    val onDropClick: () -> Unit = {},
    val onDismiss: () -> Unit = {},
    val onStepSelect: (percent: Int) -> Unit = {},
    val onNotADrop: () -> Unit = {},
)

/** The drop actions wired to [viewModel]. */
internal fun dropActions(viewModel: TrainingViewModel) =
    TrainingDropActions(
        onDropClick = viewModel::onDropClick,
        onDismiss = viewModel::onDropDismiss,
        onStepSelect = viewModel::onDropStepSelect,
        onNotADrop = viewModel::onNotADropClick,
    )

/**
 * The pop-up "Drop to" (EFF-03, mock-up `docs/design/effort-drop-sets/DropSheet.dc.html`): a bottom sheet with the
 * title, a line that says which set it drops from and that the weights are rounded to the weight step, one button per
 * drop step (the percentage large in the accent colour, the resulting weight under it), three to a row, and Cancel.
 * Opening it changes nothing; only a step does.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun DropSheet(
    sheet: DropSheetUi,
    units: UnitSystem,
    actions: TrainingDropActions,
) {
    val locale = LocalLocale.current.platformLocale
    val labels = unitLabels()
    val weights = remember(units, locale, labels) { SetFormatter(units, locale, labels) }
    ModalBottomSheet(onDismissRequest = actions.onDismiss, modifier = Modifier.testTag(DROP_SHEET_TAG)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
        ) {
            Text(
                text = stringResource(R.string.drop_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.drop_sheet_from, sheet.setNumber, weights.weight(sheet.setWeightKg)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.Xs),
                horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
                verticalArrangement = Arrangement.spacedBy(Spacing.Md),
                maxItemsInEachRow = STEPS_PER_ROW,
            ) {
                for (step in sheet.steps) {
                    DropStepButton(
                        percent = step.percent,
                        weight = weights.weight(step.weightKg),
                        onClick = { actions.onStepSelect(step.percent) },
                        modifier = Modifier.weight(1f),
                    )
                }
                // Empty places keep a last row of one or two steps as wide as the others.
                repeat((STEPS_PER_ROW - sheet.steps.size % STEPS_PER_ROW) % STEPS_PER_ROW) {
                    Spacer(Modifier.weight(1f))
                }
            }
            TextButton(
                onClick = actions.onDismiss,
                modifier = Modifier.fillMaxWidth().heightIn(min = Spacing.MinTouchTarget),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    }
}

/** One step: the percentage, and under it the weight it drops to; read as "50%, 30 kg". */
@Composable
private fun DropStepButton(
    percent: Int,
    weight: String,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val percentText = stringResource(R.string.drop_sheet_percent, percent)
    val description = stringResource(R.string.drop_sheet_step_description, percentText, weight)
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = STEP_HEIGHT).semantics { contentDescription = description },
        shape = RoundedCornerShape(STEP_CORNER),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        contentPadding = PaddingValues(Spacing.Xs),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = percentText,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            Text(
                text = weight,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}

private const val STEPS_PER_ROW = 3

/** The steps are larger than a plain button, as in the mock-up: two lines of text. */
private val STEP_HEIGHT = 72.dp

private val STEP_CORNER = 14.dp
