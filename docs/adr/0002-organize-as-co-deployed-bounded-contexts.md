# ADR 0002 — Organize the initial system as co-deployed bounded contexts

## Status
Proposed — Needs Review

## Context
The required capabilities span identity, nested namespaces, Git storage and protocol execution, SSH transport, pull requests, and a web experience. Independent services would add distributed-operational cost before scale and deployment requirements are known, while an undifferentiated codebase would blur ownership and make later extraction difficult.

## Decision
Define these explicit boundaries:
- Identity and Access;
- Namespace Catalog;
- Git Repository Service;
- Repository Governance;
- SSH Transport;
- Code Review; and
- Web Experience/BFF.

For the initial topology, co-deploy them in one Java 21/Spring Boot 4 process and integrate them through in-process application ports. Each boundary owns its model and rules; no boundary reaches into another boundary’s internals. Design boundaries to remain extractable, without committing to later service extraction.

The Namespace Catalog owns stable identities and canonical paths for arbitrary-depth groups. Code Review owns pull request lifecycle and merge orchestration, while Git Repository Service remains responsible for hosted-repository Git refs and objects. As accepted by ADR 0008, Repository Governance owns declarative profile, binding, compilation, conformance, and evaluation semantics.

## Consequences
The initial system avoids network and distributed-transaction overhead between contexts. Boundary contracts and ownership still require architectural enforcement. A single process is a shared failure and scaling unit. Physical deployment, high availability, and extraction criteria remain undecided.

## Alternatives Considered
- Independent services from the outset: deferred because operational and scaling evidence is absent.
- A layered monolith without domain boundaries: rejected because ownership and extraction seams would be unclear.

## Evidence
- [C4 workspace](../c4/workspace.dsl)
- `/home/paperboy/.llm-wiki/wiki/analyses/magrathea-git-domain-research-and-mvp-model.md`

## Related ADRs
- [ADR 0008](0008-evaluate-optional-repository-git-flow-governance.md)
