# Privacy policy

_Last updated: December 8, 2026_

Cadence is an offline app for planning recurring activities and time blocks. This policy explains what happens to
your data. In short: **it stays on your device.** The only thing the app does online is look for new versions of
itself, and you can turn that off.

## Data the app collects

None. Cadence has no account, no analytics, no advertising and no third-party SDKs. Your activities never leave the
device.

## Update checks

Cadence is distributed through [GitHub Releases](https://github.com/Exedrak/cadence-android/releases). To offer new
versions, the app connects to GitHub:

- **When:** at most once a day, when you open the app, and whenever you tap "Check now" in Settings. You can turn the
  automatic check off in **Settings → Updates**.
- **What is sent:** an ordinary HTTPS request for the latest release of this public repository. It contains no
  account, token, identifier or information about you or your activities.
- **What GitHub sees:** like any website, GitHub receives your IP address and a generic `Cadence-Android` user agent.
  GitHub's handling of that is described in the
  [GitHub privacy statement](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement).
- **Installing:** if you choose to update, the app downloads the new version from GitHub, checks it is a genuine
  Cadence release signed with the same key, and hands it to Android, which asks you to confirm.

## Data stored on your device

- The activities you create: their titles, schedules, time blocks and reminders.
- Whether each occurrence was marked as done or skipped.
- Small technical settings, such as when reminders were last checked, whether you dismissed a tip, and the last
  version found by an update check.

This data is stored in the app's private storage. Other apps cannot read it. Uninstalling Cadence deletes it.

## Backups and device transfer

If you turned on Android backup, your activities can be included in **your own** encrypted Google backup and in
device-to-device transfers. The developer has no access to it. Device-specific reminder state is excluded. You can
turn backups off in your device settings at any time.

## Permissions

| Permission | Why |
|---|---|
| Notifications | To show reminders before and when a time block starts. |
| Alarms & reminders (exact alarms) | To deliver reminders at the exact minute. Optional: without it, reminders may arrive a few minutes late. |
| Run at startup | To restore reminders after the device restarts. |
| Network access | Only to look for and download new versions of Cadence from GitHub. |
| Install apps | To install a downloaded update. Android asks you to allow it once, and to confirm every update. |

## Children

Cadence is not directed at children and collects no data from anyone.

## Changes

Any change to this policy will be published in this file, with a new date. The history is public in the
[repository](https://github.com/Exedrak/cadence-android/commits/main/PRIVACY.md).

## Contact

Questions about privacy: open an issue at <https://github.com/Exedrak/cadence-android/issues>.
