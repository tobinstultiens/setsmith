# Setsmith

A simple, offline workout tracker for Android, written in Kotlin with Jetpack Compose and Room.

The goal is a log that stays out of the way: pick an exercise, enter weight and reps, save. On top of that it adds what is missing elsewhere: set types such as drop sets, and a real set schedule with planned sets, progression and a weekly plan.

## Status

Foundation work (M0). The project scaffold is in place: four Gradle modules, Hilt, Navigation 3 and an empty home screen. There are no real screens or tables yet.

- [docs/requirements.md](docs/requirements.md): every requirement with its acceptance criteria. Each one is a GitHub issue.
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
