# Architecture

How the code is organised and where each kind of logic lives. It follows Google's [architecture recommendations](https://developer.android.com/topic/architecture/recommendations), with one deliberate difference: the domain layer owns the repository interfaces, so the build can enforce that business logic never touches Android or the database.

## Modules

```
:app            screens, ViewModels, navigation, Android services
:core:domain    pure Kotlin: models, rules, calculations, repository interfaces
:core:data      Room, DataStore, files: implements the repository interfaces
:core:ui        theme and shared Compose components
```

Allowed dependencies:

| Module | May depend on |
|---|---|
| `:core:domain` | nothing in this project; Kotlin, coroutines, `javax.inject` only |
| `:core:data` | `:core:domain` |
| `:core:ui` | `:core:domain` (to display domain models) |
| `:app` | `:core:domain`, `:core:ui`, and `:core:data` for dependency-injection wiring only |

- `:core:domain` is a plain Kotlin (JVM) Gradle module. It cannot import `android.*`, Room or Compose because they are not on its classpath.
- Everything in `:core:data` is `internal` except its Hilt modules. Code in `:app` therefore cannot use an entity or a DAO even though the module is on its classpath.
- Features are packages inside `:app`. A feature may have sub-packages that belong together: `feature/progress` holds `exercise` (the progress screen of one exercise), `records`, `statistics` and `goals` (its three tabs), `analysis` and `calendar`. The `exercise` host composes the tab content of `records`, `statistics` and `goals` directly, since they are one feature; the other sub-packages do not import each other. If build times or the number of people grow, a feature package can be moved into its own module without redesign.

## Layers and what belongs where

### Domain (`:core:domain`)

```
domain/
  model/        Exercise, Category, WorkoutSet, ExerciseType, SetType, Routine, ...
  repository/   interface ExerciseRepository, interface WorkoutRepository, ...
  calc/         OneRepMax, PersonalRecords, PlateCalculator, GraphMetrics, UnitConverter, ...
  usecase/      SaveSetUseCase, LogRoutineDayUseCase, CopyWorkoutUseCase, ...
  update/       the in-app update (UPD-01): version rules, the verification decision, the state machine,
                UpdateManager, and the interfaces data implements
```

- **Models** are immutable data classes. Weights are in kilograms, distances in metres, durations in seconds; `UnitConverter` converts for display.
- **Calculations** (`calc`) are pure functions or stateless classes: same input, same output, no storage, no clock. Every formula in `docs/calculations.md` is implemented here and nowhere else.
- **Use cases** hold one business action that carries a rule or touches more than one repository. They are named verb + noun + `UseCase`, expose a single `operator fun invoke`, hold no mutable state, and are main-safe.
- **Repository interfaces** describe what the app needs from storage in domain terms. Reads that can change return `Flow`; one-off reads and writes are `suspend` functions.
- Anything that depends on the current time takes a `java.time.Clock`, so tests can fix the date.

A use case is added only where there is a rule. A ViewModel that only displays data reads from a repository directly; there are no use cases that merely forward a call.

The in-app update (`update/`) is the one place in domain that holds state. `UpdateManager`, a process-wide singleton and the only public entry point, owns it and runs everything in an injected `@UpdateScope`; the stateful parts are internal classes it creates: `UpdateMachine` holds the update's state (a `StateFlow` that every screen shares and that survives rotation), `UpdateSteps` the verified download behind "ready", `SingleStep` the turn that lets one step run at a time, and `InstallWatch` whether a stalled install is being watched. Every change of the update's state goes through the pure `UpdateState.reduce`.

### Data (`:core:data`)

```
data/
  db/           SetsmithDatabase, entities, DAOs, migrations, seed
  repository/   RoomExerciseRepository, RoomWorkoutRepository, ... (internal)
  settings/     DataStore-backed settings repository
  resttimer/    the running rest timer's own DataStore in no_backup (not the user's data, never backed up)
  backup/       backup and restore file handling
  export/       writing the CSV export files to a picked document or the share folder
  log/          DataLog, the module's only logcat writer; R8 removes its calls from release builds
  update/       the in-app update (UPD-01): GitHub client, downloads, APK verifier, package installer;
                the app's only network code (see "Network" below)
  di/           Hilt modules binding the implementations to the domain interfaces
```

- Room is the single source of truth. Screens update because repositories expose `Flow`s of database queries.
- Repositories map between Room entities and domain models. Entities never leave this module.
- Repositories store and query. They may filter, sort and sum in SQL; any formula or rule (estimated 1RM, what counts as a record, how a blank routine field is resolved) lives in domain.
- Blocking work switches to an injected `CoroutineDispatcher`; every public function is main-safe.
- A schema change raises the version and adds a hand-written migration whose SQL is frozen at that version (it does not reuse entities or seed code). Rows that a new installation gets from the seed and an existing one from the migration are tested to be the same on both paths. There is no destructive fallback. See `db/migration/Migrations.kt`.

#### The built-in exercise library

The starter categories and exercises are a list in `core/data/.../db/seed/StarterData.kt` (`StarterData.categories`), stored by the seed when Room creates the database. The list grows in editions: every exercise is written inside an `edition(<schema version>, ...)` block, the version whose update added it. Edition 1 is the first 46 exercises in 8 categories; edition 17 (LIB-01) added Forearms and Glutes and 122 exercises, 168 in 10 categories in all.

An installed app gets a new edition once, from the migration to that schema version (for edition 17, `Migration16To17`, which changes no table and only inserts rows). Its rules, which a later edition should keep:

- The migration holds its own frozen copy of what the edition adds (category name, exercise name, type code; new categories with their colours), not a reference to the seed.
- A new category is added unless a category of that name exists (names compared without surrounding whitespace and ignoring case); it goes after all others in the manual order (highest position + 1). An existing one is used as it is.
- An exercise is added unless an exercise of that name exists in any category (same comparison), into the category of the list's category name (the first in the manual order if several have it). If the user no longer has that category under that name (renamed or deleted), the exercise is skipped; only the edition's own new categories are created.
- Nothing existing changes: no rename, move, retype, recolour, reorder or delete. A new exercise gets only its category, name and type (from version 18 also its equipment); every other column keeps its default, exactly as from the seed.
- The seed stores the categories in list order at positions 0, 1, 2, ... and the exercises edition by edition, so a new installation and an updated one with untouched starter data end with the same rows and ids (`SetsmithDatabaseMigration16To17Test`). A new edition's categories therefore go at the end of the list, as the migration puts them. Categories are listed alphabetically until the user switches to the manual order, which then starts from the alphabetical one, so these positions only show once the user orders by hand.
- A restore runs the registered migrations on the backup while it is checked (see `backup/RestoreStager.kt`), so a backup from before an edition gets the edition on restore, by the same rules; a backup from that version or later is installed as it is (`RestoreMigrationTest`).

**Equipment (EQP-01, schema version 18).** Every exercise of the list names the equipment it can be done with on its own line, next to its name and type: `exercise("Lat Pulldown", WEIGHT_AND_REPS, CABLE, MACHINE)`, and no kind for one the screens call "Other". The kinds are the domain's `Equipment`; an exercise has a set of them (`Exercise.equipment`), possibly empty. It is stored with the exercise itself, in the column `exercise.equipment`: the codes of `db/EquipmentCodes.kt` (`dumbbell`, `barbell`, `machine`, `cable`, `bodyweight`, `kettlebell`), joined by commas in that fixed order, empty for none. So every read of an exercise carries its equipment without another query, a backup carries it with the exercise table, and one set has exactly one stored text, which keeps the seed and the migration row for row the same. A new installation gets it from the seed. An installation from before version 18 got it once from `Migration17To18`, which holds a frozen copy of the whole list's equipment by name: an exercise whose name is exactly a library name (same letters and case) gets that exercise's equipment, and every other one (the user's own, or a renamed library exercise) gets a guess from its name by the migration's frozen copy of `EquipmentGuess` (`:core:domain`), the rule later code reuses. `SetsmithDatabaseMigration17To18Test` checks that both frozen copies agree with `StarterData` and the domain rule, and `StarterEquipmentListTest` that the list is the one of issue 194, kept in `core/data/src/test/resources/eqp-01-equipment-list.md`. A change to the equipment of an existing library exercise reaches installed apps only through a migration of its own.

To add an edition in a later version: raise the schema version (its exported schema JSON is the previous one with the new version number), add the exercises to `StarterData` in an `edition(<new version>, ...)` block, each with its equipment (new categories at the end of the list, with a palette colour no starter category has), write the migration with a frozen copy of the additions following the rules above, its equipment as stored codes included (the migration inserts the `equipment` column with the row; `Migration16To17` predates the column and left it to `Migration17To18`), update the shared test fixture `core/domain/src/testFixtures/.../fixture/StarterLibrary.kt` with the exercises and their equipment (which tests of other modules use; `SeedTest` fails until it equals the seed) and the counts in `SeedTest`, and add a migration test like `SetsmithDatabaseMigration16To17Test`. The names are the project's own wording of common exercise names.

### UI (`:app` and `:core:ui`)

```
app/
  navigation/               keys and the root navigation display
  feature/log/home/         HomeRoute, HomeScreen, HomeViewModel, HomeUiState
  feature/log/training/
  feature/log/copy/         the copy screen of "Copy workout"
  feature/log/share/        the review of "Share workout" (GAP-01): the tick list, then the share sheet
  feature/log/move/         the review of "Move workout" (GAP-02): the tick list, then the date; Home moves
  feature/exercises/
  feature/routines/
  feature/progress/
  feature/tools/
  feature/body/
  feature/data/
  feature/settings/
  feature/update/           the Home notice and the Settings section "Updates" (UPD-01)
```

- One activity, Jetpack Compose, Navigation 3.
- Each screen has four parts: a `Route` composable that obtains the ViewModel, a stateless `Screen` composable that takes state and lambdas, a `ViewModel`, and an immutable `UiState`.
- State flows down, events flow up as ViewModel function calls. The ViewModel exposes one `StateFlow<UiState>` built with `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)` and the screen collects it with `collectAsStateWithLifecycle`.
- The ViewModel does not send one-off events to the UI. A result such as "new record" becomes part of the state and is cleared by a ViewModel call once shown.
- ViewModels hold no `Context`, `Activity` or `Resources`, contain no business rules, and are not passed down to child composables.
- Formatting for the user (strings, locale, number formats) is UI work; the numbers being formatted come from domain.
- Feature packages do not import each other. A screen reaches another feature through a navigation key.
- `:core:ui` holds the theme and the shared components from the style guide. It has no ViewModels and no navigation.
- A feature that shows inside another feature's screen does so through a composable slot parameter, filled in by `navigation/`: the Home notice and the Settings section of `feature/update` are `updateNotice` of `HomeRoute` and `updatesSection` of `SettingsRoute`.
- **Previews live in the `debug` source set**, not in `main` (issue 91). R8 removes a `@Preview` function but not the lambdas and sample text it builds, so a preview in `main` leaves its sample strings in the release dex. A preview, and the sample data only previews use, goes in `<module>/src/debug/kotlin/` in the same package as what it previews, in a file named after that file with `Previews` added (`RoutineDialogs.kt` gets `RoutineDialogsPreviews.kt`); a file that holds nothing but previews moves as a whole. Android Studio shows them as before, because the debug variant is the one it renders. A preview reaches the composable it shows through `internal`, which a source set of the same module may use; a composable that is `private` only so that its preview cannot reach it becomes `internal`, never public. Sample data that tests use too is not preview code: it goes in the test fixtures of `:core:domain`. `scripts/check-release-preview-text.py` takes every string literal of the `src/debug/kotlin` folders and fails when one is in the dex of the release APK (run it after `./gradlew assembleRelease`). A lint or detekt rule that fails on `@Preview` in a `main` source set would enforce this; there is none yet.
- Android-bound mechanisms that are not storage (timer service, notifications, share sheet) live in `:app`. Where a use case needs one, domain declares a small interface and `:app` implements it.

## Three kinds of model

| Kind | Lives in | Example | Purpose |
|---|---|---|---|
| Entity | `:core:data` | `WorkoutSetEntity` | Shape of a database row |
| Domain model | `:core:domain` | `WorkoutSet` | What rules and calculations work on |
| UI state | `:app` | `TrainingUiState` | Exactly what one screen shows |

Mapping happens at the boundary: entity to domain model in the repository, domain model to UI state in the ViewModel.

## Where does this go?

| I am writing... | It goes in |
|---|---|
| A formula, a validation rule, a decision ("is this a record?") | `domain/calc` |
| An action that applies a rule and stores the result, or spans repositories | `domain/usecase` |
| A new question to ask the database | repository interface in domain, query in `data/db`, mapping in `data/repository` |
| A table or column | `data/db`, with a migration and a migration test |
| What a screen shows and how it reacts to taps | `ViewModel` and `UiState` in the feature package |
| Layout, text, colours | `Screen` composable, or `:core:ui` if shared |
| A background job, service or notification | `:app`, behind a domain interface if a use case triggers it |

## Dependency injection and concurrency

- Hilt with constructor injection everywhere. Use cases and calculations get `@Inject` constructors; repository bindings are in `core:data`'s Hilt modules.
- Coroutines and `Flow` between all layers. Dispatchers and the `Clock` are injected, never referenced directly.
- Short work that must outlast the screen that starts it runs in the injected `@ApplicationScope`, which lives as long as the process: a ViewModel's own scope is cancelled when its screen is left. Only a use case launches into it (`FinishPlannedDropsUseCase.afterLeaving`, EFF-04: the rest timer that planned drops held back starts when the training screen is left).
- WorkManager for deferred work (automatic backup); a foreground service for running timers.
- In a release build WorkManager logs only warnings and errors (`workManagerLogLevel` in `SetsmithApplication`, from the build's debuggable flag); a debug build keeps its normal logging.
- The `Application` does nothing when it is created: Android also creates it in the `:restart` process of the restore restart (DAT-01). It injects nothing; WorkManager is initialised on demand (its startup provider is removed in the manifest) and only in the main process, and the providers of the database and the DataStores refuse to run in `:restart`.

## Network

The app is offline except for the in-app update (UPD-01), which asks this repository's GitHub releases for a newer version. The rules:

- All network code is in `core/data/.../update/` and uses only `HttpURLConnection`; no other code opens a connection, and no HTTP library is added.
- HTTPS only: `android:usesCleartextTraffic="false"` and a network security configuration without cleartext. The release build checks its merged manifest and configuration (`verifyReleaseNetworkPolicy`, run by `assembleRelease`). The debug configuration allows cleartext to `localhost` only, for a test endpoint.
- The endpoint and its hosts are a build constant (`UpdateEndpoint`). Redirects are followed by hand and only to GitHub's hosts; each request has connect and read time-outs and a size limit enforced while reading.
- The release build has no way to change the endpoint (`src/release/.../BuildEndpoint.kt`, tested by `BuildEndpointReleaseTest`). A debug build checks nothing unless a test endpoint is set in the file `update_endpoint_override` of its private files.
- Nothing runs in the background: one check at a cold start (at most once every 24 hours, when the switch is on) and when the user taps "Check now". No WorkManager job, no notification.

## Testing

| Layer | How it is tested |
|---|---|
| Domain | Plain JUnit, no Android, no Robolectric. Calculations are tested against the fixture dataset. |
| Data | DAO and repository tests against an in-memory Room database; migration tests with the exported schemas. These use the framework SQLite driver; `BundledDriverForeignKeyTest` opens the database with the bundled driver the app ships (its host build) to prove seeding and foreign keys on it. |
| ViewModel | Unit tests with fake repositories, asserting on `uiState.value`. |
| Screens | One Compose test per screen for its main flow, on the JVM with Robolectric. |

Fakes are preferred to mocks. Fake repositories and the fixture dataset live in the test fixtures of `:core:domain` so every module can use them.

## Libraries

Kotlin, Jetpack Compose with Material 3, Navigation 3, Hilt, Room, DataStore, WorkManager, kotlinx.coroutines, kotlinx.serialization, `java.time`. Versions are pinned in `gradle/libs.versions.toml`; they were the latest stable releases when the project was scaffolded (FND-01, December 2026).

**Room: major version 3 (`androidx.room3`, 3.0.3).** Room 3 had stable releases (3.0.0 and later patch releases) by the time of FND-01, so the new major line is used rather than Room 2.8. It is configured with the `androidx.room3` Gradle plugin and KSP, and uses a SQLite driver (`androidx.sqlite:sqlite-bundled`) instead of the framework helper. Exported schemas go to `core/data/schemas`.

## Sources

- [Recommendations for Android architecture](https://developer.android.com/topic/architecture/recommendations)
- [Domain layer](https://developer.android.com/topic/architecture/domain-layer), [Data layer](https://developer.android.com/topic/architecture/data-layer), [UI layer](https://developer.android.com/topic/architecture/ui-layer)
- [Common modularization patterns](https://developer.android.com/topic/modularization/patterns)
- [Navigation 3](https://developer.android.com/guide/navigation/navigation-3)
- [Now in Android architecture learning journey](https://github.com/android/nowinandroid/blob/main/docs/ArchitectureLearningJourney.md)
