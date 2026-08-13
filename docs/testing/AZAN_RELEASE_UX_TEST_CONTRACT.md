# Azan release-critical utility UX test contract

**Status:** RED contract  
**Lifecycle:** `AZAN-RELEASE-UX-TDD-20260809-01`  
**WorkItem:** `WI-00076`

## Required behavior

1. Today resolves one primary prayer window from app-owned data:
   - an actually open Azan runtime session is presented as `Active` only while its matching prayer window still contains `now`;
   - otherwise the earliest future occurrence is selected across previous/current/next calculated days;
   - after the current day's Isha, tomorrow's Fajr is selected;
   - pausing automation never removes the next calculated prayer from the surface.
2. The primary surface shows prayer name, start, silent end, and a bounded human-readable countdown for an upcoming window. An active surface says `Alarms only until …`.
3. Today shows a forward-only prayer list after the primary card. Elapsed prayers are absent; the list can cross into the next day and never exposes per-prayer switches.
4. Readiness is always visible:
   - when exact alarms and owned-DND access are available and no runtime issue exists, Today distinguishes `Automation running` from `Automation paused`;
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
7. Today exposes one labelled master pause/resume control and, by default after setup, a travel/recalculate-location reminder. Settings durably hides only this optional reminder. Before any location/configuration is saved, a non-dismissible onboarding continues to require location plus common silent duration. Existing 320dp scrolling, three-destination navigation, debug-only transition diagnostic, and release behavior remain unchanged.

## State contract

`AzanTodayUiState` may add adjacent calculated days and open app-owned runtime rule IDs. Runtime session evidence must come from the existing durable ModeKit snapshot after recovery; the UI must not infer that DND is active solely from wall-clock position.

## Non-goals

- No Quran, Qibla, tracker, Hijri calendar, Adhan playback, Jumuah, Ramadan, or mosque discovery.
- No background location, geofencing, online geocoder, network prayer API, notifications, or widget.
- No per-prayer duration, transition injection in release, or ModeKit behavior change.
- No ad SDK, billing SDK, subscription, or purchase gating in this TDD wave.
- No public privacy-policy URL claim until a controlled publication URL exists.

## Verification

- New focused RED tests fail for missing resolver/state/UI behavior before production changes.
- Frozen-test manifest records the accepted test hash before GREEN.
- Canonical debug/release tests, APK builds, lint, standalone boundary, and independent audit remain required.
