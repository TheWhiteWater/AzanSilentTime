# Azan Silent Time MVP Scope

## User setup

The user chooses one of:

- an offline city/town autocomplete result that supplies coordinates and an explicit IANA timezone without a runtime network request;
- an explicit one-shot foreground location paired with the current device `ZoneId`; or
- manual latitude/longitude plus an explicit IANA timezone under `Advanced`.

The user then selects one supported calculation method, Shafi or Hanafi, a common 10/15/20/30/60-minute duration, and any subset of Fajr, Dhuhr, Asr, Maghrib, and Isha.

## Prayer authority

The app uses the MIT-licensed Batoul Apps Adhan library `1.2.1` through an app-owned interface. Coordinates never leave the device. Supported methods are Muslim World League, Egyptian, Karachi, Umm al-Qura, Dubai, Moon Sighting Committee, North America, Kuwait, Qatar, and Singapore. High-latitude handling is fixed to middle-of-night.

The result is canonicalized to whole-minute `Instant` values and validated for strict order. Fajr through Maghrib must map to requested local date D. Isha may map to D or D+1 only, supporting a valid post-midnight high-latitude result. Missing, stale-date, non-monotonic, or non-finite input fails with a typed error and must not partially update runtime rules.

The UI always identifies method, madhab, coordinates, timezone, and the fact that local authority times may differ.

## Stable runtime projection

The app owns exactly five stable IDs:

```text
azan:fajr
azan:dhuhr
azan:asr
azan:maghrib
azan:isha
```

Each rule projects the current active or next future prayer occurrence into ModeKit `AbsoluteWindowTrigger`. Disabled prayers retain disabled stable rules. On expiry only the completed prayer advances; configuration changes recalculate and revise affected rules.

The coordinator calculates previous/current/next prayer days so post-midnight Isha can be recovered. Five rules expose up to ten transitions. The host uses an eight-transition horizon and replenishes it after every delivered ENTER/EXIT without requiring process restart.

## Android behavior

The app consumes ModeKit artifacts for durable rule/session storage, outbox ordering, exact alarms, recovery, and one package-owned alarms-only Zen rule. It never changes global DND, ringer mode, QuietRules, Samsung Sleep, or another package’s rule.

Required recovery paths are process start, boot, time set, timezone change, package replace, exact-alarm capability change, and delivered transition. Broadcast work is bounded to nine seconds and always finishes its `PendingResult`.

## UI

### Setup

- primary offline city/town autocomplete with disambiguated suggestions;
- one-shot location action and Advanced manual fallback;
- selected coordinates and explicit timezone;
- calculation method and madhab;
- common duration;
- explicit save and recalculation feedback.

### Today

- five calculated times with per-prayer switches;
- active state and next window;
- location/timezone/method provenance;
- DND and exact-alarm readiness with direct settings links;
- bounded durable diagnostics;
- visible stale-location or recalculation failure state.

## Commercial entitlement

New users receive 30 days of complete automation beginning only after the first successful automation-ready durable reconciliation. After expiry, calculated times and configuration remain available, but new automatic windows require the non-consumable Google Play `lifetime_unlock`. Initial pricing hypothesis is USD 29.99 equivalent, localized by Play and never hard-coded. A valid pre-expiry window reaches its normal EXIT; expiry must never leave owned DND active or delete configuration. Ads and subscriptions are not used. ADR-0004 owns the complete entitlement contract.

## Privacy and permissions

Foreground coarse/fine location is requested only after an explicit action and stopped after one acceptable fix or timeout. City/town autocomplete uses an attributed app-bundled GeoNames snapshot and performs no runtime request. No background location, online or Android geocoding, reverse geocoding, automatic timezone inference, network prayer API, analytics, ads, cloud account, or remote configuration is allowed. Play Billing, when implemented, remains isolated from coordinates, city queries, prayer selections, and DND runtime state.

## Deferred

Jumuah-specific scheduling, Azan playback, Qibla, Quran, widgets, wearables, automatic travel tracking, geofencing, per-prayer duration/correction, and public SDK publication.

## Acceptance

Automated acceptance requires frozen tests, pinned ModeKit artifact coordinates, standalone boundary checks, debug/release tests, APK assembly, lint, and independent audit. Physical acceptance—only after user notice—must prove screen-off ENTER/EXIT, process-death and reboot recovery, timezone recalculation, exact-alarm revoke/regrant, stable owned-rule identity, and coexistence with QuietRules and Samsung rules.
