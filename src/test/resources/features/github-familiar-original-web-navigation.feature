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
  Scenario: Navigate a task-focused repository through reliable browser locations
    Given principal "alice" may view group "engineering/platform"
    And repository "road-runner" belongs to "engineering/platform"
    And the deployed service makes ref "main", its latest commit, file "README.md", commit history, and pull request "42" available to "alice"
    And repository "road-runner" has a project description and a README
    When "alice" opens the root Groups page and follows the canonical namespace path to "engineering/platform"
    Then existing repositories are the primary route into collaboration
    And repository creation, when offered in the namespace context, is secondary and is labelled "Planned" and non-interactive when unavailable
    When "alice" follows repository "road-runner" at a 1440 by 900 pixel browser viewport
    Then a compact repository header identifies the canonical path "engineering/platform/road-runner"
    And the breadcrumb starts with the active root destination "Groups" and exposes the full parent path "Groups / engineering / platform" before "road-runner"
    And the "Code", "Commits", and "Pull requests" sections appear directly below the repository header
    And before scrolling, the selected ref "main", latest commit, and actual file table are visible
    And the visual hierarchy makes repository identity, selected ref, latest commit, file table, and project description the dominant task-focused content
    And available repository actions appear with the content they affect
    And the README follows the file table
    And no generic planned-capability grid, separate "Advertised navigation" card, or unrelated create-repository control appears in the repository work surface
    And repository identity, refs, commits, files, file contents, project description, pull-request collection, and pull-request detail come from the real deployed backend without a fixture, stub, mock, or client-side replacement response
    When at desktop and narrow browser viewports "alice" uses trusted physical-pointer input at the rendered position of every advertised active link in this journey, rather than script-synthetic activation:
      | advertised destination                  | expected visible location                         |
      | Groups                                  | root namespace collection                         |
      | engineering                             | parent namespace                                  |
      | engineering/platform                    | nested namespace and its repositories             |
      | engineering/platform/road-runner        | repository overview                               |
      | Code                                    | file browser for ref main                         |
      | Commits                                 | commit history for engineering/platform/road-runner |
      | Pull requests                           | pull-request collection for engineering/platform/road-runner |
      | README.md                               | README.md file content in engineering/platform/road-runner |
      | pull request 42                         | populated pull-request 42 detail                  |
    Then browser hit testing resolves each pointer activation to its advertised interactive control without an overlay or displaced target intercepting it
    And every destination has a distinct perceivable view and deep-linkable browser location
    And every successful activation changes both the visible context and browser URL to the advertised destination
    And no activation produces a related console error or a failed, forbidden, or not-found network response
    And the Pull requests collection and advertised pull request "42" remain usable and retain the full canonical repository title "engineering/platform/road-runner" at both viewport sizes
    When "alice" traverses those locations, uses browser Back and Forward, reloads each destination, and directly opens each destination URL
    Then the matching namespace, repository, section, file, or pull-request view is restored from its browser URL
    And the canonical breadcrumb, selected ref, current section, and repository title are restored without falling back to another view
    When "alice" follows the same journey using only a keyboard and at a narrow browser viewport
    Then every advertised action is keyboard operable, has a visible focus indicator, and exposes a discernible accessible name, role, and state
    And the repository header, breadcrumb, section navigation, contextual actions, and content adapt without hiding or obscuring the full canonical path, selected ref, current section, or active target
    And every capability unavailable from the deployed service is either absent or visibly labelled "Planned" and non-interactive
    And the experience retains the original Magrathea Git product name, visual identity, template, components, assets, and copy
    And familiar forge information architecture and interaction conventions do not copy another vendor's protected trade dress
    And Magrathea-owned navigation, components, assets, and copy contain no GitHub, Octocat, Invertocat, or other vendor name, logo, mascot, product lockup, or mark
    And the experience neither claims nor implies vendor affiliation, endorsement, or sponsorship
    And every non-Magrathea asset has approved provenance and permission for its use
