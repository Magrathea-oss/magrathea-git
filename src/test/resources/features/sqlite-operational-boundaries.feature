@UC-SQLITE-OPERATIONS
Feature: Operate SQLite safely behind reactive application boundaries
  Local durable SQLite metadata simplifies single-node Phase 1 operation,
  but blocking database work and single-writer contention must remain explicit.

  @REQ-SQLITE-001 @non-functional-requirement @implemented-and-validated
  Scenario: A held SQLite metadata query leaves its reactive event loop available
    Given the production SQLite namespace catalog adapter uses the bounded database executor named "namespace-catalog-sqlite" with a thread cap of 1 and a queue capacity of 8
    And a controllable JDBC boundary records connection-open and query operations and pauses connection opening until explicitly released
    And a named single-thread reactive event-loop scheduler "metadata-event-loop" is available
    When an application metadata query for group "engineering/platform" is subscribed from "metadata-event-loop"
    And the JDBC boundary confirms that connection opening is paused on the designated database-executor thread
    And an independently scheduled heartbeat completes on the same event-loop thread before the JDBC boundary is released
    And the JDBC boundary releases the held connection opening
    Then the application metadata query completes successfully
    And the query subscription and heartbeat completion were observed on the same "metadata-event-loop" thread
    And every recorded JDBC connection-open and query operation ran only on the one designated "namespace-catalog-sqlite" database-executor thread
    And no recorded JDBC operation ran on the event-loop thread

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
