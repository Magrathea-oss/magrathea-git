@repository @repository-tags @governance
Feature: Apply the current Governance profile to tag writes in the development web

  @REQ-WEB-199 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Publish only admitted exact tag changes under current catalog and profile authority
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    And a governed sibling has a verified branch policy and two branches at the same tip
    And the operator has direct push and the verified profile admits specific tag names
    Then governed Tags offers only the admitted exact names and conditional deletion
    When the operator publishes a governed annotated tag and removes an allowed direct tag
    Then native Git and the audit retain the exact changes and verified policy
    And conflicts, a protected name, and withdrawn push leave the native refs intact
    And a changed or reserved Governance binding prevents a retained command from publishing
