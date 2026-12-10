@repository @repository-branches @settings
Feature: Inspect verified branch rules and available web deletion in Settings

  @REQ-WEB-206 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Read exact branch policy in Settings and distinguish it from current web deletion availability
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a governed sibling has a verified branch policy and two branches at the same tip
    Then Settings shows exact review and direct push rules to an admitted reader
    When the settings reader gains direct repository push
    Then Settings reflects current merged deletion availability for each exact branch
    When the verified governance binding changes
    Then Settings reflects the new binding and searches the exact readable branch window
    And Settings clears rules when verification is unavailable or repository READ is withdrawn
