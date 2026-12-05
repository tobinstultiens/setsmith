package io.github.tobinstultiens.setsmith.core.domain.update

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Watches an install that has sent no result yet (UPD-01), so it cannot stay [UpdateStatus.Installing] for good (the
 * system's confirmation was never shown, or was left).
 *
 * It looks at the committed session, then waits up to [UpdateRules.INSTALL_STALL_WINDOW]. The wait ends at once when
 * the status leaves Installing (a result came: nothing more to do). When the window passes and the session is gone
 * or its progress did not move, it takes the step turn, checks that the same install still waits, abandons the
 * session and makes the verified update ready again ([UpdateEvent.InstallStalled]).
 *
 * The wait itself is outside the step turn ([SingleStep]), so Install and Check now work as soon as the install is
 * settled. One watch at a time: a start while one runs does nothing.
 */
internal class InstallWatch(
    private val machine: UpdateMachine,
    private val installer: UpdateInstaller,
    private val runner: SingleStep,
    private val scope: CoroutineScope,
) {
    private val watching = AtomicBoolean(false)

    /** Starts a watch when an install waits for its result and none runs yet; returns at once. */
    fun start() {
        if (machine.status !is UpdateStatus.Installing || !watching.compareAndSet(false, true)) return
        scope.launch {
            try {
                // A session that cannot be looked at leaves the install as it is; the next watch looks again.
                attempt { watch() }
            } finally {
                watching.set(false)
            }
        }
    }

    private suspend fun watch() {
        val installing = machine.status as? UpdateStatus.Installing ?: return
        val before = installer.committedSession()
        val settled =
            withTimeoutOrNull(UpdateRules.INSTALL_STALL_WINDOW.toMillis()) {
                machine.state.first { it.status != installing }
            }
        if (settled != null) return
        val after = installer.committedSession()
        val moving = after != null && before != null && after.id == before.id && after.progress != before.progress
        if (!moving) runner.inTurn { giveUp(installing, after) }
    }

    /** Applies the stall, unless the install was settled, or a new one started, while waiting for the turn. */
    private suspend fun giveUp(
        installing: UpdateStatus.Installing,
        session: InstallSession?,
    ) {
        if (machine.status != installing || installer.committedSession()?.id != session?.id) return
        session?.let { attempt { installer.abandon(it) } }
        machine.send(UpdateEvent.InstallStalled)
    }
}
