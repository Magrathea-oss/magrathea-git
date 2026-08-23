# Requirements change receipt — restore Repository aggregate conformance

- Baseline ID: `BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1`
- Recorded: 2026-08-23
- Starting revision: `65f113fec1fe194129f41b29373db054da3202e4`
- Owning bounded context: Namespace Catalog
- Status: approved architecture clarification and truthful-status correction; production remediation requires the bounded decisions below

## Bounded user input

> l'aggregate repository doveva essere la scelta progettuale, non ho capito perchè si è deviato

## Clarification

`Repository` as a Namespace Catalog aggregate root is already the accepted design. It is not an unresolved optional model and does not require a replacement architecture decision.

ADR-0017, accepted at commit `e7724a583719e4f0cbfbef62e474af6273073b3f`, states that a catalog repository:

- is an aggregate root with stable repository UUID identity;
- owns immutable v0.1 parent `GroupId` and admitted repository name/slug;
- owns immutable `RepositoryKind`;
- owns the catalog lifecycle transition between `RECOVERY_REQUIRED` and `READY`;
- owns neither Identity and Access grants nor Git objects/refs; and
- is persisted through a current-state repository, while creation recovery uses a separate WAL/idempotency/exact-result store.

No superseding ADR or explicit user approval replaced this design.

## Confirmed deviation

Architecture archaeology is recorded in the canonical wiki analysis `analyses/repository-aggregate-architecture-deviation-in-magrathea-git.md`, SHA-256 `c0aaf041e028e4432dd00cc0b5c7af93f05c9824d0583044c51a5a51c1ded56c`, with source ledger `SRC-2026-08-23-039`, SHA-256 `4cdcc4ff8d06b23ad574e2ae63bf4eee1e29f002850a5461a6259a7a1add5c39`.

The aggregate was accepted but never realized:

1. Legacy path-keyed `RepositoryRow` and `catalog_repository` storage predate ADR-0017 (`567edac`).
2. `Group` was correctly introduced through javaspec generation and pure-domain slices (`a963c10`, `a636e1c`, `38f850e`).
3. Repository REST production commit `1fb9353` reused the legacy row and added application DTOs without changing `namespace-catalog-domain`; its commit message states that Gherkin was still pending.
4. Repository Gherkin arrived afterward (`2ed7bdb`) and continued to declare every repository an aggregate root.
5. The later acceptance RED (`01dd03b`) proved missing Cucumber glue, not absent production behavior.
6. Subsequent checks corrected authorization, HATEOAS and concealment but did not exercise aggregate construction, kind, catalog state, stable-parent persistence, or online creation recovery.
7. No reachable or unreachable inspected Git object contains a Namespace Catalog domain `Repository`, `RepositoryId`, or `RepositoryKind` implementation.

This is an implementation and review-process deviation, not an accepted deliberate difference.

## Current misplaced or absent semantics

- Identity: raw `UUID`, generated in application services and constrained by SQLite.
- Name: raw `String`, validated at the HTTP boundary rather than by a domain value.
- Canonical path: concatenated in application orchestration.
- Parent: used as `GroupId` for the request but persisted only as legacy `group_path` text and re-resolved later.
- Shared sibling uniqueness: correctly enforced by a transactional SQLite reservation, but not entered from an admitted Repository aggregate.
- Kind: absent from the catalog aggregate and schema.
- Catalog state `RECOVERY_REQUIRED`/`READY`: absent from the catalog aggregate and schema.
- Aggregate transition: absent.

## Immediate status correction

Externally useful behavior must be retained, but it must not serve as aggregate-conformance evidence.

The following declared requirements require downgrade to `@partial` until the accepted domain and persistence contract is realized:

- `REQ-WEB-020`: live forms and HAL behavior are real, but the current POST creates catalog metadata rather than a complete hosted VANILLA repository with immutable kind, grants, UUID-only Git provisioning, lifecycle state and recovery.
- `REQ-WEB-022`: stable UUID response and parent-scoped behavior are real, but no Repository aggregate is constructed or persisted.
- `REQ-WEB-023`: nested placement/path behavior is real, but immutable parent is not persisted as aggregate state.
- `REQ-WEB-027`: stable-ID lookup occurs before access, but current read authorization is resolved against the owning `GroupId`, not against a RepositoryId-keyed ACL contract as the scenario says.

`REQ-WEB-021`, `REQ-WEB-024..026`, `REQ-WEB-028`, and `REQ-WEB-029` retain real bounded external behavior. Their status is not aggregate evidence and need not be weakened solely because the aggregate is absent.

Expected inventory after the four truthful downgrades: 93 `implemented-and-validated`, 5 `implemented-not-e2e-validated`, 10 `partial`, 1 `placeholder`, and 16 `not-implemented`, across the same 125 IDs and 199 pickles.

## Required bounded decisions before production remediation

The aggregate decision itself is settled. Only these subordinate contracts remain to be approved:

1. closed `RepositoryKind` catalogue beyond the explicitly accepted `VANILLA` value, including how governed repositories are classified without duplicating governance bindings;
2. admitted repository-name value and compatibility grammar;
3. RepositoryId-keyed authorization contract and provenance of inherited Group grants;
4. migration treatment of legacy rows whose kind/state/parent identity cannot be established authoritatively—never silently infer `VANILLA` or `READY`.

Recommended defaults for review:

- `RepositoryKind` distinguishes `VANILLA` from `GOVERNED`; detailed governed family/version remains Repository Governance authority.
- A dedicated repository-name value initially preserves the already executable `[A-Za-z0-9][A-Za-z0-9._-]{0,99}` compatibility grammar.
- Applications authorize a resolved stable `RepositoryId`; the Identity and Access ACL may return direct or inherited grant provenance, while owning `GroupId` is context rather than authorization identity.
- Unclassified legacy rows remain a separate migration-boundary document/read path and cannot be admitted as aggregate state until authoritative classification succeeds.

## Remediation and replacement constraints

- Pure-domain work is Spec BDD/javaspec-owned. Because the production subject and specification are both absent, the first slice must begin with `javaspec describe`; the production path remains absent until `javaspec run --generate` creates it.
- Implement one behavior per slice: repository identity, admitted name, kind, catalog state, aggregate admission, then the separate verified transition to `READY`.
- Story BDD owns versioned schema migration, dual-read compatibility, online creation process management, WAL/idempotency, UUID-only Git provisioning, grants, restart/reconciliation, REST/HAL and browser behavior.
- Add stable parent-ID, kind and state fields through a forward migration. Backfill only from authoritative facts; ambiguous rows remain unavailable for new mutation and visible to authorized operators as migration review, never guessed.
- Preserve existing list/fetch/concealment/HATEOAS/CQRS/SQLite/Git/SSH/browser behavior during replacement.
- Do not delete legacy reads or constraints until the complete semantic, migration, crash, concurrency, capacity, corruption, restart and recovery matrix passes.
- Git storage continues to own objects and refs. Identity and Access continues to own grants. No event sourcing is introduced.

## Completion gate

1. Gherkin and ARC42 state the deviation and honest requirement statuses.
2. The four subordinate decisions are explicitly approved.
3. Pure aggregate behavior follows sealed javaspec RED→GREEN slices with generated new-subject skeletons.
4. Story BDD proves forward migration, online creation, exact replay/conflict, crash recovery, reconciliation, authorization and UUID-only Git provisioning.
5. Existing REST, Web, SSH, governance and storage regressions pass unchanged or with explicitly approved refinements.
6. Documentation and C4/ADR evidence are reconciled without creating a replacement ADR for the already accepted aggregate choice.
7. Independent requirements-quality review returns PASS against this receipt and ADR-0017.
