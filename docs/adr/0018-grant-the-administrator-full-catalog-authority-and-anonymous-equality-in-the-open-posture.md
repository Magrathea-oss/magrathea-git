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

Authority over the catalog is **posture-dependent**. The same rule must not apply in both postures,
because a grant row means something different in each one.

1. **In the authenticated posture, grants are the only source of creation authority.** No
   administrator fallback exists anywhere, and `REQ-REPO-012` is unchanged in that respect: its clause
   that `LOCAL-administrator identity, the canonical route, permission_scope, prior capability, direct
   Repository grants, and legacy tables provide no fallback creation authority` remains literally true.
   To make the affordance real and revocable, creating a root group or subgroup writes a
   `current_group_permission_grant` row carrying `REPOSITORY_CREATE` for the creator. That row is
   positive, per-group, and deletable, which is what REQ-REPO-012's revocation journey needs.
2. **In the open posture, the anonymous principal resolves to the single local administrator and its
   authority is inherent.** The open posture is a configuration that composes the API without any
   credential exchange. There is no principal distinction inside it, so a grant row on the administrator
   is redundant: the next group the administrator creates would re-grant it, and no account-disable
   affordance exists to revoke the operator. The only meaningful control surface in this posture is
   whether the operator composes it at all, and the decision says that plainly instead of dressing it
   up as revocable grants.
3. **The administrator-implicit rule is conditioned on posture composition, not on the presence of an
   administrator identity.** This is what keeps `REQ-REPO-012` intact: the implicit rule is unreachable
   in any authenticated composition, including the acceptance contexts that exercise revocation.
4. **The open posture requires explicit enablement plus operator acknowledgement**, and is never the
   published default. ADR-0012 continues to govern the default configuration of a hosted or advertised
   deployment; it is read as a statement about the default rather than a prohibition on an acknowledged
   non-default posture. If that reading is later rejected, this ADR is superseded explicitly, not
   silently.
5. **Grant affordance for non-administrator principals is the authenticated path.** The open posture
   adds no multi-user authorization, no anonymous read-only boundary, and no revocation affordance. The
   question of a permission mutation route stays a separate decision for any multi-user target.

## Consequences

- The conflict with `REQ-REPO-012` resolves by scope rather than by weakening either side:
  an administrator fallback stays forbidden in every authenticated composition, and the open posture
  stops pretending that redundant grant rows are a control surface.
- ADR-0018 #2 is now a **prerequisite** for #1, not a parallel detail. The open posture does not exist
  in the runtime today - R-105 records that security is fused with API composition, so disabling
  authentication removes the API instead of opening it. The implicit rule therefore has nothing to
  attach to until the open posture is composed.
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

Implementation status: `not-implemented`. This record holds the decision; the code slices follow, in
dependency order: first the open posture as a real composed configuration (R-105), then the creator
grant affordance for the authenticated posture, then the posture-conditioned implicit rule.
