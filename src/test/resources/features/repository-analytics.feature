@repository @repository-analytics
Feature: Read repository Analytics in one destination
  A repository reader can compare the current default-branch language measurement
  with the author activity for the selected Git revision.

  @REQ-WEB-187 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Open and recover both authorized Analytics panels
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then the Languages section reports that the default branch has no commits
    And Analytics explains the uninitialized default branch without requesting commit activity
    When the default branch contains classified files, nested attributes, and excluded entries
    And the default branch advances while an older revision is selected
    Then Analytics links from Code and keeps the measured default branch and captured activity distinct
    And a failed Languages read retries independently while Analytics preserves the selected author
    And a denied activity retry removes both Analytics panels

  @REQ-WEB-188 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Refresh the default-branch measurement while viewing captured activity
    Given an open development installation refreshes recently read language reports in the background
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then the Languages section reports that the default branch has no commits
    When the default branch contains classified files, nested attributes, and excluded entries
    Then Analytics adopts the background-measured default after it advances and preserves captured activity
    And a temporary Git outage clears the previous language report and the next scheduled read recovers it
    And leaving Analytics cancels its pending language refresh
    And a refreshed read after permission revocation conceals both panels
