# Approved change receipt — Repository aggregate subordinate contracts

- Change ID: `BL-REPOSITORY-AGGREGATE-SUBORDINATE-DECISIONS-v1`
- Parent baseline: `BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1`
- Recorded: 2026-08-23
- Starting revision: `cb5377067b8852a19796e67d8b7cc7be2ebe954d`
- Status: approved for bounded production remediation

## Bounded user approval

> procedi

This approval follows the explicit proposed defaults in the prior handoff and `BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1`. It approves those subordinate contracts; it does not approve unrelated GitLab-parity capability families.

## Approved contracts

### Repository identity and aggregate boundary

- `Repository` is the Namespace Catalog aggregate root selected by ADR-0017.
- `RepositoryId` is a pure immutable UUID-backed value object.
- The aggregate owns one stable `RepositoryId`, one immutable parent `GroupId`, one immutable admitted `RepositoryName`, one immutable `RepositoryKind`, and one catalog `RepositoryState`.
- Canonical route is derived projection data from the current admitted parent route plus `RepositoryName`; it is neither aggregate identity nor stored authorization/storage identity.
- The aggregate owns neither Identity and Access grants nor Git objects/refs.

### Repository kind

The closed v0.1 catalogue is:

- `VANILLA` — intentional no-governance behavior; no profile, binding, Governance Git document, policy query, conformance query, or governance fallback;
- `GOVERNED` — repository whose detailed family, version, semantic hash, binding revision and governance lifecycle remain Repository Governance authority.

Kind is immutable. Missing, corrupt or absent governance data never causes fallback to `VANILLA`.

### Repository name

- `RepositoryName` is a dedicated pure value object.
- Initial compatibility grammar is `[A-Za-z0-9][A-Za-z0-9._-]{0,99}`.
- The admitted text is preserved exactly; there is no silent case folding, trimming, normalization, renaming or fallback.
- A group slug and repository name continue to share one parent-scoped sibling reservation namespace.

### Catalog state

The closed v0.1 aggregate state is:

- `RECOVERY_REQUIRED` — catalog identity and reservation exist but the complete compatible creation postcondition is not yet verified;
- `READY` — compatible catalog identity, stable parent, immutable kind, required grants and UUID-addressed hosted Git storage have been verified by application orchestration.

New online creation admits the aggregate in `RECOVERY_REQUIRED`. Only a typed, complete verification decision may transition it to `READY`; replay of that transition is deterministic and cannot change identity, parent, name or kind.

### Authorization

- Repository read/push decisions are requested by resolved stable `RepositoryId`.
- Identity and Access owns direct grants and inherited group-grant evaluation. Its ACL may return owning/inherited `GroupId` provenance, but that provenance is not the authorization identity used by callers.
- Repository creation remains authorized against the stable parent `GroupId` before aggregate admission.
- After identity allocation, creator read/push grants are stored against `RepositoryId`.

### Legacy rows and migration

- A legacy row without complete authoritative aggregate facts is not a `Repository` aggregate and is not represented by an `UNKNOWN` kind.
- It remains a separate migration-boundary document/projection and is unavailable for new mutation until admitted.
- Valid governance metadata may establish a `GOVERNED` classification.
- A valid vanilla provisioning record may establish a `VANILLA` classification only after its repository UUID and immutable request facts agree.
- `READY` is never inferred from classification alone. Compatible UUID-addressed hosted Git storage and required grants must be verified; otherwise the admitted state is `RECOVERY_REQUIRED` or the row remains blocked for operator review.
- Conflicting, ambiguous, corrupt or incomplete evidence fails closed. No migration silently rewrites identity, route, kind or state.
- New writes use stable parent IDs, explicit kind and explicit state. Legacy path-keyed writes are not extended.

## BDD and ownership

- Pure values and aggregate behavior are Spec BDD/javaspec work owned by `spec-driven`, one behavior per sealed RED→GREEN slice.
- At every absent production-subject boundary, `javaspec describe` precedes specification authoring and `javaspec run --generate` is the first creator of the production path.
- Application ports, versioned SQLite migration, dual reads, process manager, WAL/idempotency, grants, hosted Git provisioning, reconciliation, REST/HAL, browser behavior and replacement evidence are Story BDD/Cucumber work owned by `story-driven`.
- Direct hand-written JUnit behavior tests remain forbidden.
- Existing externally validated REST behavior remains in place throughout migration.

## Delivery boundary

The approved remediation covers:

1. pure Repository aggregate/value behavior;
2. a versioned forward SQLite representation with stable parent ID, kind and state;
3. safe legacy classification/admission and dual-read compatibility;
4. complete online VANILLA creation with WAL/idempotency, grants, UUID-only hosted Git provisioning, `RECOVERY_REQUIRED`/`READY`, restart and reconciliation;
5. RepositoryId-keyed read authorization;
6. preservation and rerun of existing catalog, REST, CQRS, SQLite, Git, SSH, governance and browser behavior;
7. documentation and independent final review.

It does not approve rename, move, delete, kind conversion, smart HTTP, multi-user role design, visibility, internal CI, internal package registry, or general GitLab parity.
