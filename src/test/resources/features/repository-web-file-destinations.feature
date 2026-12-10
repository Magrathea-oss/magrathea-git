@repository @repository-files @pull-requests
Feature: Choose an exact branch for a web file change

  @REQ-WEB-213 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Update an existing branch or publish a new branch and hand it to Code Review
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And the installation owner enables Code Review for that repository and restarts the web application
    And Git contains distinct default and selected commits with branches and typed tags
    Then the editor offers the live branches at the captured commit
    When the operator commits the file to another existing branch at that commit
    Then Git changes only the selected existing branch
    When the operator commits another file edit to a new branch from the captured default
    Then the first tip of the new branch is the exact new commit and the default is unchanged
    And the operator opens a pull request explicitly from the confirmed new branch
    And changed source or destination refs and occupied new branch names cannot publish
    And binary upload follows the same existing-branch destination guard
