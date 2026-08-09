# System Context

## Actors

- User configures location, timezone, method, madhab, duration, and prayers.
- Azan calculates and persists product intent.
- Published ModeKit libraries persist automation state and apply exact-alarm/DND effects.
- Android owns permission, alarm, boot, timezone, and Zen-rule surfaces.
- Local mosque or authority remains the human reference for prayer-time differences.

## External boundaries

Batoul Adhan is an embedded calculation library. No prayer-time server, cloud, analytics, reverse-geocoding service, or background-location service participates in the MVP.
