@repository @repository-activity @code-review
Feature: Read review activity in the repository workspace
  Code Review supplies the time of recorded openings, comments and terminal transitions under current access.

  @REQ-WEB-190 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Browse current review activity alongside recorded pushes
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the browser opens a review from two local branches and shows both observed commits
    And the review history contains submitted comments, tied openings, and a hidden review
    Then Activity pages only visible review openings and comments at their recorded times
    And an older review activity page stays stable while a new comment arrives
    And revoked item, collection and repository access conceal the affected review activity

  @REQ-WEB-191 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Read the first committed closure alongside its original opening
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the browser opens a review from two local branches and shows both observed commits
    Then the review opener can cancel the advertised close confirmation by keyboard
    And Activity shows no transition for a cancelled closure or legacy reviews without transition times
    When the opener confirms with current grants and the first response is lost
    Then Activity shows one closure at the time of the committed state change
    And retry confirms the same closed review without moving the target branch
    And the installation restarts with the recorded closure
    And the original closure and its continuation survive replay and restart under the current individual grant
    And Activity links an untitled historical review under its stable ID

  @REQ-WEB-192 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Read a merge only after Code Review records the published Git result
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the installation owner enables Code Review for that repository and restarts the web application
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the browser opens a review from two local branches and shows both observed commits
    And a governed review shows the pinned target requirements and outstanding check names before expanding its evidence
    When the operator opens a new review through the governed repository's web API and its source advances
    And the submitted commits have the required checks and approvals and the operator has merge permission
    And the operator confirms the merge and storage temporarily cannot record the published result
    Then a close request cannot overtake the pending merge publication
    And Activity shows the opening while the Git publication awaits durable review completion
    And reopening the review offers the original submission for recovery even after the target advances
    When the operator recovers the already published result
    Then Activity shows one merge at the time Code Review records that result
    And the original merge and its continuation survive replay and restart under the current individual grant
