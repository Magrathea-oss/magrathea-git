@repository @revision-comparison
Feature: Compare two revisions within an authorized Git repository

  @REQ-WEB-235 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover a comparison and parent diff when a required Git object is unavailable
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a native Git merge has distinct small changes against its two parents
    Then a missing diff blob prevents the selected comparison and retry recovers the pinned pair
    And the selected merge parent and its patch require the same blob while independent diffs remain readable
    And a missing traversed commit or tree is distinguished from an unknown or invalid selection
    And the native attributed diff identifies an unavailable required blob
    And a fresh repository read denial conceals the unavailable comparison inputs

  @REQ-WEB-037 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Compare diverging histories and share the exact base, head and method
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And Git contains distinct default and selected commits with branches and typed tags
    And the inspected history includes a merge with distinct parents and binary and oversized changes
    Then comparing the diverging tips agrees with native Git for both comparison methods
    And comparison distinguishes unrelated histories and refuses an incomplete patch download
    And recent divergences in a deep history, ambiguous ancestry and graph limits have distinct outcomes
    And the browser compares a branch, tag and exact commit, restores the method and downloads an applicable patch
    And comparing invalid or foreign objects and revoking repository access conceals the result

  @REQ-WEB-081 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Retry a temporary failure of an exact revision comparison
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the inspected history includes a merge with distinct parents and binary and oversized changes
    Then retry recovers the exact comparison pair and method and restores keyboard focus
    And the same comparison retry after permission revocation shows no diffs or ref suggestions

  @REQ-WEB-128 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate an unexpected error in the exact revision comparison
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the inspected history includes a merge with distinct parents and binary and oversized changes
    Then an unexpected comparison error displays its logged reference and retries the selected pair and method
    And revoking the repository grant before the comparison retry removes its reference and ref suggestions

  @REQ-WEB-151 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Page through the head-only commits of an exact comparison
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a comparison branch has seventy commits after the selected base
    Then the comparison pages enumerate the native Git head-only set without changing the comparison
    And keyboard paging reveals the new window and the browser restores it after the branch advances
    And a failed comparison commit page retries the same selection under current read access

  @REQ-WEB-272 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect commits only in the base without reversing the comparison
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a comparison branch has seventy commits after the selected base
    And a merge adds a second ancestry to the comparison base
    Then the base commit pages match native Git while the comparison and patch keep their direction
    And switching sides and paging retains the pinned comparison through branch movement and browser history
    And a base commit page retries at the same side under current read access

  @REQ-WEB-273 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Choose a best common ancestor of two captured revisions
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the comparison tips have two distinct best common ancestor trees
    Then Compare exposes the exact native Git merge bases and admits only those choices
    When the operator selects each ancestor in a scoped comparison
    Then the pinned file comparison and downloaded patch use the chosen ancestor
    And the same ancestor and scope are retried only under current repository read access

  @REQ-WEB-289 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Mark commits that introduce equivalent Git patches on opposing revisions
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And divergent histories contain separately committed equivalent patches on different pages
    Then both commit sides mark only the native Git patch equivalents and retain the complete comparison
    And the browser keeps the patch marks on the pinned commits across pages and branch movement
    And a missing historical Git tree withholds patch marks while the direct diff remains available
    And current READ is required to retrieve the equivalence marks

  @REQ-WEB-152 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Page through changed files at the exact comparison
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a comparison branch has seventy commits after the selected base
    And the comparison head changes more than two pages of files
    Then changed-file pages match native Git and offer the same complete applicable patch
    And the file pages disclose an exhausted tree budget without offering a partial download
    And the browser restores the selected file page and its complete download after the branch moves and brings the recovered file controls into view under current access

  @REQ-WEB-277 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Read the complete Git patch line totals on every comparison page
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a comparison branch has seventy commits after the selected base
    And the comparison head changes more than two pages of files
    Then complete patch line totals agree with native Git across comparison pages and path scopes
    And a truncated comparison withholds complete patch line totals
    And keyboard paging and reload preserve the complete totals under current repository read access

  @REQ-WEB-153 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Download an applicable comparison patch containing binary changes
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the compared revisions have mixed text and binary changes
    Then native Git applies and reverses the complete binary patch for each comparison method
    And comparisons exceeding a blob or serialization limit withhold the entire download
    And the browser downloads the exact binary patch after a branch moves and conceals it after read revocation

  @REQ-WEB-167 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Group Git renames across the pages of an exact comparison
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the comparison contains exact and edited renames across changed-file pages
    Then the changed-file pages and complete patch agree with Git rename detection
    And the browser keeps both paths on the pinned file page after the branch moves
    And the comparison discloses when the rename budget is exceeded

  @REQ-WEB-295 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Compare exact trees with Git rename detection disabled
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And the comparison contains exact and edited renames across changed-file pages
    Then disabling renames matches all native Git path rows and provides the complete reversible patch
    And the browser restores the no-renames file window and downloads the exact patch after the branch moves
    And conflicting comparison options and revoked READ disclose no comparison

  @REQ-WEB-168 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect copies detected by Git in an exact comparison
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a comparison includes a rename and copies from changed and unchanged source files
    Then the optional copy view matches native Git and keeps a reversible complete download
    And the browser preserves copy detection on the selected file page after the branch moves
    And the comparison discloses its copy detection limit and still checks current read access

  @REQ-WEB-181 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Follow numbered lines from a split comparison to the exact Git files
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And Git records different entry versions across two merge parents and a paged comparison
    Then the numbered comparison hunks agree with Git within the displayed line budget
    And the browser follows both sides of the split diff and restores the exact layout and file page

  @REQ-WEB-182 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Limit a revision comparison to a literal Git path
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And Git records different entry versions across two merge parents and a paged comparison
    And a captured head adds paths that distinguish a literal file from a wildcard
    Then the scoped file pages, rename and copy pairings, and complete patch agree with native Git
    And the browser restores the scoped comparison and file page after branch movement
    And an invalid scope or revoked read cannot disclose scoped changes

  @REQ-WEB-217 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Ignore whitespace in a pinned comparison while preserving its complete Git patch
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And Git publishes formatting-only and substantive changes between two commits
    Then the whitespace view matches native Git and downloads the complete reversible patch
    And the comparison browser restores the whitespace choice after ref movement and reload
    And duplicate whitespace options and revoked READ cannot return a comparison

  @REQ-WEB-263 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Read more context in a pinned revision comparison without changing its Git patch
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And Git records different entry versions across two merge parents and a paged comparison
    Then the expanded comparison matches context from both native Git methods and keeps its exact patch
    And the browser preserves the expanded comparison and opens the captured context line after a ref moves
    And the display budget preserves the complete comparison download while invalid or denied context requests disclose no changes

  @REQ-WEB-219 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect copies from unchanged Git files in an exact comparison
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a comparison includes a rename and copies from changed and unchanged source files
    Then the all-source copy view matches native Git and offers the complete reversible patch
    And an edited copy can be found when the scoped comparison only adds its destination
    And the browser preserves unchanged copy sources on the pinned second file page
    And an exhausted unchanged source budget and revoked READ have distinct outcomes
