# ADR-0002 — ModeKit Artifact Boundary

**Status:** accepted  
**Date:** 2026-08-09

## Context

Azan must prove real reuse, not become another application module inside the ModeKit monorepo. Direct source inclusion would conceal accidental internal API usage and prevent independent versioning.

## Decision

Azan consumes ModeKit only through Maven coordinates pinned to one explicit version. Initial development uses Maven Local; release and CI use the same coordinates from a controlled registry.

Forbidden mechanisms are relative `includeBuild`, project dependencies to a ModeKit checkout, external `srcDir`, symlinks, and copied toolkit implementation source.

Prayer calculation and stable prayer-rule projection remain in this repository. The only accepted ModeKit change for the product is a generic, independently tested capability such as `AbsoluteWindowTrigger`.

## Compatibility policy

- Azan pins one ModeKit version; dynamic versions are forbidden.
- Upgrades require Azan verification and migration review.
- No access to ModeKit internal packages is accepted as API.
- Published POM metadata must carry transitive dependencies.
- ModeKit removal from the developer machine after artifact resolution must not affect compilation from a warm dependency cache.

## Consequences

ModeKit can evolve and publish independently. Azan owns adaptation at the library boundary. Local setup requires publishing the selected ModeKit version before the first build until a shared registry exists.
