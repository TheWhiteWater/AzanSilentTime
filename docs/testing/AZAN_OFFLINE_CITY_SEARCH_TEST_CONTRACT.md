# Offline city search test contract

**Status:** RED contract  
**Scope:** publication-friendly city/town selection without runtime network disclosure

## Required behavior

1. `City or town` is the primary manual location control on first launch and the Location destination.
2. Autocomplete uses an app-bundled GeoNames-derived index; the application does not request `INTERNET` permission and does not call a geocoding service.
3. Prefix matches rank ahead of contains matches; equal-quality matches rank by population so common cities appear first.
4. Suggestions identify city, administrative area when useful, and country to disambiguate duplicate names.
5. Selecting a suggestion fills typed latitude/longitude, explicit IANA timezone and a durable human-readable label without exposing coordinates in the normal flow.
6. Current-device one-shot location remains available.
7. Coordinates and timezone remain available under an `Advanced` disclosure for missing/small settlements and correction.
8. Malformed bundled rows fail closed and do not crash search.
9. Search is bounded to a small suggestion list and runs away from the main thread.

## Dataset and privacy

- Source: GeoNames `cities5000` export, transformed at build-authoring time into a compact TSV.
- License: Creative Commons Attribution 4.0; attribution and source snapshot metadata must ship with project documentation.
- Runtime sends no query, city, coordinates, timezone, or prayer data to GeoNames or any other service.

## Non-goals

- Address/street search.
- Online map or geocoder.
- Background location.
- Reverse geocoding the current-device result.
- Perfect coverage of every settlement below the GeoNames export threshold; current location and Advanced coordinates remain fallbacks.
