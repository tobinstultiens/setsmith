package io.github.tobinstultiens.setsmith.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import java.time.LocalDate

/**
 * Navigation key of the review of "Move workout" (GAP-02): the sets of [date], an ISO date (`2026-12-02`), to tick,
 * then the date to move them to. The review hands what the user chose back to the screen that opened it as a
 * [MoveRequest] under [pickRequest] (see [MoveRequestResults]) and closes.
 */
@Serializable
data class MoveWorkoutKey(
    val date: String,
    val pickRequest: String,
) : NavKey

/** What the move review asks for: move the workout of [from] to [to], except the sets [kept] the user unticked. */
data class MoveRequest(
    val from: LocalDate,
    val to: LocalDate,
    val kept: Set<Long>,
) {
    internal fun encode(): String = listOf(from, to, kept.sorted().joinToString(",")).joinToString("|")

    internal companion object {
        fun decode(text: String): MoveRequest {
            val (from, to, kept) = text.split('|', limit = 3)
            return MoveRequest(
                from = LocalDate.parse(from),
                to = LocalDate.parse(to),
                kept =
                    kept
                        .split(',')
                        .filter { it.isNotEmpty() }
                        .map(String::toLong)
                        .toSet(),
            )
        }
    }
}

/**
 * The moves asked for in the review of "Move workout", by request name, until the caller has taken them: the
 * counterpart of [DatePickResults] for a [MoveRequest], on the same [PickResults] mechanism, so it survives rotation
 * and the process being killed with the back stack.
 */
class MoveRequestResults internal constructor(
    initial: Map<String, String> = emptyMap(),
) : PickResults<MoveRequest>(initial, MoveRequest::decode) {
    internal fun post(
        request: String,
        move: MoveRequest,
    ) = post(request, move.encode())
}

/** The results of the move review; provided by [SetsmithNavDisplay]. */
val LocalMoveRequestResults = compositionLocalOf { MoveRequestResults() }

@Composable
internal fun rememberMoveRequestResults(): MoveRequestResults = rememberPickResults(::MoveRequestResults)
