# Standalone Project Boundary

## Repositories

```text
AzanSilentTime repository
  app-owned prayer domain
  app-owned configuration database
  app-owned Compose UI and Android entry points
  depends on versioned ModeKit artifacts

ModeKit repository
  generic rule/session engine
  generic absolute and weekly triggers
  durable Android runtime/outbox
  exact-alarm adapter
  owned-DND adapter
  contains no Azan application or prayer domain
```

## Allowed dependency direction

```text
Azan app/domain -> ModeKit public library APIs -> Android platform
ModeKit -X-> Azan
```

ModeKit must compile, test, and publish without this repository. Azan must not resolve ModeKit by reading its checkout.

## Development resolution

The initial accepted development version is `0.1.0-alpha01`. ModeKit is published to Maven Local. This repository declares normal Maven coordinates and `mavenLocal()`; there is no Gradle composite include or local filesystem source dependency.

A clean CI environment must eventually resolve the same coordinates from a controlled registry. Maven Local is a development transport, not an architectural dependency.

## Ownership

### Azan owns

- prayers, methods, madhab, coordinates, timezone policy, and duration;
- Batoul Adhan adapter and fixture policy;
- five stable Azan rule IDs;
- configuration persistence and migration;
- location permission and one-shot acquisition;
- app receivers, UI, diagnostics presentation, and release identity.

### ModeKit owns

- generic `Rule`, `AbsoluteWindowTrigger`, sessions, and mutation semantics;
- Room runtime/outbox and effect ordering;
- exact-alarm registration schema;
- one package-owned alarms-only Zen rule;
- bounded reconciliation and effect execution contracts.

## Boundary checks

Canonical verification must reject:

- `includeBuild` references to ModeKit;
- source paths escaping the repository;
- symlinked production source;
- copied packages under `dev.modekit.runtime`, `dev.modekit.schedule`, or `dev.modekit.dnd`;
- prayer names or Azan packages inside published ModeKit artifacts.
