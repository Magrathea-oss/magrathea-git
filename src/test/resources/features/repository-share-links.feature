@repository @repository-code
Feature: Share a repository or an exact Git snapshot
  Repository links carry stable repository identity and keep the recipient's current access checks.
  A snapshot link also carries the complete commit verified by the displayed Git read.

  @REQ-WEB-193 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Copy distinct repository and snapshot links from the development web
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    Then Share copies a repository link from the canonical origin and offers no snapshot for the unborn branch
    When the selected revision fits within one tree and history page
    And Git contains distinct default and selected commits with branches and typed tags
    Then the operator copies the exact displayed Git snapshot from the repository header
    And the menu stays keyboard usable on mobile when clipboard access is refused
    When native Git moves the default branch to the other observed commit
    Then the repository link follows the current default while the snapshot link still opens the original commit
    And both copied links conceal the repository after current read access is revoked
