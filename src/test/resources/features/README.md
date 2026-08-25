# Magrathea Git executable requirements index

The `.feature` files in this directory are the authoritative source for requirement behavior, classification, and status. This README is a compact inventory derived from their current tags; if it disagrees with a feature file, the feature file wins. All Cucumber runners and validation modes reuse these shared resources.

Each scenario has one repository-unique stable `@REQ-*` identifier, at least one functional/non-functional classification, and exactly one effective implementation status after scenario-level override of a feature-level status. Passing glue, a placeholder, or fixture-only execution cannot promote a requirement.

## Current inventory

- **21 feature files**
- **137 unique requirements**
- **124 functional-tagged / 115 non-functional-tagged requirements** (classifications overlap)
- **211 concrete cases** after expanding Scenario Outlines
- **105 `@implemented-and-validated`**
- **5 `@implemented-not-e2e-validated`**
- **10 `@partial`**
- **1 `@placeholder`**
- **16 `@not-implemented`**
- **0 `@needs-review`**

`REQ-GOV-032.1..032.2`, `REQ-GOV-033.1..033.6`, and `REQ-GOV-034.1..034.8` are distinct source IDs and reconcile without duplicates. `REQ-GOV-030` is now a generic workflow-neutral v3 requirement and is not implemented; `REQ-GOV-035` alone remains partial with a focused IT RED in that feature. `REQ-GOV-036.1` is placeholder, `.2/.3` are partial; `REQ-GOV-037` is not implemented with a focused IT RED; and `REQ-GOV-034.1..034.8` remain not implemented despite syntactic fixture/glue execution. `REQ-REPO-004` and `REQ-SSH-SVC-005/006` are implemented-and-validated for stopped-service vanilla provisioning, external host-socket Git interoperability, and process-level restart persistence; Docker bridge E2E remains narrower unvalidated deployment evidence. `REQ-SSH-SVC-007` is implemented-and-validated only for one query-only authoritative READY route-to-stable-ID admission: the route snapshot intentionally discovers and reads retained `catalog_repository` and `vanilla_repository_provisioning` solely as bounded overlap evidence, observes zero route or identity claims in the no-legacy case, selects `AUTHORITATIVE`, and never selects or falls back to `LEGACY`; the later separate permission query reads only `current_repository_permission_grant`. Negative matrices, hosted-storage execution, and full-listener E2E remain separate. `vanilla-graphical-web.feature` carries the namespace-catalog REST-API requirements `REQ-WEB-010..029` and preserves the accepted target that each Repository is a stable UUID-backed aggregate root. `REQ-WEB-010..017`, `REQ-WEB-019`, `REQ-WEB-021`, `REQ-WEB-024..026`, and `REQ-WEB-028..029` remain implemented-and-validated for their bounded external behavior; that behavior is not Repository aggregate evidence. `REQ-WEB-018`, `REQ-WEB-020`, `REQ-WEB-022`, `REQ-WEB-023`, and `REQ-WEB-027` are partial. For `REQ-WEB-020`, the SPA create forms, live HATEOAS submission, and post-create live reload retain real observed evidence: real-backend Cucumber acceptance is GREEN at 1 scenario/27 steps (`ReqWeb020ManagementAcceptanceHarness` + `ReqWeb020ManagementSteps`), and deployed-browser E2E passes 22/22 (`browser-validation-report.json`, image `magrathea-git:0.1.0-reqweb020-final` `ad0fecf779f6`). The historical independent requirements-quality-reviewer PASS at `f2b3c4b` (baseline `BL-REQWEB020-SPA-UI-v1`, matrix SATISFIED, no findings) remains recorded as bounded SPA/HAL evidence, but `BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1` (SHA-256 `feb69ebaac03517e19a351abc1b05c7dadae0ed235485a37f608ed958cbaeaca`) explicitly supersedes it for aggregate conformance and current requirement status. `REQ-WEB-020` is partial because its REST/HAL/browser creation path does not delegate to the implemented aggregate begin/success-completion core; completed replay, failures/reconciliation, clone/fixed-user/full-listener publication, and aggregate-backed external replacement remain absent. The packaged static-serving, security, and Cucumber integration exercises the real-backend 27-step management acceptance suite; the earlier TEST-ONLY layout-only run (1 scenario/19 steps, packaged-runtime commit `4b8ebb4`; independent visual gate commit `05d3da2`) remains superseded and is not production promotion evidence. For `REQ-WEB-021..029`, historical story-driven commit `01dd03b` retains real RouterFunction/WebTestClient evidence (RED -> GREEN: ReqWeb028 1 undefined -> 13/13 passed; 37 scenarios green across 34 suites; full reactor BUILD SUCCESS), but the architecture-conformance baseline supersedes the earlier blanket status conclusion. `REQ-WEB-022` is partial because stable response behavior is real while aggregate construction and persistence are absent; `REQ-WEB-023` is partial because nested route behavior is real while the stable parent is not persisted as aggregate state; and `REQ-WEB-027` is partial because stable lookup is real while authorization currently uses the owning GroupId rather than the stated RepositoryId-keyed contract. The superseded draft IDs `REQ-WEB-004..009` were removed in the re-author and are reconciled against ADR 0017 (see the ARC42 appendix); they are not part of the 137-requirement inventory.

| Feature file | REQs | Cases | Implemented-and-validated | Implemented-not-e2e-validated | Partial | Placeholder | Not implemented |
| --- | ---: | ---: | --- | --- | --- | --- | --- |
| `cross-repository-integration.feature` | 3 | 3 | — | — | REQ-GOV-036.2, REQ-GOV-036.3 | REQ-GOV-036.1 | — |
| `declarative-policy-yaml-safety.feature` | 3 | 15 | REQ-GOV-025, REQ-GOV-026, REQ-GOV-027 | — | — | — | — |
| `full-git-flow-and-bounded-workflow-variants.feature` | 26 | 34 | REQ-GOV-028, REQ-GOV-029, REQ-GOV-031, REQ-GOV-032.1, REQ-GOV-032.2, REQ-GOV-033.1, REQ-GOV-033.2, REQ-GOV-033.3, REQ-GOV-033.4, REQ-GOV-033.5, REQ-GOV-033.6, REQ-GOV-041 | — | REQ-GOV-035 | — | REQ-GOV-030, REQ-GOV-034.1, REQ-GOV-034.2, REQ-GOV-034.3, REQ-GOV-034.4, REQ-GOV-034.5, REQ-GOV-034.6, REQ-GOV-034.7, REQ-GOV-034.8, REQ-GOV-037, REQ-GOV-038, REQ-GOV-039, REQ-GOV-040 |
| `git-flow-profile-lifecycle.feature` | 4 | 4 | REQ-GOV-014, REQ-GOV-015, REQ-GOV-016, REQ-GOV-017 | — | — | — | — |
| `github-familiar-original-web-navigation.feature` | 3 | 3 | REQ-WEB-001, REQ-WEB-002 | — | REQ-WEB-003 | — | — |
| `governance-git-operational-boundaries.feature` | 3 | 11 | REQ-GOV-018 | — | REQ-GOV-020 | — | REQ-GOV-019 |
| `nested-groups-and-inherited-permissions.feature` | 3 | 3 | REQ-NS-001, REQ-NS-002, REQ-NS-003 | — | — | — | — |
| `pragmatic-cqrs-metadata-behavior.feature` | 3 | 3 | REQ-CQRS-001, REQ-CQRS-002, REQ-CQRS-003 | — | — | — | — |
| `pull-request-lifecycle-and-safe-merge.feature` | 6 | 7 | REQ-PR-001, REQ-PR-002, REQ-PR-003, REQ-PR-004, REQ-PR-005, REQ-PR-006 | — | — | — | — |
| `push-authorization-and-protected-default-branch.feature` | 5 | 6 | — | REQ-PUSH-001, REQ-PUSH-002, REQ-PUSH-003, REQ-PUSH-004, REQ-PUSH-005 | — | — | — |
| `repository-creation-and-browsing.feature` | 5 | 5 | REQ-REPO-001, REQ-REPO-005, REQ-REPO-006, REQ-REPO-002, REQ-REPO-003 | — | — | — | — |
| `repository-governance-profile-lifecycle.feature` | 7 | 7 | REQ-GOV-001, REQ-GOV-002, REQ-GOV-003, REQ-GOV-004, REQ-GOV-005, REQ-GOV-006, REQ-GOV-007 | — | — | — | — |
| `repository-policy-bootstrap-and-protected-main.feature` | 6 | 9 | REQ-GOV-008, REQ-GOV-009, REQ-GOV-010, REQ-GOV-011, REQ-GOV-012, REQ-GOV-013 | — | — | — | — |
| `repository-policy-panel.feature` | 4 | 4 | REQ-GOV-021, REQ-GOV-023, REQ-GOV-024 | — | — | — | REQ-GOV-022 |
| `rest-hal-api-and-safe-problems.feature` | 3 | 6 | REQ-API-001, REQ-API-003 | — | — | — | REQ-API-002 |
| `restricted-ssh-git-services.feature` | 4 | 10 | REQ-SSH-SVC-001, REQ-SSH-SVC-002, REQ-SSH-SVC-003, REQ-SSH-SVC-004 | — | — | — | — |
| `sqlite-operational-boundaries.feature` | 12 | 12 | REQ-SQLITE-001, REQ-SQLITE-002, REQ-SQLITE-003, REQ-SQLITE-004, REQ-SQLITE-005, REQ-SQLITE-006, REQ-SQLITE-007, REQ-SQLITE-008, REQ-SQLITE-009, REQ-SQLITE-010, REQ-SQLITE-011, REQ-SQLITE-012 | — | — | — | — |
| `ssh-public-key-identity.feature` | 4 | 6 | REQ-SSH-ID-001, REQ-SSH-ID-002, REQ-SSH-ID-003, REQ-SSH-ID-004 | — | — | — | — |
| `stateless-local-and-oidc-security.feature` | 8 | 38 | REQ-AUTH-001, REQ-AUTH-002, REQ-AUTH-003, REQ-AUTH-004, REQ-AUTH-005, REQ-AUTH-006, REQ-SEC-001, REQ-REACTIVE-001 | — | — | — | — |
| `vanilla-git-over-ssh.feature` | 5 | 5 | REQ-REPO-004, REQ-SSH-SVC-007, REQ-SSH-SVC-008, REQ-SSH-SVC-005, REQ-SSH-SVC-006 | — | — | — | — |
| `vanilla-graphical-web.feature` | 20 | 20 | REQ-WEB-010, REQ-WEB-011, REQ-WEB-012, REQ-WEB-013, REQ-WEB-014, REQ-WEB-015, REQ-WEB-016, REQ-WEB-017, REQ-WEB-019, REQ-WEB-021, REQ-WEB-024, REQ-WEB-025, REQ-WEB-026, REQ-WEB-028, REQ-WEB-029 | — | REQ-WEB-018, REQ-WEB-020, REQ-WEB-022, REQ-WEB-023, REQ-WEB-027 | — | — |

Detailed mapping, observed evidence boundaries, and links to every scenario are in [`docs/arc42/appendix-requirements.adoc`](../../../../docs/arc42/appendix-requirements.adoc).
