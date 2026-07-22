@UC-PULL-REQUESTS
Ability: Collaborate through pull requests and merge against current repository state
  A pull request records a proposal and conversation around source and target refs.
  Git refs remain authoritative, so merge authorization and observed tips must be revalidated at execution.

  @REQ-PR-001 @functional-requirement @implemented-and-validated
  Scenario: Open a pull request between readable refs
    Given principal "alice" may read source branch "feature/navigation"
    And principal "alice" may read target branch "main"
    When "alice" opens a pull request from "feature/navigation" to "main" titled "Improve navigation"
    Then the pull request is open
    And it records the source and target refs
    And it is listed for the target repository

  @REQ-PR-002 @functional-requirement @implemented-and-validated
  Scenario: Collaborators continue a pull request conversation
    Given pull request "42" is open
    And principal "bob" may view and comment on pull request "42"
    When "bob" adds the comment "Please include the empty-state behavior"
    Then the comment appears in the pull request conversation attributed to "bob"

  @REQ-PR-003 @functional-requirement @implemented-and-validated
  Scenario: Close an open pull request without changing its target ref
    Given pull request "42" is open against target branch "main"
    And principal "alice" may close pull request "42"
    When "alice" closes pull request "42"
    Then pull request "42" is closed
    And target branch "main" remains unchanged

  @REQ-PR-004 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Merge an authorized and currently mergeable pull request
    Given pull request "42" is open from source branch "feature/navigation" to target branch "main"
    And the current source and target tips are mergeable under repository policy
    And principal "bob" currently has permission to merge into "main"
    When "bob" merges pull request "42"
    Then "main" is updated from the revalidated target tip to the merge result
    And pull request "42" is marked merged
    And the merger and old and new target object IDs are audited

  @REQ-PR-005 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: A changed ref makes an earlier merge decision stale
    Given pull request "42" was evaluated using source object ID "S1" and target object ID "T1"
    And <changed ref> now points to <current object ID>
    When a collaborator attempts to merge pull request "42"
    Then the merge attempt is rejected as stale
    And target branch "main" is not updated by that attempt
    And mergeability is recomputed from the current source and target tips

    Examples:
      | changed ref                  | current object ID |
      | source branch "feature/navigation" | "S2"             |
      | target branch "main"               | "T2"             |

  @REQ-PR-006 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Merge permission is revoked before execution
    Given principal "bob" was permitted to inspect mergeability for pull request "42"
    And "bob" no longer has permission to merge into "main" at execution time
    When "bob" attempts to merge pull request "42"
    Then the merge is denied
    And target branch "main" remains unchanged
    And pull request "42" remains open
