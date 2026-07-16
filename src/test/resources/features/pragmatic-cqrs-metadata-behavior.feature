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

  @REQ-CQRS-002 @non-functional-requirement @implemented-and-validated
  Scenario: A read-authorized repository query cannot change command-owned metadata
    Given the group "engineering/platform" exists
    And principal "alice" may perform the task "Create Repository" in "engineering/platform"
    And principal "bob" may query repositories in "engineering/platform"
    When "alice" submits a state-changing request to create repository "engineering/platform/road-runner"
    Then the state change is committed only by the authorized task-named "Create Repository" command transaction
    And that transaction creates exactly repository "engineering/platform/road-runner"
    When "bob" performs the read-authorized repository query for "engineering/platform"
    Then the query result includes repository "engineering/platform/road-runner"
    And the complete repository metadata state is identical before and after the query, with nothing created, changed, or deleted

  @REQ-CQRS-003 @non-functional-requirement @not-implemented
  Scenario: Phase 1 CQRS does not require distributed projection infrastructure
    Given command and query responsibilities are configured for Phase 1
    When committed repository metadata is queried
    Then command and query responsibilities read their state from one SQLite database
    And the result does not depend on messaging or an asynchronously updated projection
