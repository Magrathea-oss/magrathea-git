@repository @repository-files
Feature: Publish an exact first Git commit from the empty development repository

  @REQ-WEB-210 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Publish a root commit on the captured unborn default branch
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the empty repository default branch is "release/current"
    Then the writable empty Code view offers the first commit on that exact branch
    And moving the unborn symbolic default leaves the attempted first file as a draft
    When the operator commits the first file on the restored default branch
    Then the new native Git root and a clone agree with the pinned file after restart
    And a retained first-commit command cannot replace the born branch or bypass current authorization
