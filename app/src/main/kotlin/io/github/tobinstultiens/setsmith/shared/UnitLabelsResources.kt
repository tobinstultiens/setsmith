package io.github.tobinstultiens.setsmith.shared

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.tobinstultiens.setsmith.R

/** The unit names for [SetFormatter], read from string resources. */
@Composable
fun unitLabels(): UnitLabels =
    UnitLabels(
        kilograms = stringResource(R.string.unit_kilograms),
        pounds = stringResource(R.string.unit_pounds),
        metres = stringResource(R.string.unit_metres),
        kilometres = stringResource(R.string.unit_kilometres),
        miles = stringResource(R.string.unit_miles),
        feet = stringResource(R.string.unit_feet),
        reps = stringResource(R.string.unit_reps),
    )
