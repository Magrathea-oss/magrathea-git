@repository @repository-files
Feature: Commit an exact text file edit through the development web

  @REQ-WEB-208 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Edit one tracked text file on a ready VANILLA default branch
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    Then the current nested text file offers editing while its old snapshot stays read-only
    When the operator saves the edited file through a Git commit
    Then native Git and the restarted browser show the exact one-file commit
    And a moved default preserves the browser draft and rejects the stale save
    And invalid content, paths, origins and withdrawn grants cannot publish an edit
