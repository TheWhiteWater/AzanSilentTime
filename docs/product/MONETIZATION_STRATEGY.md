# Monetization strategy and options review

**Status:** owner model selected; implementation pending  
**Date:** 2026-08-09  
**Authority:** [`ADR-0004`](../decisions/ADR-0004-THIRTY-DAY-TRIAL-LIFETIME-UNLOCK.md)

## Executive answer

The selected model is:

> **30 days of complete automation free, then one Lifetime Unlock. No ads and no subscription.**

The initial price hypothesis is **USD 29.99 equivalent**, localized by Google Play and never hard-coded in the APK. The owner-approved range is USD 20–50; USD 29.99 is the starting recommendation, with higher/lower points tested only after conversion evidence.

After expiry, calculated times and settings remain available, but new automatic DND windows require Lifetime Unlock. A window that began before expiry safely reaches its normal EXIT. Configuration is preserved so purchase can restore automation without setup loss.

## Why the previous recommendation sounded free

The earlier recommendation optimized for the current engineering goal: ship a reliable release quickly, gather evidence, and avoid introducing Billing into exact-alarm/DND acceptance. Under that plan the MVP really would be free until a later monetization wave. A voluntary Supporter product would produce some revenue but should be treated as a bridge, not the final business model.

There are therefore two separate decisions:

1. **Release sequencing:** can internal testing begin before monetization code? Yes.
2. **Public business model:** should public users pay, see ads, or receive a limited free tier? This must be decided before production publication.

## Market signal from reviewed competitors

Public Google Play listing badges observed on 2026-08-09:

- broad content products **Muslim Pro** and **Athan** show `Contains ads` and `In-app purchases`;
- focused/private products **Pillars** and **MAWAQIT** did not show those badges in the inspected listing header;
- the small direct auto-silent references **Prayer Mode: Auto Silent** and **Silent Salah** did not show monetization badges in the inspected listing header.

This is not revenue evidence, but it illustrates the product trade-off: ads/IAP commonly accompany high-session content ecosystems, while narrow prayer utilities often remain free or trust-funded. Azan is currently a low-session utility, not a Quran/content ecosystem.

## Options review

### Selected — 30-day full trial plus Lifetime Unlock

Users receive complete five-prayer automation for 30 days after the first successful automation activation. After expiry, times/settings remain visible and new automatic windows require the permanent `lifetime_unlock` purchase. Initial hypothesis: USD 29.99 equivalent.

This provides OEM proof before payment, charges for the actual automation value, avoids ads/subscription, and does not require artificial daily engagement. Its main cost is a larger entitlement/Billing/recovery contract; see ADR-0004.

### Option A — paid app up front

**Example hypothesis:** USD 2.99–4.99 once, before download.

**Strengths**

- earns from every install;
- no billing UI or entitlement state inside the app;
- no ads, analytics, or feature gating;
- simplest privacy story.

**Weaknesses**

- users cannot verify OEM-specific exact-alarm/DND reliability before paying;
- competing prayer apps are often free;
- paid listing creates much more acquisition friction before reviews exist;
- support/refund pressure is higher when behavior varies by OEM.

**Critical Play constraint**

Google Play states that a paid app may become free, but once an app has been offered free it cannot later become paid under the same package; a new package/listing would be required. If paid-up-front is desired, it must be chosen before offering this listing free publicly.

**Best when:** immediate revenue and minimal code matter more than adoption.

### Option B — one-prayer free tier plus Lifetime Pro — alternative not selected

**Free tier**

- all calculated times and transparency;
- all location methods;
- one selected prayer automated forever;
- exact-alarm and DND readiness/test surfaces;
- no time-limited expiry and no ads.

**Lifetime Pro**

- automate all five daily prayers while master automation is running;
- permanent entitlement;
- later convenience features can strengthen value without withholding reliability.

**Strengths**

- users prove the real automation on their own device before paying;
- monetizes the product's defining value rather than attention;
- preserves the privacy/no-ads identity;
- no recurring charge for a predominantly offline utility.

**Weaknesses**

- requires Play Billing, purchase restore, acknowledgement, entitlement persistence, and failure-state testing;
- must never revoke Pro due to a temporary Play outage;
- client-only entitlement is easier to pirate; server verification would add network/backend scope;
- limiting enabled prayer count needs an explicit durable product contract and careful downgrade behavior.

**Best when:** we want both adoption and real revenue.

### Option C — full free core plus voluntary Supporter

**Example hypothesis:** one non-consumable USD 3.99 purchase or several consumable tip amounts.

**Strengths**

- fastest trust and adoption;
- no feature is withheld;
- low reputational risk;
- easy to add after launch.

**Weaknesses**

- low purchase motivation;
- unpredictable revenue;
- users may reasonably treat it as a donation button;
- does not create a durable commercial moat.

**Best when:** the app is a portfolio/community product first and a business second.

### Option D — ads plus paid ad removal

**Possible implementation:** free full app with banner/native ads; one-time `Remove ads` purchase.

**Strengths**

- every active free user can theoretically generate revenue;
- familiar model with no feature limit.

**Weaknesses**

- an automatic DND utility has few app opens and therefore few impressions;
- meaningful ad revenue pushes the product toward engagement tricks and unrelated content;
- adds `INTERNET`, ad SDK supply-chain behavior, consent/region handling, Data Safety declarations, and possible location/device identifier processing;
- damages the concrete `offline/no ads/no tracking` differentiation;
- interstitials would be especially inappropriate around prayer setup; banners add visual clutter for little revenue.

**Illustrative, not a forecast:** 10,000 monthly users × four opens × one impression = 40,000 impressions. At a hypothetical USD 0.50–3.00 eCPM, that is only USD 20–120 gross per month. Actual geography, fill, format, and consent can move this substantially. A low-session utility is structurally weak ad inventory.

**Best when:** the product later becomes a high-session content app—which is currently a non-goal.

### Option E — subscription

**Example:** USD 0.99/month or 9.99/year.

**Strengths**

- recurring revenue;
- funds ongoing services.

**Weaknesses**

- the MVP has no cloud service, premium feed, account, or recurring content cost;
- poor value fit and likely user resentment;
- greater billing/support/churn complexity.

**Best when:** a real recurring service later exists. Not recommended now.

### Option F — mosque/organization sponsorship or white-label

Possible later B2B route: a mosque or organization sponsors a branded/local timetable edition or purchases deployment/support.

This can produce higher-value contracts without consumer ads, but requires mosque timetable authority, distribution/support operations, and likely a separate product boundary. It should not delay the consumer MVP.

## Illustrative unit economics

These are scenario formulas, not forecasts:

| Model | Example per 10,000 relevant users/install opportunities |
|---|---|
| Supporter | 0.5% × USD 3.99 = USD 199.50 gross |
| 30-day trial → Lifetime Unlock | 1% × USD 29.99 = USD 2,999 gross |
| 30-day trial → Lifetime Unlock | 3% × USD 29.99 = USD 8,997 gross |
| 30-day trial → Lifetime Unlock | 5% × USD 29.99 = USD 14,995 gross |
| Ads | 40,000 impressions × USD 0.50–3.00 eCPM = USD 20–120 gross/month |
| Paid upfront | Revenue equals paid installs × listing price, but paid-install conversion is the central unknown |

Google Play service fees depend on region, install timing, transaction type, and enrolled programs. Official 2026 guidance says most fee-paying developers are eligible for 15% or less in relevant programs, but the exact account/region fee must be confirmed rather than hard-coded into projections.

## Recommended execution plan

### Internal testing

Continue the current release-critical UX and reliability work without Billing. Internal testing exists to prove the scheduler, permissions, recovery, and OEM behavior—not pricing.

### Before public production

Implement the selected 30-day app-owned trial and Play Lifetime Unlock. Do not publicly launch full automation indefinitely free, and do not add ads/subscription as a shortcut.

### Billing and entitlement wave

A separate frozen TDD wave must define:

- exact trial start/expiry and post-expiry behavior;
- purchase, pending, cancelled, restore, and acknowledgement states;
- cached permanent entitlement and offline/Play-unavailable behavior;
- upgrade/downgrade reconciliation without leaving DND active or silently corrupting master automation state;
- whether early testers are grandfathered;
- Data Safety/privacy changes;
- client-only validation risk versus a bounded verification backend.

## Selected execution direction

**No ads. No subscription. No public full-free launch by accident.**

Internal testing continues while the app is technically finalized. Before public production, implement the app-owned 30-day trial and Google Play `lifetime_unlock` non-consumable under frozen tests. Use USD 29.99 equivalent as the initial Play price hypothesis.

Listing/signing identity still determines whether legacy public users must be grandfathered; it no longer changes the selected model for new users.

## Official references

- [Set up app prices](https://support.google.com/googleplay/android-developer/answer/6334373?hl=en)
- [One-time products](https://developer.android.com/google/play/billing/one-time-products)
- [Integrate Play Billing](https://developer.android.com/google/play/billing/integrate)
- [Google Play service fees](https://support.google.com/googleplay/android-developer/answer/112622?hl=en)
- [Data Safety requirements](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en)
