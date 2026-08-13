# Standalone Skeleton and Prayer Domain Frozen-Test Contract

**Lifecycle:** `AZAN-STANDALONE-SKELETON-DOMAIN-TDD-20260809-01`  
**WorkItem:** `WI-00063`  
**Authority:** `PROJECT_VISION.md`, ADR-0001, ADR-0002  
**Status:** owner-authorized RED contract

## Frozen files

- `tests/architecture/standalone-boundary.test.mjs`
- `tests/prayer-domain/nz/co/redice/azansilenttime/prayer/PrayerDomainTest.kt`
- `tests/prayer-domain/nz/co/redice/azansilenttime/prayer/AdhanPrayerTimeCalculatorTest.kt`
- `tests/prayer-domain/nz/co/redice/azansilenttime/prayer/AzanRuleProjectorTest.kt`

## Standalone boundary

The rebuilt working tree must:

- use Kotlin DSL with only `:prayer-domain` and `:app` modules;
- use SDK 36, min SDK 26, JDK 17, Kotlin/Compose/Hilt-capable Android setup;
- declare application ID `nz.co.redice.azansilenttime`;
- consume exact `dev.modekit:*:0.1.0-alpha01` Maven coordinates;
- keep all production source under this repository’s project-root `src/app` and `src/prayer-domain` partitions so Station and both Gradle modules share one auditable source tree;
- contain no relative `includeBuild`, ModeKit project dependency, external `srcDir`, flat/file dependency, symlinked production source, or copied `dev.modekit.runtime/schedule/dnd` package;
- contain no production Java/RxJava/Retrofit/foreground-service legacy implementation;
- retain legacy implementation only in Git history/tag `legacy-2020-final`.

## Prayer-domain migration

The app-owned JVM module preserves the already-reviewed domain semantics under its own package:

- exactly five prayers in order;
- bounded finite coordinates and whole-minute silent durations from 5 to 120 minutes;
- ten exact Batoul Adhan methods, direct Shafi/Hanafi mapping, fixed middle-of-night high-latitude rule;
- deterministic Auckland, New York DST, and Tromsø fixtures;
- whole-minute canonicalization and typed missing/order/date failures;
- Isha alone may cross to D+1;
- deterministic calculation fingerprint;
- exactly five stable Azan rule IDs projected to ModeKit `AbsoluteWindowTrigger` and alarms-only `DndAction`;
- active-window retention, per-prayer advancement, byte-stable unchanged rules, isolated revision changes, deterministic input order, and strict atomic failures.

ModeKit supplies generic types through the Maven artifact; prayer concepts remain in this repository.

## RED expectation

The current legacy Gradle/source tree lacks Kotlin DSL, the prayer-domain module, Maven artifact dependencies, and all required production types. Frozen Kotlin tests cannot compile and the boundary test fails.

## Non-goals

Coordinator, configuration Room schema, location, Android receivers, effect execution, runtime horizon replenishment, production UI workflow, and physical acceptance.
