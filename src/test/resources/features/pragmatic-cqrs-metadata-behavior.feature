@UC-METADATA-CQRS
Feature: Separate metadata commands from queries without distributed CQRS
  Phase 1 needs explicit command intent and side-effect-free query behavior,
  while both responsibilities use one immediately consistent SQLite metadata store.

  @REQ-CQRS-001 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: A successful command is immediately visible to an authorized query
    Given principal "alice" may create repositories in "engineering/platform"
    When the Create Repository command for "engineering/platform/road-runner" succeeds
    And "alice" immediately queries repositories in "engineering/platform"
    Then the query includes "road-runner"
    And no projection lag is reported

  @REQ-CQRS-002 @non-functional-requirement @not-implemented
  Scenario: Command and query responsibilities remain distinct
    Given repository metadata commands and queries use the Phase 1 metadata store
    When the application accepts a state-changing repository request
    Then a task-named command responsibility owns authorization, invariants, and the transaction
    And repository queries use a side-effect-free query responsibility
    And the query responsibility is not an alternate mutation path

  @REQ-CQRS-003 @non-functional-requirement @not-implemented
  Scenario: Phase 1 CQRS does not require distributed projection infrastructure
    Given command and query responsibilities are configured for Phase 1
    When committed repository metadata is queried
    Then command and query responsibilities read their state from one SQLite database
    And the result does not depend on messaging or an asynchronously updated projection
