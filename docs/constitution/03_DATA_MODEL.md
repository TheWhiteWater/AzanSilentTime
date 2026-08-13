# Data Model

## App configuration

`AzanConfiguration` stores coordinates, location mode, explicit zone ID, calculation method, madhab, master automation state, the optional post-setup travel-reminder preference, common duration, optional user label, revision, and timestamps. The travel-reminder preference affects Today guidance only; it never suppresses first-location setup or changes prayer calculation/runtime behavior. Any non-empty legacy prayer subset is normalized to all five daily prayers.

`LocationMode` is `CURRENT_DEVICE` or `MANUAL`. Current-device mode follows system timezone but requires coordinate confirmation after a timezone change. Manual mode retains its explicit IANA timezone.

## Calculated domain

`PrayerDay` owns five ordered `PrayerOccurrence` values and a deterministic calculation fingerprint. Each occurrence contains typed `Instant` prayer and silent-end values.

## Runtime projection

Exactly five stable ModeKit rules use IDs `azan:fajr`, `azan:dhuhr`, `azan:asr`, `azan:maghrib`, and `azan:isha`. Prayer-specific metadata is not stored inside ModeKit types beyond app-controlled rule IDs/names.
