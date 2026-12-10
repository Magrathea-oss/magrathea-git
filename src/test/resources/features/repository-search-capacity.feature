@repository @repository-search
Feature: Preserve exact bounded search under a large committed Git workload

  @REQ-WEB-207 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Distinguish bounded results from exhaustive results while other authorized reads remain usable
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And native Git records a large tree and a separate source byte budget fixture
    Then authorized path and source searches preserve exact early matches and report their work limits
    And concurrent searches and repository detail preserve the same exact authorized values
    When the large repository default moves to the other fixture
    Then the browser preserves the pinned search and explains the incomplete result
    And withdrawn repository READ conceals both large search results
