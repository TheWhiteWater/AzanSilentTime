# Azan publication UI test contract

**Status:** RED contract  
**Scope:** publication-oriented Compose information architecture and explicit foreground location acquisition

## Required behavior

1. Configured users get three distinct destinations: `Today`, `Location`, and `Settings`.
2. `Today` preserves the useful legacy identity while presenting the next prayer prominently, followed only by future calculated prayers and one master pause/resume action. Beneath a saved location it may show a compact travel reminder that opens `Location`; Settings can durably hide this post-setup reminder.
3. `Location` contains only location/timezone editing, a manual path, and an explicit `Use current location` action. It does not silently request location or perform background tracking.
4. `Settings` owns prayer-time method, an explained earlier/later Asr convention, silent duration, permission readiness/recovery, provenance, and save action. It avoids unexplained religious jargon and surfaces known method caveats.
5. While no location/configuration has been saved, first launch always presents a non-dismissible two-step onboarding: choose a city/current location, choose one common silent duration, then save and start. Hiding the post-setup travel reminder never suppresses this onboarding.
6. Normal release UI does not expose runtime transition injection or raw calculation fingerprint on `Today`.
7. Layouts remain vertically scrollable at 320dp width, use labelled controls and at least normal Material touch targets.
8. The app follows system light/dark theme while retaining the legacy blue identity and displays a short launch splash based on the legacy white bell artwork.
9. Current-device location is one-shot and foreground-only; the resulting configuration records `CURRENT_DEVICE` and the current explicit IANA timezone.

## Non-goals

- No network prayer API.
- No background location.
- No Jumuah/Friday-only mode.
- No migration of legacy Java/XML, services, or SharedPreferences.
- No change to ModeKit runtime/effect semantics.
