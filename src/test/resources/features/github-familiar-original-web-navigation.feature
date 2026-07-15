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

  @REQ-WEB-003 @non-functional-requirement @not-implemented
  Scenario: Present a familiar collaboration experience with an original Magrathea Git identity
    Given a collaborator opens the Magrathea Git web experience
    Then its product name, visual identity, components, assets, and copy are original Magrathea Git presentation
    And familiar GitHub-like information architecture and interaction patterns may be used without copying GitHub's product identity
    And no GitHub, Octocat, or Invertocat name, logo, mascot, product lockup, or other mark is presented as Magrathea Git branding
    And the experience neither claims nor implies GitHub affiliation, endorsement, or sponsorship
    And a descriptive GitHub reference appears only inside an explicit migration or integration function and is text-only by default
    And actual use of a GitHub or other third-party mark requires the applicable permission and remains secondary to Magrathea Git identity
    And every shipped or runtime-fetched third-party asset is appropriately licensed and approved for that use
    And no unlicensed, copied, remotely drifting, or provenance-unknown third-party asset is permitted
    And this requirement does not yet require an automated asset-license ledger or build gate and does not claim a legal conclusion
