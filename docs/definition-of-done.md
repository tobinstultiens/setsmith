# Definition of Done

An issue is done when its own acceptance criteria are met **and** all of the following hold.

## Behaviour

- Every acceptance criterion in the issue is met and shown in the pull request, by a test or a screenshot.
- The feature works offline, in light and dark theme, and in kg and lb.
- State survives rotation and the app being killed and reopened.
- All user-visible text is in string resources.

## Tests

- Domain and database logic is covered by unit tests.
- Each new screen has one Compose UI test for its main flow, run on the JVM with Robolectric.
- Calculations are tested against the fixture dataset once it exists (PRG-02).

## Data

- A schema change ships with the exported Room schema and a migration test from the previous version.
- New data is included in backup and restore once DAT-01 exists.

## Process

- The change follows [architecture.md](architecture.md): rules and formulas in `core:domain`, storage in `core:data`, screen state in ViewModels.
- Build, unit tests, Android lint, ktlint and detekt pass in GitHub Actions.
- The change is merged through a pull request that closes the issue.
- Nothing listed under "Out of scope" was built; anything discovered along the way is raised as a new issue.
- Docs that the issue touches (`docs/style-guide.md`, `docs/calculations.md`, `README.md`) are up to date.

## Drafts

Issues labelled `needs-refinement` are not ready to build. Their open questions are answered and their acceptance criteria confirmed first, then the label is removed.
