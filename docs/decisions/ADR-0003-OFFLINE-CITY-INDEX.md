# ADR-0003 — Offline city and town index

**Status:** accepted  
**Date:** 2026-08-09  
**Owner direction:** replace coordinate-first setup with city/town autocomplete while preserving privacy and a fast publication path.

## Context

Manual latitude, longitude, and IANA timezone are deterministic but unsuitable as the primary setup flow because most users do not know those values. Current-device one-shot location is convenient, but it may be disabled, denied, unavailable indoors, or inappropriate when configuring another city.

An online geocoder would simplify lookup but would add runtime network behavior, provider availability and quota dependencies, a new privacy disclosure, and query transmission. Those costs conflict with the local-first MVP.

## Decision

Azan Silent Time ships a compact city/town index derived from the GeoNames `cities5000` export under CC BY 4.0.

- `City or town` is the primary manual location control.
- Search and ranking execute entirely on-device against the bundled index.
- Suggestions include administrative area and country where useful for disambiguation.
- Selecting a suggestion supplies WGS84 coordinates, an explicit IANA timezone, and a human-readable location label.
- The selected record persists through the existing `MANUAL` configuration mode; no Room schema or ModeKit contract changes.
- One-shot foreground current-device location remains available.
- Latitude, longitude, and timezone remain available under `Advanced` for missing settlements and corrections.
- The application does not request `INTERNET`, call Android/network geocoders, reverse-geocode current-device coordinates, or transmit query/location data.

The generated snapshot, reproducible transform, checksums, license, and in-app attribution are required release artifacts.

## Ranking and bounds

Search requires at least two characters. Exact and prefix matches rank before token and substring matches; population breaks equal-quality ties. Results are bounded to six suggestions in the product UI. Dataset loading and search run off the main thread.

## Failure behavior

Malformed rows are skipped. Missing assets or index failures present a direct fallback to current-device location or `Advanced`. A no-result query never silently reuses or saves a previously selected city.

## Alternatives rejected

1. **Coordinates only:** deterministic but poor publication UX.
2. **Android `Geocoder` or remote autocomplete:** runtime network/provider behavior and new privacy/reliability dependencies.
3. **Reverse geocoding current location:** unnecessary for prayer calculation and a privacy expansion.
4. **A much smaller hand-maintained city list:** lower APK size but unacceptable global coverage and maintenance burden.

## Consequences

The release APK grows by approximately 1.6 MB compressed and cold index preparation may briefly show `Searching offline…` on a low-end device. In return, setup becomes understandable without introducing runtime network access. Settlements outside the export remain supported through current-device location or Advanced coordinates.
