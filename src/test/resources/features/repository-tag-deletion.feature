@repository @repository-tags
Feature: Delete an exact Git tag from the development web

  @REQ-WEB-195 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Delete only the direct tag ref the operator confirmed
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    Then Tags offers a confirmation with the annotated tag's direct object and a safe cancellation
    And submitting the peeled commit cannot delete the annotated tag
    When the operator confirms deletion of the displayed annotated tag
    Then native Git and Tags preserve the deletion and its underlying objects after restart
    And a stale confirmation cannot delete a tag moved by native Git
    And the operator can delete an exact tag to a blob while keeping the blob
    And a branch selection, a foreign origin and withdrawn permissions cannot delete refs
