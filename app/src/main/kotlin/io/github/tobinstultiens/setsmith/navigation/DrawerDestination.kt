package io.github.tobinstultiens.setsmith.navigation

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.icon.SetsmithIcons

/**
 * The areas of the app the navigation drawer of the home screen lists, in the order it lists them (UI-02). Each has a
 * label and an icon; [WorkoutLog] is the home screen itself, [key] gives the others their navigation key. A divider is
 * drawn before [Backup]: the areas end and the app's own housekeeping begins.
 */
enum class DrawerDestination(
    @StringRes val label: Int,
    val icon: ImageVector,
) {
    WorkoutLog(R.string.drawer_item_workout_log, SetsmithIcons.Home),
    Calendar(R.string.drawer_item_calendar, SetsmithIcons.Calendar),
    Routines(R.string.drawer_item_routines, SetsmithIcons.List),
    Exercises(R.string.drawer_item_exercises, SetsmithIcons.FitnessCenter),
    BodyTracker(R.string.drawer_item_body_tracker, SetsmithIcons.Person),
    Analysis(R.string.drawer_item_analysis, SetsmithIcons.BarChart),
    Goals(R.string.drawer_item_goals, SetsmithIcons.Flag),
    PlateCalculator(R.string.drawer_item_plate_calculator, SetsmithIcons.Calculator),
    Backup(R.string.drawer_item_backup, SetsmithIcons.Download),
    Settings(R.string.drawer_item_settings, SetsmithIcons.Settings),
}

/**
 * The screen each drawer item opens, for the day [date] (an ISO date) that is selected on the home screen, or null for
 * the workout log, which is the home screen itself.
 *
 * Where an area has no screen of its own the nearest one that does the job opens: "Exercises" is the exercise picker
 * (search, categories, new and edit exercise, an exercise's history; choosing one opens it on [date]), "Plate
 * calculator" is the calculator itself (there is no list of tools) and "Backup and export" is the backup and restore
 * screen.
 */
fun DrawerDestination.key(date: String): NavKey? =
    when (this) {
        DrawerDestination.WorkoutLog -> null
        DrawerDestination.Calendar -> CalendarKey()
        DrawerDestination.Routines -> RoutinesKey(date)
        DrawerDestination.Exercises -> AddExerciseKey(date, ExerciseListMode.MANAGE)
        DrawerDestination.BodyTracker -> BodyTrackerKey
        DrawerDestination.Analysis -> AnalysisKey
        DrawerDestination.Goals -> GoalsKey
        DrawerDestination.PlateCalculator -> PlateCalculatorKey()
        DrawerDestination.Backup -> BackupKey
        DrawerDestination.Settings -> SettingsKey
    }
