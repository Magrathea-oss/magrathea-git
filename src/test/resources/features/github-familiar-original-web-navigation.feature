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

  @REQ-WEB-003 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Work in a truthful, compact, and reliably navigable repository Code workspace
    Approved V8 is the visual and interaction-form authority for this production slice.
    This visual comparison has no advertised SSH endpoint; operational cloning is covered by REQ-WEB-033.
    Given principal "alice" may view group "engineering/platform"
    And repository "road-runner" belongs to "engineering/platform"
    And the deployed service exposes authorization-filtered repository HAL responses backed by real JGit objects and refs and real SQLite catalog and pull-request records
    And the responses include a complete root tree for ref "main", a complete bounded commit history, the exact project document "README.md", the complete current open pull-request collection, and pull request "42"
    And no fixture, stub, mock, hardcoded repository fact, copied reference value, synthetic total, or client-side Fetch replacement supplies those repository facts
    When "alice" follows repository "road-runner" from the canonical namespace "engineering/platform" at a 1440 by 900 pixel browser viewport
    Then the repository link opens the default Code workspace for "engineering/platform/road-runner" without an intermediate repository overview
    And the repository destination and selected Code navigation surface are one semantic browser destination with one canonical URL hash and deep link
    And the workspace uses this content-first compact composition:
      | functional zone       | approved content                                                                                                                        |
      | repository context    | Magrathea Git identity, repository collection context, local repository name, separate owning namespace, and visible canonical ref "refs/heads/main" |
      | primary navigation    | available Code, Commits, and Pull requests destinations                                                                                 |
      | primary column        | one repository toolbar followed directly by the integrated commit row and live file frame                                               |
      | secondary column      | unboxed About information and compact, truthfully planned repository disclosures beginning beside the toolbar                          |
    And it presents no dashboard, hero, card runway, glossy control tile, or full-width toolbar extending across the sidebar
    And the canonical group and repository identities remain authoritative for authorization, diagnostics, and deep-link restoration through unchanged GroupId and RepositoryId UUID hash routes and advertised HAL links
    And the visible breadcrumb reads "Groups / engineering / platform / road-runner" and never "Groups / engineering / engineering/platform / engineering/platform/road-runner"
    And group cards and headings use only these local slugs without an ancestor prefix:
      | canonical group      | visible local slug |
      | engineering          | engineering        |
      | engineering/platform | platform           |
    And repository cards and headings show the local name "road-runner", with owning namespace "engineering/platform" presented separately as navigable context
    And an accessible name may include parent or owning-namespace context for disambiguation, while its visible label remains local
    And the primary-column toolbar presents these current and planned forms in order:
      | position | form                                           | visible disclosure      |
      | 1        | current local ref selector showing "main"      | Ready · Fixed commit    |
      | 2        | Branches destination                           | Ready · Browse          |
      | 3        | Tags destination                               | Ready · Browse          |
      | 4        | Go to file link                                | Ready · Selected commit     |
      | 5        | Add file dropdown silhouette                   | Planned · No write      |
      | 6        | final Code primary silhouette                  | Unavailable · SSH       |
    And each unavailable toolbar form is number-free and structurally inert, with its concise missing-relation reason outside the primary label
    And no unavailable form is a link, button, focus target, or handled control, and none has pointer, hover, pressed, or enabled interaction semantics
    And the final Code silhouette is a 97 by 31 CSS pixel solid "#0c776e" Magrathea-primary form with the original code icon, the exact label "Code", white icon, label, and right-aligned chevron, and no internal divider
    And its visible "Unavailable · SSH" disclosure and inert semantics make clear that familiar solid form is not clone, code-access, or completion evidence
    And Refresh is completely absent, including any rendered control, DOM node, icon or sprite symbol, inventory item, action, CSS slot, reserved space, empty spacer, or interaction
    And at the approved 1311 by 790 and 1440 by 900 pixel desktop comparison viewports the compact geometry reconciles by functional zone:
      | functional zone       | target morphology                                                                 | alignment contract                                                                                           |
      | repository toolbar    | 31 pixel visible controls, 1 pixel borders, 6 pixel radii, compact gaps, and sentence-case labels | toolbar and file-frame left and right edges coincide; control edges and secondary text baselines align       |
      | commit row            | 47 pixel integrated row                                                           | row begins directly beneath the toolbar inside the file frame                                                |
      | file rows             | approximately 37 pixels each                                                       | rows remain compact inside the same primary-column frame                                                     |
      | primary and sidebar   | 28 pixel desktop gap                                                              | sidebar begins level with the toolbar and no toolbar item intrudes into it                                   |
      | bounded desktop workspace | two-column workspace is 1080 pixels wide at both viewports: 808 pixel primary column, 28 pixel gap, and 244 pixel sidebar | browser rounding differs from each listed width and gap by no more than 1 CSS pixel                             |
      | Go to file            | 199 pixels wide at both viewports                                                  | browser rounding differs from the width by no more than 1 CSS pixel                                           |
      | Add file and Code     | 8 pixel gap followed by the 97 by 31 pixel Code silhouette                        | Code and file-frame right edges coincide, reclaimed space belongs to Go to file, and no trailing slot remains |
    And every active repository surface shares one centered 1080 CSS pixel common content axis derived from the browser's actual CSS client width:
      | surface                                                                                          |
      | product and header inner content while the repository destination is active                      |
      | canonical breadcrumb and context bar                                                              |
      | repository identity with its owning-namespace and current-ref context                              |
      | Code, Commits, and Pull requests tabs                                                             |
      | repository workspace enclosing its toolbar, file frame, README content, and sidebar               |
    And the common axis left edge equals half the difference between the actual CSS client width and 1080 pixels, and its right edge equals that left edge plus 1080 pixels
    And current Chrome rendering has these expected common-axis coordinates:
      | comparison viewport | actual CSS client width | expected common axis     |
      | 1311 by 790 pixels  | 1296 pixels             | 108 through 1188 pixels |
      | 1440 by 900 pixels  | 1440 pixels             | 180 through 1260 pixels |
    And every listed outer surface's left and right bounding edges differ from the common axis by no more than one CSS pixel
    And no title, context control, tab, toolbar item, file frame, README surface, or sidebar extends beyond the common axis
    And browser validation compares the actual bounding rectangles of every listed global template surface and of the repository toolbar, file frame, README content, and sidebar; passing only the 808 pixel primary column, 28 pixel gap, and 244 pixel sidebar checks is insufficient
    And browser rounding differs from each bounded desktop target, aligned edge, or planned-reason baseline by no more than one CSS pixel
    And every available repository value and action comes from the current authorized response or an advertised relation
    And any displayed number is derived only from a complete bounded response whose scope is disclosed, while a missing, incomplete, forbidden, stale, or unavailable response shows a reasoned state and never a retained or fabricated value
    And the integrated commit row and file rows use current repository data, while unsupported per-file actors, messages, and timestamps remain absent
    And the unboxed sidebar shows the measured Languages section, ordinary headings, one-pixel separators and current About content, and reserves these compact eventual positions:
      | sidebar disclosure   | truthful missing-data reason             |
      | Releases             | Release relation unavailable             |
      | Packages / Artifacts | Package or artifact relation unavailable |
      | Contributors         | Contributor relation unavailable         |
    And each unavailable sidebar disclosure is visibly "Planned", reasoned, number-free, inert, and neither enclosed by a shared card nor presented as implemented functionality
    When at both 1440 by 900 and 390 by 844 pixel browser viewports "alice" completes each available journey once with a trusted physical pointer at the rendered target and once using only the keyboard:
      | journey action                                  | expected destination                                           |
      | follow repository "road-runner"                 | default Code workspace for "engineering/platform/road-runner" |
      | inspect the selected Code navigation tab         | the same canonical Code workspace                              |
      | follow Commits                                   | canonical commit-history location                              |
      | follow Pull requests                             | canonical pull-request collection                              |
      | open "README.md"                                | canonical exact-file location with current content             |
      | open pull request "42"                          | canonical populated pull-request detail                        |
      | follow Code from another repository destination | default canonical Code workspace                               |
    Then pointer hit testing resolves each activation to its visible labelled control without an overlay or displaced target intercepting it
    And the selected Code navigation tab may be non-interactive or may idempotently keep the same canonical URL and repository context
    And every other available journey changes both visible context and the canonical URL hash to its deep link
    And each action waits for destination-specific content before its network and console checks are evaluated
    And after each action the network check reports no failed, forbidden, or not-found response and the console check reports no related error
    And repository identity, selected ref, Code, Commits, Pull requests, file content, and pull-request detail agree with their current real HAL, JGit, and SQLite responses
    And a stale response cannot replace content for a newer canonical destination
    And the Pull requests collection and pull request "42" remain usable and retain canonical repository identity "engineering/platform/road-runner" at both viewport sizes
    When "alice" uses browser Back and Forward across the journey, reloads every destination, and directly opens every canonical hash deep link
    Then the matching repository Code workspace, commit history, pull-request collection, exact file, or pull-request detail is restored from that location
    And canonical repository identity, selected ref, current section, and selected detail are restored without falling back to another view
    And Back, Forward, reload, and direct-open keep the same UUID hash and HAL identities while restoring the same local breadcrumb, group, and repository labels
    Then every available action has a visible text label and a discernible accessible name, role, and state
    And selection, available state, planned state, and failure state are never communicated by an icon or color alone
    And every keyboard action has a visible focus indicator, text contrast is at least 4.5 to 1, and focus and other non-text indicators contrast by at least 3 to 1
    And narrow-layout available targets are at least 44 by 44 CSS pixels
    And at each listed physical browser viewport the repository template fits within the browser's actual CSS client width, preserves its shared gutters and normal document flow, and has zero page-level horizontal overflow and no clipped active targets; where the toolbar cannot retain its desktop morphology, only the ".planned-toolbar-scroll" region labelled "Planned controls · swipe horizontally" may overflow horizontally, never the page:
      | physical browser viewport |
      | 800 by 790 pixels         |
      | 1023 by 790 pixels        |
      | 1024 by 790 pixels        |
      | 1025 by 790 pixels        |
      | 1127 by 790 pixels        |
      | 1128 by 790 pixels        |
    And at 390 by 844 pixels the active product and header inner content, canonical breadcrumb and context bar, repository identity and context, repository tabs, primary content, and sidebar share the same available page gutters
    And at 390 by 844 pixels primary content precedes the sidebar, visible labels remain present, and the planned-toolbar strip labelled "Planned controls · swipe horizontally" is the only horizontal overflow region
    And the mobile page has no overlap, clipping, or page-level horizontal overflow and does not hide the canonical path, selected ref, current section, visible text labels, or available target
    And neither viewport replaces a local group or repository label with its concatenated canonical path
    And the normal production frontend remains bearer-strict while the separate "build:visual-preview" composition is test-only and excluded from normal static packaging
    And the browser carries no credential and only the isolated visual-preview proxy authenticates proxy-to-backend traffic
    And no credential appears in HTML, JavaScript, CSS, URLs, browser request headers, browser storage, screenshots, reports, or committed artifacts
    And icons remain legible at their registered intended sizes and when the browser is zoomed
    And the experience uses only original Magrathea assets or already-authorized Semantic Icons for their registered roles
    And the asset provenance registry records each source, author, source and local hash, modification, intended role, and declared license status, marking an unknown public license identifier as needing review instead of inventing an SPDX identifier
    And every deployed provenance source reference uses stable public text or project-qualified repository-relative text, while built HTML, JavaScript, CSS, JSON, and SVG expose no absolute private machine path, home-directory segment, temporary path, file URI, or Windows user path
    And the experience retains the original Magrathea Git identity and the canvas "#eef3ef", accent "#0c776e", and night "#08282d" tokens
    And it ships no concrete-reference raster, copied repository data, vendor asset, vendor mark, Octicon, name, logo, mascot, product lockup, or implication of vendor affiliation, endorsement, or sponsorship
    And familiar forge information architecture and interaction conventions do not copy another vendor's protected trade dress
    And approved V8 human acceptance permits implementation, but deployed equivalence and status promotion still require current build, browser, real-data, accessibility, credential-isolation, reactor, documentation, and independent-review evidence
