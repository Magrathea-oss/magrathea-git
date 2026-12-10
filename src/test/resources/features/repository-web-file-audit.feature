@repository @repository-files @operational
Feature: Retain exact Git evidence for development web file commits

  @REQ-WEB-215 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Record admitted file publications and recover an interrupted outcome from the native reflog
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a governed sibling has a verified branch policy and two branches at the same tip
    And the governed repository grants direct push under a verified file policy
    When the operator publishes audited text and governed binary changes
    Then private evidence identifies the exact native target, parent, result and reserved policy
    And unavailable attempt storage prevents publication
    When terminal audit storage fails after Git publishes a file commit
    And another native Git commit advances the same branch before recovery
    And a second pending attempt describes the same transition without the matching reflog witness
    Then a restart confirms the original file outcome without changing the current Git tip
    And the attempt without a matching witness remains pending
