# Open Questions

## Resolved for MVP

- Repository boundary: standalone Azan repository; Maven artifacts only.
- Calculator: local Batoul Adhan 1.2.1.
- Prayers: five daily prayers; no Jumuah special case.
- Location: one-shot foreground or manual; no background permission.
- Timezone: current-device or explicit manual IANA zone.
- Rule count: exactly five stable prayer rules.
- Scheduling horizon: eight transitions with delivery-time replenishment.
- DND: one package-owned alarms-only Zen rule through ModeKit.

## Explicitly deferred, not blocking debug MVP

- Remote Maven registry and credentials; Maven Local is accepted for development only.
- Previous Play/distribution identity and signing-key ownership.
- User-facing location-name lookup; no reverse geocoding in MVP.
- Additional OEM acceptance beyond the authorized first device.

None of these deferred questions changes the standalone skeleton or first frozen domain/runtime contracts.
