@repository @repository-branches
Feature: Create a Git branch in the development web

  @REQ-WEB-200 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Start a branch from an admitted Git commit without overwriting another ref
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    Then writable Branches offers a new branch at the exact selected Git branch
    And native Git and the branch list keep the confirmed result after restart
    And exact tags and object IDs resolve to the same starts as native Git
    And changed source refs are resolved at execution and existing branch names cannot be overwritten
    And invalid starts, foreign browser origins and withdrawn grants cannot create a branch
    And a governed sibling with direct push cannot use the VANILLA branch command
