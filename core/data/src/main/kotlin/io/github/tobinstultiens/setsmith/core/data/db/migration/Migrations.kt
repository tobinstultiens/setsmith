package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration

/**
 * Every migration of the database, in version order.
 *
 * A schema change raises the version in `SetsmithDatabase`, commits the new schema JSON from
 * `core/data/schemas`, adds its migration here (one file per step, see [Migration1To2]) and a
 * test in `SetsmithDatabaseMigrationTest` that migrates real rows from the previous version.
 * A migration is hand-written SQL frozen at its version: it does not use entities or seed code
 * that later versions may change. Rows that a new installation gets from the seed and an upgraded
 * one from a migration are tested to be the same on both paths. A migration may also change no table and only add
 * rows, as [Migration16To17] adds an edition of the built-in exercise library; it still raises the version.
 * The app never falls back to a destructive migration, so a missing migration fails loudly
 * instead of deleting the user's data.
 */
internal val ALL_MIGRATIONS: List<Migration> =
    listOf(
        Migration1To2,
        Migration2To3,
        Migration3To4,
        Migration4To5,
        Migration5To6,
        Migration6To7,
        Migration7To8,
        Migration8To9,
        Migration9To10,
        Migration10To11,
        Migration11To12,
        Migration12To13,
        Migration13To14,
        Migration14To15,
        Migration15To16,
        Migration16To17,
        Migration17To18,
    )
