@repository @repository-activity
Feature: Read recorded Git pushes in repository Activity
  The Activity destination presents successful SSH ref updates from the stable repository.

  @REQ-WEB-189 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Browse retained push activity under current repository access
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then the authorized Activity entry explains that the repository has no recorded pushes
    When native Git publishes branch updates and creates and deletes a tag over SSH
    Then Activity reports only verified Git outcomes and keeps an older page stable during a new push
    And activity storage failure leaves the Git push committed and the retained pages recover independently
    And a runtime restart preserves recorded activity and current READ still governs the feed
