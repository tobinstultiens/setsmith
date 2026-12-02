package io.github.tobinstultiens.setsmith.core.domain.settings

/** Which colour scheme the app uses: always light, always dark, or whatever the device uses. */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    ;

    companion object {
        val Default: ThemeMode = SYSTEM
    }
}
