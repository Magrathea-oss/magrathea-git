@repository @repository-tags
Feature: Preserve audit evidence of development web tag changes

  @REQ-WEB-197 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Keep durable evidence of the exact ref change and distinguish uncertain outcomes
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    Then the audit records the operator and the exact direct objects for web tag creation and deletion
    And a duplicate name records a rejected change while an unauthorised request creates no audit entry
    And unavailable audit storage prevents Git publication before the attempt is durable
    And an interrupted audit confirmation retains the proposed object and an unresolved outcome after restart
