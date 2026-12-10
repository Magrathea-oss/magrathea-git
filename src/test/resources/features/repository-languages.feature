@repository @repository-analytics
Feature: Understand the languages on the default branch
  A repository reader sees a dated byte distribution from a single Git commit.
  Tracked language overrides and exclusions belong to that revision.

  @REQ-WEB-043 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Read a bounded language distribution in an open development repository
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then the Languages section reports that the default branch has no commits
    When the default branch contains classified files, nested attributes, and excluded entries
    Then the advertised language projection agrees with the exact included Git blob sizes
    And desktop and mobile show the language distribution and its captured default branch and commit
    When the default branch advances while an older revision is selected
    Then reloading the page shows the new default commit and byte counts without changing the selected revision
    And the selected history omits the distribution and returning to Code restores it
    And an over-budget tree reports a limit without publishing partial counts
    And revoking current read permission conceals language data and removes the distribution

  @REQ-WEB-143 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover Languages without changing the selected Git commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then the Languages section reports that the default branch has no commits
    When the default branch contains classified files, nested attributes, and excluded entries
    Then an unexpected Languages failure shows its logged reference and retries the default branch in the same Code view
    And a denied Languages retry clears its reference and conceals the distribution

  @REQ-WEB-241 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover the default language inventory when required Git objects become readable
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then the Languages section reports that the default branch has no commits
    When the default branch contains classified files, nested attributes, and excluded entries
    And the default branch advances to a native Git inventory with separately stored source objects
    Then Languages withholds the measured distribution when a required commit, tree, source blob or committed attribute is unavailable
    And keyboard retry restores the native byte distribution without changing the selected Code revision
    And Analytics retries the default language report while preserving the selected activity and author
    And a denied Analytics retry conceals the report even while the required object is unavailable
