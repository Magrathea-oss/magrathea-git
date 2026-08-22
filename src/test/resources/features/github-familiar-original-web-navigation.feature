@UC-WEB-NAVIGATION
Ability: Navigate collaboration features through an original and familiar web experience
  The web experience should use familiar repository collaboration information architecture
  while identifying itself as Magrathea Git and using original or appropriately licensed assets.

  @REQ-WEB-001 @functional-requirement @implemented-and-validated
  Scenario: Navigate from a nested group to repository code
    Given principal "alice" may view group "engineering/platform"
    And repository "road-runner" belongs to "engineering/platform"
    When "alice" opens the "engineering/platform" group page
    And follows repository "road-runner"
    Then the repository page identifies the full path "engineering/platform/road-runner"
    And the repository page presents GitHub-familiar navigation to code, commits, and pull requests
    And "alice" can open the code section as a file browser for "engineering/platform/road-runner"
    And "alice" can open the commits section and the pull requests section for "engineering/platform/road-runner"

  @REQ-WEB-002 @functional-requirement @implemented-and-validated
  Scenario: Move between code and pull request work without losing repository context
    Given principal "alice" is viewing the code of repository "engineering/platform/road-runner"
    When "alice" navigates from the code section to the pull requests section
    And opens pull request "42"
    Then the page still identifies repository "engineering/platform/road-runner"
    And the repository identifier and its GitHub-familiar breadcrumb or tab context are preserved
    And "alice" can return from pull request "42" to the repository code section

  @REQ-WEB-003 @functional-requirement @non-functional-requirement @partial
  Scenario: Work repository-first through the original Magrathea Git forge experience
    Given principal "alice" may view group "engineering/platform"
    And repository "road-runner" belongs to "engineering/platform"
    And the deployed service makes its file tree, commit history, and pull request "42" available to "alice"
    And repository "road-runner" has a project description and a README
    When "alice" opens the "engineering/platform" group page in a browser
    Then its existing repositories are the primary route into collaboration
    And repository creation is a secondary option that is labelled "Planned" and non-interactive when unavailable
    When "alice" follows repository "road-runner" at a 1440 by 900 pixel browser viewport
    Then a compact repository header identifies the canonical path "engineering/platform/road-runner"
    And the "Code", "Commits", and "Pull requests" sections appear directly below the repository header
    And before scrolling, the code section shows the actual file tree and latest commit content from "road-runner"
    And the file tree and commit content come from the deployed service rather than catalog, dashboard, or placeholder content
    And available repository actions appear with the content they affect
    And no separate generic "Advertised navigation" card competes with the repository content
    And the project description and README appear after the file list
    When "alice" moves from code to a commit detail and then to pull request "42" through the pull requests section
    Then the canonical repository path and current section remain clear at every destination
    And "alice" can return to the code section without losing repository context
    When "alice" follows the same journey using only a keyboard and at a narrow browser viewport
    Then every available action is keyboard operable and has a visible focus indicator
    And the repository header, section navigation, contextual actions, and content adapt without hiding the canonical path or current section
    And every capability unavailable from the deployed service is either absent or visibly labelled "Planned" and non-interactive
    And the experience retains the original Magrathea Git product name, visual template, components, assets, and copy
    And Magrathea-owned navigation, components, assets, and copy contain no GitHub, Octocat, Invertocat, or other vendor name, logo, mascot, product lockup, or mark
    And the experience neither claims nor implies vendor affiliation, endorsement, or sponsorship
    And every non-Magrathea asset has approved provenance and permission for its use
