# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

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

[Unreleased]: https://github.com/Exedrak/cadence-android/compare/v0.2.0...HEAD
[0.2.0]: https://github.com/Exedrak/cadence-android/compare/v0.1.1...v0.2.0
[0.1.1]: https://github.com/Exedrak/cadence-android/compare/v0.1.0...v0.1.1
[0.1.0]: https://github.com/Exedrak/cadence-android/releases/tag/v0.1.0
