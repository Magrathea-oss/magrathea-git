# Baseline receipt — BL-COMPLETE-FORGE-GAP-v1

Stable ID: `BL-COMPLETE-FORGE-GAP-v1`
Date: 2026-08-22
Owner: bdd-java-planner
Preceding milestone: REQ-WEB-003 template/UX correction accepted at revision `ac0088f`.

## Initial user intent (verbatim, bounded)

> "inoltre finito il template mi serve analizzare quali requisiti mancano ancora per renderla un esperienza completa gitlab/github vanno escluse solo le funzionalità packamge manager/ci per le quali ci saranno integrazione con tool esterni tipo nexus/jenkins"

## Approved interpretation

Analyze the requirements still missing for Magrathea Git to provide a complete modern Git forge experience comparable in capability breadth and interaction quality to GitHub and GitLab, while retaining original Magrathea branding and product semantics. Vendor products are reference sources, not normative models and not branding or trade-dress targets.

Every relevant forge capability family is in analysis scope except an internally implemented package/artifact registry and an internally implemented CI execution engine. Those two capability families must instead be represented by explicit external-integration requirements for Nexus-like artifact repositories and Jenkins-like CI systems.

## Acceptance criteria

- `AC-GAP-1` — Produce a source-backed capability inventory covering the complete forge journey: onboarding and identity, groups/organizations, repositories and Git transport, code browsing and history, branches/tags/releases, issues/planning, pull/merge requests and review, collaboration/content, discovery/search, notifications/activity, permissions/security/audit, administration/operations, migration/import/export, APIs/webhooks/integrations, and relevant quality attributes.
- `AC-GAP-2` — Map every capability family to existing repository requirement IDs and current evidence using honest statuses: `implemented-and-validated`, `implemented-not-e2e-validated`, `partial`, `config-only`, `placeholder`, `absent`, or `not-implemented`. Routes, DTOs, placeholders, hardcoded responses, and smoke-only checks are not completion evidence.
- `AC-GAP-3` — Identify missing, ambiguous, contradictory, stale, or insufficiently evidenced requirements and propose bounded candidate requirement groups, dependencies, security/architecture decisions, and implementation priority. Candidate requirements remain non-normative until accepted into Gherkin.
- `AC-GAP-4` — Exclude built-in package/artifact/container registry behavior and built-in CI runner/orchestrator/pipeline execution behavior. Instead identify the complete external integration contract needed for Nexus-like and Jenkins-like tools, including configuration, authentication/authorization, event delivery, status/deep-link presentation, failure/retry behavior, audit, secret handling, and lifecycle boundaries.
- `AC-GAP-5` — Distinguish product completeness from vendor parity: preserve original Magrathea identity and deliberate architecture/domain differences; do not import vendor-specific semantics without an explicit product decision.
- `AC-GAP-6` — Produce a prioritized gap matrix suitable for subsequent user approval and Gherkin backlog authoring, without implementing production behavior in this analysis milestone.

## Quality constraints

- Use current, attributable GitHub/GitLab documentation and current Magrathea Git Gherkin/ARC42/implementation evidence.
- Reconcile against every configured production feature root; do not rely on stale wiki status claims.
- Separate functional gaps from security, resilience, operability, performance, accessibility, migration, and compliance gaps.
- Mark unresolved product decisions explicitly; do not invent certainty.
- Generated artifacts and reports are written in English.
- No dataset work: this is requirements/domain/documentation analysis, not a javaspec training slice.

## Explicit exclusions

- Implementation of any missing capability.
- An internal package manager, package registry, artifact repository, or container registry.
- An internal CI engine, CI runner fleet, pipeline scheduler, or job execution runtime.
- Copying GitHub/GitLab branding, assets, trade dress, or vendor-specific product identity.
- Declaring legal, licensing, security, or regulatory compliance without named evidence and human approval.

## Deliverables

1. Updated wiki research and capability taxonomy from `bdd-java-domain-expert`.
2. A requirement-to-capability gap matrix against current Gherkin and evidence.
3. A documented external integration boundary for Nexus-like and Jenkins-like tools.
4. Prioritized candidate requirement families and dependency/decision gates.
5. Independent requirements-quality review bound to this baseline.
