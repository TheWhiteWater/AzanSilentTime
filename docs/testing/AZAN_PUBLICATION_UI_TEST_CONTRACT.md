# Azan publication UI test contract

**Status:** RED contract  
**Scope:** publication-oriented Compose information architecture and explicit foreground location acquisition

## Required behavior

1. Configured users get three distinct destinations: `Today`, `Location`, and `Settings`.
2. `Today` preserves the useful legacy home model: date plus five prayer rows/cards, each with its calculated time and enabled switch.
3. `Location` contains only location/timezone editing, a manual path, and an explicit `Use current location` action. It does not silently request location or perform background tracking.
4. `Settings` owns calculation method, madhab, silent duration, permission readiness/recovery, provenance, and save action.
5. First launch presents the focused location setup rather than the configured navigation shell.
6. Normal release UI does not expose runtime transition injection or raw calculation fingerprint on `Today`.
7. Layouts remain vertically scrollable at 320dp width, use labelled controls and at least normal Material touch targets.
8. The app follows system light/dark theme while retaining the legacy blue identity.
9. Current-device location is one-shot and foreground-only; the resulting configuration records `CURRENT_DEVICE` and the current explicit IANA timezone.

## Non-goals

- No network prayer API.
- No background location.
- No Jumuah/Friday-only mode.
- No migration of legacy Java/XML, services, or SharedPreferences.
- No change to ModeKit runtime/effect semantics.
