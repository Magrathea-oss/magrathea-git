@UC-NAMESPACE-ORGANIZATION
Ability: Organize repositories in nested groups with inherited permissions
  Magrathea Git must let collaborators use repositories in arbitrarily deep group paths
  while authorization follows the resolved repository identity and current group permissions.

  @REQ-NS-001 @functional-requirement @implemented-and-validated
  Scenario: Create a repository below several subgroup levels
    Given the group "engineering" contains the subgroup "platform"
    And the subgroup "engineering/platform" contains the subgroup "security"
    When an authorized collaborator creates the repository "key-service" in "engineering/platform/security"
    Then the repository has the canonical path "engineering/platform/security/key-service"
    And it is listed in the "engineering/platform/security" group

  @REQ-NS-002 @functional-requirement @implemented-and-validated
  Scenario: A permission granted on an ancestor applies to a descendant repository
    Given the repository "engineering/platform/security/key-service" exists
    And principal "alice" has repository-read permission inherited from "engineering"
    When "alice" requests the repository summary
    Then the repository summary is available to "alice"
    And the authorization decision identifies "engineering" as the inherited permission scope

  @REQ-NS-003 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Authorization follows stable repository identity rather than a raw storage path
    Given "engineering/platform/security/key-service" resolves to repository "repo-1042"
    And principal "mallory" has no read permission for repository "repo-1042"
    When "mallory" requests that repository through its namespace path
    Then access is denied
    And no repository storage path is used as authorization evidence
