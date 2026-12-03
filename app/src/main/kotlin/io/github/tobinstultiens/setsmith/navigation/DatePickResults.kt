package io.github.tobinstultiens.setsmith.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import java.time.LocalDate

/**
 * The app's one way of returning a result from a screen opened to pick something: the picked values, by request
 * name, until the caller has taken them.
 *
 * A screen that needs a value opens the picking screen's key with a request name (`CalendarKey(pickRequest = ...)`,
 * `PickExerciseKey(pickRequest = ...)`). When the user picks, the navigation display stores the value here under
 * that name and goes back, so the caller's screen is shown again; it reads the value with [peek] and removes it with
 * [consume] once it has used it. The results survive rotation and the process being killed (they are saved with
 * the back stack). Each kind of value has its own subclass ([DatePickResults], [ExercisePickResults]), so a caller
 * cannot read a date as an exercise.
 */
abstract class PickResults<T : Any> internal constructor(
    initial: Map<String, String>,
    private val parse: (String) -> T,
) {
    private val results = mutableStateMapOf<String, String>().apply { putAll(initial) }

    internal fun asMap(): Map<String, String> = results.toMap()

    internal fun post(
        request: String,
        value: String,
    ) {
        results[request] = value
    }

    /** The value picked for [request], or null if none is waiting. Reading it in a composable observes changes. */
    fun peek(request: String): T? = results[request]?.let(parse)

    /** Removes the value picked for [request] after the caller has used it. */
    fun consume(request: String) {
        results.remove(request)
    }
}

/**
 * The dates picked in the calendar's picker mode, by request name, until the caller has taken them.
 *
 * A screen that needs a date opens `CalendarKey(pickRequest = "my-request")`. When the user taps a day the
 * navigation display stores the ISO date here under that name and goes back, so the caller's screen is shown
 * again; it reads the date with [peek] and removes it with [consume] once it has used it. The results survive
 * rotation and the process being killed (they are saved with the back stack).
 */
class DatePickResults internal constructor(
    initial: Map<String, String> = emptyMap(),
) : PickResults<LocalDate>(initial, LocalDate::parse)

/** The results of the picker mode of the calendar; provided by [SetsmithNavDisplay]. */
val LocalDatePickResults = compositionLocalOf { DatePickResults() }

@Composable
internal fun rememberDatePickResults(): DatePickResults = rememberPickResults(::DatePickResults)

/** Remembers results of one kind, saved with the back stack (request and value as one string per entry). */
@Composable
internal fun <R : PickResults<*>> rememberPickResults(create: (Map<String, String>) -> R): R =
    rememberSaveable(
        saver =
            Saver(
                save = { it.asMap().entries.map { entry -> "${entry.key}\u0000${entry.value}" } },
                restore = { saved ->
                    create(saved.associate { it.substringBefore('\u0000') to it.substringAfter('\u0000') })
                },
            ),
    ) { create(emptyMap()) }
