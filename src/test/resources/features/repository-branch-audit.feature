@repository @repository-branches @audit
Feature: Preserve conditional web branch mutation evidence

  @REQ-WEB-203 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Persist exact branch attempts and observed outcomes under current repository authority
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a governed sibling has a verified branch policy and two branches at the same tip
    Then admitted branch creation and deletion retain exact Git and policy evidence
    And known ref conflicts and rejected ancestry are terminal while denied commands cannot enter the evidence
    And Git cannot publish a branch change if the audit attempt fails to commit
    And a failed audit confirmation leaves the Git result pending across restart
