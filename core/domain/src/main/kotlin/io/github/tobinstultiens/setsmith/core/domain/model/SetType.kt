package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * The kind of a logged set. Only [NORMAL] exists until set types are built (EXT-01);
 * the storage already keeps a type per set so adding one needs no schema change.
 */
enum class SetType {
    NORMAL,
}
