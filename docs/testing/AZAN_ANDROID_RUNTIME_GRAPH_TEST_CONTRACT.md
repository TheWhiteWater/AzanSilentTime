# Azan Android Runtime Graph Frozen-Test Contract

**Lifecycle:** `AZAN-ANDROID-RUNTIME-GRAPH-TDD-20260809-01`  
**WorkItem:** `WI-00070`  
**Status:** owner-authorized RED contract

## Frozen files

- `tests/app/nz/co/redice/azansilenttime/runtime/TransitionIntentDecoderTest.kt`
- `tests/app/nz/co/redice/azansilenttime/runtime/AzanReceiversTest.kt`
- `tests/app/nz/co/redice/azansilenttime/AzanRuntimeManifestTest.kt`

## Transition boundary

Only ModeKit transition action/schema v1 is accepted. Transition ID and rule ID must be non-blank, revision positive, kind an exact enum value, epoch-second present, and nanos in `0..999_999_999`. Invalid, missing, overflow, wrong-action, or wrong-version payloads are ignored without runtime mutation. `observedAt` comes from host receipt time rather than the alarm payload.

## Broadcast boundary

- Transition receiver is explicit/non-exported and delegates only decoded transitions.
- Recovery actions are allowlisted and map exactly to BOOT, TIME_CHANGED, TIMEZONE_CHANGED, PACKAGE_REPLACED, or CAPABILITY_CHANGED.
- Exact-alarm capability recovery uses a separate non-exported receiver.
- Work runs off `onReceive` through `goAsync`, is bounded below Android's 10-second deadline (default 9 seconds), and always calls `PendingResult.finish()` in `finally`.
- Missing runtime or malformed/unrecognized broadcasts return without asynchronous work.

## Manifest and policy

The host declares `SCHEDULE_EXACT_ALARM`, `ACCESS_NOTIFICATION_POLICY`, and `RECEIVE_BOOT_COMPLETED`; it must not declare `USE_EXACT_ALARM`, background location, or Internet. Transition and exact-alarm capability receivers are non-exported; the system recovery receiver is exported. The ModeKit condition-provider service remains package-owned through merged artifact metadata.

## Production graph

Hilt binds one app configuration database/repository, one dedicated `azan-modekit-runtime.db`, local Batoul calculator, fixed-horizon coordinator, `AlarmManagerExactAlarmPlatform`, explicit Azan transition PendingIntents, package-owned alarms-only DND platform/controller, and one effect executor containing schedule and DND handlers. `AzanApplication` installs the runtime before process-start recovery. Early boot recovery is delayed only to avoid OEM Room contention; missing setup is handled without process crash.

All alarm/DND platform calls occur only in effect drain after ModeKit durable reconciliation. No destructive Room fallback is introduced.

## Non-goals

Compose UI, location acquisition, permission prompting, device install, DND interaction, process kill, timezone changes, reboot, physical evidence, or release signing.

## RED expectation

Tests fail because strict decoder, bounded receivers/runtime locator, recovery mapper, manifest declarations, process runtime installation, and production graph do not yet exist.
