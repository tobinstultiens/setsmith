package io.github.tobinstultiens.setsmith.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

/**
 * The exercises chosen in the exercise picker's pick mode, by request name, until the caller has taken them: the
 * counterpart of [DatePickResults] for exercise ids, on the same [PickResults] mechanism.
 *
 * A screen that needs an exercise opens `PickExerciseKey(pickRequest = "my-request")`. When the user chooses one
 * the navigation display stores its id here under that name and goes back; the caller reads it with [peek] and
 * removes it with [consume] once it has used it:
 *
 * ```
 * val results = LocalExercisePickResults.current
 * val picked: Long? = results.peek("my-request")
 * LaunchedEffect(picked) { if (picked != null) { viewModel.onExercisePicked(picked); results.consume("my-request") } }
 * ```
 */
class ExercisePickResults internal constructor(
    initial: Map<String, String> = emptyMap(),
) : PickResults<Long>(initial, String::toLong)

/** The results of the exercise picker's pick mode; provided by [SetsmithNavDisplay]. */
val LocalExercisePickResults = compositionLocalOf { ExercisePickResults() }

@Composable
internal fun rememberExercisePickResults(): ExercisePickResults = rememberPickResults(::ExercisePickResults)
