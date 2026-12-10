@repository @commit-search
Feature: Search reachable commits in an authorized revision

  @REQ-WEB-040 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Filter a pinned commit graph and continue through bounded windows after the branch moves
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a searchable merge history contains multiple authors, literal message text and dated commits
    Then every page of filtered commits agrees with Git after the selected branch advances
    And a sparse search distinguishes further traversal, exhaustion and a hard storage work limit
    And the browser filters the selected history, reloads its continuation and reopens a matching commit
    And invalid queries, exchanged cursors, foreign objects and revoked access disclose no history

  @REQ-WEB-176 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Follow only the first parent through a merge history
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a searchable merge history contains multiple authors, literal message text and dated commits
    Then the first-parent pages agree with native Git before and after a branch update
    And first-parent and all-parent continuations cannot be exchanged
    And the browser keeps first-parent traversal in the filtered search and restored continuation
    And revoking read access conceals the first-parent continuation

  @REQ-WEB-221 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Search the Git history of one literal file or directory
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the captured Git history contains a literal directory, unrelated changes and a merge
    Then paged path search agrees with native Git and composes with traversal and message filters
    And directory History opens the literal search and restores its window after the branch advances
    And invalid paths, exchanged continuations and revoked READ disclose no path history

  @REQ-WEB-294 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Search full Git path history through a merge that kept its first parent's content
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a merge keeps the path from its first parent and discards multiple pages of side changes
    Then full path history pages agree with native Git across traversal and commit range options
    And the browser restores the pinned full path history and resets its mode when the path is cleared
    And invalid history modes, unavailable side ancestry and revoked READ never disclose the selected window

  @REQ-WEB-290 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Filter a pinned history to merge or non-merge commits
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a captured history has multiple pages of merge and non-merge commits
    Then both commit type filters page through the same results as native Git with path and traversal selections
    And the browser restores a merge-only continuation after the branch advances and can select non-merge commits
    And mismatched commit type cursors and revoked READ disclose no history

  @REQ-WEB-291 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Exclude the history reachable from a second exact Git commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a captured history has an exact baseline on a divergent branch
    Then the complete range pages agree with native Git with traversal, type and literal path filters
    And the browser restores the same range page after both branch tips advance
    And invalid endpoints, exchanged range cursors and revoked READ disclose no history

  @REQ-WEB-296 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Follow Git ancestry from the excluded commit in a pinned history range
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a captured range includes descendants of the excluded commit and merged side ancestry
    Then the ancestry pages agree with native Git for the pinned range and selected history filters
    And the browser restores the ancestry continuation after both branches advance
    And invalid ancestry selections, exchanged cursors and revoked READ disclose no history

  @REQ-WEB-225 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find commits that added or removed occurrences of literal changed text
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the captured Git history adds, removes and preserves occurrences of literal text
    Then changed text search agrees with native Git across windows, paths and merge traversal
    And the browser applies changed text and restores its continuation after the branch moves
    And invalid changed text, exchanged continuations and revoked READ disclose no matching commits

  @REQ-WEB-252 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find commits whose added or removed lines match a Git regular expression
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the captured Git history adds, removes and preserves occurrences of literal text
    Then pattern search matches Git's added and removed lines across pages, paths and merge traversal
    And the mobile browser corrects an invalid Git pattern and restores its captured continuation after the branch moves
    And invalid patterns, conflicting filters, exchanged cursors and revoked READ disclose no commits

  @REQ-WEB-253 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find historical changes involving an exact Git object ID
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the captured history changes a shared binary blob and records an absent submodule target
    Then exact object search agrees with native Git across paths, pages, merges and object types
    And the browser opens the recorded submodule history and restores a paged object search after the branch moves
    And invalid object IDs, conflicting filters, exchanged cursors and revoked READ disclose no commits

  @REQ-WEB-041 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Poll a branch feed as its head changes under current repository permission
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a searchable merge history contains multiple authors, literal message text and dated commits
    Then the selected local branch feed survives the arrival of commit history and its XML points to the published commits
    And polling the same feed after a ref advance yields the new head and preserves stable item identities
    And denied, invalid and foreign branch feed reads publish no cached items

  @REQ-WEB-078 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover a failed commit search at its selected continuation
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a searchable merge history contains multiple authors, literal message text and dated commits
    Then keyboard retry recovers the failed commit window with the same filters and cursor after the branch advances
    And a delayed commit search retry cannot replace results for new filters
    And a denied commit search retry retains filters and displays no history

  @REQ-WEB-137 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate an unexpected error in a filtered commit search continuation
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a searchable merge history contains multiple authors, literal message text and dated commits
    Then an unexpected commit search error shows its logged reference and retries the captured filters and cursor after the branch moves
    And a denied commit search retry clears the reference and results while keeping the filters

  @REQ-WEB-237 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover an exact history search when a required Git object is unavailable
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a captured changed-text history has individually stored Git objects and an available later branch tip
    Then a missing merge parent stops the all-parent search and branch feed while first-parent metadata remains readable
    And a missing historical tree stops native path search while metadata remains readable
    And a missing source blob stops the changed-text continuation and the exact browser retry succeeds after the branch advances
    And a current read denial conceals required history faults while an unknown selection remains absent
