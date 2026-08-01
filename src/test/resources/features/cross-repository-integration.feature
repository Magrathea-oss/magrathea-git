@UC-CROSS-REPOSITORY-INTEGRATION
Ability: Authorize cross-repository integration through the governance policy evaluator

  @REQ-GOV-036.1 @functional-requirement @placeholder
  Scenario: Authorize cross-repository integration
    Given source "X" and target "Y" are distinct Magrathea-hosted stable repository identities
    And no client URL, path, remote, or shell command selects either repository
    And the merger currently has source-read and target typed-merge permission
    And contribution and review facts bind the exact source repository, ref, and object ID to the exact target repository, ref, and object ID
    And both repositories use the same Git object format, the required source history is complete and non-shallow, and the target relies on no source alternate or promisor object
    When the merger requests the initially supported MERGE_COMMIT integration
    Then authorization is ALLOW with a MERGE_COMMIT effect plan
    And authorization, binding, review, source ref, and target ref facts are re-read at execution time
    And policy evaluation itself performs no transfer, filesystem, network, script, or shell work

  @REQ-GOV-036.2 @functional-requirement @partial
  Scenario: Transfer missing object closure to target quarantine
    Given authorization is ALLOW for cross-repository MERGE_COMMIT integration
    And some source objects are already present in target
    When the transfer is initiated
    Then only the missing object closure reachable from the authorized source tip and required by the plan enters an internal target-side quarantine
    And no source ref or tag is transferred
    And the transfer stays within 64 MiB of pack data, 50000 objects, 16 MiB per object, delta depth 50, and all applicable gov-limits-v1 time and graph bounds

  @REQ-GOV-036.3 @functional-requirement @partial
  Scenario: Verify and promote from quarantine
    Given a verified quarantine pack with valid checksums, object IDs, object types, strict object validity, connectivity, and the exact authorized closure
    When promotion is requested
    Then only the target ref is updated from its expected object ID after promotion
    And the source repository remains unchanged
    And a failed target compare-and-swap leaves no ref to promoted objects; any unreachable objects are audited and cleaned later
    And a commit signature is not treated as authorization unless a separately accepted trust primitive requires it
