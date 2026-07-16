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

  @REQ-CQRS-003 @non-functional-requirement @implemented-and-validated
  Scenario: An authorized Phase 1 query succeeds without distributed projection infrastructure
    Given the group "engineering/platform" exists
    And principal "alice" may create repositories in "engineering/platform"
    And principal "bob" may query repositories in "engineering/platform"
    And the authorized Phase 1 command responsibility has committed repository "engineering/platform/road-runner" to one file-backed SQLite metadata database
    And the Phase 1 query responsibility uses that same database file as its authority
    And no messaging service, projection checkpoint store, or projection worker is available
    When "bob" performs the authorized repository query for "engineering/platform"
    Then the query succeeds and includes repository "engineering/platform/road-runner"
    And it completes without publishing a message, opening a message subscription, reading or writing a projection checkpoint, starting a projection worker, polling for projection progress, or waiting for projection lag
