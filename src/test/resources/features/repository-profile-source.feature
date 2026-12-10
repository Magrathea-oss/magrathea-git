@repository @repository-profile
Feature: Identify the Git document used in a repository's About section
  A reader can follow a displayed excerpt to its source at the captured commit.
  The repository and revision in that link come from the authorized read.

  @REQ-WEB-042 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Open the exact source of an About excerpt in the development browser
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the default commit contains a README and the previous commit has only a project document
    Then About identifies the README excerpt and links to its exact Git source
    When the reader selects the revision with only the project document
    Then About identifies the project excerpt and links to its exact Git source
    When the branch advances and the reader follows the saved excerpt link
    Then the file view and a fresh reload show the complete original document at its captured commit
    And revoking current repository read access conceals the file and the About excerpt on reload

  @REQ-WEB-145 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover the About excerpt at its captured source
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the default commit contains a README and the previous commit has only a project document
    Then About identifies the README excerpt and links to its exact Git source
    When the reader switches revisions and the selected About source read fails unexpectedly
    Then About shows its logged error reference while the selected file listing remains available
    When the selected branch advances and the reader retries About
    Then About restores the exact previous excerpt and source link in place
    And a typed Git outage on an About read can be retried without a log reference
    And revoking current repository read access before an About retry conceals its content and clears its actions

  @REQ-WEB-246 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Open a project document heading at its captured Git commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And native Git publishes a project document with duplicate headings and fenced examples
    Then Code exposes exact heading links while preserving the Git document text
    When the default moves and the reader opens the second Setup heading by keyboard
    Then direct navigation and reload focus the original heading in the captured document
    And an unavailable heading target leaves the captured document readable
    And current repository READ governs the saved heading link

  @REQ-WEB-302 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Open an oversized project document as Raw at its captured Git commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And native Git publishes a README that exceeds the file preview limit
    Then a keyboard reader can skip the dense file list to reach About without leaving the captured revision
    And About offers Raw for that exact README and commit beside the preview-limit notice
    When the default moves and the reader opens Raw from that notice by keyboard
    Then Raw and a fresh reload show all original Git text at the captured commit
    And current repository READ governs the saved project document Raw link
