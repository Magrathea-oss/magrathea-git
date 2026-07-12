@UC-WEB-NAVIGATION
Ability: Navigate collaboration features through an original and familiar web experience
  The web experience should use familiar repository collaboration information architecture
  while identifying itself as Magrathea Git and using original or appropriately licensed assets.

  @REQ-WEB-001 @functional-requirement @not-implemented
  Scenario: Navigate from a nested group to repository code
    Given principal "alice" may view group "engineering/platform"
    And repository "road-runner" belongs to "engineering/platform"
    When "alice" opens the "engineering/platform" group page
    And follows repository "road-runner"
    Then the repository page identifies "engineering/platform/road-runner"
    And "alice" can navigate to its code, commits, and pull requests

  @REQ-WEB-002 @functional-requirement @not-implemented
  Scenario: Move between code and pull request work without losing repository context
    Given principal "alice" is viewing code in "engineering/platform/road-runner"
    When "alice" navigates to pull requests
    And opens pull request "42"
    Then the page still identifies repository "engineering/platform/road-runner"
    And "alice" can return to the repository code

  @REQ-WEB-003 @non-functional-requirement @needs-review @not-implemented
  Scenario: The collaboration interface presents original product identity
    Given a collaborator opens the Magrathea Git web experience
    Then the interface identifies the product as "Magrathea Git"
    And the interface does not present GitHub branding as Magrathea Git branding
    And every third-party visual asset in the interface has recorded license approval
