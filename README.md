# Azan Silent Time

Standalone Android application that calculates all five daily prayer times locally and creates bounded alarms-only DND windows automatically while its master automation is running.

## Architecture boundary

This repository owns the application, prayer domain, configuration, UI, and release lifecycle. It consumes ModeKit `0.1.0-alpha01` through Maven coordinates only. It does not include or copy ModeKit source.

## Local build

Publish the selected ModeKit artifacts to Maven Local, then run:

```bash
./gradlew test :app:assembleDebug
node scripts/station-verify.mjs --json
```

The legacy implementation remains available at Git tag `legacy-2020-final`; it is not part of the current working tree.

See [`PROJECT_VISION.md`](PROJECT_VISION.md) and [`docs/architecture/PROJECT_BOUNDARY.md`](docs/architecture/PROJECT_BOUNDARY.md).
