# Approved-change receipt — no-login visual preview

- Receipt ID: `BL-REQWEB-VISUAL-NO-LOGIN-PREVIEW-v1`
- Parent implementation baseline: `BL-REQWEB-FORGE-UX-V3-APPROVAL-v1`
- Existing behaviors under visual inspection: `REQ-WEB-003`, `REQ-WEB-020`
- Recorded: 2026-08-27
- Status: approved test-only visual-validation boundary

## Bounded user direction

> posticipa tutte le funzionalità legate alla sicurezza per il momento, i primi test visivi voglio farli senza authenticazione
>
> procedi, mi serve solo per velocizzare i test visivi

English interpretation: postpone new security-related functionality for now and provide a no-login path solely to accelerate the first visual tests.

## Approved scope

- Defer new authentication and authorization feature slices, including the proposed changed-principal and changed-parent idempotency work.
- Preserve all already implemented LOCAL/OIDC authentication and authorization behavior. Do not delete, weaken, bypass, or reclassify that production behavior.
- Provide or validate a test-only browser preview in which the tester enters no credentials and performs no login interaction.
- Keep the protected backend authenticated out of band at the test proxy boundary when real backend data is required.
- Use real HAL responses and real SQLite/JGit-backed state for live visual inspection; do not fabricate repository rows, counts, or capabilities.
- Keep credentials and bearer values out of production bundles and static assets. A preview proxy may acquire, refresh, and attach a short-lived credential server-side without changing the content-hashed frontend bundle.
- Retain the existing Magrathea visual identity and truthful live, derived-live, and planned/inert distinctions.

## Visual validation boundary

The accelerated preview should establish, at minimum:

1. direct opening of the preview URL without a browser login or credential prompt;
2. successful rendering of real group, subgroup, repository, code, commit, file, and pull-request data already supported by the deployed backend;
3. desktop `1440x900` and narrow `390x844` screenshots;
4. trusted pointer and keyboard interaction for available destinations;
5. Back, Forward, reload, and direct-open behavior for canonical routes;
6. no related browser-console error or failed required network request;
7. planned widgets remain inert, number-free, and explicitly labelled `Planned`;
8. no credential, bearer value, or secret appears in a static asset, screenshot, report, URL, response body, or browser-visible diagnostic.

## Explicit exclusions

This boundary does not:

- make the production API anonymous;
- validate authentication, authorization, login, logout, credential exchange, token expiry, or security failure behavior;
- complete or promote any deferred security requirement;
- prove packaged production deployment unless a new package is actually built and deployed;
- turn a test-only proxy into a supported production component;
- upgrade the overall partial status of `REQ-WEB-003` or `REQ-WEB-020` without their complete requirement evidence.

## Completion evidence

The task may be reported complete only with a pinned preview boundary, exact URL, immutable asset identities, real-response evidence, viewport screenshots, trusted interaction results, console/network results, and an explicit statement that backend authentication remains enabled outside the browser interaction.
