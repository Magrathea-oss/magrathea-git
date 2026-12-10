@repository @repository-files
Feature: Commit uploaded bytes through the development web

  @REQ-WEB-211 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Upload a file and replace a tracked executable on an exact VANILLA default tip
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the current branch contains a native executable file for replacement
    Then only the current directory advertises file upload
    When the operator chooses a local binary and commits it under the current directory
    Then Git contains the exact selected bytes and an unchanged executable
    When the operator replaces the executable with a local binary above the preview limit
    Then native Git and the restarted browser preserve the exact replacement, mode and historical bytes
    And stale, oversized, invalid, foreign and unauthorized uploads leave the published ref unchanged

  @REQ-WEB-212 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Upload the first file to an unborn VANILLA default
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the empty repository default branch is "release/current"
    Then the unborn default offers upload of the first file
    When the operator uploads a local file at the upload byte limit
    Then native Git shows one root commit with the exact file and the first upload disappears

  @REQ-WEB-270 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Upload multiple local files in one exact Git commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the current branch contains a native executable file for replacement
    Then the current directory offers one bounded selection of multiple local files
    And a colliding, malformed or over-budget batch leaves files, refs and audit evidence intact
    When the operator uploads two files together at the combined byte limit
    Then native Git and the private audit confirm a single commit for the complete upload
    And stale or withdrawn authority prevents another batch publication
