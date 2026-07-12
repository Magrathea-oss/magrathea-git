@UC-SQLITE-OPERATIONS
Feature: Operate SQLite safely behind reactive application boundaries
  Local durable SQLite metadata simplifies single-node Phase 1 operation,
  but blocking database work and single-writer contention must remain explicit.

  @REQ-SQLITE-001 @non-functional-requirement @not-implemented
  Scenario: Blocking metadata access does not run on a reactive event-loop thread
    Given a reactive request requires metadata from SQLite
    When the application performs the blocking database operation
    Then the operation runs on the designated bounded database executor
    And the reactive event-loop thread is not blocked by that operation

  @REQ-SQLITE-002 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: Committed metadata remains available after a single-node restart
    Given creation of repository "engineering/platform/road-runner" has committed successfully
    When the Magrathea Git node restarts with its durable metadata storage
    Then an authorized repository query includes "engineering/platform/road-runner"

  @REQ-SQLITE-003 @non-functional-requirement @not-implemented
  Scenario: Exhausted write-contention handling does not report a false success
    Given SQLite cannot grant the writer lock within the configured contention policy
    When a metadata command attempts to commit
    Then the command does not report success
    And no partial metadata change from that command is visible
    And the contention outcome is available to operational diagnostics
