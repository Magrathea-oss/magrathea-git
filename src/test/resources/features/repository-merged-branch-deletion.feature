@repository @repository-branches
Feature: Delete a merged Git branch in the development web

  @REQ-WEB-201 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Delete the confirmed branch only when Git proves integration into the current default
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And native Git identifies merged and unmerged branches at the actual default
    Then Branches offers deletion only for an admitted merged branch with a cancellable confirmation
    When the operator confirms deletion of the displayed merged branch
    Then native Git and Branches retain only the confirmed deletion after restart
    And default, unmerged and invalid ref requests cannot delete branches
    And a moved branch, changed default or busy reftable invalidates the confirmed selection
    And a foreign origin and revoked grants cannot delete a merged branch
    And direct push to a governed sibling does not admit the VANILLA deletion
