# Work Breakdown

## Completed upstream prerequisites

1. Generic ModeKit `AbsoluteWindowTrigger` accepted under frozen tests.
2. Offline prayer calculation and stable-rule projection prototyped and audited before extraction.

Those prayer-specific sources/tests are inputs to migrate into this repository; they are not accepted here until frozen hashes, standalone dependencies, verification, and audit are recorded in this project.

## Bounded implementation waves

1. Publish generic ModeKit modules as `0.1.0-alpha01` Maven artifacts and verify POM/API boundary.
2. Replace legacy tree with SDK36 Kotlin/Compose standalone skeleton and artifact-only ModeKit dependencies.
3. Freeze and migrate prayer domain, calculator fixtures, and stable five-rule projection.
4. Add Room configuration model/migrations and explicit timezone/location ownership.
5. Add coordinator: three-day calculation, durable projection, eight-transition horizon replenishment, and effect drain.
6. Add protected recovery receivers, transition decoder, exact-alarm capability recovery, process-start policy, and owned DND graph.
7. Add Compose setup/today UI, permission readiness, diagnostics, and accessibility tests.
8. Replace coordinate-first setup with the accepted offline city/town index, current-device action, and Advanced manual fallback.
9. Run canonical debug/release/build/lint audit.
10. After advance notice, perform physical coexistence acceptance beside QuietRules.

## Exit rule

No wave may claim acceptance from upstream ModeKit tests alone. Azan maintains its own frozen tests and receipts against the published artifact version it consumes.
