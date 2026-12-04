package io.github.tobinstultiens.setsmith.shared

/**
 * The notification permission as a test sets it: [shouldAsk] until [markAsked]. One question for both timers (LOG-10,
 * TLS-01), as in the app.
 */
internal class FakeNotificationPermissionPrompt(
    var granted: Boolean = false,
) : NotificationPermissionPrompt {
    var asked = false
        private set

    override fun shouldAsk(): Boolean = !granted && !asked

    override fun markAsked() {
        asked = true
    }
}
