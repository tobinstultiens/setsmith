package io.github.tobinstultiens.setsmith.core.data.db.migration

import androidx.room3.migration.Migration

/**
 * Every migration of the database, in version order. Version 1 is the first schema, so the
 * list is empty.
 *
 * A schema change raises the version in `SetsmithDatabase`, commits the new schema JSON from
 * `core/data/schemas`, adds its migration here (one file per step, `Migration1To2.kt`, ...) and a
 * test in `SetsmithDatabaseMigrationTest` that migrates real rows from the previous version.
 * The app never falls back to a destructive migration, so a missing migration fails loudly
 * instead of deleting the user's data.
 */
internal val ALL_MIGRATIONS: List<Migration> = emptyList()
