# Magrathea Git executable requirements backlog

These shared feature files are the single Gherkin source for all Cucumber runners and validation modes. Runner-specific copies must not be created.

Every scenario has a stable `@REQ-*` identifier, a functional and/or non-functional classification, and an explicit current evidence status. Repository Governance scenarios inherit `@not-implemented` from their feature and have no glue or implementation evidence. Status must change only after relevant semantic implementation and validation evidence exists; status-code-only checks must use `@protocol-smoke` and cannot upgrade a requirement.

The accepted, planned Repository Governance backlog is split by living-documentation concern:

- `repository-governance-profile-lifecycle.feature` — deliberate exact selection, catalog order, public-engine parity, immutable publication/customization, and the R1 family/upgrade rules;
- `repository-policy-bootstrap-and-protected-main.feature` — typed safe bootstrap and protected-main receive-pack/approved-PR enforcement;
- `git-flow-profile-lifecycle.feature` — representative feature, release, and hotfix behavior supplied by the first-party YAML profile;
- `governance-git-operational-boundaries.feature` — durable/rebuildable private authority, tenant isolation, and fail-closed corruption behavior;
- `repository-policy-panel.feature` — selection, preview, semantic diff, conformance freshness, history, and audit journeys;
- `declarative-policy-yaml-safety.feature` — strict YAML safety, deterministic compilation, and bounded failure behavior.

The baseline repository, SSH push, pull-request, and CQRS features remain dependencies rather than being duplicated. In particular, baseline current authorization, expected-object-ID race checks, approval/check freshness, and conditional ref updates still apply to governed commands. `REQ-REPO-001` now depends on `REQ-GOV-001` and no longer describes a newly cataloged repository as writable before policy bootstrap.

## Product terms still needing decisions

The scenarios deliberately avoid inventing unresolved semantics:

- named role vocabulary, action mappings, permission overrides, visibility, and administrator/governance-authority semantics;
- namespace collision, move, redirect, deletion/recreation, name-reuse, and import continuity behavior;
- web login and administrator bootstrap;
- exact baseline and `magrathea:classic` protections beyond their published YAML;
- fine-grained `magrathea:git-flow` branch names, default branch, lifecycle origins, release/hotfix update and overlap rules, approval/check counts, merge strategy, tag form/signing, source deletion, support branches, forks, and break glass;
- profile signing/key lifecycle, audit retention/tamper controls, Governance Git storage schema and maintenance procedures;
- numeric parser/compiler/evaluator limits, scheduler capacity, backup/restore objectives, RPO/RTO, and availability targets;
- measurable responsive, accessibility, browser, localization, performance, contention, and “GitHub-familiar” acceptance criteria.

Scenarios whose acceptance depends directly on these choices carry `@needs-review`. The accepted R1 boundaries are not deferred: every new repository deliberately selects a lifetime profile family and exact immutable version/hash before writability; only explicit conformant same-family upgrades are allowed; Git Flow, protected-main-via-PR, and classic are first-party YAML compiled by the same public engine; and Governance Git is private application persistence. All of that behavior remains `@not-implemented`.
