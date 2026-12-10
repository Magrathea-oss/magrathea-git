@repository @repository-branches @governance
Feature: Apply the current Governance profile to branch writes in the development web

  @REQ-WEB-202 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Create and remove only exact branches allowed by Catalog, Governance and Git
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a governed sibling has a verified branch policy and two branches at the same tip
    And current direct push and a verified profile admit specific governed branch names
    Then governed Branches offers only admitted exact creation names and a merged permitted branch
    When the operator creates the admitted branch and deletes the permitted merged branch
    Then native Git retains only those governed branch changes after restart
    And protected, unmerged, stale and withdrawn authority cannot change governed branch refs
    And a reserved, changed or unavailable profile prevents retained governed branch commands
