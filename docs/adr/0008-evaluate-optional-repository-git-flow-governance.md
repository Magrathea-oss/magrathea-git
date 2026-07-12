# ADR 0008 — Evaluate optional repository Git Flow governance

## Status
Proposed

Review state: Deferred — Needs Review. The mode is disabled by default and is not implemented.

## Context
Some repositories may want a Git Flow-style policy with production and development branches plus feature, release, and hotfix lifecycles. Git Flow is contextual and often unsuitable for continuous delivery, so it must not become a server-wide default. Its apparent branch vocabulary does not settle the authorization, pull-request, merge, tag, multi-ref update, override, and raw-push semantics needed for safe server enforcement.

## Decision
Evaluate Git Flow as a future optional, repository-scoped governance mode. Keep it disabled by default. Do not implement or advertise support until its behavior is agreed through requirements and a later accepted decision.

The evaluation may use provisional vocabulary for a production branch, development branch, feature branches, release branches, hotfix branches, naming patterns, and version tags. The classic Git Flow transitions are reference material, not accepted Magrathea Git requirements.

Before acceptance, define at least:
- how branches are classified and how ambiguous names, renames, and default-branch changes behave;
- legal origins and targets for starting, publishing, finishing, abandoning, and deleting each branch class;
- whether transitions require server-mediated pull requests or may occur through raw pushes;
- required reviews or checks, permitted merge strategies, tag type and creation, branch deletion, and back-merge behavior;
- whether a finish operation requires an atomic multi-ref update and how expected old object IDs detect races;
- rules for force pushes, concurrent releases and hotfixes, maintenance branches, existing nonconforming repositories, and forks;
- emergency override, authorization, reauthorization, and audit behavior; and
- safe enable, disable, and reconfiguration behavior while lifecycle branches exist.

Preserve a future enforcement seam as a repository governance policy evaluated for every affected ref in receive-pack, after stable repository resolution and with execution-time authorization. UI or pull-request validation alone is insufficient because clients can push directly. Keep governance configuration in application metadata behind behavior-focused ports, independent of SQLite and SSH transport details.

This proposal does not select domain types, configuration schema, branch names, enforcement rules, or a delivery phase. The archived git-flow AVH tool provides vocabulary only and is not a runtime dependency.

## Consequences
Repositories retain unrestricted behavior except for separately accepted baseline protection policies. No Git Flow implementation claim can be made from this proposal. Future enforcement can cover both web-mediated and SSH push paths without embedding policy in transport or persistence adapters.

Agreement will require behavior scenarios covering each transition, failure, race, and override. Receive-pack enforcement may increase push complexity, especially for multi-ref operations and user-facing rejection diagnostics.

## Alternatives Considered
- Enable Git Flow globally or by default: rejected because it is not appropriate for every delivery model and its semantics are unresolved.
- Implement the classic model exactly as described by a tool or article: rejected because those descriptions do not define Magrathea Git authorization, PR, tagging, race, and override behavior.
- Enforce only in the web UI or pull-request flow: rejected because direct receive-pack updates would bypass policy.
- Permanently exclude repository governance: not selected because optional demand may justify it after requirements are established.

## Evidence
- `/home/paperboy/.llm-wiki/wiki/concepts/git-flow-repository-governance.md`
- `/home/paperboy/.llm-wiki/wiki/analyses/magrathea-git-domain-research-and-mvp-model.md`

## Related ADRs
- [ADR 0004](0004-separate-metadata-and-git-storage-authority.md)
- [ADR 0005](0005-restrict-ssh-to-public-key-git-service-dispatch.md)
