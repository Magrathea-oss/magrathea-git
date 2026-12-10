@repository @repository-branches @audit
Feature: Recover interrupted development web branch observations from Git

  @REQ-WEB-204 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover exact published attempts while preserving ambiguous evidence and native refs
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a governed sibling has a verified branch policy and two branches at the same tip
    And exact branch effects lose their observations behind older attempts
    And the development installation restarts with writable audit storage
    Then the exact published creation and deletion gain durable outcomes
    And matching native refs and incomplete evidence remain pending without any Git write
