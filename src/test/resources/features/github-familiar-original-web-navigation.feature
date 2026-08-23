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
  Scenario: Work in a truthful, locally labelled, and reliably navigable repository workspace
    Automated evidence for this scenario does not replace the external human acceptance
    required for the corrected local-label experience.
    Given principal "alice" may view group "engineering/platform"
    And repository "road-runner" belongs to "engineering/platform"
    And the deployed service exposes authorization-filtered repository HAL responses backed by real JGit objects and refs and real SQLite catalog and pull-request records
    And the responses include a complete root tree for ref "main", a complete bounded commit history, the exact project document "README.md", the complete current open pull-request collection, and pull request "42"
    And no fixture, stub, mock, or client-side replacement supplies those repository facts
    When "alice" follows repository "road-runner" from the canonical namespace "engineering/platform" at a 1440 by 900 pixel browser viewport
    Then the repository link opens the default Code workspace for "engineering/platform/road-runner" without an intermediate repository overview
    And the repository destination and selected Code surface are one semantic browser destination with one canonical URL hash and deep link
    And the canonical group and repository identities remain authoritative for authorization, diagnostics, and deep-link restoration through unchanged GroupId and RepositoryId UUID hash routes and advertised HAL links
    And the visible breadcrumb reads "Groups / engineering / platform / road-runner" and never "Groups / engineering / engineering/platform / engineering/platform/road-runner"
    And group cards and headings use only these local slugs without an ancestor prefix:
      | canonical group      | visible local slug |
      | engineering          | engineering        |
      | engineering/platform | platform           |
    And repository cards and headings show the local name "road-runner", with owning namespace "engineering/platform" presented separately as navigable context
    And an accessible name may include parent or owning-namespace context for disambiguation, while its visible label remains local
    And the workspace presents this V3 hierarchy:
      | level                  | content                                                                                                           |
      | product context        | Magrathea Git identity and repository collection context                                                          |
      | repository context     | canonical repository identity and the exact current-ref snapshot                                                   |
      | primary navigation     | Code, Commits, and Pull requests                                                                                   |
      | primary work           | current ref, latest commit, repository collection and refresh actions, file workbench, and project document       |
      | supporting status      | About, repository pulse, and the planned forge runway                                                             |
    And the workspace classifies exactly these widgets:
      | status       | count | widgets                                                                                                                                        |
      | live         | 8     | Repository identity; Current ref; Latest commit; File workbench; Project document; About; Repository collection; Refresh repository           |
      | derived-live | 4     | Code navigation; Commits navigation; Pull requests navigation; Repository pulse                                                               |
      | planned      | 7     | Clone/access; Branches/tags; Contributors/membership; Releases; External checks; External artifacts; Governance/settings                      |
    And every live value and action comes from the current authorized response or an advertised relation
    And derived-live values and numbers are calculated only from complete, bounded responses whose scope and completeness are disclosed beside the value
    And repository pulse counts describe only the complete returned root level, complete bounded history, and complete current open pull-request collection rather than wider repository totals
    And a missing, incomplete, forbidden, stale, or unavailable response replaces its affected live or derived-live value with a disclosed state and never retains a stale number
    And the planned External checks and External artifacts represent Jenkins-like check providers and Nexus-like artifact repositories without displaying either vendor's marks
    And every planned widget is inert, visibly labelled "Planned", number-free, neither a link nor a button, and explains which backend relation is missing without showing a fake value, URL, command, result, or identity
    And visibility of the seven "Planned" widgets is gap disclosure only and does not implement those capabilities or count them as complete forge functionality
    When at both 1440 by 900 and 390 by 844 pixel browser viewports "alice" completes each journey action once with a trusted physical pointer at the rendered target and once using only the keyboard:
      | journey action                                      | expected destination                                            |
      | follow repository "road-runner"                     | default Code workspace for "engineering/platform/road-runner"  |
      | inspect the selected Code tab                        | the same canonical Code workspace                               |
      | follow Commits                                       | canonical commit-history location                               |
      | follow Pull requests                                 | canonical pull-request collection                               |
      | open "README.md"                                    | canonical exact-file location                                   |
      | open pull request "42"                              | canonical populated pull-request detail                         |
      | follow Code from another repository destination      | the default canonical Code workspace                            |
    Then pointer hit testing resolves each activation to its visible labelled control without an overlay or displaced target intercepting it
    And the currently selected Code tab may be non-interactive or may idempotently keep the same canonical URL and context
    And every other active journey destination changes both the visible context and the canonical URL hash to its deep link
    And each action waits for its destination-specific content before its network and console gates are evaluated
    And after each action the network gate reports no failed, forbidden, or not-found response and the console gate reports no related error
    And repository identity, Code, Commits, Pull requests, file content, and pull-request detail agree with their current real HAL, JGit, and SQLite responses
    And the Pull requests collection and pull request "42" remain usable and retain the canonical repository identity "engineering/platform/road-runner" at both viewport sizes
    When "alice" uses browser Back and Forward across the journey, reloads every destination, and directly opens every canonical hash deep link
    Then the matching repository Code, commit history, pull-request collection, exact file, or pull-request detail is restored from that location
    And the canonical repository identity, selected ref, current section, and selected detail are restored without falling back to another view
    And Back, Forward, reload, and direct-open keep the same UUID hash and HAL identities while restoring the same local breadcrumb, group, and repository labels
    Then every action has a visible text label and a discernible accessible name, role, and state
    And selection, live state, derived-live state, planned state, and failure state are never communicated by an icon or color alone
    And every keyboard action has a visible focus indicator, text contrast is at least 4.5 to 1, and focus and other non-text indicators contrast by at least 3 to 1
    And narrow-layout action targets are at least 44 by 44 CSS pixels wherever the complete target can be enlarged
    And at both viewport sizes the hierarchy adapts without overlap, clipping, or horizontal page overflow and without hiding the canonical path, selected ref, current section, visible text labels, or active target
    And neither viewport replaces a local group or repository label with its concatenated canonical path
    And icons remain legible at their registered intended sizes and when the browser is zoomed
    And the experience uses exactly five byte-identical generic original Semantic Icons assets and twelve original Magrathea custom forge icons for their registered roles
    And the asset provenance registry records each source, author, source and local hash, modification, intended role, and declared license status
    And the provenance registry marks a missing public license identifier as needing review rather than inventing an SPDX identifier
    And the experience retains the original Magrathea Git identity and the canvas "#eef3ef", accent "#0c776e", and night "#08282d" tokens
    And familiar forge information architecture and interaction conventions do not copy another vendor's protected trade dress
    And Magrathea-owned product chrome and icons contain no vendor name, logo, mascot, product lockup, or mark and imply no vendor affiliation, endorsement, or sponsorship
