# Azan Silent Time MVP Scope

## User setup

The user chooses one of:

- an offline city/town autocomplete result that supplies coordinates and an explicit IANA timezone without a runtime network request;
- an explicit one-shot foreground location paired with the current device `ZoneId`; or
- manual latitude/longitude plus an explicit IANA timezone under `Advanced`.

The user then selects one supported prayer-time method, an earlier or later Asr convention, and a common whole-minute duration from 5 to 120 minutes. The UI explains that the Asr choice affects Asr only and should match a trusted local mosque or timetable. While automation is running, Fajr, Dhuhr, Asr, Maghrib, and Isha are all scheduled; the user pauses or resumes the automation as one system rather than selecting individual prayers.

## Prayer authority

The app uses the MIT-licensed Batoul Apps Adhan library `1.2.1` through an app-owned interface. Coordinates never leave the device. Supported methods are Muslim World League, Egyptian, Karachi, Umm al-Qura, Dubai, Moon Sighting Committee, North America, Kuwait, Qatar, and Singapore. High-latitude handling is fixed to middle-of-night.

The result is canonicalized to whole-minute `Instant` values and validated for strict order. Fajr through Maghrib must map to requested local date D. Isha may map to D or D+1 only, supporting a valid post-midnight high-latitude result. Missing, stale-date, non-monotonic, or non-finite input fails with a typed error and must not partially update runtime rules.

The UI always identifies the prayer-time method, Asr convention, coordinates, timezone, and the fact that local-authority times may differ. It surfaces known preset caveats instead of presenting calculated times as religious authority.

## Stable runtime projection

The app owns exactly five stable IDs:

```text
azan:fajr
azan:dhuhr
azan:asr
azan:maghrib
azan:isha
```

Each rule projects the current active or next future prayer occurrence into ModeKit `AbsoluteWindowTrigger`. All five rules share the master running/paused state. On expiry only the completed prayer advances; configuration changes recalculate and revise affected rules.

The coordinator calculates previous/current/next prayer days so post-midnight Isha can be recovered. Five rules expose up to ten transitions. The host uses an eight-transition horizon and replenishes it after every delivered ENTER/EXIT without requiring process restart.

## Android behavior

The app consumes ModeKit artifacts for durable rule/session storage, outbox ordering, exact alarms, recovery, and one package-owned alarms-only Zen rule. It never changes global DND, ringer mode, QuietRules, Samsung Sleep, or another package’s rule.

Required recovery paths are process start, boot, time set, timezone change, package replace, exact-alarm capability change, and delivered transition. Broadcast work is bounded to nine seconds and always finishes its `PendingResult`.

## UI

### Setup

- non-dismissible first-location onboarding while no configuration exists;
- two primary choices: offline city/current location and common silent duration;
- clear promise that all five daily prayers are calculated and automated after save;
- one-shot location action and Advanced manual fallback;
- selected coordinates and explicit timezone;
- prayer-time method and explained Asr convention remain in Settings;
- explicit save and recalculation feedback.

### Today

- next prayer and a forward-only list of upcoming prayers, without elapsed rows;
- one master pause/resume action;
- active state and next window;
- an optional post-setup travel reminder with a direct recalculate-location action;
- a durable Settings preference that hides only that travel reminder, never first-location onboarding;
- location/timezone/method provenance;
- DND and exact-alarm readiness with direct settings links;
- bounded durable diagnostics;
- visible stale-location or recalculation failure state.

## Commercial entitlement

New users receive 30 days of complete automation beginning only after the first successful automation-ready durable reconciliation. After expiry, calculated times and configuration remain available, but new automatic windows require the non-consumable Google Play `lifetime_unlock`. Initial pricing hypothesis is USD 29.99 equivalent, localized by Play and never hard-coded. A valid pre-expiry window reaches its normal EXIT; expiry must never leave owned DND active or delete configuration. Ads and subscriptions are not used. ADR-0004 owns the complete entitlement contract.

## Privacy and permissions

Foreground coarse/fine location is requested only after an explicit action and stopped after one acceptable fix or timeout. City/town autocomplete uses an attributed app-bundled GeoNames snapshot and performs no runtime request. No background location, online or Android geocoding, reverse geocoding, automatic timezone inference, network prayer API, analytics, ads, cloud account, or remote configuration is allowed. Play Billing, when implemented, remains isolated from coordinates, city queries, automation state, and DND runtime state.

## Deferred

Jumuah-specific scheduling, Azan playback, Qibla, Quran, widgets, wearables, automatic travel tracking, geofencing, per-prayer duration/correction, and public SDK publication.

## Acceptance

Automated acceptance requires frozen tests, pinned ModeKit artifact coordinates, standalone boundary checks, debug/release tests, APK assembly, lint, and independent audit. Physical acceptance—only after user notice—must prove screen-off ENTER/EXIT, process-death and reboot recovery, timezone recalculation, exact-alarm revoke/regrant, stable owned-rule identity, and coexistence with QuietRules and Samsung rules.
