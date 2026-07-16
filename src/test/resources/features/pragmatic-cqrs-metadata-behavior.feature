@UC-METADATA-CQRS
Feature: Separate metadata commands from queries without distributed CQRS
  Phase 1 needs explicit command intent and side-effect-free query behavior,
  while both responsibilities use one immediately consistent SQLite metadata store.

  @REQ-CQRS-001 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: An authorized create command is immediately visible to an authorized query
    Given the group "engineering/platform" exists
    And principal "alice" may create repositories in "engineering/platform"
    And principal "alice" may query repositories in "engineering/platform"
    And repository command and query responsibilities use the same durable SQLite metadata database as their authority
    When "alice" submits the Create Repository command for "engineering/platform/road-runner"
    And the authorized command transaction commits successfully
    And "alice" immediately performs the authorized repository query for "engineering/platform"
    Then the query result includes repository "engineering/platform/road-runner"
    And the result reports no projection lag between that command commit and the query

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
