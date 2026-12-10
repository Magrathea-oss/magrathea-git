@repository @repository-analytics
Feature: Understand who authored the commits in a selected Git revision
  An authorized reader can inspect a recent history window at one immutable commit.

  @REQ-WEB-185 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inspect a bounded author distribution at a captured Git commit
    The author report entry keeps keyboard focus while independent Code panels settle for the same revision.

    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a captured revision adds Git author aliases and more than one hundred twenty-eight commits
    Then the advertised author report agrees with native Git shortlog and discloses its bounded window
    And the browser restores the report and its Code and Commits links at the original revision after the branch and mailmap change
    And retry repeats the same author report after a Git storage outage
    And current repository READ governs both report data and its browser destination

  @REQ-WEB-186 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Compare weekly Git commit activity by author at the captured revision
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a captured revision adds Git author aliases and more than one hundred twenty-eight commits
    Then the report matches native Git committer dates and mailmap names in twelve UTC weeks
    And the mobile reader can compare all commits and each Git author's weekly activity with the keyboard after the branch and mailmap change
    And the Git shortlog counts remain readable if the weekly activity exceeds the native output limit
    And current repository READ governs both report data and its browser destination

  @REQ-WEB-240 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover Git author reports and repository statistics after a required object is restored
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a captured author report and a later mailmap revision have individually stored Git objects
    Then a missing mailmap withholds the captured author report and keyboard retry restores its Git names after the default branch moves
    And a missing ancestor withholds history statistics and author counts while leaving the default language inventory readable
    And keyboard retry restores native Git statistics from the same Code view
    And current repository READ governs the unavailable analytics responses
