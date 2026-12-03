package io.github.tobinstultiens.setsmith.shared

/**
 * Whether the app should still ask for the notification permission (Android 13 and later) before it shows the
 * workout timer's notification (LOG-10). It is asked once, with a short reason first, the first time the user starts
 * a timer; refused or not, it is not asked again on later starts, and the timer works the same without it. Implemented
 * by the timer's notification code; tests use a fake.
 */
interface NotificationPermissionPrompt {
    /** True on Android 13 and later while the permission is not granted and the user was not asked yet. */
    fun shouldAsk(): Boolean

    /** The user was asked (or chose not to be): [shouldAsk] is false from now on. */
    fun markAsked()
}
