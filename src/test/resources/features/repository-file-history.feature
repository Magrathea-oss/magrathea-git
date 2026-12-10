@repository @file-history
Feature: Trace an exact file through Git history

  @REQ-WEB-038 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Follow a renamed file across a merge and reopen its historical version
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a side branch edits and renames a tracked file and merges into the selected history
    Then file history reports real path changes across pages and follows the edited rename
    And a resolved merge preserves both path histories and their common change only once
    And UTC date bounds filter the complete lineage and continuation stays bound to its query
    And a browser opens history from the file, restores a page, and reads the older path at its commit
    And history identifies a signed commit and stays accessible when a file exceeds the preview limit
    And file history contains invalid selections, work limits, foreign objects and revoked permissions

  @REQ-WEB-251 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Follow a pinned file along Git's first-parent history
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And Git records a file rename, first-parent edits and a merge that changes the file
    Then first-parent file history matches Git across bounded pages and excludes side commits
    And first-parent history remains readable when an unselected merge parent is unavailable
    And a dated first-parent page recovers and restores its historical path after the branch advances
    And changing the traversal starts its own window and Back restores the captured page
    And mismatched traversal cursors and revoked permission disclose no file changes

  @REQ-WEB-079 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover a dated file history continuation after temporary storage loss
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a side branch edits and renames a tracked file and merges into the selected history
    Then keyboard retry restores the same dated file history window after an outage
    And retrying file history after revocation retains the date filters and shows no changes

  @REQ-WEB-134 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Correlate an unexpected error in the dated file history continuation
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a side branch edits and renames a tracked file and merges into the selected history
    Then an unexpected history read shows its logged reference and retries the selected date window and cursor
    And a denied file history retry clears the reference and changes while keeping the date selection

  @REQ-WEB-234 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover exact history when a required Git object is unavailable
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And Git contains distinct default and selected commits with branches and typed tags
    And a captured rename history has individually stored Git objects and an available later branch tip
    When a parent needed on the dated file history continuation becomes unavailable
    Then the exact dated continuation recovers by keyboard after the object returns and the branch advances
    And Commits also withholds partial history and retries the captured revision
    And a missing rename input reports an unavailable object while unrelated history and unknown selections keep their outcomes
    And a fresh read denial conceals the state of the unavailable history input
