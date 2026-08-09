# Open Questions

## Resolved for MVP

- Repository boundary: standalone Azan repository; Maven artifacts only.
- Calculator: local Batoul Adhan 1.2.1.
- Prayers: five daily prayers; no Jumuah special case.
- Location: offline city/town index, one-shot foreground, or Advanced manual coordinates; no runtime geocoder or background permission.
- Timezone: current-device or explicit manual IANA zone.
- Rule count: exactly five stable prayer rules.
- Scheduling horizon: eight transitions with delivery-time replenishment.
- DND: one package-owned alarms-only Zen rule through ModeKit.

## Release decisions

- Monetization implementation: ADR-0004 selects 30 days of full automation followed by a localized one-time Lifetime Unlock, initially targeting USD 29.99 equivalent. Before public production, implement the durable trial/Billing contract and decide whether verified legacy public users are grandfathered; see [`MONETIZATION_STRATEGY.md`](../product/MONETIZATION_STRATEGY.md).

## Explicitly deferred, not blocking debug MVP

- Remote Maven registry and credentials; Maven Local is accepted for development only.
- Previous Play/distribution identity and signing-key ownership.
- Reverse geocoding the one-shot current-device result; the accepted offline city/town index does not perform reverse geocoding.
- Additional OEM acceptance beyond the authorized first device.

None of these deferred questions changes the standalone skeleton or first frozen domain/runtime contracts.
