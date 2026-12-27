# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [0.5.1] - 2026-12-27

Installs over 0.5.0 and keeps your activities. Activities you already have are not changed: those with no end date
still repeat until you give them one.

### Changed

- An activity now appears only on the dates you give it. The editor asks for the dates first, with "From" and
  "Until" always visible, and a new activity is set to a single day. It only repeats (daily, on some weekdays or
  every few days) within its dates, and keeps going forever only if you turn on "Keep repeating with no end date".
  Its reminders follow the same days.
- The activity list shows when an activity ends ("Every day until Dec 31") or its single date.

## [0.5.0] - 2026-12-08

Installs over 0.4.0 and keeps your activities. If you have 0.3.0 or later, the app offers this update itself.

### Added

- Projects, in a new tab. A project has a name, a color and a start and end date, and breaks into tasks: one-off
  blocks with a date, a time and optional reminders. Check tasks off in the project to fill its progress bar.
- A project shows as a bar across its days in the day, week and month views. Tap it to open the project.
- A Stats tab: how much you got done in the last 30 days, a chart of each of the last eight weeks, and each
  activity's current and best streak. Skipping a block on purpose never breaks a streak.
- A home-screen widget with the blocks still ahead of you today, in their colors. Tap it to open Cadence.
- Back up everything to a JSON file you choose, and restore it from Settings. A file that isn't a valid backup
  changes nothing.

## [0.4.0] - 2026-12-08

Installs over 0.3.0 and keeps your activities. If you have 0.3.0, the app offers this update itself.

### Added

- A month view: the whole month in a grid, with each day's activities as colored labels. Tap a day to open it.
- In the week view, tap a day's header to open that day.

### Changed

- The week is now a 24-hour timeline in seven columns, like the day view, instead of a list. Blocks that overlap are
  stacked with an indent so each title stays readable.

## [0.3.0] - 2026-12-08

Installs over 0.2.0 and keeps your activities. Install this one by hand; later versions update from inside the app.

### Added

- Cadence finds and installs its own updates. Once a day, when you open it, it asks GitHub for a new version and
  offers it in a banner. The update is downloaded, checked, and installed after you confirm. This is the last version
  you need to install by hand.
- A Settings screen, opened from the Activities tab: turn the daily check off, see the installed version, or check
  now.

### Changed

- The app now uses the network, only for update checks and downloads. The [privacy policy](https://github.com/Exedrak/cadence-android/blob/main/PRIVACY.md) explains
  what is sent (nothing about you or your activities).

## [0.2.0] - 2026-12-08

Installs over 0.1.1 and keeps your activities and their history.

### Added

- Each activity has a color, picked in the editor; new activities start with the least used one.
- The day view is a 24-hour timeline: blocks sit at their time in their color, overlapping blocks share the width,
  and a line marks the current time. It opens scrolled to now or to the first block.

### Changed

- Database schema v3 (adds the activity color; existing activities become teal).

## [0.1.1] - 2026-12-08

First signed build, which can be installed directly from GitHub Releases.

### Changed

- The release APK and App Bundle are now signed in CI with the upload key from repository secrets.

### Fixed

- Release notes no longer end with the changelog's link definitions.

## [0.1.0] - 2026-12-08

First release: a complete offline MVP.

### Added

- Recurring activities that repeat daily, on chosen weekdays, or every *N* days, with an optional end date.
- Time blocks: a start time and a duration. The wall-clock time is kept across daylight-saving changes.
- Day and week agenda. Overlapping blocks are flagged, and each occurrence can be marked done, skipped or pending.
- Reminders up to 24 hours before a block starts:
  - exact when allowed, and a few minutes late at worst otherwise;
  - restored after a reboot, an app update, or a clock or time-zone change;
  - reminders missed while the phone was off are shown if their block has not ended;
  - Done and Skip actions directly from the notification.
- A banner in the agenda that explains what limits reminders (notifications off, inexact alarms, battery
  optimization) and links to the matching setting.
- English and Spanish, with per-app language selection on Android 13+.
- Material 3 with dynamic color, and a full teal palette for light and dark themes.

[Unreleased]: https://github.com/Exedrak/cadence-android/compare/v0.5.1...HEAD
[0.5.1]: https://github.com/Exedrak/cadence-android/compare/v0.5.0...v0.5.1
[0.5.0]: https://github.com/Exedrak/cadence-android/compare/v0.4.0...v0.5.0
[0.4.0]: https://github.com/Exedrak/cadence-android/compare/v0.3.0...v0.4.0
[0.3.0]: https://github.com/Exedrak/cadence-android/compare/v0.2.0...v0.3.0
[0.2.0]: https://github.com/Exedrak/cadence-android/compare/v0.1.1...v0.2.0
[0.1.1]: https://github.com/Exedrak/cadence-android/compare/v0.1.0...v0.1.1
[0.1.0]: https://github.com/Exedrak/cadence-android/releases/tag/v0.1.0
