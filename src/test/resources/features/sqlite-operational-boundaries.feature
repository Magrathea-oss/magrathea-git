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

  @REQ-SQLITE-002 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: A committed repository retains its stable identity across a single-node restart
    Given a first single-node catalog uses production command application use cases and a production adapter against a newly created file-backed SQLite database
    And the first node's catalog service creates hierarchy "engineering/platform" as catalog setup before any authorized command
    And on the first node principal "alice" is authorized only for the task-named "Create Repository" command in "engineering/platform"
    When "alice" submits that authorized command to create repository "engineering/platform/road-runner"
    Then the committed result records the repository's exact UUID and canonical path "engineering/platform/road-runner"
    When the first node's adapter and database schedulers are closed and disposed and all of its application and authorization objects are discarded
    And a second single-node catalog is independently assembled as a fresh-process simulation with a new production adapter, application query use case, and independently reconstructed query authorization for "alice" against the exact same database file
    And solely because the second node's query contract requires a preceding-commit observation to determine visibility status, that node reconstructs the observation from the expected repository UUID and canonical path retained by the test oracle
    And "alice" performs the authorized repository query for "engineering/platform" through the second node
    Then the query includes exactly one repository with the same UUID and canonical path "engineering/platform/road-runner" recorded before the restart
    And no first-node object crosses the restart boundary; only installation-configuration values, the database-file path, and the expected repository UUID and canonical path are retained by the test oracle

  @REQ-SQLITE-003 @non-functional-requirement @not-implemented
  Scenario: Exhausted write-contention handling does not report a false success
    Given SQLite cannot grant the writer lock within the configured contention policy
    When a metadata command attempts to commit
    Then the command does not report success
    And no partial metadata change from that command is visible
    And the contention outcome is available to operational diagnostics
