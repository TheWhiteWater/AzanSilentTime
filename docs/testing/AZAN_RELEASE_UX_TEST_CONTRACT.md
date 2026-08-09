# Azan release-critical utility UX test contract

**Status:** RED contract  
**Lifecycle:** `AZAN-RELEASE-UX-TDD-20260809-01`  
**WorkItem:** `WI-00076`

## Required behavior

1. Today resolves one primary automation window from app-owned data:
   - an actually open Azan runtime session is presented as `Active` only while its matching prayer window still contains `now`;
   - otherwise the earliest enabled future occurrence is selected across previous/current/next calculated days;
   - after the current day's Isha, tomorrow's enabled Fajr can be selected;
   - disabled prayers are never selected;
   - if all prayers are disabled, the surface truthfully says automation is paused.
2. The primary surface shows prayer name, start, silent end, and a bounded human-readable countdown for an upcoming window. An active surface says `Alarms only until …`.
3. Today continues to show the five current civil-day prayer rows. The current active or next current-day row is distinguished; completed rows no longer receive the same emphasis as the primary window.
4. Readiness is always visible:
   - when exact alarms and owned-DND access are available and no runtime issue exists, Today shows `Automation ready`;
   - missing exact-alarm and/or DND access exposes direct labelled actions on Today;
   - a runtime issue prevents a ready claim and remains visible.
5. Prayer times respect Android's system 12/24-hour preference. Formatting remains explicit to the configured IANA timezone and current locale.
6. Settings exposes an in-app `About & privacy` surface containing:
   - app version;
   - local/offline calculation statement;
   - no ads, analytics, account, or app Internet permission statement;
   - one-shot location disclosure;
   - package-owned alarms-only DND boundary;
   - calculated-guidance disclaimer;
   - GeoNames attribution.
7. Existing 320dp scrolling, prayer-specific switch semantics, three-destination navigation, debug-only transition diagnostic, and release behavior remain unchanged.

## State contract

`AzanTodayUiState` may add adjacent calculated days and open app-owned runtime rule IDs. Runtime session evidence must come from the existing durable ModeKit snapshot after recovery; the UI must not infer that DND is active solely from wall-clock position.

## Non-goals

- No Quran, Qibla, tracker, Hijri calendar, Adhan playback, Jumuah, Ramadan, or mosque discovery.
- No background location, geofencing, online geocoder, network prayer API, notifications, or widget.
- No global pause schema, per-prayer durations, transition injection in release, or ModeKit behavior change.
- No ad SDK, billing SDK, subscription, or purchase gating in this TDD wave.
- No public privacy-policy URL claim until a controlled publication URL exists.

## Verification

- New focused RED tests fail for missing resolver/state/UI behavior before production changes.
- Frozen-test manifest records the accepted test hash before GREEN.
- Canonical debug/release tests, APK builds, lint, standalone boundary, and independent audit remain required.
