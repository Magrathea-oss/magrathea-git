@repository @repository-tags
Feature: Create an annotated Git tag from the development web

  @REQ-WEB-196 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Publish a native unsigned tag object at the operator's exact commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    Then Tags allows the operator to annotate the exact selected commit
    And native Git and Tags retain the exact annotation and its tagger after restart
    And invalid annotations, conflicting names, and foreign browser origins publish no ref
    And current push and read grants govern any retained annotation command
