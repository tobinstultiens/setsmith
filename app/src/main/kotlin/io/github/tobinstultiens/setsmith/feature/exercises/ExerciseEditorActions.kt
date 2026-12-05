package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.core.os.ConfigurationCompat
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.SetField
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeImpact
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitChangeMode
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.ConfirmationDialog
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing
import java.text.NumberFormat
import java.util.Locale

/** The callbacks of the exercise editor, grouped so the screen's signature stays readable. */
data class ExerciseEditorActions(
    val onBack: () -> Unit,
    val onNameChange: (String) -> Unit,
    val onNotesChange: (String) -> Unit,
    val onCategoryChange: (Long) -> Unit,
    val onTypeChange: (ExerciseType) -> Unit,
    val onWeightUnitChange: (ExerciseWeightUnit) -> Unit,
    val onSave: () -> Unit,
    val onSaveAndNew: () -> Unit,
    val onConfirmTypeChange: () -> Unit,
    val onDismissTypeChange: () -> Unit,
    val onChooseWeightUnitMode: (WeightUnitChangeMode) -> Unit,
    val onDismissWeightUnitChange: () -> Unit,
    val onDelete: () -> Unit,
    val onConfirmDelete: () -> Unit,
    val onDismissDelete: () -> Unit,
    val extras: ExerciseExtrasActions = ExerciseExtrasActions(),
    val newCategory: NewCategoryActions = NewCategoryActions(),
)

/** The callbacks of the editor's permanent extras (EXR-03): link, increment, rest time, default graph and star. */
data class ExerciseExtrasActions(
    val onLinkChange: (String) -> Unit = {},
    val onIncrementChange: (Double?) -> Unit = {},
    val onRestChange: (Long) -> Unit = {},
    val onDefaultGraphChange: (GraphMetric?) -> Unit = {},
    val onFavouriteChange: (Boolean) -> Unit = {},
)

/** The callbacks of the "New category" entry of the category choice and its dialog (GAP-05). */
data class NewCategoryActions(
    val onOpen: () -> Unit = {},
    val onNameChange: (String) -> Unit = {},
    val onColorChange: (Int) -> Unit = {},
    val onCreate: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)

/** Callbacks that do nothing, for previews. */
internal val previewActions =
    ExerciseEditorActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
