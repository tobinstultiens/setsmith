package io.github.tobinstultiens.setsmith.feature.body

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementUnit
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme

@PreviewLightDark
@Composable
private fun ManageMeasurementsScreenPreview() {
    SetsmithTheme {
        ManageMeasurementsScreen(
            state =
                ManageMeasurementsUiState(
                    isLoading = false,
                    measurements =
                        listOf(
                            ManagedMeasurementRow(
                                1,
                                "Body Weight",
                                ShownUnit(MeasurementUnit.KILOGRAMS),
                                true,
                                false,
                                true,
                            ),
                            ManagedMeasurementRow(2, "Body Fat", ShownUnit(MeasurementUnit.PERCENT), true, true, true),
                            ManagedMeasurementRow(
                                3,
                                "Neck",
                                ShownUnit(MeasurementUnit.CENTIMETRES),
                                false,
                                true,
                                false,
                            ),
                        ),
                ),
            actions = ManageMeasurementsActions({}, {}, { _, _ -> }, { _, _ -> }, { _, _, _ -> }),
        )
    }
}
