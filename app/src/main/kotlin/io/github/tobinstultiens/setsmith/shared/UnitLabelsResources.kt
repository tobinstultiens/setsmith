package io.github.tobinstultiens.setsmith.shared

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import io.github.tobinstultiens.setsmith.R

/** The unit names for [SetFormatter], read from string resources. */
@Composable
fun unitLabels(): UnitLabels = unitLabels(LocalResources.current)

/** The unit names for [SetFormatter], read from [resources]; for text built outside composition, such as a share. */
fun unitLabels(resources: Resources): UnitLabels =
    UnitLabels(
        kilograms = resources.getString(R.string.unit_kilograms),
        pounds = resources.getString(R.string.unit_pounds),
        metres = resources.getString(R.string.unit_metres),
        kilometres = resources.getString(R.string.unit_kilometres),
        miles = resources.getString(R.string.unit_miles),
        feet = resources.getString(R.string.unit_feet),
        reps = resources.getQuantityString(R.plurals.unit_reps, 2),
        rep = resources.getQuantityString(R.plurals.unit_reps, 1),
    )
