@namespace-catalog @sqlite @stopped-service
Feature: Inspect historical namespace reservations

  @REQ-SQLITE-017 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Find compatibility reservations with no matching recorded namespace owner
    Given an owner-only installation copy with historical sibling reservations and mixed catalog records
    When the installation owner inspects the sibling reservations before starting the service
    Then the report lists only unmatched compatibility keys in stable order
    And the catalog and its committed write-ahead log remain unchanged
    And the inspection supports the legacy catalog schema and discloses its report limit
    And an active installation or missing catalog refuses inspection without exposing keys

  @REQ-SQLITE-018 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Release one unclaimed compatibility reservation from a stopped installation
    Given an owner-only stopped catalog with historical reservations and retained ownership evidence
    When the installation owner releases the exact unclaimed compatibility key
    Then only that compatibility reservation is removed
    And repeating the release reports the key already absent without changing catalog rows
    And current, legacy, reserved and recorded recovery claims prevent release
    And an active installation or incomplete catalog refuses release
    And a concurrent catalog writer prevents release until the claim can be checked
    And an unexpected side effect rolls the release back
