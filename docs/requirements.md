# Requirements

Setsmith is a native Android workout tracker (Kotlin, Jetpack Compose, Room). It is built in two stages:

1. **Parity** (milestones M0 to M4): behave like the FitNotes Android app, which is the behavioural reference, with the same simple and dense layout. Name, icon and artwork are original; nothing is copied out of the reference app.
2. **Extensions** (milestone M5): set types such as drop sets, and a real set schedule with planned sets, progression and a weekly plan. These are drafts and are refined once parity is done.

Every requirement below is one GitHub issue. The acceptance criteria of a requirement are its Definition of Done; the general rules in [definition-of-done.md](definition-of-done.md) apply to all of them on top.

Conventions used throughout:

- Weights are stored in kilograms, distances in metres and durations in seconds, and converted for display.
- "Selected day" is the date shown on the home screen.
- "Fixture dataset" is the shared test dataset introduced in PRG-02 and reused by later issues.

## Issue index

| ID | Issue | Title | Milestone |
|---|---|---|---|
| FND-01 | [#1](https://github.com/tobinstultiens/setsmith/issues/1) | Project scaffold | M0 Foundation |
| FND-02 | [#2](https://github.com/tobinstultiens/setsmith/issues/2) | Continuous integration on pull requests | M0 Foundation |
| FND-03 | [#3](https://github.com/tobinstultiens/setsmith/issues/3) | Database schema v1 and seed data | M0 Foundation |
| FND-04 | [#4](https://github.com/tobinstultiens/setsmith/issues/4) | App shell and visual style | M0 Foundation |
| LOG-01 | [#5](https://github.com/tobinstultiens/setsmith/issues/5) | Home screen: the selected day's workout | M1 Workout logging |
| LOG-02 | [#6](https://github.com/tobinstultiens/setsmith/issues/6) | Day navigation | M1 Workout logging |
| LOG-03 | [#7](https://github.com/tobinstultiens/setsmith/issues/7) | Exercise picker | M1 Workout logging |
| LOG-04 | [#8](https://github.com/tobinstultiens/setsmith/issues/8) | Training screen: log weight and reps | M1 Workout logging |
| LOG-05 | [#9](https://github.com/tobinstultiens/setsmith/issues/9) | All ten exercise types | M1 Workout logging |
| LOG-06 | [#10](https://github.com/tobinstultiens/setsmith/issues/10) | Set comments and workout comments | M1 Workout logging |
| LOG-07 | [#11](https://github.com/tobinstultiens/setsmith/issues/11) | Reorder, replace and delete exercises and sets | M1 Workout logging |
| LOG-08 | [#12](https://github.com/tobinstultiens/setsmith/issues/12) | Copy, move and share a workout | M1 Workout logging |
| LOG-09 | [#13](https://github.com/tobinstultiens/setsmith/issues/13) | Mark sets complete | M1 Workout logging |
| LOG-10 | [#14](https://github.com/tobinstultiens/setsmith/issues/14) | Workout timer | M1 Workout logging |
| LOG-11 | [#15](https://github.com/tobinstultiens/setsmith/issues/15) | Supersets | M1 Workout logging |
| EXR-01 | [#16](https://github.com/tobinstultiens/setsmith/issues/16) | Categories | M2 Exercises and routines |
| EXR-02 | [#17](https://github.com/tobinstultiens/setsmith/issues/17) | Custom exercises | M2 Exercises and routines |
| EXR-03 | [#18](https://github.com/tobinstultiens/setsmith/issues/18) | Permanent exercise notes and per-exercise defaults | M2 Exercises and routines |
| RTN-01 | [#19](https://github.com/tobinstultiens/setsmith/issues/19) | Routines | M2 Exercises and routines |
| RTN-02 | [#20](https://github.com/tobinstultiens/setsmith/issues/20) | Predefined sets in routines | M2 Exercises and routines |
| RTN-03 | [#21](https://github.com/tobinstultiens/setsmith/issues/21) | Log a routine day | M2 Exercises and routines |
| PRG-01 | [#22](https://github.com/tobinstultiens/setsmith/issues/22) | Exercise history | M3 Progress tracking |
| PRG-02 | [#23](https://github.com/tobinstultiens/setsmith/issues/23) | Estimated 1RM and personal records | M3 Progress tracking |
| PRG-03 | [#24](https://github.com/tobinstultiens/setsmith/issues/24) | Exercise graphs | M3 Progress tracking |
| PRG-04 | [#25](https://github.com/tobinstultiens/setsmith/issues/25) | Exercise statistics | M3 Progress tracking |
| PRG-05 | [#26](https://github.com/tobinstultiens/setsmith/issues/26) | Calendar | M3 Progress tracking |
| PRG-06 | [#27](https://github.com/tobinstultiens/setsmith/issues/27) | Analysis | M3 Progress tracking |
| PRG-07 | [#28](https://github.com/tobinstultiens/setsmith/issues/28) | Exercise goals | M3 Progress tracking |
| TLS-01 | [#29](https://github.com/tobinstultiens/setsmith/issues/29) | Rest timer | M4 Tools, body tracker, data, settings |
| TLS-02 | [#30](https://github.com/tobinstultiens/setsmith/issues/30) | 1RM calculator and set calculator | M4 Tools, body tracker, data, settings |
| TLS-03 | [#31](https://github.com/tobinstultiens/setsmith/issues/31) | Plate calculator | M4 Tools, body tracker, data, settings |
| BDY-01 | [#32](https://github.com/tobinstultiens/setsmith/issues/32) | Body tracker: measurements and entries | M4 Tools, body tracker, data, settings |
| BDY-02 | [#33](https://github.com/tobinstultiens/setsmith/issues/33) | Body tracker: graphs and goals | M4 Tools, body tracker, data, settings |
| DAT-01 | [#34](https://github.com/tobinstultiens/setsmith/issues/34) | Backup and restore | M4 Tools, body tracker, data, settings |
| DAT-02 | [#35](https://github.com/tobinstultiens/setsmith/issues/35) | Automatic backup | M4 Tools, body tracker, data, settings |
| DAT-03 | [#36](https://github.com/tobinstultiens/setsmith/issues/36) | CSV export | M4 Tools, body tracker, data, settings |
| DAT-04 | [#37](https://github.com/tobinstultiens/setsmith/issues/37) | Delete workout history | M4 Tools, body tracker, data, settings |
| SET-01 | [#38](https://github.com/tobinstultiens/setsmith/issues/38) | Settings screen | M4 Tools, body tracker, data, settings |
| REL-01 | [#39](https://github.com/tobinstultiens/setsmith/issues/39) | Release build | M4 Tools, body tracker, data, settings |
| EXT-01 | [#40](https://github.com/tobinstultiens/setsmith/issues/40) | Set types | M5 Extensions |
| EXT-02 | [#41](https://github.com/tobinstultiens/setsmith/issues/41) | Drop-set logging | M5 Extensions |
| EXT-03 | [#42](https://github.com/tobinstultiens/setsmith/issues/42) | Planned set schemes in routines | M5 Extensions |
| EXT-04 | [#43](https://github.com/tobinstultiens/setsmith/issues/43) | Automatic progression | M5 Extensions |
| EXT-05 | [#44](https://github.com/tobinstultiens/setsmith/issues/44) | Weekly schedule | M5 Extensions |

## M0 Foundation

### FND-01 — Project scaffold

- Labels: area:foundation, parity
- Depends on: none

#### Requirement

Set up the Android project so every later issue has a place to put code and a way to build and test it: Kotlin, Jetpack Compose with Material 3, Hilt, Room, Navigation 3 and DataStore, in the four modules `app`, `core:domain`, `core:data` and `core:ui` described in [architecture.md](architecture.md).

#### Acceptance criteria

- [ ] `./gradlew assembleDebug` succeeds on a clean clone using only the Gradle wrapper.
- [ ] The four modules exist with the dependency directions of `docs/architecture.md`; `core:domain` is a plain Kotlin (JVM) module with no Android dependency, and it offers test fixtures to the other modules.
- [ ] Hilt is wired across the modules and a single activity hosts Navigation 3.
- [ ] The application id is `io.github.tobinstultiens.setsmith`, min SDK is 26 and target SDK is the current stable release.
- [ ] The debug app installs on an API 26 emulator and on a current one and shows an empty home screen with the app name.
- [ ] All dependency versions live in `gradle/libs.versions.toml`.
- [ ] `./gradlew test` passes with at least one sample unit test in `core:domain` and one Compose UI test in `app`; Compose UI tests run on the JVM with Robolectric so no emulator is needed.
- [ ] ktlint and detekt are configured and `./gradlew lint ktlintCheck detekt` passes.
- [ ] `README.md` documents how to build, test and install the app, and `docs/architecture.md` records the Room major version chosen.

#### Out of scope

- Any real screen or database table.
- CI (FND-02).

### FND-02 — Continuous integration on pull requests

- Labels: area:foundation, parity
- Depends on: FND-01

#### Requirement

Every pull request and every push to `main` is built and checked automatically, so a red change is noticed before it is merged.

#### Acceptance criteria

- [ ] A GitHub Actions workflow runs on `pull_request` and on push to `main`.
- [ ] The workflow runs `assembleDebug`, unit tests (including the Robolectric Compose tests), Android lint, ktlint and detekt, and fails if any of them fails.
- [ ] Gradle caching is enabled and a warm run finishes in under 10 minutes.
- [ ] The debug APK and the test and lint reports are uploaded as workflow artifacts.
- [ ] `main` requires the check to pass before merging if the account plan allows branch protection on private repositories; otherwise `README.md` states the rule that only green PRs are merged.

#### Out of scope

- Signed release builds (REL-01).
- Emulator-based instrumented tests.

### FND-03 — Database schema v1 and seed data

- Labels: area:foundation, parity
- Depends on: FND-01

#### Requirement

Create the first Room database with the core tables (category, exercise, logged set, workout comment), the starter categories and exercises, and the tooling that keeps later schema changes safe. The set table already reserves a set type and a parent set so drop sets (EXT-01, EXT-02) need no restructuring later.

#### Acceptance criteria

- [ ] On first launch the database contains the categories Abs, Back, Biceps, Cardio, Chest, Legs, Shoulders and Triceps, each with a colour and at least five common exercises with a sensible exercise type.
- [ ] The seed is defined in one file, runs exactly once, and does not bring back categories or exercises the user later deletes.
- [ ] The logged-set table holds: exercise, date, order within the exercise, weight (kg), reps, distance (m), duration (s), distance unit, comment, completed flag, personal-record flag, set type (default `NORMAL`) and a nullable parent-set reference.
- [ ] Deleting an exercise deletes its logged sets, and deleting a category deletes its exercises, through foreign keys.
- [ ] The Room schema JSON is exported to `core/data/schemas` and committed.
- [ ] A migration test harness (`MigrationTestHelper`) exists with a passing test that opens version 1.
- [ ] DAO tests cover insert, query by date, ordering and cascade delete.
- [ ] Repositories expose data as `Flow` so screens update when data changes.

#### Out of scope

- Tables for routines, supersets, goals, body tracker and timers; each is added by the issue that needs it, with a migration test.

### FND-04 — App shell and visual style

- Labels: area:foundation, parity
- Depends on: FND-01

#### Requirement

Define how the app looks and how screens are reached: the same simple, flat and dense feel as the reference app, with our own name, icon and artwork. Provide the shared components that the logging screens are built from.

#### Acceptance criteria

- [ ] Light, dark and follow-system themes exist, and the choice is stored and applied on next launch.
- [ ] `docs/style-guide.md` records the colours, type scale, spacing and component usage, and the rules: flat lists, one accent colour, no decorative imagery, no animation beyond platform defaults.
- [ ] The home screen has a top bar with the date, actions for calendar and add exercise, and an overflow menu with placeholder destinations for routines, body tracker, analysis, tools and settings.
- [ ] Shared components exist with previews in light and dark: number stepper (minus, editable field, plus), set row, category colour marker, section header and confirmation dialog.
- [ ] The number stepper accepts typed input, steps by a given increment, never goes below zero and uses the locale's decimal separator.
- [ ] The app has an original adaptive launcher icon and name; no asset, icon or text is taken from another app.
- [ ] Touch targets are at least 48 dp and interactive elements have content descriptions for TalkBack.

#### Out of scope

- The content of any destination behind the placeholders.
- The settings screen itself (SET-01).

## M1 Workout logging

### LOG-01 — Home screen: the selected day's workout

- Labels: area:log, parity
- Depends on: FND-03, FND-04

#### Requirement

The home screen shows the workout of the selected day: each exercise in workout order with its logged sets. It opens on today.

#### Acceptance criteria

- [ ] The date is shown as "Today", "Yesterday", "Tomorrow" or a full date.
- [ ] Each exercise is listed in workout order with its name and its sets, formatted for the exercise type (for example `80 kg × 8`).
- [ ] A day without sets shows an empty state with a "Start new workout" action.
- [ ] Tapping an exercise opens its training screen for the selected day.
- [ ] Display options are stored and applied: number of sets shown per exercise (1 to 10 or all), whether the first or the last sets are shown, show category name, show category colour.
- [ ] The list updates immediately when sets are added, changed or removed.

#### Out of scope

- Comments (LOG-06), completion progress (LOG-09), superset markers (LOG-11).

### LOG-02 — Day navigation

- Labels: area:log, parity
- Depends on: LOG-01

#### Requirement

Move between days from the home screen without opening a calendar.

#### Acceptance criteria

- [ ] Swiping left or right, or tapping the arrows, moves one day forward or back.
- [ ] Tapping the date returns to today.
- [ ] With the option "skip empty days" on, swipes and arrows jump to the nearest day that has a workout in that direction; if there is none, they move one day.
- [ ] The selected day survives rotation and the app being restored from the background; a cold start opens today.

#### Out of scope

- Jumping to an arbitrary date (PRG-05).

### LOG-03 — Exercise picker

- Labels: area:log, parity
- Depends on: LOG-01

#### Requirement

Choose an exercise to log, by browsing categories or by searching.

#### Acceptance criteria

- [ ] The add action and "Start new workout" open the list of categories; choosing a category lists its exercises alphabetically.
- [ ] A search field filters exercises across all categories, ignoring case, and matches partial words in any order ("pre bar" finds "Barbell Bench Press").
- [ ] Choosing an exercise opens its training screen for the selected day.
- [ ] The exercise appears on the home screen once its first set for that day is saved.

#### Out of scope

- Creating and editing categories and exercises (EXR-01, EXR-02), favourites (EXR-03).

### LOG-04 — Training screen: log weight and reps

- Labels: area:log, parity
- Depends on: LOG-03

#### Requirement

The training screen is where sets are logged. This issue delivers it for weight-and-reps exercises: enter values, save, change and delete sets.

#### Acceptance criteria

- [ ] The screen has the tabs Track, History and Graph; History and Graph are placeholders until PRG-01 and PRG-03.
- [ ] The Track tab shows steppers for weight and reps, Save and Clear buttons, and the numbered list of the day's sets for this exercise.
- [ ] With no sets on the selected day, the fields are pre-filled from the first set of the exercise's most recent workout; after saving, the fields keep the saved values.
- [ ] Plus and minus change weight by the weight increment (default 2.5 kg or 5 lb) and reps by 1.
- [ ] Save adds a new set every time; saving the same values twice gives two sets.
- [ ] Tapping a set selects it and loads its values; the buttons become Update and Delete; tapping it again deselects it.
- [ ] Deleting the last set of an exercise removes the exercise from that day.
- [ ] A weight entered in lb shows the same number after saving and reloading, although it is stored in kg.
- [ ] Every change is written immediately and survives the app being killed.

#### Out of scope

- Other exercise types (LOG-05), comments (LOG-06), records and trophies (PRG-02).

### LOG-05 — All ten exercise types

- Labels: area:log, parity
- Depends on: LOG-04

#### Requirement

Support every exercise type: Weight and Reps, Distance and Time, Weight and Distance, Weight and Time, Reps and Distance, Reps and Time, Weight only, Reps only, Distance only, Time only.

#### Acceptance criteria

- [ ] The Track tab shows exactly the fields of the exercise's type.
- [ ] Distance has a unit chosen per set from m, km, mi and ft; the last used unit is remembered per exercise.
- [ ] Time is entered as hours, minutes and seconds and stored in seconds.
- [ ] Set rows on the training screen and home screen are formatted for the type (for example `5.0 km  25:00`).
- [ ] Pre-fill, save, update and delete behave as in LOG-04 for every type.
- [ ] A set where every field is empty or zero cannot be saved and an inline message says why.
- [ ] Unit tests run the save, update and format logic over all ten types.

#### Out of scope

- Creating exercises of these types by hand (EXR-02); the seed already contains several types.

### LOG-06 — Set comments and workout comments

- Labels: area:log, parity
- Depends on: LOG-04

#### Requirement

Two kinds of comment that belong to one day: a comment on a single logged set ("felt easy", "left shoulder sore") and a comment on that day's whole workout ("short on time"). Permanent cues that stay with an exercise are EXR-03, not this.

#### Acceptance criteria

- [ ] Every set row has a comment icon that opens a dialog to add, change or delete that set's comment.
- [ ] The icon is highlighted when the set has a comment, and the comment text can be read on the Track tab.
- [ ] Deleting a set deletes its comment.
- [ ] "Comment workout" in the home screen menu adds, changes or deletes the comment of the selected day.
- [ ] The workout comment is shown on the home screen for that day.
- [ ] The workout comment is available to the calendar and to the share text (PRG-05, LOG-08).

#### Out of scope

- Permanent exercise notes and links (EXR-03).

### LOG-07 — Reorder, replace and delete exercises and sets

- Labels: area:log, parity
- Depends on: LOG-04

#### Requirement

Rearrange a workout after the fact: change the order of sets and exercises, swap an exercise for another, and remove exercises.

#### Acceptance criteria

- [ ] Sets of an exercise can be dragged into a new order on the Track tab and are renumbered.
- [ ] The training screen has a navigation panel listing the day's exercises; tapping one switches to it and dragging reorders them.
- [ ] The order is the same on the home screen and survives a restart.
- [ ] Long-pressing an exercise on the home screen starts a selection mode for one or more exercises with the actions Reorder, Replace and Delete.
- [ ] Replace offers exercises of the same type and moves the day's sets to the chosen exercise.
- [ ] Delete asks for confirmation and removes only that day's sets of the selected exercises.

#### Out of scope

- The Superset action in selection mode (LOG-11).

### LOG-08 — Copy, move and share a workout

- Labels: area:log, parity
- Depends on: LOG-06, LOG-07

#### Requirement

Reuse an earlier workout, move a workout to another date, and share a workout as text.

#### Acceptance criteria

- [ ] "Copy workout" lets the user pick a past day, tick the exercises and sets to copy, optionally change values, and adds them to the selected day.
- [ ] "Copy previous workout" copies the most recent workout before the selected day in one step and is also offered in the empty state.
- [ ] Copied sets are new sets: not completed, without set comments, and independent of the source.
- [ ] "Move workout" moves all sets and the workout comment to a chosen date; if that date already has a workout, the sets are appended after confirmation.
- [ ] "Share workout" sends plain text through the Android share sheet with the date, exercises, sets and comments, with options to include total volume and set counts.
- [ ] The share text format is covered by a unit test.

#### Out of scope

- Picking the date from a month calendar (added by PRG-05; until then a date list or the system date picker is used).

### LOG-09 — Mark sets complete

- Labels: area:log, parity
- Depends on: LOG-04

#### Requirement

Optionally tick sets off as they are done, so pre-entered sets (copied or from a routine) can be worked through one by one.

#### Acceptance criteria

- [ ] A setting "Mark sets complete" (off by default) adds a checkbox to every set row.
- [ ] Ticking a set is stored; the home screen and the navigation panel show completed and total sets per exercise.
- [ ] A setting "Auto-select next set" selects the next incomplete set after one is ticked.
- [ ] When the last set of an exercise is ticked, the app asks whether to go to the next exercise that still has incomplete sets.
- [ ] Turning the setting off hides the checkboxes and progress without discarding the stored state.

#### Out of scope

- Starting the rest timer on completion (TLS-01), stopping the workout timer (LOG-10).

### LOG-10 — Workout timer

- Labels: area:log, parity
- Depends on: LOG-09

#### Requirement

Record how long a workout took, either by running a timer during the workout or by entering times afterwards.

#### Acceptance criteria

- [ ] The timer can be started and stopped from the home screen for today and shows the elapsed time.
- [ ] Optional auto-start when the first set of today is saved.
- [ ] Optional auto-stop when every set of today is complete (needs "Mark sets complete").
- [ ] Start and end time can be entered or corrected by hand for any day.
- [ ] While running, an ongoing notification shows the elapsed time and a stop action; notification permission is requested on Android 13 and later, and the timer still works if it is refused.
- [ ] The elapsed time is correct after the app is killed or the phone restarts, because it is derived from the stored start time.
- [ ] The duration is stored per day and available to the analysis screen (PRG-06).

#### Out of scope

- Rest timer between sets (TLS-01).

### LOG-11 — Supersets

- Labels: area:log, parity
- Depends on: LOG-07, LOG-08

#### Requirement

Group exercises of a workout into a superset and move between them automatically while logging.

#### Acceptance criteria

- [ ] In selection mode, "Superset" groups two or more exercises of the day under a name (default "Superset 1") and a colour.
- [ ] Grouped exercises are kept next to each other and marked with a bar in the superset colour on the home screen and in the navigation panel.
- [ ] Per superset, the option "Jump between exercises" (on by default) moves the training screen to the next exercise of the superset after a set is saved, and back to the first after the last.
- [ ] A superset's name and colour can be changed, an exercise can be removed from it, and it can be dissolved; a superset with fewer than two exercises dissolves itself.
- [ ] "Copy superset" lists supersets from recent workouts and adds the chosen one, with its exercises and sets, to the selected day.
- [ ] Copying or moving a workout (LOG-08) keeps its supersets.

#### Out of scope

- Delaying the rest timer until a superset round is finished (TLS-01).

## M2 Exercises and routines

### EXR-01 — Categories

- Labels: area:exercises, parity
- Depends on: LOG-03

#### Requirement

Manage the categories exercises are grouped in.

#### Acceptance criteria

- [ ] Categories can be created with a name and a colour, renamed, recoloured and deleted from the exercise picker.
- [ ] Names must be non-empty and unique, ignoring case.
- [ ] Categories are ordered alphabetically or by hand (drag); the choice is stored.
- [ ] Deleting a category states how many exercises and logged sets will be removed, asks for confirmation, and removes them.
- [ ] The category colour is used wherever the category is shown.

#### Out of scope

- Editing exercises (EXR-02).

### EXR-02 — Custom exercises

- Labels: area:exercises, parity
- Depends on: EXR-01, LOG-05

#### Requirement

Create, change and delete exercises, including the starter exercises.

#### Acceptance criteria

- [ ] An exercise has a name, notes, category, type and weight unit (app default, kg or lb).
- [ ] "Save and new" saves and keeps the form open with the same category and type and an empty name.
- [ ] Names must be non-empty and unique, ignoring case.
- [ ] Changing the type lists the fields that will be removed from the exercise's history, asks for confirmation, and removes them.
- [ ] Changing the weight unit asks whether to convert the logged values (100 kg becomes 220.46 lb) or keep the numbers (100 kg becomes 100 lb).
- [ ] Deleting an exercise states how many logged sets will be removed, asks for confirmation, and removes them.
- [ ] Starter exercises can be changed and deleted in the same way.

#### Out of scope

- Link, increment, rest time, default graph and favourites (EXR-03).

### EXR-03 — Permanent exercise notes and per-exercise defaults

- Labels: area:exercises, parity
- Depends on: EXR-02

#### Requirement

Keep permanent cues with an exercise: free text ("keep your back straight") and a link to a video or image. Also store the per-exercise defaults other features use, and let exercises be marked as favourites.

#### Acceptance criteria

- [ ] An exercise has notes (free text) and one link; the link must be a valid `http` or `https` address.
- [ ] The training screen has a notes action, highlighted when notes or a link exist, that shows them every time the exercise is logged.
- [ ] The link opens in the browser or the matching app.
- [ ] A weight increment per exercise overrides the default and is used by the stepper.
- [ ] A default rest time and a default graph can be stored per exercise for TLS-01 and PRG-03.
- [ ] Exercises can be starred; favourites are listed at the top of the picker.
- [ ] The picker can optionally show each exercise's workout count and last-used date.

#### Out of scope

- Storing images or videos inside the app.

### RTN-01 — Routines

- Labels: area:routines, parity
- Depends on: EXR-02

#### Requirement

Describe a training plan as a routine made of days, each with an ordered list of exercises.

#### Acceptance criteria

- [ ] Routines are reached from the home screen menu and can be created (name, notes), renamed, deleted after confirmation, and copied in full.
- [ ] A routine has named days in a set order; a day has exercises chosen with the exercise picker.
- [ ] Days and exercises can be reordered by dragging; an exercise can be moved to another day or removed.
- [ ] "Add from workout" adds the exercises of a logged day to a routine day.
- [ ] Deleting an exercise from the database removes it from every routine.
- [ ] All changes are stored immediately and survive a restart.

#### Out of scope

- Predefined sets (RTN-02), logging a routine day (RTN-03).

### RTN-02 — Predefined sets in routines

- Labels: area:routines, parity
- Depends on: RTN-01

#### Requirement

Give each exercise in a routine day its planned sets. Each field of a planned set is either a fixed value or left blank, where blank means "use what I did last time".

#### Acceptance criteria

- [ ] A routine exercise has an ordered list of predefined sets with the fields of its exercise type.
- [ ] Predefined sets can be added, changed, deleted and reordered; blank fields are shown as a dash.
- [ ] The routine day shows a summary per exercise (for example "3 sets").
- [ ] When the day is logged, a blank field takes the value of the set at the same position in the exercise's most recent workout; without such a set it stays empty.
- [ ] "Add from workout" (RTN-01) also brings the logged sets in as predefined sets.
- [ ] Unit tests cover: fixed value, blank with history, blank without history, and fewer past sets than planned sets.

#### Out of scope

- Set types, rep ranges and percentages (EXT-03), progression rules (EXT-04).

### RTN-03 — Log a routine day

- Labels: area:routines, parity
- Depends on: RTN-02, LOG-11

#### Requirement

Turn a routine day into the selected day's workout in one step, with a chance to adjust it first.

#### Acceptance criteria

- [ ] "Log all" on a routine day opens a review of its exercises and resolved sets, all ticked.
- [ ] Exercises and single sets can be unticked and values changed before saving.
- [ ] Saving adds the ticked sets to the selected day after the existing exercises, not completed.
- [ ] Sets that still lack a required value are highlighted and block saving until filled or unticked.
- [ ] Exercises of a routine day can be grouped into supersets (name, colour), and logging recreates those supersets in the workout.
- [ ] Tapping a single exercise in a routine day opens its training screen for the selected day.
- [ ] If the selected day already contains exercises of this routine day, the app warns before adding them again.

#### Out of scope

- A weekly schedule that proposes which day to log (EXT-05).

## M3 Progress tracking

### PRG-01 — Exercise history

- Labels: area:progress, parity
- Depends on: LOG-06

#### Requirement

The History tab of the training screen shows everything logged for an exercise.

#### Acceptance criteria

- [ ] Past workouts of the exercise are listed newest first, each with its date and sets; set comments are visible.
- [ ] The list loads in pages and stays smooth with several years of data.
- [ ] Tapping a date shows that workout's totals: volume, reps and sets for weight exercises; distance and duration for cardio.
- [ ] Tapping a set shows its details: volume for weight sets; speed and pace for distance-and-time sets.
- [ ] A set can be opened for editing on its own day from here.
- [ ] One or more sets can be copied from history to the selected day.
- [ ] An exercise without history shows an empty state.

#### Out of scope

- Estimated 1RM and record highlighting (PRG-02).

### PRG-02 — Estimated 1RM and personal records

- Labels: area:progress, parity
- Depends on: PRG-01

#### Requirement

Calculate the estimated one-rep maximum and keep track of personal records. Weight-and-reps exercises get the full records views; every other exercise type gets a trophy for its best entry.

#### Acceptance criteria

- [ ] Estimated 1RM uses Brzycki, `weight / (1.0278 − 0.0278 × reps)`, below 10 reps and Epley, `weight × (1 + reps / 30)`, from 10 reps up; one rep returns the weight itself. The rules are written down in `docs/calculations.md`.
- [ ] Two values confirmed in the reference app are unit tests: 59 kg × 8 gives 73.26 and 32 kg × 12 gives 44.8.
- [ ] The "Actual" records view shows the heaviest weight lifted at each rep count; a record that is beaten by the same or more weight at more reps is shown faded.
- [ ] The "Estimated" records view shows 1RM to 15RM derived from the best estimated 1RM; a setting caps the reps a set may have to count towards it.
- [ ] Both views can be limited to a date range.
- [ ] Saving a set that is a new actual record marks it with a trophy and shows a short notice; a setting "Track personal records" turns this off.
- [ ] Exercises of other types get the same trophy and notice for the best single entry in their main measure: heaviest weight, most reps, longest distance or longest time.
- [ ] Record marks stay correct when sets are changed or deleted, and "Recalculate personal records" rebuilds them all.
- [ ] History (PRG-01) shows trophies and the estimated 1RM in the workout and set details.
- [ ] A fixture dataset with known expected values is added and the calculations are unit-tested against it.

#### Out of scope

- Speed and pace records, and a records view for exercise types other than weight and reps.

### PRG-03 — Exercise graphs

- Labels: area:progress, parity
- Depends on: PRG-02

#### Requirement

The Graph tab of the training screen plots an exercise's progress over time.

#### Acceptance criteria

- [ ] Metrics offered for weight exercises: Estimated 1RM, Max Weight, Workout Volume, Workout Reps, Max Reps, Weight for a chosen rep count, Rep Maxes.
- [ ] Metrics offered for distance and time exercises: Max Distance, Max Time, Max Speed, Max Pace, Total Distance, Total Time.
- [ ] Only metrics valid for the exercise type are offered, and each metric's definition is in `docs/calculations.md`.
- [ ] Ranges: 1 month, 3 months, 6 months, 1 year, all, custom.
- [ ] Options, stored once changed: show points, trend line, start the y-axis at zero.
- [ ] Tapping a point shows its value and date.
- [ ] The graph can be shared as an image through the share sheet.
- [ ] The exercise's default graph (EXR-03) is the one shown first.
- [ ] Each metric is unit-tested against the fixture dataset; the charting library is recorded in the style guide.

#### Out of scope

- Body tracker graphs (BDY-02), analysis across exercises (PRG-06).

### PRG-04 — Exercise statistics

- Labels: area:progress, parity
- Depends on: PRG-02

#### Requirement

Show an exercise's totals and bests for a chosen period.

#### Acceptance criteria

- [ ] Periods: this workout, week, month, year, all time, custom range.
- [ ] Weight exercises show: workouts, sets, reps, volume, max weight, max reps, max set volume and best estimated 1RM.
- [ ] Distance and time exercises show: workouts, total distance, total time, max distance, max time, max speed and best pace.
- [ ] Weeks start on the day chosen in settings.
- [ ] Tapping a "max" value shows the set behind it.
- [ ] All values match the fixture dataset in unit tests.

#### Out of scope

- Statistics across exercises and categories (PRG-06).

### PRG-05 — Calendar

- Labels: area:progress, parity
- Depends on: LOG-06, LOG-02

#### Requirement

See which days have workouts, jump to any date, and filter workouts by what was trained.

#### Acceptance criteria

- [ ] A month view that can be swiped between months highlights today and marks workout days with a dot per trained category in the category colour, or one dot with an option.
- [ ] Tapping a day shows a panel with its exercises, sets and workout comment; a second action opens that day on the home screen.
- [ ] The header shows how many workouts the month has.
- [ ] A list view shows workouts in date order, with options to show dots, category names and sets.
- [ ] A filter by categories (match all or match any) and by exercise with optional criteria (weight at least X, reps at least N) limits both views to matching days.
- [ ] Weeks start on Monday, Saturday or Sunday as chosen in settings.
- [ ] The calendar is used as the date picker for copy and move (LOG-08).

#### Out of scope

- Planned future workouts (EXT-05).

### PRG-06 — Analysis

- Labels: area:progress, parity
- Depends on: PRG-04, LOG-10

#### Requirement

Look at training as a whole instead of one exercise at a time.

#### Acceptance criteria

- [ ] A breakdown for a week, month, year or custom range shows each category's share of workouts, sets, reps and volume, and opens into the same breakdown per exercise.
- [ ] A yearly comparison shows workouts, sets, reps and volume per month for selectable years, optionally limited to a category or an exercise.
- [ ] Workout duration is plotted over time with its average.
- [ ] From a year the user can drill into a month and from a month into a week.
- [ ] All figures match the fixture dataset in unit tests.

#### Out of scope

- Exporting analysis results.

### PRG-07 — Exercise goals

- Labels: area:progress, parity
- Depends on: PRG-04

#### Requirement

Set a target for an exercise and see how close it is.

#### Acceptance criteria

- [ ] Goal types for weight exercises: estimated 1RM, max weight, max set volume, workout volume, workout reps. For distance and time exercises: max workout distance, max workout time.
- [ ] A goal has an exercise, a type, a target value and optional start and end dates.
- [ ] The goal list shows current value, target, progress and whether the goal is reached; only sets inside the date window count.
- [ ] Tapping a goal shows the set or workout behind the current value.
- [ ] Goals can be reordered, changed and deleted.

#### Out of scope

- Body tracker goals (BDY-02).

## M4 Tools, body tracker, data, settings

### TLS-01 — Rest timer

- Labels: area:tools, parity
- Depends on: LOG-11, EXR-03

#### Requirement

Count down the rest between sets and alert when it is over, also when the phone is locked.

#### Acceptance criteria

- [ ] The training screen has a timer with a duration in minutes and seconds and start, pause and reset; the countdown is visible while logging.
- [ ] The last used duration is remembered; an exercise's default rest time (EXR-03) takes priority.
- [ ] Optional auto-start when a set is saved or, with "Mark sets complete", when a set is ticked.
- [ ] Per superset, an option delays auto-start until a full round of the superset is done.
- [ ] Alerts are configurable: vibrate, and a beep with its own volume.
- [ ] The timer keeps correct time in the background and with the screen off, shows the remaining time in a notification on the lock screen, and alerts on time.
- [ ] The timer state survives rotation and the app being killed.

#### Out of scope

- Workout duration (LOG-10).

### TLS-02 — 1RM calculator and set calculator

- Labels: area:tools, parity
- Depends on: PRG-02

#### Requirement

Two small calculators: what is my estimated maximum, and what weight is a given percentage of it.

#### Acceptance criteria

- [ ] The 1RM calculator turns a weight and reps into an estimated 1RM and a table of 2RM to 15RM, using the PRG-02 formulas.
- [ ] The set calculator takes a maximum (typed, or the current exercise's estimated 1RM or actual max) and lists percentages from 50% to 100% in 5% steps, plus a custom percentage.
- [ ] Results can be rounded to the nearest 2.5, 5 or 10, or not at all.
- [ ] "Add to workout" adds a chosen weight with entered reps as a set of the current exercise on the selected day.
- [ ] Both open from the training screen pre-filled with the current exercise and unit.

#### Out of scope

- Planned percentage-based sets in routines (EXT-03).

### TLS-03 — Plate calculator

- Labels: area:tools, parity
- Depends on: EXR-03

#### Requirement

Show which plates to put on each side of the bar for a target weight.

#### Acceptance criteria

- [ ] A target weight (pre-filled from the training screen) gives the plates per side for the bar weight, using the fewest plates within the available quantities.
- [ ] Default plates in kg: 0.25, 0.5, 1, 1.25, 2.5, 5, 10, 15, 20, 25, 50. In lb: 0.25, 0.5, 1, 1.25, 2.5, 5, 10, 25, 35, 45, 55, 100.
- [ ] Each plate's weight, colour and available quantity can be changed, plates can be switched off, and custom plates added.
- [ ] Bar weight has a default (20 kg or 45 lb) and can be set per exercise.
- [ ] If the weight cannot be made, the closest lower loadable weight and the remainder are shown.
- [ ] The result is drawn as a bar with plates in their colours.
- [ ] The algorithm is unit-tested, including limited quantities and unreachable weights.

#### Out of scope

- Machines and dumbbells.

### BDY-01 — Body tracker: measurements and entries

- Labels: area:body, parity
- Depends on: FND-03, FND-04

#### Requirement

Log body weight, body fat and other measurements over time.

#### Acceptance criteria

- [ ] The body tracker, reached from the home screen menu, lists the enabled measurements with their latest value.
- [ ] Body Weight (kg or lb) and Body Fat (%) are enabled by default; neck, shoulders, chest, upper arm, forearm, waist, hips, thigh and calf (cm or in) exist but are disabled.
- [ ] Custom measurements can be added with a name and a unit: kg, lb, cm, in, % or a custom unit text.
- [ ] An entry has a value, a date and time (default now) and a comment, and can be changed and deleted.
- [ ] Each measurement has a history list, newest first.
- [ ] Measurements can be reordered, enabled, disabled, and reset (all entries deleted after confirmation).

#### Out of scope

- Graphs and goals (BDY-02), progress photos.

### BDY-02 — Body tracker: graphs and goals

- Labels: area:body, parity
- Depends on: BDY-01, PRG-03

#### Requirement

Plot each measurement and compare it with a goal.

#### Acceptance criteria

- [ ] Each measurement has a graph with the same ranges and options as exercise graphs (PRG-03).
- [ ] A measurement can have a goal: increase, decrease or a specific value.
- [ ] With an increase or decrease goal, the latest entry shows a green or red arrow compared with the previous entry.
- [ ] A specific-value goal is drawn as a line on the graph and the remaining difference is shown.
- [ ] The goal logic is unit-tested.

#### Out of scope

- Exercise goals (PRG-07).

### DAT-01 — Backup and restore

- Labels: area:data, parity
- Depends on: FND-03

#### Requirement

Save everything to one file and bring it back from that file, on the same or another phone.

#### Acceptance criteria

- [ ] "Back up" writes one file, `setsmith_backup.setsmith` with an optional timestamp in the name, containing the whole database and the settings, saved through the system file picker or shared.
- [ ] "Restore" takes a file from the system file picker, checks that it is a valid backup, warns that all current data is replaced, replaces it, and reloads the app.
- [ ] A backup made with an older schema version is migrated during restore; one from a newer version is refused with a clear message.
- [ ] A damaged or foreign file is refused and the current data stays untouched.
- [ ] An automated test backs up a populated database, restores it into an empty app and finds identical data.

#### Out of scope

- Scheduled backups (DAT-02), importing other apps' data.

### DAT-02 — Automatic backup

- Labels: area:data, parity
- Depends on: DAT-01

#### Requirement

Back up without having to think about it, into a folder of the user's choice. The folder can belong to a cloud storage app such as Google Drive.

#### Acceptance criteria

- [ ] The user picks a backup folder with the system folder picker and the permission is kept across restarts.
- [ ] About an hour after the last set of a day is logged, a timestamped backup is written to the folder without the app being open.
- [ ] Only the five newest automatic backups are kept.
- [ ] The time and result of the last backup are shown, and "Back up now" runs one immediately.
- [ ] If the folder is gone or the permission is lost, the user is told by a notification and in the backup settings.
- [ ] Android's own backup is configured to include the database and settings.

#### Out of scope

- A direct Google Drive or Dropbox integration.

### DAT-03 — CSV export

- Labels: area:data, parity
- Depends on: LOG-05, BDY-01

#### Requirement

Export workouts and body tracker entries as CSV for use in a spreadsheet.

#### Acceptance criteria

- [ ] Workout export has one row per set, in date and workout order, with the columns `Date, Exercise, Category, Weight, Weight Unit, Reps, Distance, Distance Unit, Time, Set Type, Comment`.
- [ ] Body tracker export has the columns `Date, Time, Measurement, Value, Unit, Comment`.
- [ ] Files are UTF-8 with a header row, RFC 4180 quoting, ISO dates (`2026-12-02`), time as `h:mm:ss` and a decimal point in every locale.
- [ ] An optional date range limits the export.
- [ ] The file is saved through the system file picker or shared.
- [ ] Unit tests cover quoting of commas, quotes and line breaks in comments, and every exercise type.

#### Out of scope

- CSV import.

### DAT-04 — Delete workout history

- Labels: area:data, parity
- Depends on: PRG-02

#### Requirement

Remove logged workouts in bulk without touching the rest of the data.

#### Acceptance criteria

- [ ] Three choices: all workout history, a date range, or one exercise's history.
- [ ] Before deleting, the number of sets that will be removed is shown and a separate confirmation step is required.
- [ ] The screen suggests making a backup first and links to it.
- [ ] Exercises, categories, routines, goals and body tracker entries are kept.
- [ ] Personal records are recalculated afterwards.

#### Out of scope

- Undo.

### SET-01 — Settings screen

- Labels: area:settings, parity
- Depends on: LOG-10, PRG-05, TLS-01

#### Requirement

One screen where every option of the app can be found and changed.

#### Acceptance criteria

- [ ] General: theme (light, dark, system), metric or imperial, first day of the week (Monday, Saturday, Sunday), default weight increment, keep screen on, confirm before exit.
- [ ] Home screen: the display options from LOG-01.
- [ ] Workout: track personal records, rep cap for estimated records, mark sets complete, auto-select next set, skip empty days, workout timer options.
- [ ] Rest timer: auto-start, vibrate, beep and volume.
- [ ] Data: entries leading to backup, automatic backup, export and delete history when those exist.
- [ ] Every option introduced by an earlier issue is on this screen; none is reachable only elsewhere.
- [ ] Switching between metric and imperial changes the unit of exercises without their own unit and never changes stored values.
- [ ] Every change applies immediately without a restart, is stored, and is part of the backup.
- [ ] "Keep screen on" keeps the screen awake on the training screen.

#### Out of scope

- Options of the extension features (M5).

### REL-01 — Release build

- Labels: area:foundation, parity
- Depends on: FND-02

#### Requirement

Produce a signed, minified app that can be installed on a phone and updated without losing data.

#### Acceptance criteria

- [ ] A release build type with R8 and resource shrinking exists; the signing key comes from GitHub secrets or a local properties file and is never committed.
- [ ] Version name and code are derived from the git tag.
- [ ] Pushing a tag `v*` runs a workflow that builds the signed APK and attaches it to a GitHub release.
- [ ] The release APK passes a smoke test on API 26 and on a current device: start, log a set, restart, set still there.
- [ ] R8 keep rules are verified for Room, Hilt and serialisation; the release build contains no debug logging or test data.
- [ ] Installing a newer release over an older one keeps all data.
- [ ] `README.md` explains how to cut a release and install it.

#### Out of scope

- Publishing to an app store.

## M5 Extensions

### EXT-01 — Set types

- Labels: area:log, extension, needs-refinement
- Depends on: LOG-05, PRG-02

#### Requirement

Give every logged set a type: warm-up, normal, drop or failure. This is the basis for drop sets and for planned set schemes.

#### Acceptance criteria

- [ ] A set's type can be chosen when logging and changed later; the default is normal.
- [ ] The type is shown as a compact marker on the set row everywhere sets are listed.
- [ ] How each type counts is written in `docs/calculations.md` and unit-tested: warm-up sets never count for records or estimated 1RM; drop and failure sets count for volume and reps.
- [ ] Graphs, statistics and analysis can include or exclude warm-up sets.
- [ ] The type is part of the share text, the CSV export and the backup.

#### Out of scope

- The chained logging flow for drop sets (EXT-02).

#### Open questions

- Are more types wanted (AMRAP, rest-pause, myo-reps)?
- Should effort be recorded per set (RPE or reps in reserve)?
- Do warm-up sets count towards volume by default?

### EXT-02 — Drop-set logging

- Labels: area:log, extension, needs-refinement
- Depends on: EXT-01

#### Requirement

Log a drop set as what it is: one set followed immediately by lighter sets, kept together as a chain.

#### Acceptance criteria

- [ ] From a saved set, "Add drop" creates a drop set linked to it, pre-filled with a reduced weight (default 20% less, rounded to the increment) and empty reps.
- [ ] The chain is shown indented under its parent and numbered as one set (3, 3.1, 3.2).
- [ ] The rest timer does not auto-start between a set and its drops.
- [ ] Deleting the parent set asks whether to delete the drops or keep them as normal sets.
- [ ] History, share text and CSV export show the chain as one group.

#### Out of scope

- Planning drop sets in a routine (EXT-03).

#### Open questions

- Is the reduction a percentage, a fixed step, or chosen per exercise?
- Does a chain count as one set or several in set totals?

### EXT-03 — Planned set schemes in routines

- Labels: area:routines, extension, needs-refinement
- Depends on: RTN-03, EXT-01

#### Requirement

Describe the planned sets of a routine exercise richly enough to follow in the gym: set type, a rep range, and a weight that is fixed, a percentage of the maximum, or taken from last time.

#### Acceptance criteria

- [ ] A predefined set gains a set type, a rep range (minimum and maximum) and a weight mode: fixed, percentage of estimated 1RM, or blank.
- [ ] A shorthand such as `3 × 8–12` creates the sets in one step.
- [ ] Drop-set chains can be planned.
- [ ] Logging the routine day pre-fills typed sets; the training screen shows each set's target next to what was done, to be ticked off.
- [ ] Target resolution is unit-tested for every weight mode.

#### Out of scope

- Changing targets automatically between sessions (EXT-04).

#### Open questions

- Are effort targets (RPE) or timed sets needed in a plan?
- Should a percentage refer to the estimated 1RM or to a separately entered training max?

### EXT-04 — Automatic progression

- Labels: area:routines, extension, needs-refinement
- Depends on: EXT-03

#### Requirement

Let the app work out the next session's targets from how the last one went.

#### Acceptance criteria

- [ ] A routine exercise can have a rule: none, double progression (when all working sets reach the top of the rep range, add the increment and return to the bottom), linear (add the increment after every successful session), or a percentage cycle over several weeks.
- [ ] The next targets are computed from the last logged session of that routine exercise and shown with the reason.
- [ ] Targets can be overridden for one session without changing the rule.
- [ ] Missed targets repeat the weight; after a configurable number of misses the weight is reduced by a configurable percentage.
- [ ] The rule engine has no Android dependencies and is unit-tested with scenarios for each rule.

#### Out of scope

- Generating whole programs.

#### Open questions

- Which named schemes should be available ready-made?
- Does progression look at the last session of the exercise anywhere, or only within the same routine?

### EXT-05 — Weekly schedule

- Labels: area:routines, extension, needs-refinement
- Depends on: RTN-03, PRG-05

#### Requirement

Plan when each routine day is trained, and show today's planned workout on the home screen.

#### Acceptance criteria

- [ ] A routine's days can be assigned to weekdays, or run as a rotating cycle (including rest days) from a start date.
- [ ] The home screen shows today's planned routine day with a "Start" action that opens the log review of RTN-03.
- [ ] The calendar shows planned future days differently from logged workouts.
- [ ] A missed day is skipped in weekday mode and pushes the cycle back in rotating mode.
- [ ] An optional reminder notification on training days can be set.

#### Out of scope

- Several active routines at once, unless refinement asks for it.

#### Open questions

- Can more than one routine be active at the same time?
- Should a missed day in weekday mode be offered again the next day?
