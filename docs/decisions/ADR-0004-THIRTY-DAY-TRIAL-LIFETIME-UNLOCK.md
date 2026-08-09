# ADR-0004 — Thirty-day full trial and lifetime unlock

**Status:** accepted owner direction  
**Date:** 2026-08-09  
**Owner direction:** provide one free month of full automation, followed by a USD 20–50 one-time purchase rather than ads or subscription.

## Context

A fully free product plus voluntary Supporter purchase is not a dependable business model. Advertising is structurally weak for a background automation utility and would add network/ad-SDK privacy scope. A subscription does not match an offline utility without a recurring service.

A time-bounded full trial allows the user to prove exact-alarm and DND behavior on their own OEM before paying a meaningful lifetime price. Google Play one-time products are permanent non-consumable purchases, but Play does not provide a native free-trial period for a one-time product. The 30-day trial must therefore be an app-owned durable entitlement state; Play Billing owns only the lifetime purchase.

## Decision

Azan Silent Time will use:

- **30 days of full automation at no charge**;
- **one non-consumable Lifetime Unlock** after the trial;
- initial base-price hypothesis **USD 29.99 equivalent**, localized and configurable in Google Play rather than hard-coded in the APK;
- no advertising;
- no subscription;
- no external checkout for digital access.

USD 19.99, 29.99, 39.99, and 49.99 may be tested later through controlled Play pricing evidence. USD 29.99 is the initial recommendation: high enough to be a real product rather than a donation, but less aggressive than USD 49.99 before reviews and conversion evidence exist.

## Trial start

The trial does not begin merely when the APK is installed. It begins at the first durable successful automation activation where:

1. a valid configuration exists;
2. at least one prayer is enabled;
3. exact-alarm capability is available;
4. owned-DND policy access/state control is available; and
5. runtime reconciliation has successfully persisted the enabled rule projection.

The start is a committed `Instant`. Expiry is exactly `start + 30 days`; timezone or wall-clock display changes do not redefine it.

## During the trial

The complete MVP automation remains available:

- any subset of the five prayers;
- common silent duration;
- all local location/calculation paths;
- exact scheduling, recovery, and the package-owned alarms-only DND rule.

The UI shows the remaining trial days without interrupting setup or active prayer windows. Purchase may be offered before expiry, but no forced modal is shown during an active DND window.

## After expiry

The application remains useful and transparent:

- Today continues to show calculated prayer times, next-window preview, provenance, and settings;
- location and calculation settings remain editable;
- automatic ENTER transitions at or after expiry are not scheduled or delivered;
- an automation window that validly began before expiry is allowed to reach its normal EXIT, after which no new window starts;
- the owned DND rule must never remain active because entitlement expired;
- the UI clearly shows `Trial ended` and the localized Lifetime Unlock offer.

Expiry is not allowed to delete configuration or individual prayer selections. Purchasing later restores automation from the preserved configuration through normal durable reconciliation.

## Purchase and offline contract

Entitlement states must distinguish at least:

- `NOT_STARTED`;
- `TRIAL_ACTIVE`;
- `TRIAL_EXPIRED`;
- `PURCHASE_PENDING`;
- `LIFETIME_UNLOCKED`.

Rules:

- product ID is stable and app-owned; proposed ID: `lifetime_unlock`;
- displayed price comes from Play ProductDetails, never a hard-coded currency string;
- `PENDING` does not unlock until Play reports `PURCHASED`;
- completed purchases are acknowledged within the Play lifecycle;
- lifetime entitlement is cached durably after verified purchase;
- temporary Billing/Play unavailability never revokes a previously established lifetime entitlement;
- purchase restore on a new install/device queries Play;
- the offline calculation/runtime path does not depend on an active Billing connection.

## Enforcement boundary

The first implementation may use durable local trial state and accept that clearing app data or reinstalling can reset an unpurchased trial. Robust cross-reinstall enforcement requires an account/backend or another privacy-expanding authority and is not to be smuggled into the MVP.

Client-only purchase validation also has piracy risk. Before valuable entitlement enforcement is scaled, evaluate a minimal purchase-verification backend separately. That backend must never receive coordinates, city queries, prayer selections, or DND state.

## Existing and test users

- Debug builds may use an explicit debug-only entitlement override; release builds may not expose it.
- Play license testers use Play's test purchase surfaces.
- If this release is proven to be a signer-compatible upgrade of a previously free public Azan listing, existing users require an explicit grandfathering decision before the paywall ships. The default is not to silently remove previously granted automation.
- A new listing has no grandfathered public cohort.

## Safety and persistence

Trial/lifetime state is product-owned durable data with explicit Room schema and migrations. Entitlement decisions occur before projecting/scheduling future enabled rules. Android effects still occur only after durable commit. Purchase callbacks never call alarm or DND platforms directly; they persist entitlement, then invoke normal coordinator reconciliation.

Trial expiry, purchase, restore, reboot, process death, timezone change, Billing unavailable, and clock rollback require frozen tests. Physical acceptance must prove expiry cannot leave the owned DND rule active and does not touch foreign/global rules.

## Alternatives rejected

1. **Ads:** low-session inventory, privacy/Data Safety expansion, and product-positioning damage.
2. **Subscription:** no recurring service justifies recurring payment.
3. **Voluntary Supporter only:** donation model, weak purchase motivation.
4. **Paid app before download:** simple but prevents OEM proof before payment and creates a high acquisition barrier.
5. **One-prayer free tier:** viable alternative, but owner selected a full one-month trial instead.

## Consequences

- Public production now requires a Billing/entitlement TDD wave and Play product configuration.
- Internal reliability testing may continue before Billing integration.
- Public release must not accidentally ship full automation indefinitely free.
- The privacy claim changes from `no billing` to `no ads/analytics/account`; Play Billing behavior must be reflected accurately in Data Safety and the privacy policy.
