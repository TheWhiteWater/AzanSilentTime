# ADR-0001 — Clean Kotlin Rebuild

**Status:** accepted  
**Date:** 2026-08-09

## Context

The legacy repository uses Java, RxJava, Retrofit prayer APIs, direct ringer-mode changes, a foreground service, old AlarmManager code, Gradle 6-era tooling, and application ID `nz.co.redice.demoservice`. Its core product intent remains useful, but its implementation conflicts with current Android policy and the reusable ModeKit runtime.

## Decision

Rebuild the current branch from a clean Kotlin/Compose application while preserving legacy implementation only in Git history and tag `legacy-2020-final`.

The new application uses Kotlin, Compose, Coroutines/Flow, Room, Hilt, JDK 17, compile/target SDK 36, and min SDK 26. Production package identity is `nz.co.redice.azansilenttime`; signer and upgrade compatibility remain release-gate questions.

## Consequences

No Java/RxJava/Retrofit/foreground-service/ringer-mode implementation is migrated. Behavioral lessons may become frozen tests. A debug build is not claimed as an upgrade to a previously distributed APK until signing ownership is proven.
