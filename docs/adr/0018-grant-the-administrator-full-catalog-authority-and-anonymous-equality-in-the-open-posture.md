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

REQ-WEB-287 verifies stopped-service public-key enrollment for the existing LOCAL administrator. The browser-created repository supplies current READ and PUSH. Native Git uses the fixed transport user and the enrolled key. [Packaged evidence](../reports/open-development-web-access.md#enroll-the-local-administrators-ssh-key-before-the-first-push).

REQ-WEB-288 verifies the developer launcher can compose that enrollment before startup and bind both development listeners to loopback. Native Git and the browser reopen the same repository and commit with the existing host key after a process replacement. [Launcher evidence](../reports/open-development-web-access.md#start-the-no-login-web-and-git-ssh-together).

Behavior that must be proven before this ADR can be called implemented-and-validated:

- An anonymous request creates a root group, a subgroup, and a repository, and the repository is then
  reachable over SSH in the same process (the R-106 shape).
- The same administrator-implicit rule is exercised through both `GroupCatalogAuthorizationPort`
  consumers, so a capability granted by one cannot be denied by the other.
- The default configuration still refuses to compose an open posture, and the open posture requires an
  explicit enablement plus the acknowledgement that the deployment is single-operator.

Creator-grant implementation history: the creator-grant rule is delivered as `REQ-NS-004` (2026-09-30):
`NamespaceGroupCatalogCommandRepository` carries creator-carrying `createRootGroup` and `createSubgroup`
overloads, `SqliteNamespaceCatalogAdapter` writes the `REPOSITORY_CREATE` grant in the same transaction as
the group row and its sibling reservation, and `GroupCatalogService` passes the authorized principal while
the ungoverned seeding paths stay grant-less. Meaningful RED was `1 scenario / 11 reported steps (7 passed,
3 skipped, 1 failed)`; focused GREEN `1 scenario / 11 steps passed`; the 26-module acceptance reactor is
`BUILD SUCCESS` with `Tests run: 17550, Failures: 0, Errors: 0`. Live packaged-runtime verification on 2026-10-04 at image
`magrathea-git:0.1.0-99d2f207`: group creation returned 201 and the following repository creation returned 201 READY for both a
 root group and a subgroup, with exactly one `REPOSITORY_CREATE` grant row per created group; a pre-upgrade directory keeps 403 on
 its grant-less groups while a group created after the upgrade on the same directory returns 201, so no fallback and no backfill is
 in play. Current implementation status (2026-11-18): `implemented-and-validated` for the bounded local
open-web posture. `REQ-AUTH-007` and `REQ-SEC-003` prove anonymous packaged-browser group,
subgroup and repository creation, current creator grants without administrator fallback,
browser reload and runtime reconstruction, same-process SSH clone with a registered key,
revoked-creation denial, foreign-origin refusal, and six invalid startup configurations.
Focused verification passes 7 scenarios / 34 steps. The separate enablement and acknowledgement
are exposed by the development launcher; ordinary LOCAL/OIDC defaults remain closed.
See [the implementation evidence and deployment limits](../reports/open-development-web-access.md).

[REQ-WEB-283](../reports/browser-catalog-bearer.md#sign-in-to-the-packaged-local-browser) verifies the credential exchange and sign-in in the packaged LOCAL posture. The development shell selects its credential-free transport at startup.

The same open posture permits a keyed comment on a viewable open review. The catalog reservation spans the write, and the durable result lets the browser retry after a lost reply. The response author comes from the resolved local principal. [Development comment evidence](../reports/development-review-comment-submission.md).

In the acknowledged open posture, current catalog access and the Code Review repository grant admit a new same-repository pull request. The author receives individual view and close grants in the creation transaction. A fresh repository requires explicit Code Review enablement. The local installation owner can grant it through the stopped-service development launcher. An ordinary startup preserves the stored permission. [Operator workflow](../reports/development-review-enablement.md). [Opening evidence](../reports/review-opening.md).

The same posture advertises an exact close action for an open review under current view and close grants. Namespace Catalog reserves current repository READ before Code Review checks the lifecycle, grants and pending merge publication under its writer reservation. Authorized requests can confirm the same recorded closure after a lost response. [Closure evidence](../reports/development-review-closing.md).

Opening Files changed requires current repository and individual review access. A new inline comment also requires an open review and a line present in its recorded comparison. Replaying the key rechecks the grants. [Open-posture verification](../reports/inline-review-comments.md).

In the single-operator development posture the current repository and individual review grants admit thread reads. A new reply or resolution change also requires an open PR and the observed thread version. [Discussion admission and replay](../reports/review-discussions.md).

## Commit-bound review evidence

The acknowledged development operator may approve a viewable open review with the current repository grant. The stopped installation also accepts a locally reported check for the current source under that operator’s identity. Browser approval grants no merge permission. [Behavior and verification](../reports/review-evidence.md).

A governed no-login review can prepare the stopped-service command for a declared check and a specific source commit. The owner chooses an observed outcome. The command resolves the operator again and rechecks the source and grants under the installation lock. [Development check reporting](../reports/development-check-reporting.md).

The development operator must hold current repository and individual review access to inspect the merge requirements. The served summary is read-only. The immutable catalog kind selects the authority, and every governed read verifies the active binding and profile. [Development review requirements](../reports/review-merge-requirements.md).

A governed review can report its repository merge grant, permitted target strategies and exact Git feasibility. The advisory query has no merge mutation. [Verified development scope](../reports/review-merge-assessment.md).

A web-opened review now uses the protected application command and retains its opening facts after a merge. An authorized retry can recover the exact published Git result after restart. Browser confirmation now holds current catalog, review and governance authority until the hosted Git update returns. Recovery of a witnessed publication requires the original submitter and current grants. [Development web merge](../reports/development-web-merge.md). [Command integration](../reports/web-opened-protected-merge.md), [recovery evidence](../reports/protected-merge-recovery.md).

The stopped installation owner can enable or revoke the active operator’s merge permission on one repository. Enabling it requires current read access and a ready governed repository. Revocation remains available after that access is lost. Browser requests still require the independent checks and approvals of the bound policy. [Local command evidence](../reports/local-development-merge-permission.md).


The explicit development sample reuses the existing single-operator posture. The owner requests a fresh directory, prepares a real governed repository under its stable catalog identity and enables review access for the installation principal. The sample leaves approvals, required checks and permission to merge to their respective authorities. The review shows the operator’s approval of the current commit pair. Every browser using this installation shares that principal, so a second tab contributes no additional approval. [Sample verification](../reports/development-review-sample.md).

The protected review sample accepts a second approval through a separate loopback OIDC reviewer profile. The installation lock admits one profile at a time. The external reviewer acts under their own bound UUID, catalog read permission and PR assignment. Reopening the no-login web restores the single local operator for merge confirmation. [Assigned review evidence](../reports/assigned-pull-request-review.md).

The acknowledged open web also allows the current operator to request and withdraw a PR-specific review from a ready governed repository. This requires the operator's current review authority and the candidate's active external binding and current repository read access on assignment. Identity enrollment and explicit catalog grants retain their OS-owner boundary. [Development Reviewers panel](../reports/development-reviewers-panel.md).
