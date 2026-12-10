@repository @repository-files
Feature: Change tracked paths through exact Git commits in the development web

  @REQ-WEB-209 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Create and delete a nested file on a ready VANILLA default branch
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    Then the current directory offers file creation while the historical directory has no command
    When the operator creates a nested text file from the directory
    Then the new commit matches native Git staging and opens the exact new file
    And the operator can cancel deletion and then confirm it in a new Git commit
    And native Git and the restarted web show the deleted path and pruned directories correctly
    And stale selections, path collisions and withdrawn grants preserve the current Git tip

  @REQ-WEB-227 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Move a tracked file in a single exact Git commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And Git has an executable binary file and an occupied destination in the captured tree
    Then the captured file offers a move even when it exceeds the preview limit
    When the operator submits the move after a conflicting path and a stale branch
    Then the published tree matches native Git move and records both exact paths
    And moves to other existing and new branches preserve the default and current grants govern further moves

  @REQ-WEB-268 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Copy a tracked file to a new Git path while keeping the source
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And Git tracks a binary executable and an occupied copy destination
    Then the current oversized file offers Copy file through its authorized Git selection
    When the operator copies the file after an occupied path and a changed branch tip
    Then native Git confirms both exact entries, the single-parent commit and the private copy evidence
    And a new copy branch leaves the default unchanged and withdrawing grants prevents further copies
