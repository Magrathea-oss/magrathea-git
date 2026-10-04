# ADR-0018: Grant the administrator full catalog authority and anonymous equality in the open posture

Status: Accepted (explicit human decision, 2026-09-27)

## Context

The first deployment target is a homelab local-area network with a single developer operator, per the
first-release direction in ADR-0017. Deploying the packaged application to that host produced two
verified findings recorded in `docs/arc42/11-risks-and-technical-debt.adoc`:

- R-106 - the local authentication runtime and the SSH Git listener could not share one process.
  Resolved in `e8a3b426`; one process now serves both surfaces.
- R-107 - `POST /api/groups/{groupId}/repositories` answered `403 urn:magrathea-git:problem:forbidden`
  for every one of the 62 attempted creations, because `OnlineVanillaRepositoryCreationUseCase` consumes
  `CurrentStableGroupRepositoryCreationAuthorizationAcl`, which requires a
  `current_group_permission_grant` row carrying `REPOSITORY_CREATE`, while nothing in `src/main` ever
  writes that row. The same administrator created fifteen groups unhindered through
  `LocalGroupCatalogAuthorizationPort`, which grants `CREATE_REPOSITORY` outright.

The operator decision being recorded is what the target actually needs: one trusted operator who can
create everything, and - because the homelab posture runs without a credential prompt - an anonymous
principal that is that operator.

## Decision

Authority over the catalog comes from **grants in both postures**. The operator confirmed option B
after seeing the objection to it, and confirmed that a redundant grant row is acceptable.

1. **Creating a group grants the creator.** `createRootGroup` and `createSubgroup` write a
   `current_group_permission_grant` row carrying `REPOSITORY_CREATE` for the authenticated creator.
   That row is positive, per-group, and deletable, which is what the `REQ-REPO-012` revocation journey
   needs.
2. **No administrator fallback exists anywhere.** `REQ-REPO-012` stays literal in every composition:
   `LOCAL-administrator identity, the canonical route, permission_scope, prior capability, direct
   Repository grants, and legacy tables provide no fallback creation authority`. The rule an
   administrator relies on is the row the runtime wrote when it created the group, not a bypass.
3. **A redundant grant row on the single operator is accepted, not hidden.** In a single-operator
   deployment the rows are structurally always present, so they are not a control surface for the
   operator. The decision says that outright rather than implying revocability that no affordance
   supports. The control surface for the operator is account state, and the open posture has none.
4. **The open posture is only about principal resolution.** It composes the API without a credential
   exchange and resolves the anonymous principal to the single local administrator. It changes nothing
   about authority, which continues to come from grants. It requires explicit enablement plus operator
   acknowledgement and is never the published default; ADR-0012 continues to govern the default
   configuration. If that reading of ADR-0012 is later rejected, this ADR is superseded explicitly.
5. **Grant affordance for non-administrator principals is the authenticated path.** The open posture
   adds no multi-user authorization, no anonymous read-only boundary, and no revocation affordance. A
   permission mutation route stays a separate decision for any multi-user target.

## Consequences

- The conflict with `REQ-REPO-012` disappears instead of being traded away: there is no fallback rule
  in any posture, and the earlier option A wording is withdrawn as unnecessary.
- Authority no longer depends on the open posture, so the open posture is no longer a prerequisite for
  reachable repository creation. It stays a separate item for login-free browsing (R-105).
- Online VANILLA repository creation becomes reachable in the packaged runtime, which is what the
  already-validated `REQ-REPO-005` and `REQ-WEB-022` behavior claims but never demonstrated from
  outside the harness.
- The open posture is single-operator by construction. There is no multi-user authorization inside it,
  no anonymous read-only boundary, and no revocation affordance; stating that is part of the decision,
  not an omission.
- Administrator authority is asserted by two authorization ports that must now agree, so the shared rule
  needs its own behavior evidence at both the catalog service and the creation use case.
- The eventual published default keeps ADR-0012's posture. A deployment that turns the open posture on
  is making an explicit choice, and the documentation must say so.

## Validation

Behavior that must be proven before this ADR can be called implemented-and-validated:

- An anonymous request creates a root group, a subgroup, and a repository, and the repository is then
  reachable over SSH in the same process (the R-106 shape).
- The same administrator-implicit rule is exercised through both `GroupCatalogAuthorizationPort`
  consumers, so a capability granted by one cannot be denied by the other.
- The default configuration still refuses to compose an open posture, and the open posture requires an
  explicit enablement plus the acknowledgement that the deployment is single-operator.

Implementation status: `partial`. The creator-grant rule is delivered as `REQ-NS-004` (2026-09-30):
`NamespaceGroupCatalogCommandRepository` carries creator-carrying `createRootGroup` and `createSubgroup`
overloads, `SqliteNamespaceCatalogAdapter` writes the `REPOSITORY_CREATE` grant in the same transaction as
the group row and its sibling reservation, and `GroupCatalogService` passes the authorized principal while
the ungoverned seeding paths stay grant-less. Meaningful RED was `1 scenario / 11 reported steps (7 passed,
3 skipped, 1 failed)`; focused GREEN `1 scenario / 11 steps passed`; the 26-module acceptance reactor is
`BUILD SUCCESS` with `Tests run: 17550, Failures: 0, Errors: 0`. Live packaged-runtime verification on 2026-10-04 at image
`magrathea-git:0.1.0-99d2f207`: group creation returned 201 and the following repository creation returned 201 READY for both a
 root group and a subgroup, with exactly one `REPOSITORY_CREATE` grant row per created group; a pre-upgrade directory keeps 403 on
 its grant-less groups while a group created after the upgrade on the same directory returns 201, so no fallback and no backfill is
 in play. The open posture remains a separate later item for login-free browsing. The open posture remains a separate later item for
login-free browsing.
