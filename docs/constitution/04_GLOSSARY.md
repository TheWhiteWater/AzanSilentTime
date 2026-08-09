# Glossary

- **Azan** — this standalone product/repository.
- **ModeKit** — separately versioned automation libraries consumed through Maven.
- **Prayer day** — five calculated prayers associated with requested local date D; only Isha may fall on D+1.
- **Stable prayer rule** — one bounded runtime rule per prayer category, revised rather than accumulated.
- **Silent window** — half-open interval `[prayerAt, silentUntil)`.
- **Owned Zen rule** — the one `AutomaticZenRule` created and controlled by this application package.
- **Current-device location** — user-confirmed coordinates paired with current device timezone behavior.
- **Manual location** — explicit coordinates paired with explicit fixed IANA timezone.
- **Calculation fingerprint** — deterministic provenance of method, madhab, high-latitude rule, location, zone, date, duration, and calculator version.
