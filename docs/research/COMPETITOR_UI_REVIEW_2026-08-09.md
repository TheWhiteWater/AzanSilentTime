# Competitor UI review — publication gap check

**Date:** 2026-08-09  
**Purpose:** identify the smallest high-value UI additions Azan Silent Time needs before publication; explicitly avoid expanding into a general Islamic lifestyle app.

## Products reviewed

### Direct auto-silent/DND references

- [Prayer Mode: Auto Silent](https://play.google.com/store/apps/details?id=com.prayer.abrar&hl=en)
- [Prayer mode (F-Droid)](https://f-droid.org/en/packages/com.yahyaoui.prayermode/)
- [Silent Salah](https://play.google.com/store/apps/details?id=com.bitsyncr.silentsalah&hl=en)
- [Auto Mobile Silent Prayer Time](https://play.google.com/store/apps/details?id=com.loreapps.auto.silent.prayer&hl=en)

### Strong prayer-time UX references

- [Taqwa Time](https://play.google.com/store/apps/details?id=com.taqwatime.app&hl=en)
- [Taqwa: Prayer Focus & Tracker](https://play.google.com/store/apps/details?id=com.prayerfocus.app&hl=en)
- [Pillars](https://play.google.com/store/apps/details?id=com.pillars.pillars&hl=en)
- [MAWAQIT](https://play.google.com/store/apps/details?id=com.kanout.mawaqit&hl=en)
- [Athan](https://play.google.com/store/apps/details?id=com.athan&hl=en)
- [Muslim Pro](https://play.google.com/store/apps/details?id=com.bitsmedia.android.muslimpro&hl=en)

Review used the public store screenshots, listing copy, permissions, and visible user reviews. External screenshots are not copied into this repository.

## Repeated patterns worth adopting

### 1. Next-prayer hero and countdown

Prayer Mode, Taqwa, Prayer Focus, MAWAQIT, Athan, and Muslim Pro all make the next or current prayer the strongest element. Common information:

- prayer name and time;
- countdown;
- explicit current/upcoming state;
- sometimes the start/end interval;
- past prayers visually recede.

Azan currently gives all five rows equal emphasis. At night it shows only the completed civil day, even though the next scheduled event is tomorrow's Fajr. This is the largest information-hierarchy gap.

### 2. Visible automation state

Direct competitors show `Prayer mode enabled`, a service/master status, or activation/deactivation notifications. Azan shows missing readiness, but when everything is ready it does not explicitly say that automation is armed. During an active window it also lacks a prominent `Alarms only until …` state derived from actual runtime/session evidence.

### 3. Guided permission completion

Silent Salah uses a short onboarding sequence and shows permission/service status in one place. Azan correctly avoids forced permission prompts, but after first save the user must discover Settings before exact-alarm and DND access can be completed. The warning should carry direct actions or setup should include a final access step.

### 4. Automatic/manual city selection

Taqwa and Prayer Focus offer detect automatically plus a city-name fallback. This validates ADR-0003. Azan's bundled offline autocomplete is more private than the common online/provider implementations and should remain a visible product advantage.

### 5. Time-format and locale respect

Pillars exposes 12/24-hour format. Several products localize prayer names and UI. Azan currently hardcodes `HH:mm`, ignoring the Android user's 12/24-hour preference. Respecting the system format is launch-critical; full translation can follow later.

### 6. Trust and product identity

Pillars prominently communicates privacy/no ads. Competitors provide About, support, version, privacy, and legal surfaces. Azan has stronger technical privacy than most reviewed apps but exposes almost none of that reassurance inside the product beyond `Search works offline` and GeoNames attribution.

## Current Azan strengths

- no ads, account, analytics, or runtime network permission;
- city search and prayer calculation remain local;
- no background location/geofence;
- direct five-prayer controls with clear touch targets;
- dedicated Location and Settings instead of one technical form;
- exact-alarm and owned-DND readiness is truthful;
- Advanced preserves deterministic coordinates/timezone without burdening normal users.

A Play review on Pillars specifically complains about mandatory always-on precise location and missing manual location. Azan already avoids both problems.

## Publication priorities

### P1 — do before release candidate

1. **Next automation window hero**
   - Show next enabled prayer across D/D+1, its prayer time, silent end, and countdown.
   - When active, show `Alarms only until HH:mm`.
   - Highlight next/active row and visually mute completed rows.

2. **Direct readiness completion**
   - Put exact-alarm and DND actions directly in the Today warning, or add a final setup step.
   - When ready, display a compact `Automation ready` state.

3. **Respect Android 12/24-hour preference**
   - Do not force `HH:mm` for every locale.

4. **About/privacy/version surface**
   - Explain local calculation, no Internet/ads/analytics, one-shot location, owned DND behavior, calculation disclaimer, GeoNames attribution, app version, and privacy-policy link.

### P2 — high value after release fundamentals

5. **Clear save/recalculation feedback** — `Saved · 5 rules · 8 upcoming transitions`, without raw fingerprints.
6. **Safe release diagnostic** — a bounded user-facing test of the owned alarms-only rule, with explicit start/end and automatic cleanup; do not expose transition injection.
7. **Activation/deactivation notification** — only if notification permission and product policy are accepted; keep it minimal.
8. **Tomorrow/date preview** — useful for trust, but less important once the next D+1 window is shown.
9. **Global pause/resume** — useful user control, but requires a durable state contract that preserves individual prayer selections.

## Features deliberately not copied

These increase permissions, policy risk, data handling, or product scope without helping the fast publication goal:

- SMS auto-reply, automatic call decline, Accessibility Service app blocking;
- mosque geofencing, background travel tracking, maps, nearby mosque search;
- Quran, Qibla, adhkar, streaks, social feed, subscriptions, accounts, ads;
- prayer audio/Adhan playback and broad notification customization;
- Jumuah/Ramadan/Eid/Tahajjud special scheduling;
- per-prayer duration, manual angle corrections, and large method expansion before the core release is stable.

## Recommended bounded next UI wave

Implement only P1 items 1–4, then return to release identity/icon, privacy publication, signing/versioning, reproducible ModeKit transport, and final recovery acceptance. Do not begin the P2 list until the release candidate is otherwise buildable.
