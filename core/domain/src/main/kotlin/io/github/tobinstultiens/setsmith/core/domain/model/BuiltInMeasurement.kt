package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * The measurements every installation starts with. Body weight and body fat are enabled; the
 * lengths exist but are disabled until the user enables them. They are never deleted, so each one
 * exists exactly once.
 */
enum class BuiltInMeasurement {
    BODY_WEIGHT,
    BODY_FAT,
    NECK,
    SHOULDERS,
    CHEST,
    UPPER_ARM,
    FOREARM,
    WAIST,
    HIPS,
    THIGH,
    CALF,
}
