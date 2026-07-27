@UC-SSH-PUSH
Ability: Apply current authorization and protected-ref policy to pushes
  A successful SSH session does not by itself authorize a ref change.
  Receive-pack must decide each proposed update against current repository and ref policy.

  @REQ-PUSH-001 @functional-requirement @non-functional-requirement @implemented-not-e2e-validated
  Scenario: An authorized fast-forward to an explicitly allowed branch is accepted
    Given canonical repository route "engineering/platform/road-runner" resolves to stable repository identity "repo-1042"
    And principal "alice" currently has repository-scoped "REPOSITORY_PUSH" for "repo-1042"
    And repository "repo-1042" is "GOVERNANCE_WRITABLE" and bound to one exact immutable "magrathea:protected-main-via-pr" profile version and semantic hash
    And that exact profile version and semantic hash explicitly allow branch "feature/navigation"
    And "refs/heads/feature/navigation" points to real commit "A"
    And real commit "B" is a descendant of commit "A"
    When "alice" proposes a fast-forward of "refs/heads/feature/navigation" from expected old object "A" to new object "B"
    And execution revalidates the current "REPOSITORY_PUSH" permission, "GOVERNANCE_WRITABLE" state, and exact bound profile version and semantic hash
    Then the push reports success only after an exact expected-old ref mutation changes "refs/heads/feature/navigation" from "A" to "B"
    And the durable accepted audit remains available after its store is reopened

  @REQ-PUSH-002 @functional-requirement @non-functional-requirement @implemented-not-e2e-validated
  Scenario: Revoked push permission denies a quarantined update at execution
    Given canonical repository route "engineering/platform/road-runner" resolves to stable repository identity "repo-1042"
    And receive-pack service admission for principal "alice" occurred while "alice" had repository-scoped "REPOSITORY_PUSH" for "repo-1042"
    And a real update proposes changing "refs/heads/feature/navigation" from object "A" to incoming real commit "B"
    And before execution "refs/heads/feature/navigation" points to object "A" and incoming commit "B" is not ordinarily visible in the target repository
    And receive-pack holds every incoming object only in a per-attempt quarantine
    And "alice" has that repository-scoped permission revoked before the proposed real update executes
    When execution performs a fresh query for "alice"'s current "REPOSITORY_PUSH" permission on "repo-1042"
    Then the fresh query finds that current permission absent
    And execution denies the proposed update
    And no accepted push intent is created
    And no incoming object is promoted
    And no ref is mutated
    And the per-attempt quarantine is removed
    And "refs/heads/feature/navigation" remains exactly at object "A" and ordinary target-object visibility remains exactly unchanged
    And after the audit store is reopened, a durable sanitized push audit with outcome "DENIED_PERMISSION" remains available

  @REQ-PUSH-003 @functional-requirement @non-functional-requirement @implemented-not-e2e-validated
  Scenario: A protected default branch rejects a quarantined fast-forward forbidden by its exact policy
    Given canonical repository route "engineering/platform/road-runner" resolves to stable repository identity "repo-1042"
    And principal "alice" currently has repository-scoped "REPOSITORY_PUSH" for "repo-1042"
    And repository "repo-1042" is "GOVERNANCE_WRITABLE" under scenario-private binding revision "2" to exact immutable profile "magrathea:protected-main-via-pr" version "1.1.0" with semantic hash "sha256:5851f9cbf3927a36fb73b036f581e1249d3c8717929fce18f350d53393da1d8b"
    And symbolic "HEAD" targets "refs/heads/main" only as default-branch fixture context
    And exact ref "refs/heads/main" points to real commit "A"
    And real commit "B" is a descendant of commit "A" and is absent from ordinary target object storage
    When "alice" sends one fast-forward of "refs/heads/main" from expected old object "A" to incoming real commit "B" through the production receive-pack protocol adapter
    And incoming commit "B" arrives only in a fresh physical per-attempt quarantine
    And execution freshly revalidates by stable repository UUID "alice"'s current "REPOSITORY_PUSH" permission, repository "GOVERNANCE_WRITABLE" state, exact binding revision, family, version, and hash, and the profile's source, stored and compiled representations, and recomputed semantic-hash integrity
    Then exact policy evaluation for "refs/heads/main" returns decision "DENY", diagnostic code "GOV-POLICY-002", and message "An exact deny rule matched the input facts."
    And an exact command-level denial audit records repository "repo-1042", principal "alice", ref "refs/heads/main", objects "A" and "B", binding revision "2", the profile family, version, and hash, decision "DENY", and diagnostic code "GOV-POLICY-002"
    And that denial audit commits durably before receive-pack reports generic rejection "ng refs/heads/main ref update rejected"
    And the receive-pack response exposes no policy diagnostic, profile identity, stable repository UUID, canonical repository route, or filesystem path
    And no accepted push intent is created, no incoming object is promoted, no post-receive completion is invoked, and no ref is mutated
    And the physical per-attempt quarantine is removed
    And exact ref "refs/heads/main" remains at real commit "A" and commit "B" remains absent from ordinary target object storage
    And after the audit store is reopened, that exact command-level denial audit remains available

  @REQ-PUSH-004 @functional-requirement @non-functional-requirement @implemented-not-e2e-validated
  Scenario Outline: The protected default branch cannot be force-updated or deleted
    REQ-GOV-012 owns the raw four-form policy matrix, and REQ-PUSH-003 owns production fast-forward denial.
    This outline adds no creation, stale-race, multi-command, or network end-to-end behavior.
    Given canonical repository route "engineering/platform/road-runner" resolves to stable repository identity "repo-1042"
    And principal "alice" currently has repository-scoped "REPOSITORY_PUSH" for "repo-1042"
    And repository "repo-1042" is "GOVERNANCE_WRITABLE" under scenario-private binding revision "2" to exact immutable profile "magrathea:protected-main-via-pr" version "1.1.0" with semantic hash "sha256:5851f9cbf3927a36fb73b036f581e1249d3c8717929fce18f350d53393da1d8b"
    And symbolic "HEAD" targets "refs/heads/main" only as default-branch fixture context
    And exact ref "refs/heads/main" points to real commit "A"
    And <change fixture>
    And the complete target-ref snapshot and complete ordinary target object-file snapshot are captured before the attempt
    When "alice" sends one <change> of exact ref "refs/heads/main" from expected old object "A" to new object "<new object>" through production "LocalBareSshGitProtocolAdapter"
    And <post-flush input>
    And <quarantine evidence>
    And execution freshly revalidates by stable repository UUID "alice"'s current "REPOSITORY_PUSH" permission, repository "GOVERNANCE_WRITABLE" state, exact binding revision, family, version, and hash, and the profile's source, stored and compiled representations, and recomputed semantic-hash integrity
    Then exact policy evaluation for "refs/heads/main" returns decision "DENY", diagnostic code "GOV-POLICY-002", and message "An exact deny rule matched the input facts."
    And the existing durable "RawReceivePackDenialAudit" records repository "repo-1042", principal "alice", ref "refs/heads/main", old object "A", new object "<new object>", binding revision "2", the profile family, version, and hash, decision "DENY", and diagnostic code "GOV-POLICY-002"
    And that denial audit preserves "<new object>" verbatim as "RawReceivePackDenialAudit.newObjectId"
    And that denial audit commits durably before receive-pack reports generic rejection "ng refs/heads/main ref update rejected"
    And neither receive-pack response stream exposes any policy diagnostic, profile identity, stable repository UUID, canonical repository route, or filesystem path
    And no accepted push intent is created, no object is promoted, no post-receive completion is invoked, and no ref is mutated
    And the complete target-ref snapshot and complete ordinary target object-file snapshot remain exactly unchanged, with exact ref "refs/heads/main" still at real commit "A"
    And the fresh physical per-attempt quarantine is removed
    And after the audit store is reopened, that exact "RawReceivePackDenialAudit" remains available

    Examples:
      | change                        | new object                               | change fixture                                                                              | post-flush input                                                            | quarantine evidence                                                                                                                                                |
      | non-fast-forward force update | B                                        | real commit "B" is divergent from commit "A" and absent from ordinary target object storage | the command flush is followed by a real nonempty pack containing commit "B" | incoming commit "B" exists physically only in the fresh per-attempt quarantine and remains absent from ordinary target object storage                              |
      | deletion                      | 0000000000000000000000000000000000000000 | the new object is the exact all-zero SHA-1 absence sentinel                                 | the command flush is followed immediately by EOF with no pack bytes         | the fresh physical per-attempt quarantine can read commit "A" through the target-object alternate but contains no received loose-object, pack, or pack-index files |

  @REQ-PUSH-005 @functional-requirement @non-functional-requirement @implemented-not-e2e-validated
  Scenario: A concurrent branch movement rejects an admitted stale expected-old update
    This bounded scenario covers one in-process command and one controlled competing ref update.
    It does not establish packaged-network end-to-end operation, multi-command server atomicity, a universal mutation fence or startup reconciliation, terminal-audit persistence-failure recovery, promotion-failure handling, arbitrary races, or cleanup or garbage collection of unreachable objects.
    Given canonical repository route "engineering/platform/road-runner" resolves to stable repository UUID "6f3c2e6d-1ac8-4e7f-9a2b-104200000001"
    And principal "alice" currently has repository-scoped "REPOSITORY_PUSH" for "6f3c2e6d-1ac8-4e7f-9a2b-104200000001"
    And repository "6f3c2e6d-1ac8-4e7f-9a2b-104200000001" is "GOVERNANCE_WRITABLE" under scenario-private binding revision "2" to exact immutable profile "magrathea:protected-main-via-pr" version "1.1.0" with semantic hash "sha256:5851f9cbf3927a36fb73b036f581e1249d3c8717929fce18f350d53393da1d8b"
    And that exact profile version and semantic hash explicitly allow branch "feature/navigation"
    And exact ref "refs/heads/feature/navigation" points to real commit "A"
    And real commits "B" and "C" are distinct sibling descendants created independently from commit "A"
    And commit "C" is ordinarily stored while commit "B" is absent from ordinary target object storage
    And the complete initial target-ref snapshot is captured
    When "alice" sends one update of exact ref "refs/heads/feature/navigation" from expected old object "A" to incoming real commit "B" through production "LocalBareSshGitProtocolAdapter"
    And the command flush is followed by a real nonempty pack containing commit "B" in a fresh physical per-attempt quarantine
    And execution freshly revalidates by stable repository UUID "alice"'s current "REPOSITORY_PUSH" permission, repository "GOVERNANCE_WRITABLE" state, exact binding revision, family, version, and hash, and the profile's source, stored and compiled representations, recomputed semantic-hash integrity, and exact allowance for "feature/navigation"
    And execution durably persists the accepted "PENDING" intent before promoting commit "B" or applying the client ref command
    And immediately after that admission and before JGit applies the client command, a test-controlled real JGit expected-old update moves "refs/heads/feature/navigation" from "A" to "C"
    Then JGit's under-lock expected-old recheck records exact command result "LOCK_FAILURE" for the rejected "A" to "B" command
    And the exact standard report status is "unpack ok" followed by "ng refs/heads/feature/navigation failed to lock"
    And neither receive-pack response stream exposes any policy diagnostic, profile identity, stable repository UUID, canonical repository route, filesystem path, terminal outcome vocabulary, internal exception text, or stack trace
    And post-receive receives an empty successful-command subset while the complete command outcome retains ref "refs/heads/feature/navigation", expected object "A", proposed object "B", and result "LOCK_FAILURE"
    And no accepted completion is constructed or persisted and no policy-denial audit is created
    And before the in-process adapter returns, separate durable terminal outcome "REJECTED_STALE_EXPECTED_OLD" records the attempt ID, ref "refs/heads/feature/navigation", expected object "A", proposed object "B", observed object "C", and JGit result "LOCK_FAILURE"
    And the final complete target-ref snapshot equals the initial snapshot except for "refs/heads/feature/navigation" moving from "A" to "C", with no final ref pointing to "B"
    And commit "B" is ordinarily stored but unreachable from every final ref
    And the fresh physical per-attempt quarantine is removed without erasing ordinarily stored commit "B"
    And after the journal is reopened, the attempt returns known terminal outcome "REJECTED_STALE_EXPECTED_OLD" rather than unresolved "PENDING", has no accepted completion, and rejects any later accepted completion for the same attempt ID
