# Setsmith

A simple, offline workout tracker for Android, written in Kotlin with Jetpack Compose and Room. Its only network use is the check for a newer release of this repository on GitHub (see [Updates](#updates)), which can be switched off.

The goal is a log that stays out of the way: pick an exercise, enter weight and reps, save. On top of that it adds what is missing elsewhere: set types such as drop sets, and a real set schedule with planned sets, progression and a weekly plan.

## Status

Foundation work (M0). The project scaffold is in place: four Gradle modules, Hilt, Navigation 3, the theme and shared components ([docs/style-guide.md](docs/style-guide.md)), a home screen that lists the selected day's workout (LOG-01), the exercise picker (LOG-03), the training screen for all ten exercise types (LOG-04, LOG-05), category management from the picker (EXR-01), the History tab of the training screen (PRG-01), creating, changing and deleting exercises from the picker (EXR-02), an exercise's permanent notes and link (shown from the training screen's notes action), its own weight step, a default rest time and the graph that opens first, favourites at the top of the picker and an optional usage line there (EXR-03), the exercise editor's rework (UI-14: a short form for a new exercise, with category chips, four "What you log" toggles and a closed "More options"; the edit page with the favourite star in the top bar and a Defaults section), the calendar (PRG-05, with the UI-11 layout: a one-line top bar with today, month or list view and filter, and the display options in its overflow menu; one month row with the month's workout count; the month grid with the selected day's panel at the bottom - categories, duration, a line per exercise with its set count and top set, and an "Open day" button; the list of workouts; week start in Settings; and a date picker mode for copy and move) the body tracker (BDY-01; with BDY-02 each measurement has a graph with the ranges and options of the exercise graphs, and a goal: increase or decrease, shown as a green or red arrow on the latest entry, or a specific value, drawn as a line on the graph with what is left to go; issue 97: the entry screen shows a line with the measurement's last value, how long ago it was recorded and the difference from the value being typed, every entry of a history shows its change from the measurement's previous entry (with an arrow, coloured by the goal, and never by colour alone), a combined history lists the entries of all measurements under date headers and can be filtered to one measurement, and a selected point on a graph opens all measurements recorded on that date; rules in [docs/calculations.md](docs/calculations.md)) routines from the navigation drawer (UI-09, issue 113: one screen per routine, with every day as a block with its exercises, set counts and a Log all button, the routine's name as a title that switches routines, a pencil for edit mode, and copy and delete in the overflow, so the old routine list and day screens are gone; RTN-01: named days in order, each with exercises chosen in the picker, reordered by dragging, moved between days, filled from a logged workout, copied and deleted; and RTN-02: each exercise of a day opens its numbered predefined sets, each field fixed or blank, added, changed, reordered by dragging and deleted, with a "3 sets" summary on the day, brought in with the logged sets by "Add from workout", and the rule that fills a blank field from the last workout ready for logging a day; and RTN-03: tapping an exercise of a day opens its training screen on the day selected at home, the predefined sets behind a "3 sets" or "Add sets" button, exercises of a day grouped into supersets as on the home screen, and "Log all", which reviews the day's resolved sets with ticks and changes and adds them to the selected day in one step, recreating its supersets) and changing a logged day (LOG-07: sets dragged into another order on the Track tab by pressing and holding one, exercises in the training screen's "Exercises" panel, and on the home screen a long press selects exercises to reorder, replace by another of the same type, or delete), with placeholder destinations for the rest. The database is at schema version 17 (version 1, plus the body tracker's measurements and entries in version 2, plus the categories' manual order in version 3, plus the exercises' notes and weight unit in version 4, plus routines, their days and the days' exercises in version 5, plus the order of the exercises within a day in version 6, plus an exercise's link, own weight step, default rest time, graph that opens first and favourite star in version 7, plus supersets in version 8, plus the workout time of a day in version 9, plus a superset's rest timer option in version 10, plus the predefined sets of routine exercises in version 11, plus the supersets of routine days in version 12, plus exercise goals in version 13, plus the plates of the plate calculator and an exercise's own bar weight in version 14, plus a body measurement's goal in version 15, plus a set's effort, drop sets, a routine's planned targets and planned sets in version 16, stored and calculated by EFF-01 with no screen yet; see "Which sets count" in [docs/calculations.md](docs/calculations.md); version 17 changes no table and brings the larger built-in exercise library to an installed app), with the starter categories, exercises, built-in measurements and default plates. The built-in exercise library (LIB-01) has 168 exercises in 10 categories (Abs, Back, Biceps, Cardio, Chest, Forearms, Glutes, Legs, Shoulders, Triceps), with dumbbell, barbell, cable, machine, kettlebell and bodyweight exercises; a new installation gets it from the seed, an installed app gets the additions once on the update to version 17 without anything of its own being changed. The list lives in `core/data/.../db/seed/StarterData.kt`; how it is stored, the rules of the update and how to add to it in a later version are in "The built-in exercise library" in [docs/architecture.md](docs/architecture.md). Backup and restore (DAT-01) is reached through Settings, Backup and restore: it writes the whole database and the settings to one `.setsmith` file through the system file picker or the share sheet, and restores such a file after checking all of it (see `core/data/.../backup/RestoreInstaller.kt` for how a restore replaces the data safely). Settings also has Export to CSV (DAT-03): one CSV file of all sets and one of the body tracker entries, for an optional date range, saved through the file picker or shared. Settings also has Delete workout history (DAT-04): all of it, a date range (both days included, chosen in the calendar) or one exercise's history (chosen in the exercise picker). The screen shows what will go in numbers (sets, sets with a comment, days left without sets, workout comments, workout times), suggests a backup first and links to it, and deletes only after a second step (for all history, a typed word); the delete recounts in its own transaction and refuses if the numbers changed, and rebuilds the personal record marks in that same transaction. Exercises, categories, routines, the body tracker and settings are never touched; for one exercise the workout comments and workout times stay (rules in `core/domain/.../calc/HistoryDeletionRules.kt`). Personal records (PRG-02): the estimated one-rep max, a trophy on record sets with a short notice when a set becomes one, the Records tab of the progress screen of weight-and-reps exercises (actual and estimated records, limited to a date range) and "Recalculate personal records" in Settings, which rebuilds the stored record marks (they are also rebuilt once on the first start after an update and on every restore); the formulas and rules are in [docs/calculations.md](docs/calculations.md). The 1RM calculator and the set calculator (TLS-02) open from the menu of a weight-and-reps exercise: a weight and reps give the estimated 1RM and the 2RM to 15RM table, a maximum (typed, or its best estimated 1RM or heaviest weight) gives the percentages from 50% to 100% and a custom one, results can be rounded to the nearest 2.5, 5 or 10, and a chosen row can be added to the workout as a set (rules in [docs/calculations.md](docs/calculations.md)). The plate calculator (TLS-03) opens from the menu of every exercise that records weight, with the Track tab's weight as the target, and from "Plate calculator" in the navigation drawer: it shows the plates for each side of the bar as a drawing in the plates' colours and as text, with the fewest plates within the quantities owned, or the closest lower weight and what is missing; the bar is the default of the unit (20 kg or 45 lb, in Settings) or the exercise's own one, set from the calculator. Its Plates screen (also in Settings) changes each plate's weight, colour and quantity, switches plates off, adds and deletes own plates and restores the default set of a unit (rules in [docs/calculations.md](docs/calculations.md)). Exercise statistics (PRG-04) are the Statistics tab of the progress screen, opened by the trophy of the training screen and of the exercise overview (on Records when the type has records): the totals and the best sets of an exercise for this workout, the calendar week (starting on the day chosen in Settings), month or year around the day the training screen is open on, all time or a custom range, with the set behind every max or best one tap away. Exercise goals (PRG-07) are the Goals tab of an exercise's progress screen (that exercise's goals, with the exercise preselected when adding) and a list of all goals reached by "Goals" in the navigation drawer: a goal is an exercise, a goal type that fits what its type records (estimated 1RM, max weight, max set volume, workout volume, workout reps, max workout distance, max workout time), a target in the exercise's unit and optional start and end dates; the list shows each goal's current value → target, a percentage with a thin bar and its state (not started, in progress, reached, ended), goals are added, changed, deleted after confirming and reordered by dragging, and tapping one shows the set or the day behind its current value with a way to open that day (rules in [docs/calculations.md](docs/calculations.md)). Exercise graphs (PRG-03) are the Graph tab of the training screen, laid out by UI-06: the metric is one dropdown (all the metrics that apply to the exercise's type, the exercise's default graph first) beside an options menu (the checkable items points, trend line and start the y axis at zero, stored once for every graph and kept per graph kind, and Share, which sends the graph as an image), the range is one row of 1m, 3m, 6m, 1y, All and a calendar segment for a custom range (its two dates in a line under the row), the chart takes all the remaining height (at least 300 dp), and under it the selected point with previous and next arrows and "Open day" (the body tracker's graph uses the same controls; the graph options are no longer in Settings) (the metric definitions are in [docs/calculations.md](docs/calculations.md)). The exercise overview (issue 95) shows one exercise outside a workout, with nothing added to any day: "View history" in the exercise picker's menu of an exercise, and a tap on an exercise in the calendar's day panel, open its History and Graph (the same tabs as the training screen, read-only, each day with "Go to day"), with, in the top bar, its trophy (the records of a weight-and-reps exercise, the statistics of any other type; the statistics are relative to the exercise's most recent day, without a "this workout" period when it was never logged) and its notes and link. Records, graph points and statistics lead to their workout (issue 96): the trophy of a record set and a row of the Records tab's actual view open the record history of that rep count (the sets that were records, newest first, each with "Go to day"), a selected graph point has previous and next controls (across rep counts on Rep maxes) and "Go to day", the statistics panel has "Go to day" for the set behind a value, and the calendar's day panel has previous and next workout arrows that respect its filters (rules in [docs/calculations.md](docs/calculations.md)). The workout timer (LOG-10) is a row under the day on the home screen: Start for today, the elapsed time with Stop while it runs (also in an ongoing notification with Stop, shown after the notification permission is granted), the duration afterwards, entering or correcting the times of any day by hand, and two options in its menu, auto-start with the first set and auto-stop when every set is ticked (rules in [docs/calculations.md](docs/calculations.md)). The rest timer (TLS-01) is an action in the training screen's one-line top bar (UI-03: back; the exercise name with a caret, which opens the day's exercises; rest timer; trophy, which opens the progress screen (Records, Statistics and Goals as tabs, starting on Records, or on Statistics for a type without records); notes; and an overflow menu with the 1RM, set and plate calculators that apply) that shows the time left while it runs: its panel sets the duration (the exercise's default rest time first, else the last one used), starts, pauses, resumes and resets it, and holds its options (start automatically when a set is saved, or ticked with "Mark sets complete"; vibrate; beep with its own volume). One timer for the whole app; it keeps time with the app in the background or killed, alerts at the end with the screen off, shows a countdown notification with Pause and Reset on the lock screen, and a superset can wait for a full round before it starts (rules in [docs/calculations.md](docs/calculations.md)). Settings (SET-01) is one screen with every option of the app, in sections General (theme light, dark or system, metric or imperial, first day of the week, the default weight step, the default bar weight and the plates of the plate calculator, keep screen on while the training screen is shown, confirm before leaving the app with Back on the home screen), Home screen, Workout, Rest timer, Exercises and Data (backup and restore, automatic backup, export, delete history). Every change applies and is stored at once and is part of the backup; the options that are also offered where they are used (the rest timer's panel, the workout timer's menu) are the same stored settings, so a change in one place shows in the other; an option that depends on another is shown disabled with its reason. Switching between metric and imperial only changes what is shown: everything stays stored in kilograms and metres. The other screens are still placeholders.

A day's workout can be copied, moved and shared from the home menu (LOG-08): "Copy workout" picks a past day in the calendar and opens a screen to untick exercises or sets and change values for the copy, "Copy previous workout" (also offered on an empty day) copies the latest earlier workout in one step, "Move workout" opens a review of the day (everything ticked, in the same tick list) to untick what stays, then moves the ticked sets to the date chosen in the calendar, with the comment and the workout time when everything is ticked (asking first when that day has a workout), and "Share workout" opens a review of the day (everything ticked, in the same tick list as "Copy workout") to untick what not to send, then sends the ticked sets as plain text through the share sheet, optionally with set counts and total volume (rules in [docs/calculations.md](docs/calculations.md)).

Supersets (LOG-11): in the home screen's selection mode "Superset" groups two or more exercises of the day under a name and a colour (or adds free exercises to a selected superset). Their exercises stay together in the day's order, with a bar in the superset's colour and its name on the home screen and in the training screen's "Exercises" panel; tapping the name opens its editor (rename, recolour, "Jump between exercises", remove an exercise, dissolve). With the jump option on, saving a set of a member opens the next one. "Copy superset" in the home menu copies a superset of a recent workout with its sets, and copying or moving a workout keeps its supersets (rules in [docs/calculations.md](docs/calculations.md)).

Sets can be ticked off (LOG-09): with "Mark sets complete" on in Settings every set on the Track tab has a checkbox, the home screen and the exercise list of the training screen show completed and total sets per exercise, "Auto-select next set" selects the next incomplete set after a tick, and ticking the last set asks whether to go to the next exercise that still has incomplete sets (rules in `core/domain/.../calc/SetCompletion.kt`).

In-app update (UPD-01): the app checks this repository's latest GitHub release at a cold start (at most once every 24 hours, when "Check for updates automatically" is on in Settings) or when the user taps "Check now" in the section Updates of Settings; it downloads a newer version on an unmetered network (on a metered one it offers a Download button with the size), verifies it, and shows "Version X is ready" with Install and Later under the date bar of the home screen. How it works and what it sends: [Updates](#updates).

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
| Build the release APK (R8, signed if a key is set up, see [Releases](#releases)) | `./gradlew assembleRelease` |
| Unit tests, including the Compose UI tests (Robolectric, no emulator) and the release build logic | `./gradlew test` |
| Android lint (debug variant), ktlint and detekt | `./gradlew lint ktlintCheck detekt` |
| Fix ktlint formatting | `./gradlew ktlintFormat` |
| Install on a connected device or running emulator | `./gradlew installDebug` |

### Continuous integration

`.github/workflows/ci.yml` runs on every pull request and every push to `main`, as three jobs in parallel and a fourth that joins them:

- `build-test`: `assembleDebug` and `test` (including the Robolectric Compose tests and the tests of `build-logic/`). Uploads the debug APK (`debug-apk`) and the test reports (`test-reports`).
- `release-build`: `assembleRelease`, the release variant with R8 and resource shrinking, unsigned, so a shrinking or keep-rule problem fails the pull request.
- `static-checks`: Android lint of the debug variant, ktlint and detekt. Uploads the reports (`static-check-reports`).
- `check`: fails unless all three jobs succeeded (also when one failed, was skipped or the run was cancelled).

`assembleRelease` does not run lint's fatal checks on the release variant (`checkReleaseBuilds = false` in the Android modules): the full lint of the debug variant already covers them, and they cost minutes. `./gradlew lintRelease` still works by hand. Gradle is cached between runs, one cache entry per job. The release workflow runs the same checks without `release-build` (see [Releases](#releases)).

Rule: only pull requests whose `check` job is green are merged.

### Emulators

Two AVDs (in the default AVD directory, `~/.android/avd`) for checking the app by hand (and for screenshots) are set up on the development machine: `setsmith_api26` (Android 8.0, the minimum SDK) and `setsmith_current` (Android 17, API 37, the target SDK). Both use Google APIs x86_64 images. Start one headless on its own port, then install:

```
$ANDROID_HOME/emulator/emulator -avd setsmith_api26 -port 5556 -no-window -no-audio -no-snapshot -gpu swiftshader_indirect
$ANDROID_HOME/emulator/emulator -avd setsmith_current -port 5558 -no-window -no-audio -no-snapshot -gpu swiftshader_indirect
ANDROID_SERIAL=emulator-5556 ./gradlew installDebug   # or emulator-5558
```

Drop `-no-window` to see the screen. The images come from `sdkmanager "system-images;android-26;google_apis;x86_64" "system-images;android-37.0;google_apis;x86_64"`.

Modules: `:app`, `:core:domain` (plain Kotlin, no Android), `:core:data`, `:core:ui`. See [docs/architecture.md](docs/architecture.md).

## Releases

A release (REL-01) is an APK signed with the release key, built with R8 (code shrinking, optimisation and obfuscation) and resource shrinking, not debuggable, with no logging of its own. It is published as a GitHub release; there is no app store.

- **Version.** It comes from the git tag: tag `v1.2.3` gives version name `1.2.3` and version code `1 * 1 000 000 + 2 * 1 000 + 3 = 1002003`. MINOR and PATCH are 0 to 999, MAJOR 0 to 2099, without leading zeros. Any other tag (`v1.2`, `v1.2.3-rc1`) fails the release build with a message that says why. A local build without `-PreleaseTag` takes the nearest tag from `git describe`; on a later commit or with uncommitted changes the name is marked as a development build (`1.2.3-dev.4-gabc1234`), and without any tag it is `0.0.0-dev-g<commit>` (or `0.0.0-dev` outside a git checkout) with code 1. The rules and their tests are in `build-logic/` (`ReleaseVersion.kt`). The debug build keeps its own fixed version (code 1).
- **Signing.** The key is never in the repository (`.gitignore` covers `keystore.properties`, `*.jks` and `*.keystore`). The release build takes it from four environment variables (CI) or from an untracked `keystore.properties` in the project root (a local build). With neither it builds an **unsigned** APK (`app-release-unsigned.apk`), which Android does not install; it never signs with the debug key. With only some of the values it fails and names what is missing. Rules and tests: `build-logic/` (`SigningSetup.kt`).
- **R8.** The libraries (Room, Hilt, WorkManager, kotlinx.serialization, DataStore, the bundled SQLite driver, Compose, lifecycle) ship their own keep rules, and the app needs none of its own beyond them. The project's own rules go in `<module>/src/main/keepRules/*.keep`, one narrow rule per need with its reason; today there is one: `core/data/src/main/keepRules/logging.keep` removes the calls of `DataLog`, the only logging of the app's own code, from the release build. CI builds the release variant (unsigned) on every pull request, in its `release-build` job.

### Once: create the release key and add the secrets (owner)

1. Create the key, somewhere outside the repository, and choose a strong password (`keytool` comes with the JDK):

   ```
   keytool -genkeypair -keystore setsmith-release.jks -storetype PKCS12 -keyalg RSA -keysize 4096 -validity 10000 -alias setsmith
   ```

   Keep the file and its password safe and backed up, in two places. **Every update must be signed with this same key.** Android installs an update only if it is signed with the key of the installed app; if the key is lost, a new version can only be installed after uninstalling the old one, so every user has to back up in the app, uninstall, install and restore.

2. Add four repository secrets (GitHub, Settings, Secrets and variables, Actions, New repository secret; or with the GitHub CLI, `gh secret set NAME`, which asks for the value):

   | Secret | Value |
   |---|---|
   | `RELEASE_KEYSTORE_BASE64` | the keystore file in base64: `base64 -w 0 setsmith-release.jks` (macOS: `base64 -i setsmith-release.jks`) |
   | `RELEASE_KEYSTORE_PASSWORD` | the keystore password |
   | `RELEASE_KEY_ALIAS` | the key alias, `setsmith` above |
   | `RELEASE_KEY_PASSWORD` | the key password (with a PKCS12 keystore the same as the keystore password) |

   The release workflow decodes the keystore into the runner's temporary folder for the build step only and deletes it afterwards; the secrets are passed only to the steps that need them. It stops at once, before building, when a secret is missing.

### Cut a release (owner)

1. Make sure `main` has everything for the release and its CI run is green.
2. Tag the commit and push the tag:

   ```
   git switch main && git pull
   git tag v1.2.3
   git push origin v1.2.3
   ```

3. `.github/workflows/release.yml` runs (Actions, Release): it checks the tag and that the four secrets are set, runs the checks of CI (all but its unsigned release build, since the next step builds the release variant), builds the release APK with the key and `-PreleaseTag=v1.2.3`, verifies it with `apksigner verify` and checks that its version is the tag's, and creates the GitHub release **Setsmith 1.2.3** for the tag with `setsmith-1.2.3.apk`, its SHA-256 checksum and the R8 mapping file `setsmith-1.2.3-mapping.txt` (to read the stack trace of a crash in this version, `retrace` from the Android SDK's command-line tools).
4. The APK appears on the repository's Releases page.

**The in-app update depends on this.** It looks only at the latest release (not a draft or pre-release) and needs its assets to be named exactly `setsmith-<version>.apk` and `setsmith-<version>.apk.sha256` (the checksum file's first word is the APK's SHA-256), with `<version>` the tag without its `v`. It installs only a higher version code than the installed one, which the tag scheme gives as long as every release has a higher tag. A release without both assets is ignored, with "unexpected answer" after Check now.

If the workflow fails before it publishes, fix the cause on `main`, delete the tag (`git push --delete origin v1.2.3`, `git tag -d v1.2.3`) and tag again; or tag the fix as the next patch version. Never publish two different APKs with the same version.

### Install and update

- On the phone: download `setsmith-<version>.apk` from the release page and open it; Android asks once to allow installing apps from the browser or file manager that opened it. From a computer: `adb install setsmith-<version>.apk`.
- **Update:** the app does it itself (see [Updates](#updates)), or install the newer APK over the installed one (`adb install -r` from a computer). All data stays. Android refuses an older version over a newer one.
- **A release cannot be installed over a debug build, or the other way round:** they are signed with different keys (and the debug build has version code 1). To switch, keep the data: in the app, Settings, Backup and restore, Back up to file; uninstall the app; install the other build; restore the file the same way.

### Build a signed release locally

Create `keystore.properties` in the project root (it is ignored by git; never commit it):

```
storeFile=/path/to/setsmith-release.jks
storePassword=...
keyAlias=setsmith
keyPassword=...
```

A relative `storeFile` is relative to the project root. Then `./gradlew assembleRelease` writes `app/build/outputs/apk/release/app-release.apk`, signed, with the version of `git describe`, or of an explicit tag with `./gradlew assembleRelease -PreleaseTag=v1.2.3`. The environment variables `RELEASE_KEYSTORE_FILE`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD` do the same and take precedence over the file. Check the result with `$ANDROID_HOME/build-tools/<version>/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk`.

## Updates

The app can update itself from this repository's GitHub releases (UPD-01). The code is in `core/domain/.../update/` (rules, verification decision, state) and `core/data/.../update/` (network, files, installer).

**What is sent, and to whom.** Only to GitHub, over HTTPS:

- `GET https://api.github.com/repos/tobinstultiens/setsmith/releases/latest`, with the headers `Accept: application/vnd.github+json`, `User-Agent: Setsmith/<installed version>` and `Accept-Encoding: identity`. No token, no account, no cookie, no device or user identifier, no data of the app.
- When a newer release is found: the same headers to download its `.apk.sha256` and `.apk` from `github.com`, which redirects to GitHub's file hosts. Redirects are followed only to `github.com`, `api.github.com`, `objects.githubusercontent.com` and `release-assets.githubusercontent.com`, over HTTPS.
- GitHub sees the phone's IP address and the version in the User-Agent, as for any download from the release page. Nothing else is contacted, there is no analytics.

**When.** At a cold start of the app, at most once every 24 hours, and only when "Check for updates automatically" is on (Settings, Updates; on by default); and when "Check now" is tapped. Never in the background: no scheduled job, no notification. On a metered network (mobile data) the app stops at "Version X is available (size)" with a Download button. Unanswered checks and failures of an automatic check stay silent.

**How a download is verified.** The answer of the GitHub API is not trusted; it only says where to look. The APK is downloaded (limit 100 MB, checked while streaming) to the app's private cache under a temporary name and renamed when complete, then:

1. its SHA-256 must equal the first word of the release's `.apk.sha256` file;
2. the package name inside it must be this app's;
3. its version code must be higher than the installed one;
4. its signing certificates must be exactly the installed app's (Android 9 and later: the current signers, `GET_SIGNING_CERTIFICATES`; Android 8: `GET_SIGNATURES`, the same set for an app without key rotation, which Android 8 does not support).

A file that fails any check is deleted and the reason is shown in Settings. Only a verified file is offered ("Version X is ready" on the home screen, with Install and Later; Later hides it until the app is started again). Install streams it into a `PackageInstaller` session, hashing it again on the way, so a file changed after the check is refused. Android then checks the signature itself and refuses anything that is not signed with the installed app's key. A session that is not committed, whatever stopped it, is abandoned. An install that never sends a result (the system's confirmation was not shown, or was left) does not stay "Installing": when the app comes to the front again, or on Check now, the updater looks at the session, and if it is gone or has not moved for 60 seconds it abandons it and offers the verified file again. A result that comes during that wait ends it at once, and Install and Check now work straight away; Check now during an install checks nothing and only starts this look, so an install that is moving goes on. An unfinished download left by a killed app is deleted at the next start. An unexpected error in any step never crashes the app: it ends as "Something went wrong in the updater" after Check now (the automatic check stays silent), and a file being downloaded or checked is deleted.

**Permissions.** `INTERNET` and `ACCESS_NETWORK_STATE` (metered or not); `REQUEST_INSTALL_PACKAGES`, which shows Setsmith in the system setting "Install unknown apps" (the app asks the user to allow it there the first time, and opens that setting); `UPDATE_PACKAGES_WITHOUT_USER_ACTION`, so that on Android 12 and later the system can skip its confirmation dialog when Setsmith updates itself and the app targets a recent enough API level. Otherwise the system shows its own confirmation.

**Debug builds** check nothing by default. For a test, put a URL of a test endpoint (HTTPS, or `http://localhost:<port>/...`) in the file `update_endpoint_override` of the app's private files (`adb shell run-as io.github.tobinstultiens.setsmith`); the release build has no such override (`BuildEndpointReleaseTest`).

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
