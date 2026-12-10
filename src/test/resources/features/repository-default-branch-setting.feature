@repository @repository-branches @settings
Feature: Change the default branch of a ready VANILLA development repository

  @REQ-WEB-205 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Select an exact local branch through Settings and update the symbolic Git HEAD
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And the repository has two native default-branch candidates
    Then Settings offers a cancellable change to the captured branch
    When the operator confirms the exact default branch change
    Then Git clone and default web reads follow the new symbolic HEAD across restart
    And changed HEAD, changed tips and reftable contention reject the captured selection
    And the default change is refused for a readable legacy-only repository with direct grants and for a missing repository
    And invalid refs, foreign origin and withdrawn grants cannot redirect HEAD
    And a governed repository cannot use the VANILLA default change

  @REQ-WEB-222 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Choose the name of an unborn default branch before the first commit
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then Settings offers a cancellable name change for the unborn symbolic Git default
    When the operator confirms the new unborn branch name
    Then a native empty clone and the restarted Code view use the new name without a fabricated branch tip
    And stale selections, invalid names and a busy reftable cannot change the unborn default
    When the operator publishes the first file on the selected unborn branch
    Then the new native Git root and a clone agree with the pinned file after restart
    And a retained unborn name change cannot redirect a born default or bypass current authorization

  @REQ-WEB-223 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Adopt an existing branch after the first Git push left the default unborn
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a native SSH push publishes a first commit on a branch other than the unborn default
    Then Settings reviews the exact pushed branch while the original default has no commit
    When the operator rejects the stale tip and confirms the freshly observed pushed branch
    Then default Code, Commits and a native SSH clone follow the selected tip across restart
    And a stale or newly unauthorized selection cannot redirect the recovered default
