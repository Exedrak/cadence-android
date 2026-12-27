# Cadence

[![CI](https://github.com/Exedrak/cadence-android/actions/workflows/ci.yml/badge.svg)](https://github.com/Exedrak/cadence-android/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-teal.svg)](LICENSE)
![Min SDK](https://img.shields.io/badge/minSdk-26-blue)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)

**Cadence** is an offline-first Android app that helps you plan your time with recurring activities and
*timeboxes*: fixed blocks of time with a start and a duration. It reminds you with reliable local alerts when a block
is about to start.

It works without an account, a backend or a network connection. Your data stays on your device.

> **Status:** **v0.5.1**. You can plan recurring activities in colors, follow your day or week on a 24-hour timeline, see the whole month at a glance, break bigger work into projects with dated tasks and progress, keep streaks and see stats, glance at today from a home-screen widget, back everything up to a file, get reminders that survive reboots, clock changes and denied exact alarms, and update the app from inside it. See the [changelog](CHANGELOG.md) and the [roadmap](#roadmap).

---

## Table of contents

- [Product vision](#product-vision)
- [Screenshots](#screenshots)
- [Architecture](#architecture)
- [Tech stack](#tech-stack)
- [Key technical decisions](#key-technical-decisions)
- [Permissions & privacy](#permissions--privacy)
- [Getting started](#getting-started)
- [Quality & CI](#quality--ci)
- [Releasing](#releasing)
- [Roadmap](#roadmap)
- [License](#license)

## Product vision

| Principle | What it means for the product |
|---|---|
| **Recurring by default** | An activity happens daily, on chosen weekdays, or every *N* days. You never re-enter it. |
| **Projects for bigger work** | A project spans several days and breaks into one-off tasks with a date and time. It shows as a bar across its days, and its tasks fill in a progress bar. |
| **Progress you can see** | Streaks and a weekly chart show how consistent you have been, without punishing the days you planned off. |
| **Timeboxes, not to-do lists** | Each activity owns a concrete time block, so your day is a schedule rather than a backlog. |
| **Alerts you can trust** | Notifications fire on time, survive reboots, time-zone and clock changes, and degrade gracefully when the system restricts exact alarms. |
| **Calm, minimal UI** | Material 3 and a few taps to create or adjust anything. No features the MVP does not need. |
| **Private by design** | 100 % local storage. No accounts, analytics or third-party SDKs. The only network use is an optional daily check for new versions on GitHub. |

## Screenshots

| Day timeline | Day timeline (dark) | Week timeline (dark) | Month |
|---|---|---|---|
| <img src="docs/screenshots/agenda_day.png" width="200" alt="Day timeline with colored blocks side by side, a project bar and a line at the current time"> | <img src="docs/screenshots/agenda_day_dark.png" width="200" alt="Day timeline in the dark theme"> | <img src="docs/screenshots/agenda_week.png" width="200" alt="Week timeline in seven columns in the dark theme, with a project bar across the days and overlapping blocks stacked"> | <img src="docs/screenshots/agenda_month.png" width="200" alt="Month grid with project bars and each day's activities as colored labels"> |

| Projects | Project (dark) | Stats | Activity editor | Activities (dark) | Settings |
|---|---|---|---|---|---|
| <img src="docs/screenshots/projects.png" width="200" alt="Two projects with their dates and progress bars"> | <img src="docs/screenshots/project_detail.png" width="200" alt="A project's tasks with check boxes, dates and times, in the dark theme"> | <img src="docs/screenshots/stats.png" width="200" alt="Stats: 86 % done over the last 30 days, a weekly bar chart and each activity's streak"> | <img src="docs/screenshots/editor.png" width="200" alt="Editing an activity: color picker, its dates from and until, weekdays and the time block"> | <img src="docs/screenshots/activities.png" width="200" alt="List of activities in the dark theme"> | <img src="docs/screenshots/settings.png" width="200" alt="Settings with the update check, an available version and backup to a file"> |

The screenshots are rendered on the JVM with [Roborazzi](https://github.com/takahirom/roborazzi), from the same
composables the app uses. Refresh them with `.\gradlew.bat :app:recordRoborazziDebug`.

## Architecture

Cadence follows **Clean Architecture** with an **MVVM / unidirectional data flow** presentation layer. Modules separate
responsibilities, and the business rules live in a pure-Kotlin module so they can be tested in milliseconds on the JVM.

```mermaid
flowchart TD
    app[":app<br/>Compose UI · ViewModels · Navigation · Hilt graph"]
    ds[":core:designsystem<br/>Material 3 theme & components"]
    domain[":core:domain<br/>Models · recurrence engine · agenda · alerts<br/>(pure Kotlin)"]
    data[":core:data<br/>Room · repositories"]
    sched[":core:scheduling<br/>AlarmManager · notifications · receivers"]

    app --> ds
    app --> domain
    app --> data
    app --> sched
    data --> domain
    sched --> domain
```

| Module | Responsibility | Status |
|---|---|---|
| `:app` | Entry point, agenda (day, week and month), projects, stats, home-screen widget, backup, activity list and editor screens, reminder status banner, ViewModels, type-safe navigation, dependency graph | ✅ M5 |
| `:core:designsystem` | Theme (dynamic color + brand fallback), typography, shared components | ✅ M0 |
| `:core:domain` | Activity, project and recurrence models, project progress, agenda and conflict calculation, occurrence status, alert calculation and reconciliation | ✅ M5 |
| `:core:data` | Room database with exported schemas and tested migrations, repository implementations, Hilt bindings | ✅ M4 |
| `:core:scheduling` | Exact or inexact alarm scheduling, reminder notifications, boot and time-change receivers, periodic safety check | ✅ M5 |

**Dependency rule:** `domain` depends on nothing Android. `data` and `scheduling` implement interfaces declared in
`domain`. The UI only talks to use cases and repositories through those interfaces.

## Tech stack

| Concern | Choice |
|---|---|
| Language | Kotlin 2.4 |
| UI | Jetpack Compose, Material 3, dynamic color |
| Architecture | Clean Architecture, MVVM, unidirectional data flow with `StateFlow` |
| Dependency injection | Hilt (KSP) |
| Persistence | Room (KSP); SharedPreferences for small device-local state |
| Concurrency | Kotlin Coroutines and Flow |
| Date & time | `java.time` (native on API 26+) |
| Scheduling | `AlarmManager` for punctual alerts, WorkManager for periodic reconciliation |
| Build | Gradle (Kotlin DSL), version catalog, AGP 9 with built-in Kotlin |
| Static analysis | ktlint (with Compose rules), Android Lint |
| Testing | JUnit, Truth, Turbine, Robolectric, Compose UI tests, hand-written fakes |
| CI | GitHub Actions, Dependabot |

## Key technical decisions

1. **Occurrences are computed, not stored.** The database holds the *rule* (daily, weekdays or every *N* days), the
   timebox (start time and duration), reminder offsets, and a small table of exceptions (skipped or completed
   occurrences). Concrete occurrences are derived on demand. This keeps storage tiny, makes edits to a rule apply
   instantly everywhere, and turns the hardest logic into pure, deterministic functions.
2. **One wake-up, one reconciliation function.** Only a single alarm is pending: the earliest alert across all
   activities. `ReconcileAlerts` is the only entry point, and every trigger calls it:
   - the alarm itself;
   - boot, app update, clock and time-zone changes;
   - the user granting exact alarms;
   - app start, which also heals a force stop that cleared the alarm;
   - any edit to an activity;
   - a periodic WorkManager safety check.

   Each run shows the reminders due since a stored cursor, then schedules the next wake-up. Alerts missed during a
   reboot or delayed by an inexact alarm are therefore caught up. Reminders for occurrences that are done, skipped
   or already over stay silent. Because each run recomputes everything from the database, a lost or stale trigger is
   corrected by the next one, and the app never holds hundreds of pending alarms.
3. **Wall-clock semantics.** Timeboxes are stored as local times and resolved in the device's current `ZoneId`, so
   "07:00 workout" stays at 07:00 across daylight-saving changes and travel. The DST edge cases (skipped and repeated
   hours) are covered by unit tests.
4. **Play-policy friendly alarms.** The app uses `SCHEDULE_EXACT_ALARM`, which the user can grant or revoke, and falls
   back to inexact alarms when it is denied. It does not use the restricted `USE_EXACT_ALARM` or
   `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` permissions. Alarms are allowed in Doze. When something limits reminders,
   the agenda shows one banner with the most severe issue (notifications off, inexact alarms, or a dismissible battery
   tip), and the banner links to the matching system screen.
5. **A storage format independent of the code.** Dates are stored as epoch days, times as seconds of day and durations
   as seconds (compact, sortable, lossless). The recurrence type uses stable string codes instead of enum names, so
   renaming code never corrupts saved data. A row that breaks a domain invariant surfaces as an explicit
   `CorruptDataException` instead of a crash deep in the UI. Schemas are exported to
   [`core/data/schemas`](core/data/schemas) and committed, so every database change shows up in code review.
6. **Unidirectional UI state.** Each screen observes one immutable `UiState` and sends typed events to its
   ViewModel. Composables are stateless, so the same function is used for the app, the previews and the Compose UI
   tests, which run on the JVM through Robolectric. The editor works on an `ActivityForm` that may be invalid while
   the user types and only becomes a domain `ActivityDraft` after validation.
7. **Occurrence status is an exception, not a copy.** Marking one occurrence as done or skipped stores a single row
   keyed by activity and date (schema v2). *Pending* is the absence of a row, so the table stays small and deleting an
   activity cascades. Skipped occurrences do not count as overlaps. The v1→v2 auto-migration is covered by a
   `MigrationTestHelper` test against the committed schemas, like every later migration.
8. **The timeline layout is a pure function.** `layoutDay` clips each block to the day in wall-clock minutes and
   assigns columns: overlapping blocks form a group that shares one column count, and each block takes the leftmost
   free column. The day view puts a group's blocks side by side; a week column is too narrow for that, so there each
   overlapping block is indented and drawn over the one before it, keeping its title readable. It is unit-tested
   apart from Compose, which only turns minutes into dp. Activity colors are stored as stable codes (schema v3, auto-migrated with `teal` as the default) and mapped to light and dark tones whose text
   contrast is checked by a test to be at least 7:1.
9. **Self-updates from GitHub Releases, verified before install.** Without Google Play, the app updates itself:
   `CheckForUpdate` asks the GitHub API for the latest release at most once a day (and only while the user allows
   it), and remembers the result so the offer survives offline. The APK is downloaded over HTTPS into the cache and
   checked against the size and SHA-256 GitHub publishes. Before the system sees it, it must be this package, a
   higher version code, and signed with the installed app's key. It is installed through a `PackageInstaller`
   session, and Android asks the user to confirm. Debug builds (different package and key) never update
   themselves.
10. **A project task is an activity that happens once.** Rather than a second kind of calendar item, a task is an
   `Activity` with the `Once` rule and a `projectId` (schema v4, with a cascading foreign key). The agenda,
   conflicts, reminders and done/skipped statuses all work for tasks unchanged. A task always takes its project's
   color, applied when the agenda is built, so recoloring a project needs no update of its tasks. Skipped tasks
   leave the progress count, so dropping a step never makes a project look stuck.
11. **Streaks forgive what was planned away.** A streak counts consecutive *done* occurrences of an activity's own
   schedule, so a weekly activity is not punished for the days it does not happen. A skipped occurrence neither
   breaks nor extends it, and today's still-pending block breaks nothing. Completion counts only what was due:
   skipped occurrences and today's pending ones are left out. Stats are computed from the status table on the fly,
   like the agenda, and project tasks are left to their project's progress.
12. **The widget is redrawn on change, not on a timer.** The home-screen widget (Jetpack Glance) shows today's
   running and upcoming pending blocks, computed by the same `ObserveAgenda` as the app. It is redrawn whenever an
   activity, project or status changes, and every 30 minutes (the system minimum) so ended blocks drop off, with no
   alarm or background service of its own.
13. **Backups are plain, versioned JSON that the user places.** Export writes every activity, project and status to
   a file chosen through the system picker (Storage Access Framework), so the app needs no storage permission and
   nothing leaves the phone unless the user moves the file. The format is independent of the Room schema, with ISO
   dates and the same stable codes. Restoring validates the whole file through the domain models first, then
   replaces everything in one transaction, so a damaged or newer-format file changes nothing.
14. **Plain module build scripts for now.** With only a few modules, explicit `build.gradle.kts` files are clearer than
   convention plugins. Shared logic will move to `build-logic/` once duplication appears.
15. **ktlint + Android Lint instead of detekt (for now).** detekt's stable line (1.23.x) does not support Kotlin 2.4 yet. It will
   be added once detekt 2.0 is stable rather than pinning an alpha.

## Permissions & privacy

| Permission | Why | When it is requested |
|---|---|---|
| `POST_NOTIFICATIONS` (API 33+) | Show timebox reminders | In context, when you add a reminder to an activity. If denied, the agenda explains how to turn it back on |
| `SCHEDULE_EXACT_ALARM` (API 31+) | Fire reminders at the exact minute | Explained in the agenda, then granted in system settings. Reminders fall back to inexact alarms while it is denied |
| `RECEIVE_BOOT_COMPLETED` | Restore reminders after a reboot | Install-time, no prompt |
| `INTERNET` | Look for and download new versions on GitHub, nothing else | Install-time, no prompt. The daily check can be turned off in Settings |
| `REQUEST_INSTALL_PACKAGES` | Install a downloaded update | The first update leads to "Install unknown apps" in system settings; Android asks to confirm every install |

There are no analytics and no third-party SDKs; activities never leave the device. Data is included only in the user's own Android
backup and device-to-device transfer (see [`data_extraction_rules.xml`](app/src/main/res/xml/data_extraction_rules.xml)).
Read the full [privacy policy](PRIVACY.md). The Play Console answers (data safety, permissions, listing) are in
[`docs/play-store.md`](docs/play-store.md).

## Getting started

### Prerequisites

- [Android Studio](https://developer.android.com/studio) (latest stable). It bundles the JDK (25) used to run Gradle.
- Android SDK Platform 37 with minor version 2 (Android Studio's SDK Manager installs it when Gradle syncs).
- A device running Android 8.0 (API 26) or newer, or an Android Emulator.

### Build & run from Android Studio

1. Clone the repository and open the project folder in Android Studio.
2. Let Gradle sync, choose a device and press **Run ▶**.

### Build & run from the command line (Windows / PowerShell)

```powershell
git clone https://github.com/Exedrak/cadence-android.git
cd cadence-android
.\gradlew.bat :app:assembleDebug
```

Install on a connected device or a running emulator:

```powershell
.\gradlew.bat :app:installDebug
adb shell am start -n dev.exedrak.cadence.debug/dev.exedrak.cadence.MainActivity
```

On macOS or Linux, use `./gradlew` instead of `.\gradlew.bat`.

### Testing on a physical device (USB debugging)

1. On the phone, open **Settings › About phone** and tap **Build number** seven times to unlock *Developer options*.
2. In **Developer options**, enable **USB debugging**.
3. Connect the phone, accept the RSA fingerprint prompt, then check that `adb devices` lists it.

> On machines with 8 GB of RAM or less, a physical device is noticeably faster than the emulator.

### Checking reminders on a device

Create an activity that starts in a few minutes with an *At start* reminder, then use these commands:

```powershell
# The pending wake-up (one alarm for the whole app)
adb shell dumpsys alarm | Select-String -Context 0,3 "dev.exedrak.cadence"
# Deny exact alarms: reminders keep working, a few minutes late at worst, and the agenda explains why
adb shell appops set dev.exedrak.cadence.debug SCHEDULE_EXACT_ALARM deny
# Simulate Doze: the alarm still fires
adb shell dumpsys deviceidle force-idle
adb shell dumpsys deviceidle unforce
```

Rebooting the phone, or changing its time or time zone, re-registers the alarm. A reminder that came due while the
phone was off is shown on boot, provided its block has not ended yet.

### Using the Android Emulator on Windows

The x86_64 emulator needs hardware acceleration. If `emulator -accel-check` reports that no hypervisor is installed:

1. Make sure virtualization (Intel VT-x / AMD-V) is enabled in the BIOS/UEFI.
2. Either turn on **Windows Hypervisor Platform** (*Turn Windows features on or off*), or install the
   **Android Emulator hypervisor driver** from Android Studio's *SDK Manager › SDK Tools*. Both need administrator
   rights and a restart.

## Quality & CI

Every push to `main` and every pull request runs the [CI workflow](.github/workflows/ci.yml):

```powershell
.\gradlew.bat ktlintCheck          # code style (ktlint + Compose rules)
.\gradlew.bat :app:lintDebug       # Android Lint
.\gradlew.bat testDebugUnitTest :core:domain:test   # JVM unit tests
.\gradlew.bat :app:assembleDebug   # build
.\gradlew.bat :app:assembleRelease # R8-minified release (unsigned without signing variables)
```

To auto-format the code locally, run `.\gradlew.bat ktlintFormat`.

Accessibility is checked by tests and screenshots:
- Every icon button has a label, and checkboxes name the activity they complete.
- Each timeline block is announced as one phrase (title, time range, status) and offers "Mark as done" as an
  accessibility action; color swatches are radio buttons named after their color.
- Block text keeps at least 7:1 contrast on every activity color, in both themes.
- Day and section titles are headings. In the week, each day header opens that day; in the month, each day is one
  button announced with its date and its activities.
- The agenda is rendered at 2x font size (see [`agenda_day_large_font.png`](docs/screenshots/agenda_day_large_font.png)).

## Releasing

Release builds are signed only from environment variables, so no key ever enters the repository:

| Variable | Value |
|---|---|
| `CADENCE_KEYSTORE_PATH` | Path to the upload keystore (`.jks`) |
| `CADENCE_KEYSTORE_PASSWORD` | Keystore password |
| `CADENCE_KEY_ALIAS` | Key alias |
| `CADENCE_KEY_PASSWORD` | Key password |

Without them, `assembleRelease` and `bundleRelease` produce unsigned artifacts (R8 still runs).

To publish a version:
1. Move the `Unreleased` notes in [`CHANGELOG.md`](CHANGELOG.md) under the new version, and bump `versionCode` and
   `versionName` in `app/build.gradle.kts`.
2. Push a tag such as `v0.1.0`. The [release workflow](.github/workflows/release.yml) builds the APK, the App Bundle
   and the R8 mapping, then attaches them to a GitHub release, using the changelog entry as notes.
3. To sign in CI, add the repository secrets `CADENCE_KEYSTORE_BASE64` (the keystore, base64-encoded),
   `CADENCE_KEYSTORE_PASSWORD`, `CADENCE_KEY_ALIAS` and `CADENCE_KEY_PASSWORD`. To create an upload key:

   ```powershell
   keytool -genkeypair -v -keystore cadence-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
   ```

Commits follow [Conventional Commits](https://www.conventionalcommits.org/) (`feat:`, `fix:`, `test:`, `docs:`,
`build:`, `ci:`, `chore:` …).

## Roadmap

| Milestone | Scope | Status |
|---|---|---|
| **M0 — Scaffolding** | Gradle and version catalog, modules, Hilt, theme, ktlint, Android Lint, CI, docs | ✅ Done |
| **M1 — Domain** | Recurrence engine (daily, weekdays, every *N* days), timebox and occurrence calculation, TDD with DST edge cases | ✅ Done |
| **M2 — Persistence** | Room schema, exported migrations, repositories and their tests | ✅ Done |
| **M3 — Activity editor** | Create and edit an activity in a few taps (rule, time, duration, reminders) | ✅ Done |
| **M4 — Agenda** | Day and week views, activity detail, skip or complete an occurrence | ✅ Done |
| **M5 — Reliable alerts** | Permission flow, exact or inexact scheduler, notification channels, boot and time-change receivers | ✅ Done |
| **M6 — Polish & Play readiness** | Accessibility, dark theme review, screenshots, R8, signing via environment, privacy policy → **v0.1.0** | ✅ Done |
| **M7 — Colors & day timeline** | A color per activity, 24-hour day timeline with side-by-side overlaps and a now-line → **v0.2.0** | ✅ Done |
| **In-app updates** | Check GitHub Releases once a day, download, verify and install from inside the app; settings screen → **v0.3.0** | ✅ Done |
| **M8 — Week & month** | Week timeline in seven columns, month grid that opens a day → **v0.4.0** | ✅ Done |
| **M9 — Projects** | Projects with dated subtasks, an all-day bar across their dates, progress | ✅ Done |
| **M10 — Streaks & stats** | Current and best streak per activity, completion rate over recent weeks | ✅ Done |
| **M11 — Widget** | Home-screen widget with today's next blocks | ✅ Done |
| **M12 — Export & import** | Back up everything to a local JSON file and restore it → **v0.5.0** | ✅ Done |

## License

Released under the [MIT License](LICENSE).
