# Prayer-calculation terminology audit — 2026-08-13

**Scope:** Settings terminology and claims only. This is a software/product audit, not a religious ruling.

## Sources checked

- Batoul Apps Adhan Java README for the exact `1.2.1` calculation presets used by the app: https://github.com/batoulapps/adhan-java
- The locally resolved `com.batoulapps.adhan:adhan:1.2.1` bytecode, confirming preset parameters and `SHAFI` = single-shadow / `HANAFI` = double-shadow behavior.
- AlAdhan calculation-method guidance and public methods catalogue for a second implementation reference: https://aladhan.com/calculation-methods and https://api.aladhan.com/v1/methods
- PrayTimes calculation documentation for the single-shadow versus double-shadow Asr conventions: https://praytimes.org/docs/calculation

## Findings and UI decisions

1. **`Madhab` was unexplained and too broad.** In this app/library it changes only the Asr calculation. The UI now asks for `Asr time calculation` and labels the choices `Earlier Asr` and `Later Asr`.
2. The stored enum names remain `SHAFI` and `HANAFI` for schema/library compatibility. The UI explains that the earlier single-shadow convention is used by Shafi'i, Maliki, Hanbali, and others, while the later double-shadow convention is used by the Hanafi school. Users are still directed to match their mosque/timetable rather than infer a choice from the app.
3. **Calculation methods are conventions, not a universal correctness ranking.** The UI tells users to match the method used by their local mosque or Islamic authority and explains that methods particularly affect Fajr and Isha.
4. Full organization names and common abbreviations replace raw enum-title casing.
5. Known caveats are visible:
   - Adhan documents a Ramadan-specific Isha adjustment for Umm al-Qura; this app does not currently implement it.
   - Adhan includes the North America/ISNA preset for completeness but marks it as not recommended.
6. High-latitude handling remains fixed to Adhan's middle-of-night rule. The app continues to describe calculated times as guidance and recommends checking a trusted local timetable.

## Product guardrail

Do not auto-select a religious/legal convention from country or city without an authoritative maintained mapping. Location determines the astronomy; the user's trusted local timetable determines which supported convention should be selected.
