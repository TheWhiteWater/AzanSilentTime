# Azan Configuration Room Frozen-Test Contract

**Lifecycle:** `AZAN-CONFIGURATION-ROOM-TDD-20260809-01`  
**WorkItem:** `WI-00066`  
**Authority:** project constitution, MVP scope, standalone boundary  
**Status:** owner-authorized RED contract

## Frozen files

- `tests/app/nz/co/redice/azansilenttime/configuration/AzanConfigurationModelTest.kt`
- `tests/app/nz/co/redice/azansilenttime/configuration/RoomAzanConfigurationRepositoryTest.kt`

## Model

`AzanConfigurationDraft` and durable `AzanConfiguration` own:

- `CURRENT_DEVICE` or `MANUAL` location mode;
- validated coordinates;
- typed IANA `ZoneId`;
- location-confirmation state;
- calculation method and madhab;
- deterministic prayer enable set;
- supported common silent duration;
- optional post-setup travel-reminder preference;
- optional normalized user label;
- durable revision and timestamps.

Manual mode cannot be marked as needing current-device location confirmation. Revisions start at 1, timestamps are ordered, and unsupported duration is rejected before persistence.

## Repository

- Room owns one singleton row only.
- First save creates revision 1.
- Byte-equivalent normalized save returns the existing value without revision/timestamp churn.
- A semantic change increments only one revision and retains `createdAt`.
- Save/read/observe preserve all typed values.
- Save is one Room transaction; it performs no Android platform effect.
- Closing and reopening a named database preserves configuration.
- Unknown persisted enum or invalid zone fails with typed storage error; it is never silently defaulted.

## Timezone policy

For `CURRENT_DEVICE`, a changed system timezone updates the stored zone, sets `locationNeedsConfirmation=true`, increments revision, and retains coordinates until explicit refresh. Repeating the same timezone is stable.

For `MANUAL`, system timezone change returns the stored configuration byte-for-byte because manual coordinates own their explicit IANA timezone.

## Schema and migration policy

- Initial app-owned configuration schema is version 1 with exported Room schema.
- The database factory registers the explicit migration registry.
- Version 2 introduced the durable master automation field.
- Version 3 adds `showTravelReminder` through explicit migration `2→3` with `true` as the safe legacy default.
- `fallbackToDestructiveMigration` and destructive migration variants are forbidden.
- Future version bumps require an explicit migration and frozen migration test before release.

## RED expectation

The tests fail to compile because configuration models, Room entity/DAO/database, repository, codec, schema contract, and timezone policy do not exist.

## Non-goals

ModeKit runtime data, coordinator calculation, alarm/DND effects, location acquisition, receivers, UI workflow, or physical device operations.
