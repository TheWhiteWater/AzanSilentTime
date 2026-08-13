# Azan Silent Time Project Vision

**Revision:** 1.0  
**Date:** 2026-08-09  
**Status:** accepted owner direction

## North star

Azan Silent Time is a standalone Android application that calculates all five daily prayer times locally and automatically activates only its own alarms-only Do Not Disturb rule for every prayer while automation is running.

It is the second real consumer of ModeKit, but it is not a ModeKit submodule. It has its own repository, Gradle build, application identity, product domain, persistence, UI, release lifecycle, and physical acceptance evidence.

## Product promise

After explicit setup, the application clearly shows the next prayer, upcoming prayers, and which coordinates, timezone, prayer-time method, Asr convention, and duration produced each silent window. It remains reliable through process death, reboot, timezone changes, overlap, and exact-alarm capability changes by consuming versioned ModeKit libraries. Users control one global pause/resume state; individual daily prayers are not separate schedules.

Times are calculated guidance, not a claim of religious authority. The UI must state that local mosque or authority times may differ.

## Hard repository boundary

The application may consume only published ModeKit artifacts:

```text
dev.modekit:modekit-core
dev.modekit:modekit-runtime-android
dev.modekit:modekit-trigger-schedule
dev.modekit:modekit-action-dnd
```

The checked project must not:

- include the ModeKit build by relative path;
- point Gradle source sets into the ModeKit repository;
- use symlinks to ModeKit source;
- copy QuietRules or ModeKit runtime, alarm, DND, or Room implementation source;
- put prayer-specific types into ModeKit.

A developer may publish ModeKit to Maven Local for development. Replacing that repository with an internal or public Maven registry must require no Azan source change—only repository credentials/configuration.

## First proof

The first accepted vertical slice covers automatic Fajr, Dhuhr, Asr, Maghrib, and Isha windows; one global pause/resume control; a common configurable 5–120 minute silent duration; local Batoul Adhan calculation; foreground one-shot or manual coordinates; explicit timezone ownership; five stable absolute-window rules; durable recovery; and coexistence with QuietRules and foreign Samsung rules.

## Non-goals

Jumuah-specific schedules, Azan audio, Qibla, background location, automatic travel tracking, reverse geocoding, cloud accounts, analytics, ads, prayer-time APIs, geofencing, and public ModeKit SDK publication are not part of this MVP.

## Success condition

The project succeeds only if its standalone checkout can build against versioned ModeKit artifacts and physical evidence shows that its own DND rule works without changing QuietRules, Samsung Sleep, global DND state, or another package’s rule.
