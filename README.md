# Azan Silent Time

A native Android app that silences the phone for the five daily prayers through its own Do Not Disturb rule. In
development; not on Google Play.

## Why it is interesting

Prayer times are not fixed clock times: they follow the sun at the user's location, so the real problem is location
and time on a phone.

- **Location.** A one-shot GPS or network fix, or an offline city index in which every city carries its own timezone
  ([ADR-0003](docs/decisions/ADR-0003-OFFLINE-CITY-INDEX.md)). No background location.
- **Calculation on the phone.** Times are computed locally (Batoul Apps' Adhan library) with regional methods: Muslim
  World League, Umm al-Qura, North America, Egyptian, Karachi, Singapore and others, plus the Asr convention. The app
  shows which coordinates, timezone and method produced each silent window.
- **Surviving the phone.** Exact alarms drive the app's own Do Not Disturb rule. When the user travels, a receiver
  catches the timezone change, the configuration takes the new zone, and the windows are recalculated and
  rescheduled. Reboot, app update and a change to the exact-alarm permission trigger the same recovery.
- **Boundaries.** Scheduling and the Do Not Disturb action live in ModeKit, a separate Android library, consumed only
  as versioned Maven artifacts (`dev.modekit:*:0.1.0-alpha01`), never by source. The app touches only its own rule,
  never another app's rule or the global setting.

Modules: `prayer-domain` (pure Kotlin: prayer calculation and windows) and `app` (Android: configuration in Room,
runtime receivers, Compose UI). Tests sit in `tests/`.

## History

The first version was written in Java in 2020 (tag `legacy-2020-final`). The current Kotlin version was rewritten in
2026, test-first with coding agents, with acceptance on a physical Samsung phone.

## Local build

ModeKit is not published to a public registry yet. Publish its artifacts to Maven Local, then run:

```bash
./gradlew test :app:assembleDebug
```

See [`PROJECT_VISION.md`](PROJECT_VISION.md) and [`docs/architecture/PROJECT_BOUNDARY.md`](docs/architecture/PROJECT_BOUNDARY.md).
