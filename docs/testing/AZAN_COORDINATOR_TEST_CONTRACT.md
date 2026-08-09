# Azan Coordinator Frozen-Test Contract

**Lifecycle:** `AZAN-COORDINATOR-TDD-20260809-01`  
**WorkItem:** `WI-00068`  
**Status:** owner-authorized RED contract

## Frozen file

- `tests/app/nz/co/redice/azansilenttime/runtime/AzanCoordinatorTest.kt`

## Recovery contract

For one serialized recovery request the coordinator:

1. reads the durable app-owned configuration;
2. derives the configured-zone civil date from the request time;
3. calculates exactly `D-1`, `D`, and `D+1`, with every calculation input copied from the durable configuration;
4. reads the dedicated ModeKit runtime snapshot;
5. projects exactly five stable Azan rules with `AzanRuleProjector`;
6. commits the rules, repaired sessions, desired state, eight-transition registration horizon, and pending effects through `RoomRuntimeStore.reconcile`;
7. invokes effect drain only after that transaction returns successfully.

Missing configuration fails with a typed coordinator code and performs no calculation, runtime write, or effect drain. Prayer calculation/projection failures propagate before runtime mutation.

## Delivery contract

For both ENTER and EXIT:

1. `RoomRuntimeStore.ingestTransition` durably records the delivery and any desired-DND effect;
2. the coordinator recalculates the three-day prayer range at delivery observation time;
3. it projects/reconciles stable rules and restores the eight-transition horizon;
4. only then it drains the committed effect batch.

ENTER during a window retains that stable rule byte-for-byte. At the half-open EXIT boundary, that prayer advances to its next occurrence and only its changed rule revision increments. Duplicate transition semantics remain owned by ModeKit.

## Concurrency and ordering

A coordinator mutex serializes recoveries and deliveries. A drain failure does not roll back the preceding ModeKit transaction: five rules and pending effects remain durable for retry. No platform API is called within either app Room or ModeKit Room transactions.

## Horizon

The coordinator uses `DefaultRuntimeRegistrationPlanner(limit = 8)`. The active horizon is the count of DESIRED, REGISTERED, or BLOCKED evidence and remains eight after initial recovery, ENTER, and EXIT while enough future prayer transitions exist.

## Non-goals

Android receivers, intent decoding, PendingIntent/alarm/DND adapters, permissions, Hilt graph wiring, UI, location acquisition, configuration schema changes, and physical-device work.

## RED expectation

The test fails to compile because `AzanCoordinator`, its typed failure/result contracts, and the effect-drainer boundary do not exist.
