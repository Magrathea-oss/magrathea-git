# ADR 0001 — Adopt the Phase 1 platform and product architecture constraints

## Status
Accepted

## Context
Magrathea Git is a self-hosted Git collaboration server. The user has fixed the principal platform and product capabilities for Phase 1.

## Decision
Use Java 21 and Spring Boot 4 with reactive application orchestration.

Provide:
- Git fetch and push over SSH using the fixed transport username `git`;
- pull requests;
- arbitrary-depth, GitLab-like groups and repository namespaces; and
- an original web interface with GitHub-familiar information architecture and interactions.

“GitHub-familiar” does not permit copying proprietary assets, source code, or protected trade dress.

## Consequences
All further design and dependency choices must support Java 21 and Spring Boot 4. Namespace, authorization, Git transport, code-review, and web concerns are first-class architecture concerns rather than optional integrations.

## Alternatives Considered
- Other JVM or framework versions: rejected because they conflict with explicit constraints.
- A Git-only server without code review or namespace hierarchy: rejected because it omits required capabilities.

## Evidence
- [C4 workspace](../c4/workspace.dsl)
- `/home/paperboy/.llm-wiki/wiki/analyses/magrathea-git-domain-research-and-mvp-model.md`
