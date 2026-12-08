# Google Play readiness

Notes for publishing Cadence on Google Play. Nothing here is automated; it is a checklist for the Play Console.

## Build

- Upload the **App Bundle** (`app-release.aab`) produced by the [release workflow](../.github/workflows/release.yml)
  for a `v*` tag, signed with the upload key from repository secrets (see *Releasing* in the README).
- Use Play App Signing. The key in the repository secrets is only the **upload** key.
- Upload `mapping.txt` from the same release, so crash reports are deobfuscated.
- Target API level: 37 (above the current Play requirement). Minimum: API 26.

## Store listing (draft)

- **App name:** Cadence: time blocks & routines
- **Short description (≤ 80):** Plan recurring routines in time blocks and get reminders you can rely on.
- **Full description:** Cadence turns your routines into a calm, predictable schedule. Create activities that
  repeat daily, on chosen weekdays, or every few days. Give each one a time block and a reminder. See your day or
  week at a glance, spot overlaps, and mark each block as done or skipped. Everything stays on your phone: no
  account, no ads, no tracking.
- **Category:** Productivity. **Contact:** the GitHub issues page.
- **Screenshots:** [`docs/screenshots`](screenshots). Refresh them with `.\gradlew.bat :app:recordRoborazziDebug`.

## Data safety form

| Question | Answer |
|---|---|
| Does the app collect or share any user data? | **No** |
| Is all data encrypted in transit? | Yes. The only network use is the update check and download, over HTTPS |
| Can users request that data be deleted? | Yes: all data is local, and uninstalling or clearing app storage deletes it |

**Privacy policy URL:** `https://github.com/Exedrak/cadence-android/blob/main/PRIVACY.md`

## Sensitive permissions

- `SCHEDULE_EXACT_ALARM` is allowed for apps whose core function needs precise alarms, such as calendar reminders.
  The app works without it and falls back to inexact alarms. It does **not** declare `USE_EXACT_ALARM` or
  `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, which Play restricts.
- No foreground service types and no background location.
- **Before a Play release, remove the self-updater.** Play doesn't allow apps to update themselves outside Play, and
  restricts `REQUEST_INSTALL_PACKAGES`. A Play build would need a flavor without `:core:update`, and would use the
  Play In-App Updates API instead.

## Content rating and audience

- Content rating questionnaire: a utility app with no user-generated content, no sharing and no ads.
- Target audience: 18+ is the simplest choice; the app has no content that is unsuitable for younger users.
