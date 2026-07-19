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

  @REQ-PUSH-002 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: Push permission is revalidated when a ref update executes
    Given principal "alice" was permitted to begin receive-pack
    And "alice" no longer has push permission when the proposed ref update executes
    When receive-pack evaluates the proposed update
    Then the update is rejected
    And the ref remains unchanged

  @REQ-PUSH-003 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: A protected default branch rejects a direct update forbidden by its policy
    Given "main" is the default branch of "engineering/platform/road-runner"
    And the current protection policy forbids principal "alice" from directly updating "main"
    When "alice" proposes an update to "main" through receive-pack
    Then the update to "main" is rejected
    And "main" remains unchanged
    And the policy denial is audited

  @REQ-PUSH-004 @functional-requirement @non-functional-requirement @not-implemented
  Scenario Outline: The protected default branch cannot be force-updated or deleted
    Given "main" is the protected default branch of "engineering/platform/road-runner"
    When a client proposes <change> to "main" through receive-pack
    Then the update to "main" is rejected
    And "main" remains unchanged

    Examples:
      | change         |
      | a force update |
      | deletion       |

  @REQ-PUSH-005 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: A concurrent branch movement rejects a stale proposed update
    Given a push proposes to update "feature/navigation" from expected object ID "A" to "B"
    And "feature/navigation" moves from object ID "A" to "C" before execution
    When receive-pack evaluates the proposed update
    Then the stale update to "B" is rejected
    And "feature/navigation" remains at object ID "C"
