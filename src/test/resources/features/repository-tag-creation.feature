@repository @repository-tags
Feature: Create a lightweight Git tag from the development web

  @REQ-WEB-194 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Create one exact tag under the current read and push grants
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    Then the writable Tags page confirms the new tag with a link to the exact selected commit
    And native Git and Tags show the same new lightweight ref after an ordinary restart
    And duplicate names and competing creations cannot overwrite a tag
    And invalid names, non-commit targets and foreign browser origins create no ref
    And withdrawing current push or read access prevents a retained creation request from changing Git
