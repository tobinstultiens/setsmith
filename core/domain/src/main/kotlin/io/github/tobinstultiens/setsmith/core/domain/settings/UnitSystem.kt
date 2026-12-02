package io.github.tobinstultiens.setsmith.core.domain.settings

/** Which units weights and distances are shown in. Stored values stay kilograms and metres. */
enum class UnitSystem {
    METRIC,
    IMPERIAL,
    ;

    companion object {
        val Default: UnitSystem = METRIC
    }
}
