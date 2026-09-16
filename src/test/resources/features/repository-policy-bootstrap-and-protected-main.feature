@UC-REPOSITORY-POLICY-ENFORCEMENT
Ability: Bootstrap and enforce a selected repository profile without a policy bypass
  These scenarios depend on canonical repository identity, current authorization, expected-object-ID checks,
  pull-request precondition facts, and conditional Git ref updates specified by the repository, push, and pull-request features.
  They add profile-specific governance and do not replace those baseline requirements.

  @REQ-GOV-008 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Initialize a classic repository through its declared bootstrap
    Given a new repository is non-writable and bound to an exact "magrathea:classic" version and hash
    And its refs are in the expected uninitialized state
    When an authorized actor invokes the profile's typed initialization with an exact seed commit and idempotency key
    Then the complete candidate ref snapshot is checked against the selected classic profile
    And bootstrap provenance records the repository, actor, binding, seed, created refs, and outcome
    And the repository becomes writable only after the resulting snapshot is verified

  @REQ-GOV-009 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Seed protected main before ordinary pull-request enforcement begins
    Given a new repository is non-writable and bound to an exact "magrathea:protected-main-via-pr" version and hash
    And branch "main" is unborn
    When an authorized actor initializes protected main at exact seed object ID "S1"
    Then the one-time server operation creates "main" from expected zero to "S1"
    And the resulting snapshot and bootstrap provenance are verified before writability
    And later changes to "main" remain subject to the profile's ordinary pull-request rule

  @REQ-GOV-010 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Initialize Git Flow production and development refs atomically
    Given a new repository is non-writable and bound to an exact "magrathea:git-flow" version and hash
    And the selected profile declares production ref "main" and development ref "develop"
    And both refs are unborn with exact seed object ID "S1"
    When an authorized actor initializes the Git Flow repository
    Then "main" and "develop" are created as one atomic conformant ref transaction at "S1"
    And no conflicting lifecycle ref is present
    And the repository becomes writable only after the complete resulting snapshot is verified

  @REQ-GOV-011 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Keep a repository non-writable when its required bootstrap cannot be atomic
    Given a profile requires coupled creation of production and development refs
    And the Git storage cannot guarantee the required atomic ref transaction
    When initialization is attempted
    Then no partial profile topology is accepted
    And the repository remains non-writable under its selected profile
    And the platform does not fall back to classic or policy-disabled behavior

  @REQ-GOV-012 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Reject every raw push mutation of protected main
    Given repository "engineering/platform/road-runner" is active under "magrathea:protected-main-via-pr"
    And "main" is <initial state>
    When any actor proposes <mutation> of "main" through raw receive-pack
    Then the command targeting "main" is rejected by the exact active profile
    And "main" remains <initial state>
    And the profile identity, binding revision, hash, and denial are audited

    Examples:
      | initial state                     | mutation                           |
      | unborn                            | creation                           |
      | at object ID "M1"                | a fast-forward update              |
      | at object ID "M1"                | a non-fast-forward or force update |
      | at object ID "M1"                | deletion                           |

  @REQ-GOV-013 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Permit protected main mutation only through a current approved pull-request command
    Given open pull request "42" targets "main" from source tip "S1" to expected target tip "M1"
    And its current approvals and checks satisfy the exact active "magrathea:protected-main-via-pr" profile
    And principal "bob" is currently authorized to merge it
    When "bob" executes the typed pull-request merge command with the accepted binding revision and hash
    Then current authorization, approvals, checks, source tip "S1", target tip "M1", merge strategy, and result topology are revalidated
    And "main" changes only by compare-and-set from "M1" to the validated merge result
    And the operation and exact old and new object IDs are audited
