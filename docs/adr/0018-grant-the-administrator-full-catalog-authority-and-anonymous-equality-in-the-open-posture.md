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

1. **The single local administrator holds full catalog authority.** It may create root groups,
   subgroups, and repositories in any group without a per-group permission row. The two
   `GroupCatalogAuthorizationPort` implementations must share one administrator-implicit rule so the
   catalog browsing service and the repository creation use case agree; the split that produced R-107 is
   not an acceptable steady state.
2. **In the open posture, the anonymous principal resolves to that single local administrator.** The
   open posture is the configuration in which no credential exchange is required. It is enabled
   explicitly and is operator-acknowledged; it is never reached by omission, and dropping a filter must
   not be required for features to work.
3. **The open posture is not the published default.** ADR-0012's rejection of a `NONE` or
   disabled-security mode continues to govern the default configuration of a hosted or advertised
   deployment. ADR-0012 is read as a statement about the default configuration, not as a prohibition on
   an acknowledged non-default posture for a trusted network. If that reading is later rejected, this
   ADR is superseded explicitly rather than silently.
4. **Grant affordance remains the open question.** This ADR authorizes the administrator-implicit rule.
   It does not decide whether a permission mutation route is ever added; that stays a separate decision
   for any multi-user target.

## Consequences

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

Implementation status: `not-implemented`. This record holds the decision; the code slices follow.
