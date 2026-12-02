package io.github.tobinstultiens.setsmith.core.domain.backup

/** Why a file was not restored. In every case the current data is left exactly as it was. */
enum class RestoreRefusal {
    /** The file is not a Setsmith backup at all (another app's file, a photo, a plain database). */
    NOT_A_BACKUP,

    /** The file is a Setsmith backup, but incomplete or corrupt. */
    DAMAGED,

    /** The backup was made by a newer version of the app whose database this version cannot read. */
    NEWER_SCHEMA,

    /** The backup file layout is newer than this version of the app understands. */
    NEWER_FORMAT,

    /** The file could not be read completely, for example because the copy was interrupted. */
    UNREADABLE,

    /** There is not enough free storage to check the backup safely. */
    NOT_ENOUGH_SPACE,

    /** An earlier restore is already committed and waits for the app to restart; it is not replaced. */
    RESTORE_PENDING,
}
