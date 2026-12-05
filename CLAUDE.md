# Setsmith

Native Android workout tracker: Kotlin, Jetpack Compose, Room, Hilt. Offline, except for the in-app update check against this repository's GitHub releases (UPD-01; see "Network" in `docs/architecture.md`).

Read before changing code:

- `docs/architecture.md`: modules, layers and where each kind of logic belongs. Follow it; if an issue seems to need an exception, say so in the pull request instead of bending the rule quietly.
- `docs/definition-of-done.md`: what every issue must meet on top of its own acceptance criteria.
- `docs/requirements.md`: all requirements; each is a GitHub issue with the same ID in its title.

Rules that are easy to break:

- `:core:domain` is pure Kotlin. No `android.*`, Room or Compose imports there.
- Everything in `:core:data` is `internal` except its Hilt modules.
- Business rules and formulas live in `:core:domain`, never in ViewModels, composables or repositories.
- Feature packages in `:app` do not import each other.
- A schema change needs a Room migration and a migration test.

Build and test commands are in `README.md`.
