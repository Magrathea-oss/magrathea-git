@repository @repository-tags
Feature: Inspect tag mutation evidence in the development web

  @REQ-WEB-198 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Read a repository-scoped audit window while the operator retains current access
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    Then authorized Tags offers a repository-scoped audit with an empty first window
    When admitted Git commands record completed, rejected and pending attempts across two audit windows
    Then the operator inspects the exact evidence and its older window using the keyboard on mobile
    And a newer attempt preserves the older window and arbitrary cursors reveal no other evidence
    And a temporary audit storage failure clears the evidence and allows retry
    And withdrawing direct push removes audit access while Tags stays readable
