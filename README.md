# Setsmith

A simple, offline workout tracker for Android, written in Kotlin with Jetpack Compose and Room.

The goal is a log that stays out of the way: pick an exercise, enter weight and reps, save. On top of that it adds what is missing elsewhere: set types such as drop sets, and a real set schedule with planned sets, progression and a weekly plan.

## Status

Planning. There is no app code yet.

- [docs/requirements.md](docs/requirements.md): every requirement with its acceptance criteria. Each one is a GitHub issue.
- [docs/architecture.md](docs/architecture.md): modules, layers and where each kind of logic belongs.
- [docs/definition-of-done.md](docs/definition-of-done.md): the rules every issue has to meet on top of its own criteria.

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
