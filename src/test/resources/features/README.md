# Magrathea Git executable requirements index

The `.feature` files in this directory are the authoritative source for requirement behavior, classification, and status. This README is only a compact inventory derived from their tags; if it disagrees with a feature file, the feature file wins. All Cucumber runners and validation modes must reuse these shared feature resources rather than create runner-specific copies.

Each scenario has one stable `@REQ-*` identifier, a functional and/or non-functional classification, and exactly one effective implementation-status tag. A status declared on a feature applies to its scenarios unless a scenario declares its own status. Change status only when semantic implementation and validation evidence supports the change. A status-code-only check must use `@protocol-smoke` and cannot upgrade a requirement.

## Current inventory

As derived from the current feature tags:

- **18 feature files**
- **84 unique requirements**
- **71 functional-tagged requirements / 71 non-functional-tagged requirements** (classifications overlap)
- **158 concrete cases** after expanding Scenario Outlines
- **66 `@implemented-and-validated`**: `REQ-AUTH-001`, `REQ-AUTH-002`, `REQ-AUTH-003`, `REQ-AUTH-004`, `REQ-AUTH-005`, `REQ-API-001`, `REQ-API-003`, `REQ-CQRS-001`, `REQ-CQRS-002`, `REQ-CQRS-003`, `REQ-GOV-001`, `REQ-GOV-002`, `REQ-GOV-003`, `REQ-GOV-004`, `REQ-GOV-005`, `REQ-GOV-006`, `REQ-GOV-007`, `REQ-GOV-008`, `REQ-GOV-009`, `REQ-GOV-010`, `REQ-GOV-011`, `REQ-GOV-012`, `REQ-GOV-013`, `REQ-GOV-014`, `REQ-GOV-015`, `REQ-GOV-016`, `REQ-GOV-017`, `REQ-GOV-018`, `REQ-GOV-021`, `REQ-GOV-023`, `REQ-GOV-024`, `REQ-GOV-025`, `REQ-GOV-026`, `REQ-GOV-027`, `REQ-GOV-028`, `REQ-GOV-029`, `REQ-GOV-030`, `REQ-GOV-031`, `REQ-GOV-032`, `REQ-GOV-033`, `REQ-GOV-034`, `REQ-NS-001`, `REQ-NS-002`, `REQ-NS-003`, `REQ-PR-001`, `REQ-PR-002`, `REQ-PR-003`, `REQ-PR-004`, `REQ-PR-005`, `REQ-PR-006`, `REQ-REACTIVE-001`, `REQ-SEC-001`, `REQ-REPO-001`, `REQ-REPO-002`, `REQ-REPO-003`, `REQ-SQLITE-001`, `REQ-SQLITE-002`, `REQ-SQLITE-003`, `REQ-SSH-ID-001`, `REQ-SSH-ID-002`, `REQ-SSH-ID-003`, `REQ-SSH-ID-004`, `REQ-SSH-SVC-001`, `REQ-SSH-SVC-002`, `REQ-SSH-SVC-003`, `REQ-SSH-SVC-004`
- **5 `@implemented-not-e2e-validated`**: `REQ-PUSH-001`, `REQ-PUSH-002`, `REQ-PUSH-003`, `REQ-PUSH-004`, `REQ-PUSH-005`
- **1 `@partial`**: `REQ-GOV-020`
- **12 `@not-implemented`**: every other requirement listed below
- **0 requirements with a `needs-review` status**

| Feature file | `@implemented-and-validated` IDs | `@implemented-not-e2e-validated` IDs | `@partial` IDs | `@not-implemented` IDs |
| --- | --- | --- | --- | --- |
| `declarative-policy-yaml-safety.feature` | `REQ-GOV-025`–`REQ-GOV-027` | — | — | — |
| `full-git-flow-and-bounded-workflow-variants.feature` | `REQ-GOV-028`–`REQ-GOV-034` | — | — | `REQ-GOV-035–REQ-GOV-040` |
| `git-flow-profile-lifecycle.feature` | `REQ-GOV-014`–`REQ-GOV-017` | — | — | — |
| `github-familiar-original-web-navigation.feature` | — | — | — | `REQ-WEB-001`–`REQ-WEB-003` |
| `governance-git-operational-boundaries.feature` | `REQ-GOV-018` | — | `REQ-GOV-020` | `REQ-GOV-019` |
| `nested-groups-and-inherited-permissions.feature` | `REQ-NS-001`–`REQ-NS-003` | — | — | — |
| `pragmatic-cqrs-metadata-behavior.feature` | `REQ-CQRS-001`–`REQ-CQRS-003` | — | — | — |
| `pull-request-lifecycle-and-safe-merge.feature` | `REQ-PR-001`–`REQ-PR-006` | — | — | — |
| `push-authorization-and-protected-default-branch.feature` | — | `REQ-PUSH-001`–`REQ-PUSH-005` | — | — |
| `repository-creation-and-browsing.feature` | `REQ-REPO-001`–`REQ-REPO-003` | — | — | — |
| `repository-governance-profile-lifecycle.feature` | `REQ-GOV-001`–`REQ-GOV-007` | — | — | — |
| `repository-policy-bootstrap-and-protected-main.feature` | `REQ-GOV-008`–`REQ-GOV-013` | — | — | — |
| `repository-policy-panel.feature` | `REQ-GOV-021`, `REQ-GOV-023`, `REQ-GOV-024` | — | — | `REQ-GOV-022` |
| `rest-hal-api-and-safe-problems.feature` | `REQ-API-001, REQ-API-003` | — | — | `REQ-API-002` |
| `restricted-ssh-git-services.feature` | `REQ-SSH-SVC-001`–`REQ-SSH-SVC-004` | — | — | — |
| `sqlite-operational-boundaries.feature` | `REQ-SQLITE-001`–`REQ-SQLITE-003` | — | — | — |
| `ssh-public-key-identity.feature` | `REQ-SSH-ID-001`–`REQ-SSH-ID-004` | — | — | — |
| `stateless-local-and-oidc-security.feature` | `REQ-AUTH-001`–`REQ-AUTH-005`, `REQ-REACTIVE-001`, `REQ-SEC-001` | — | — | — |
