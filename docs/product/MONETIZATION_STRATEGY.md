# Monetization strategy

**Status:** proposed owner decision  
**Date:** 2026-08-09

## Recommendation

Launch Azan Silent Time as a **free, no-ad, no-subscription, privacy-first utility**. Do not add an advertising SDK to the release candidate. Preserve the option to add a **single optional one-time Google Play Supporter purchase** after the core release has real usage evidence.

The prayer-time calculation, five prayer switches, offline city index, exact scheduling, recovery, and owned alarms-only DND behavior must not be purchase-gated. Reliability and safety are not premium features.

## Why advertising is a poor fit

Advertising would directly weaken the product's strongest differentiation:

- the application currently has no `INTERNET` permission and does not transmit location or city searches;
- an ad SDK adds network behavior, consent/Data Safety work, SDK supply-chain risk, visual noise, and failure states unrelated to the utility;
- a prayer-focus/DND utility is opened briefly, producing few useful ad impressions until it has substantial scale;
- competitors already use `privacy first` and `no ads` as trust signals, while Azan can substantiate those claims technically.

Ads could be reconsidered only after measured scale demonstrates meaningful revenue potential and the owner explicitly accepts the privacy/product-positioning change. They are not a silent default.

## Why not a subscription

The MVP has no cloud service, continuously refreshed paid content, account, or expensive recurring operation. A subscription would not match the value delivered and would create avoidable resentment and billing support work.

## Why not paid-up-front for the first listing

A paid app is technically simple, but it raises the acquisition barrier before product-market evidence exists. More importantly, Google Play states that once an app has been offered for free, that same package cannot later be changed to paid; charging up front therefore needs to be decided before publication and is difficult to reverse without a new package/listing.

Given the unresolved legacy listing/signing identity, a paid-up-front decision should not be coupled to the current release-readiness wave.

Official reference: [Set up your app's prices](https://support.google.com/googleplay/android-developer/answer/6334373?hl=en).

## Proposed staged model

### Stage 1 — release and trust

- Free download.
- No ads, subscription, account, analytics, or billing SDK.
- Use aggregate Play Console acquisition, stability, retention, and review signals rather than adding an analytics SDK.
- Validate that exact-alarm/DND setup and recovery work for real users.

### Stage 2 — optional lifetime Supporter

After the release is stable, test one non-consumable Play one-time product such as `supporter_lifetime`:

- one payment, localized by Play;
- suggested starting hypothesis: approximately USD 3.99 equivalent, adjusted after store feedback;
- core automation remains identical for purchasers and non-purchasers;
- recognition may be limited to a Supporter acknowledgement and later convenience extras;
- purchase failure or Play unavailability never blocks local automation.

Google defines a non-consumable one-time product as a permanent benefit associated with the user's account. Use the then-current supported Play Billing Library; official 2026 documentation requires Billing Library 8+ for new releases/updates after 2026-08-31 and currently demonstrates 9.1.0.

Official references:

- [One-time products](https://developer.android.com/google/play/billing/one-time-products)
- [Integrate Play Billing](https://developer.android.com/google/play/billing/integrate)

### Stage 3 — one-time Pro only if users request convenience features

Potential permanent convenience value—not reliability gating—could include:

- home-screen widget;
- global pause/resume that preserves individual prayer selection;
- per-prayer durations;
- multiple saved location profiles;
- richer future-day preview;
- optional appearance choices.

Do not promise or build these for monetization before usage and support evidence exists.

## Billing guardrails if Stage 2 is approved

- Google Play Billing only; no Stripe/external checkout for in-app digital value.
- No subscription unless the product later gains a genuine recurring service.
- Restore/query purchases on foreground and acknowledge purchases within the Play lifecycle.
- Follow Google's recommendation for server verification before valuable entitlements are introduced. A client-only supporter acknowledgement may be acceptable as a bounded low-value experiment, but must not protect safety-critical behavior.
- Keep billing isolated so the offline scheduler and DND runtime have no dependency on Play availability.
- Update privacy/Data Safety and test no-Play/offline behavior before release.

## Decision still required

Before Play publication, the owner must choose one:

1. **Recommended:** free/no ads now; optional one-time Supporter later.
2. Paid up front from first publication.
3. Explicitly accept an ad-supported privacy expansion.

Absent an explicit change, option 1 is the release assumption.
