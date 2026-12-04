# Setsmith

A simple, offline workout tracker for Android, written in Kotlin with Jetpack Compose and Room.

The goal is a log that stays out of the way: pick an exercise, enter weight and reps, save. On top of that it adds what is missing elsewhere: set types such as drop sets, and a real set schedule with planned sets, progression and a weekly plan.

## Status

Foundation work (M0). The project scaffold is in place: four Gradle modules, Hilt, Navigation 3, the theme and shared components ([docs/style-guide.md](docs/style-guide.md)), a home screen that lists the selected day's workout (LOG-01), the exercise picker (LOG-03), the training screen for all ten exercise types (LOG-04, LOG-05), category management from the picker (EXR-01), the History tab of the training screen (PRG-01), creating, changing and deleting exercises from the picker (EXR-02), an exercise's permanent notes and link (shown from the training screen's notes action), its own weight increment, a default rest time and graph, favourites at the top of the picker and an optional usage line there (EXR-03), the calendar (PRG-05: month grid and list of workouts, filter, week start in Settings, and a date picker mode for copy and move) the body tracker (BDY-01) routines from the home menu (RTN-01: named days in order, each with exercises chosen in the picker, reordered by dragging, moved between days, filled from a logged workout, copied and deleted) and changing a logged day (LOG-07: sets dragged into another order on the Track tab, exercises in the training screen's "Exercises" panel, and on the home screen a long press selects exercises to reorder, replace by another of the same type, or delete), with placeholder destinations for the rest. The database is at schema version 10 (version 1, plus the body tracker's measurements and entries in version 2, plus the categories' manual order in version 3, plus the exercises' notes and weight unit in version 4, plus routines, their days and the days' exercises in version 5, plus the order of the exercises within a day in version 6, plus an exercise's link, own weight increment, default rest time, default graph and favourite star in version 7, plus supersets in version 8, plus the workout time of a day in version 9, plus a superset's rest timer option in version 10), with the starter categories, exercises and built-in measurements. Backup and restore (DAT-01) is reached through Settings, Backup and restore: it writes the whole database and the settings to one `.setsmith` file through the system file picker or the share sheet, and restores such a file after checking all of it (see `core/data/.../backup/RestoreInstaller.kt` for how a restore replaces the data safely). Settings also has Export to CSV (DAT-03): one CSV file of all sets and one of the body tracker entries, for an optional date range, saved through the file picker or shared. Settings also has Delete workout history (DAT-04): all of it, a date range (both days included, chosen in the calendar) or one exercise's history (chosen in the exercise picker). The screen shows what will go in numbers (sets, sets with a comment, days left without sets, workout comments, workout times), suggests a backup first and links to it, and deletes only after a second step (for all history, a typed word); the delete recounts in its own transaction and refuses if the numbers changed, and rebuilds the personal record marks in that same transaction. Exercises, categories, routines, the body tracker and settings are never touched; for one exercise the workout comments and workout times stay (rules in `core/domain/.../calc/HistoryDeletionRules.kt`). Personal records (PRG-02): the estimated one-rep max, a trophy on record sets with a short notice when a set becomes one, the records screen of weight-and-reps exercises (actual and estimated records, limited to a date range) and "Recalculate personal records" in Settings, which rebuilds the stored record marks (they are also rebuilt once on the first start after an update and on every restore); the formulas and rules are in [docs/calculations.md](docs/calculations.md). The 1RM calculator and the set calculator (TLS-02) open from the menu of a weight-and-reps exercise: a weight and reps give the estimated 1RM and the 2RM to 15RM table, a maximum (typed, or its best estimated 1RM or heaviest weight) gives the percentages from 50% to 100% and a custom one, results can be rounded to the nearest 2.5, 5 or 10, and a chosen row can be added to the workout as a set (rules in [docs/calculations.md](docs/calculations.md)). Exercise statistics (PRG-04) are reached from the training screen's menu: the totals and the best sets of an exercise for this workout, the calendar week (starting on the day chosen in Settings), month or year around the day the training screen is open on, all time or a custom range, with the set behind every max or best one tap away. Exercise graphs (PRG-03) are the Graph tab of the training screen: a metric chosen from the ones that apply to the exercise's type (the exercise's default graph first), a range of 1, 3, 6 or 12 months, all or custom, a line chart with the value and date of a tapped point, the options show points, trend line and start the y-axis at zero (stored, for every exercise), and the graph shared as an image (the metric definitions are in [docs/calculations.md](docs/calculations.md)). The workout timer (LOG-10) is a row under the day on the home screen: Start for today, the elapsed time with Stop while it runs (also in an ongoing notification with Stop, shown after the notification permission is granted), the duration afterwards, entering or correcting the times of any day by hand, and two options in its menu, auto-start with the first set and auto-stop when every set is ticked (rules in [docs/calculations.md](docs/calculations.md)). The rest timer (TLS-01) is an action in the training screen's top bar that shows the time left while it runs: its panel sets the duration (the exercise's default rest time first, else the last one used), starts, pauses, resumes and resets it, and holds its options (start automatically when a set is saved, or ticked with "Mark sets complete"; vibrate; beep with its own volume). One timer for the whole app; it keeps time with the app in the background or killed, alerts at the end with the screen off, shows a countdown notification with Pause and Reset on the lock screen, and a superset can wait for a full round before it starts (rules in [docs/calculations.md](docs/calculations.md)). Settings (SET-01) is one screen with every option of the app, in sections General (theme light, dark or system, metric or imperial, first day of the week, the default weight increment, keep screen on while the training screen is shown, confirm before leaving the app with Back on the home screen), Home screen, Workout, Rest timer, Calendar, Exercises and Data (backup and restore, automatic backup, export, delete history). Every change applies and is stored at once and is part of the backup; the options that are also offered where they are used (the rest timer's panel, the workout timer's menu) are the same stored settings, so a change in one place shows in the other; an option that depends on another is shown disabled with its reason. Switching between metric and imperial only changes what is shown: everything stays stored in kilograms and metres. The other screens are still placeholders.

A day's workout can be copied, moved and shared from the home menu (LOG-08): "Copy workout" picks a past day in the calendar and opens a screen to untick exercises or sets and change values for the copy, "Copy previous workout" (also offered on an empty day) copies the latest earlier workout in one step, "Move workout" moves the sets, the comment and the workout time to another date (asking first when that day has a workout), and "Share workout" sends the day as plain text through the share sheet, optionally with set counts and total volume (rules in [docs/calculations.md](docs/calculations.md)).

Supersets (LOG-11): in the home screen's selection mode "Superset" groups two or more exercises of the day under a name and a colour (or adds free exercises to a selected superset). Their exercises stay together in the day's order, with a bar in the superset's colour and its name on the home screen and in the training screen's "Exercises" panel; tapping the name opens its editor (rename, recolour, "Jump between exercises", remove an exercise, dissolve). With the jump option on, saving a set of a member opens the next one. "Copy superset" in the home menu copies a superset of a recent workout with its sets, and copying or moving a workout keeps its supersets (rules in [docs/calculations.md](docs/calculations.md)).

Sets can be ticked off (LOG-09): with "Mark sets complete" on in Settings every set on the Track tab has a checkbox, the home screen and the exercise list of the training screen show completed and total sets per exercise, "Auto-select next set" selects the next incomplete set after a tick, and ticking the last set asks whether to go to the next exercise that still has incomplete sets (rules in `core/domain/.../calc/SetCompletion.kt`).

Automatic backup (DAT-02) is set up on the same screen: the user picks a folder with the system folder picker (it may belong to a cloud storage app), and about an hour after the last change to the workout log (sets, comments, exercises created, changed or deleted, which can rewrite or remove logged sets, and a bulk delete of workout history) a `setsmith_autobackup_<date>_<time>.setsmith` file is written there by WorkManager, without the app being open; the five newest automatic backups are kept and nothing else in the folder is touched (rules in `core/domain/.../backup/AutomaticBackupRules.kt`). A lost folder or permission is shown on the screen and by a notification. Android's own backup is on for the database and the settings only (`app/src/main/res/xml/backup_rules.xml`, `data_extraction_rules.xml`).

- [docs/requirements.md](docs/requirements.md): every requirement with its acceptance criteria. Each one is a GitHub issue.
- [docs/calculations.md](docs/calculations.md): the formulas and numeric rules, such as how weights are converted between units.
- [docs/architecture.md](docs/architecture.md): modules, layers and where each kind of logic belongs.
- [docs/definition-of-done.md](docs/definition-of-done.md): the rules every issue has to meet on top of its own criteria.

## Build, test and install

Requirements: the Android SDK (platform 37.1 and build-tools; set `ANDROID_HOME` or create an untracked `local.properties` with `sdk.dir=...`) and a JDK 17.

Gradle and the Kotlin toolchain are pinned to JDK 17 (`gradle/gradle-daemon-jvm.properties`, `jvmToolchain(17)`). You do not have to change your default JDK: Gradle uses an installed JDK 17 and downloads one if none is found. Only the Gradle wrapper is needed, there is no separate Gradle install.

| Task | Command |
|---|---|
| Build the debug APK (`app/build/outputs/apk/debug/`) | `./gradlew assembleDebug` |
| Unit tests, including the Compose UI tests (Robolectric, no emulator) | `./gradlew test` |
| Android lint, ktlint and detekt | `./gradlew lint ktlintCheck detekt` |
| Fix ktlint formatting | `./gradlew ktlintFormat` |
| Install on a connected device or running emulator | `./gradlew installDebug` |

### Continuous integration

`.github/workflows/ci.yml` runs on every pull request and every push to `main`: `assembleDebug`, `test` (including the Robolectric Compose tests), Android lint, ktlint and detekt. It fails if any of them fails. The debug APK (`debug-apk`) and the test and lint reports (`reports`) are uploaded as workflow artifacts. Gradle is cached between runs.

Rule: only pull requests whose `check` run is green are merged.

### Emulators

Two AVDs (in the default AVD directory, `~/.android/avd`) for checking the app by hand (and for screenshots) are set up on the development machine: `setsmith_api26` (Android 8.0, the minimum SDK) and `setsmith_current` (Android 17, API 37, the target SDK). Both use Google APIs x86_64 images. Start one headless on its own port, then install:

```
$ANDROID_HOME/emulator/emulator -avd setsmith_api26 -port 5556 -no-window -no-audio -no-snapshot -gpu swiftshader_indirect
$ANDROID_HOME/emulator/emulator -avd setsmith_current -port 5558 -no-window -no-audio -no-snapshot -gpu swiftshader_indirect
ANDROID_SERIAL=emulator-5556 ./gradlew installDebug   # or emulator-5558
```

Drop `-no-window` to see the screen. The images come from `sdkmanager "system-images;android-26;google_apis;x86_64" "system-images;android-37.0;google_apis;x86_64"`.

Modules: `:app`, `:core:domain` (plain Kotlin, no Android), `:core:data`, `:core:ui`. See [docs/architecture.md](docs/architecture.md).

## Milestones

| Milestone | Content |
|---|---|
| M0 Foundation | Project scaffold, CI, database, app shell and visual style |
| M1 Workout logging | Home screen, training screen, all exercise types, comments, copy and share, supersets |
| M2 Exercises and routines | Categories, custom exercises, exercise notes, routines with predefined sets |
| M3 Progress tracking | History, records, graphs, statistics, calendar, analysis, goals |
| M4 Tools, body tracker, data, settings | Rest timer, calculators, body tracker, backup, export, settings, release build |
| M5 Extensions | Set types, drop sets, planned set schemes, progression, weekly schedule (drafts) |

M0 to M4 match the behaviour of the FitNotes Android app, which serves as the reference. The name, icon and artwork of this app are its own.
