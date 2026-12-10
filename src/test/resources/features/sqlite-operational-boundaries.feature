@UC-SQLITE-OPERATIONS
Feature: Operate SQLite safely behind reactive application boundaries
  Local durable SQLite metadata simplifies single-node Phase 1 operation,
  but blocking database work and single-writer contention must remain explicit.

  @REQ-SQLITE-024 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Inventory a stopped historical catalog in bounded UUID pages before admission
    Given a stopped LOCAL installation has native Git history and exact legacy records for a VANILLA and a GOVERNED repository
    When the operator inventories the legacy catalog one Repository UUID per page
    Then the inventory returns each historical UUID once in order with its proven kind and admission eligibility
    When the operator admits the GOVERNED repository and discovers missing VANILLA objects on the stopped installation
    Then the inventory distinguishes the existing admission from unverified native Git authority without changing either source

  @REQ-SQLITE-025 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Report a competing catalog claim and refuse inspection while the installation is running
    Given a stopped legacy repository has conflicting VANILLA and GOVERNED claims
    When the operator inventories the legacy catalog one Repository UUID per page
    Then the inventory reports the unresolved catalog evidence and still includes the independent eligible repository
    And the same inventory refuses a live LOCAL installation

  @REQ-SQLITE-022 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Admit existing VANILLA and GOVERNED repositories from their separate historical evidence
    Given a stopped LOCAL installation has native Git history and exact legacy records for a VANILLA and a GOVERNED repository
    When the operator admits each legacy Repository UUID through the packaged command and repeats it
    Then both repositories retain their parents and grants with exact stable reservations and verified READY state
    And the migration records its historical evidence without writing an online creation WAL result
    And the restarted application browses the original governed commit and native Git clones and pushes to the original VANILLA UUID

  @REQ-SQLITE-023 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Leave a historical repository unadmitted when its kind or hosted readiness cannot be proven
    Given a stopped legacy repository has <fault>
    When the operator attempts its packaged historical admission
    Then the command refuses admission and preserves the original catalog and selected refs

    Examples:
      | fault                                    |
      | no UUID-addressed hosted Git directory   |
      | a hosted ref with missing objects        |
      | conflicting VANILLA and GOVERNED claims  |
      | an unavailable private governed binding |
      | a private binding on a VANILLA claim     |

  @REQ-SQLITE-020 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Migrate a legacy hierarchy and its current grants through the packaged command
    Given a stopped installation has a path-only hierarchy, legacy Group grants, a hosted repository and an unrelated stable Group
    When the operator runs the packaged legacy Group migration twice
    Then stable Group IDs and exact parent links survive the retry with the same grants and sibling reservations
    And the restarted application opens the original repository by its migrated parent and protects the occupied names
    And native Git clones the original commit and pushes to the same hosted repository

  @REQ-SQLITE-021 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Leave the old catalog and grants intact if the Group migration cannot prove exact ownership
    Given a stopped path-only catalog has <defect>
    When the operator invokes the packaged Group migration on the rejected catalog
    Then the command refuses the installation without changing its Group identities, grant schema or reservations

    Examples:
      | defect                                               |
      | a legacy parent that disagrees with the child path    |
      | a repository claiming the same sibling as a subgroup |
      | an unsupported legacy grant table                    |

  @REQ-SQLITE-019 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Restore a stopped LOCAL installation before a legacy catalog migration
    Given the packaged LOCAL installation has a published policy and a VANILLA repository created through the catalog and populated by native Git
    And the stopped installation has path-keyed Group grants committed in its SQLite WAL and the former hosted storage layout
    When the operator copies the stopped installation and runs the packaged Group-grant migration on the disposable source
    Then the packaged migration preserves the exact Group and Repository identities and current grants
    When the operator restores the pre-migration copy into a fresh installation directory
    Then the restored bytes include the committed WAL and the original native Git authority
    And the packaged Group-grant migration runs before the restored installation opens the original collection and replays the exact creation receipt
    And the migration command refuses a live installation and preserves the legacy grants of a separate installation with an unmapped Group scope
    And the retained backup stays byte-identical after the restored installation accepts Git writes

  @REQ-SQLITE-015 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Admit a legacy VANILLA repository only when its stable parent is unambiguous
    Given a real migrated file-backed SQLite catalog contains exactly this canonical legacy catalog_repository row whose canonical_path is exactly group_path/name
      | repository_id                        | group_path           | name        | canonical_path                   |
      | 6f73a6dd-9f4e-4b47-8615-e38b68d01a4c | engineering/platform | road-runner | engineering/platform/road-runner |
    And that parent route maps to exactly one stable GroupId and has exactly one coherent route-keyed sibling reservation
      | parent canonical route | stable parent GroupId                | reservation parent_scope | reservation sibling_slug |
      | engineering/platform   | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | engineering/platform     | road-runner              |
    And exactly this one vanilla_repository_provisioning row agrees with the legacy RepositoryId and canonical path, with an exact nonblank principal_id and a 64-character lowercase-hex key_fingerprint
      | repository_id                        | canonical_path                   | principal_id | key_fingerprint                                                  |
      | 6f73a6dd-9f4e-4b47-8615-e38b68d01a4c | engineering/platform/road-runner | developer    | 0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef |
    And the legacy parent mapping has the defect "<defect>"
    When vanilla admission is requested for the legacy repository
    Then admission rejects the requested RepositoryId with LEGACY_VANILLA_EVIDENCE_INVALID
    And the failed transaction preserves the source rows and writes no repository or sibling reservation
    When the exact parent mapping is restored and vanilla admission is retried
    Then the repository is admitted in recovery state under the original stable parent

    Examples:
      | defect                                         |
      | no group at the parent route                   |
      | parent row without an ID                       |
      | noncanonical parent ID                         |
      | two groups at the parent route                 |
      | same parent UUID spelled differently elsewhere |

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

  @REQ-SQLITE-003 @non-functional-requirement @implemented-and-validated
  Scenario: Exhausted SQLite writer contention returns a bounded diagnostic without metadata changes
    Given the production namespace catalog adapter and command use case use a real file-backed SQLite database containing group "engineering/platform" and baseline repository "engineering/platform/coyote"
    And the adapter has an explicit SQLite busy timeout of 50 milliseconds with no adapter or application retry after that policy is exhausted
    And principal "alice" is authorized only for the task-named "Create Repository" command in "engineering/platform"
    And an independent database connection has acquired and holds the SQLite writer lock until explicitly released
    When "alice" submits the production authorized command to create repository "engineering/platform/road-runner" while the writer lock remains held
    Then the command terminates after the configured contention policy is exhausted without returning a committed-success result
    And its terminal signal carries a stable typed operational outcome with sanitized operation identifier "create-repository", contention category "SQLITE_BUSY_OR_LOCKED", and configured busy timeout 50 milliseconds
    And the operational outcome contains neither SQL text nor the database file path
    When the independent connection releases the writer lock and a fresh direct-authority metadata snapshot is read
    Then repository "engineering/platform/road-runner" is absent and the complete metadata snapshot is identical to the baseline
    And the attempted transaction was rolled back without any partial repository or associated metadata row

  @REQ-SQLITE-004 @non-functional-requirement @implemented-and-validated
  Scenario: A legacy sibling collision fails closed and releases every JDBC connection it opens
    Given a legacy SQLite catalog already holds a cross-type sibling collision under one parent scope before the namespace-catalog migration backfill
    And the production namespace catalog adapter is pointed at that legacy catalog through a recording JDBC boundary that counts opened and closed connections
    When a request that must apply the migration schema against the persistent collision is issued
    Then it raises the typed migration-collision error and releases the JDBC connection it opened
    When the same request is repeated several times against the persistent collision
    Then every repeated attempt raises the typed migration-collision error and no leaked connection accumulates

  @REQ-SQLITE-005 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Keep an unclassified legacy repository readable but blocked from aggregate mutation
    Given a real file-backed legacy SQLite catalog contains exactly one legacy repository with stable RepositoryId "6f73a6dd-9f4e-4b47-8615-e38b68d01a4c" and exact admitted-compatible name "road-runner"
    And its legacy parent route "engineering/platform" resolves to exactly one stable parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d"
    And its canonical route is exactly "engineering/platform/road-runner"
    And its sibling reservation under that parent GroupId coherently reserves exact name "road-runner" for RepositoryId "6f73a6dd-9f4e-4b47-8615-e38b68d01a4c"
    And neither valid VANILLA provisioning evidence nor valid GOVERNED evidence exists for that RepositoryId
    When the production additive repository-catalog migration is applied
    And the existing compatibility query is executed
    Then it returns exactly one unchanged legacy route projection with RepositoryId "6f73a6dd-9f4e-4b47-8615-e38b68d01a4c", exact name "road-runner", and canonical route "engineering/platform/road-runner"
    When command-side aggregate mutation resolution is requested by stable RepositoryId "6f73a6dd-9f4e-4b47-8615-e38b68d01a4c"
    Then it returns typed LegacyRepositoryMutationBlocked for that RepositoryId with reason "KIND_EVIDENCE_MISSING"
    And no complete authoritative namespace_repository_catalog row is created for that RepositoryId
    And no legacy repository, reservation, provisioning, governance, grant, or Git state is changed

  @REQ-SQLITE-006 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Enforce complete immutable forward-only Repository aggregate rows
    Given a real file-backed SQLite catalog has applied the production additive repository-catalog migration and contains stable parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d"
    And another Group has stable GroupId "b2c3d4e5-6f70-4a8b-9c0d-2e3f4a5b6c7d"
    When these complete authoritative Repository aggregate rows are inserted under that stable parent
      | RepositoryId                         | exact RepositoryName | RepositoryKind | RepositoryState   |
      | 6f73a6dd-9f4e-4b47-8615-e38b68d01a4c | road-runner          | VANILLA        | RECOVERY_REQUIRED |
      | 8b0f1464-c642-4d4f-b110-68d6ec729c0a | policy-engine        | GOVERNED       | READY             |
    Then namespace_repository_catalog contains exactly those rows under that parent GroupId with every value preserved
    When each insert below is attempted independently with fresh valid, complete, parent-bound, and non-colliding values for every catalog column except the one shown
      | catalog column   | attempted value                              |
      | repository_id    | SQL NULL                                     |
      | repository_id    | not-a-uuid                                   |
      | repository_id    | 6F73A6DD-9F4E-4B47-8615-E38B68D01A4D         |
      | parent_group_id  | SQL NULL                                     |
      | parent_group_id  | ffffffff-ffff-4fff-8fff-ffffffffffff         |
      | repository_name  | SQL NULL                                     |
      | repository_name  | road/runner                                  |
      | repository_kind  | SQL NULL                                     |
      | repository_kind  | MIRRORED                                     |
      | repository_state | SQL NULL                                     |
      | repository_state | ARCHIVED                                     |
    Then each invalid or incomplete insert is rejected
    And after each rejection the complete authoritative row set is identical to its immediately preceding snapshot
    When RepositoryState updates for RepositoryId "6f73a6dd-9f4e-4b47-8615-e38b68d01a4c" are attempted in order
      | current RepositoryState | requested RepositoryState | expected result             |
      | RECOVERY_REQUIRED       | RECOVERY_REQUIRED          | accepted same-state replay  |
      | RECOVERY_REQUIRED       | READY                      | accepted forward transition |
      | READY                   | READY                      | accepted same-state replay  |
    Then that Repository aggregate row is READY with its RepositoryId, parent GroupId, exact RepositoryName, and RepositoryKind unchanged
    When each forbidden operation below is attempted independently against that READY Repository aggregate row
      | forbidden operation          | attempted value                      |
      | change RepositoryId          | 9c1a2575-d753-4e50-a221-79e7fd83ad1b |
      | change parent GroupId        | b2c3d4e5-6f70-4a8b-9c0d-2e3f4a5b6c7d |
      | change RepositoryName        | road-runner-renamed                  |
      | change RepositoryKind        | GOVERNED                             |
      | change RepositoryState       | RECOVERY_REQUIRED                    |
      | delete the authoritative row | not applicable                       |
    Then each forbidden operation is rejected
    And after each rejection the complete authoritative row set is identical to the immediately preceding READY snapshot

  @REQ-SQLITE-007 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Round-trip an authoritative recovery-required Repository without duplicating a matching legacy projection
    Given a real migrated file-backed SQLite catalog contains stable parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d" at current canonical route "engineering/platform"
    And no legacy catalog_repository row exists for RepositoryId "6f73a6dd-9f4e-4b47-8615-e38b68d01a4c"
    And the domain has admitted one complete Repository with these exact facts
      | RepositoryId                         | parent GroupId                       | exact RepositoryName | RepositoryKind | RepositoryState   |
      | 6f73a6dd-9f4e-4b47-8615-e38b68d01a4c | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | road-runner          | VANILLA        | RECOVERY_REQUIRED |
    When the application current-state command persists that Repository
    Then exactly one authoritative row and exactly one shared sibling reservation under that parent are committed atomically
    And the command emits exactly one committed result only after both rows have committed
    When the application current-state query reloads RepositoryId "6f73a6dd-9f4e-4b47-8615-e38b68d01a4c"
    Then it emits exactly one Repository through approved domain reconstruction with every exact fact unchanged
    When the bounded route projection is queried for parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d"
    Then it derives canonical route "engineering/platform/road-runner" from current parent route "engineering/platform" and exact RepositoryName "road-runner"
    And it returns that RepositoryId exactly once while no legacy catalog_repository row exists for it
    When an exactly matching legacy catalog_repository row is added only as a migration test fixture
      | repository_id                        | group_path           | name        | canonical_path                   |
      | 6f73a6dd-9f4e-4b47-8615-e38b68d01a4c | engineering/platform | road-runner | engineering/platform/road-runner |
    And the bounded route projection is queried again for the same parent GroupId
    Then it returns one item identical to the first projection and never a duplicate
    And the matching legacy catalog_repository row remains unchanged

  @REQ-SQLITE-008 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Fail closed when authoritative and legacy Repository facts disagree
    Given a real migrated file-backed SQLite catalog contains stable parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d" at current canonical route "engineering/platform"
    And it contains this one complete authoritative Repository row and its coherent stable sibling reservation
      | RepositoryId                         | parent GroupId                       | exact RepositoryName | RepositoryKind | RepositoryState   |
      | 6f73a6dd-9f4e-4b47-8615-e38b68d01a4c | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | road-runner          | VANILLA        | RECOVERY_REQUIRED |
    And each overlap mismatch below is evaluated independently by adding exactly the shown legacy catalog_repository test fixture to a fresh catalog with that same parent, authoritative row, and reservation
      | overlap mismatch                                           | repository_id                        | group_path           | name        | canonical_path                   |
      | same RepositoryId but different parent/group_path          | 6f73a6dd-9f4e-4b47-8615-e38b68d01a4c | engineering/runtime  | road-runner | engineering/platform/road-runner |
      | same RepositoryId but different name                       | 6f73a6dd-9f4e-4b47-8615-e38b68d01a4c | engineering/platform | coyote      | engineering/platform/road-runner |
      | same RepositoryId but different canonical_path             | 6f73a6dd-9f4e-4b47-8615-e38b68d01a4c | engineering/platform | road-runner | engineering/platform/coyote      |
      | different RepositoryId claiming the same parent route/name | 8b0f1464-c642-4d4f-b110-68d6ec729c0a | engineering/platform | road-runner | engineering/platform/coyote      |
      | different RepositoryId claiming the same canonical_path    | 8b0f1464-c642-4d4f-b110-68d6ec729c0a | engineering/runtime  | coyote      | engineering/platform/road-runner |
    When the bounded route projection for parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d" is subscribed for each overlap mismatch
    Then each subscription terminates with typed RepositoryCatalogIntegrityException reason "LEGACY_OVERLAP_MISMATCH"
    And each subscription emits zero projection items before termination
    And no subscription performs legacy fallback
    And after each termination the complete authoritative row, stable sibling reservation, and legacy fixture remain unchanged
    And each error exposes only stable RepositoryId "6f73a6dd-9f4e-4b47-8615-e38b68d01a4c" and reason "LEGACY_OVERLAP_MISMATCH", with no route, SQL text, or database path

  @REQ-SQLITE-009 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Admit an exactly evidenced legacy VANILLA Repository idempotently in recovery state
    Given a real migrated file-backed SQLite catalog contains exactly this canonical legacy catalog_repository row whose canonical_path is exactly group_path/name
      | repository_id                        | group_path           | name        | canonical_path                   |
      | 6f73a6dd-9f4e-4b47-8615-e38b68d01a4c | engineering/platform | road-runner | engineering/platform/road-runner |
    And that parent route maps to exactly one stable GroupId and has exactly one coherent route-keyed sibling reservation
      | parent canonical route | stable parent GroupId                 | reservation parent_scope | reservation sibling_slug |
      | engineering/platform   | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | engineering/platform     | road-runner              |
    And no child Group or other Repository claims that parent route and exact name
    And exactly this one vanilla_repository_provisioning row agrees with the legacy RepositoryId and canonical path, with an exact nonblank principal_id and a 64-character lowercase-hex key_fingerprint
      | repository_id                        | canonical_path                   | principal_id                         | key_fingerprint                                                  |
      | 6f73a6dd-9f4e-4b47-8615-e38b68d01a4c | engineering/platform/road-runner | 86bbc59a-fdb8-47f7-9254-ece0389a637d | 0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef |
    And no repository_governance_metadata, namespace_repository_catalog, or namespace_stable_sibling_reservation row exists for that RepositoryId and parent/name
    When legacy Repository admission is requested by stable RepositoryId "6f73a6dd-9f4e-4b47-8615-e38b68d01a4c"
    Then all admission evidence is validated from exactly one SQLite snapshot
    And one Repository is constructed through the approved domain admission path with exactly these aggregate facts
      | RepositoryId                         | parent GroupId                       | exact RepositoryName | RepositoryKind | RepositoryState   |
      | 6f73a6dd-9f4e-4b47-8615-e38b68d01a4c | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | road-runner          | VANILLA        | RECOVERY_REQUIRED |
    And one SQLite transaction atomically commits that authoritative namespace_repository_catalog row plus exactly this stable-ID sibling reservation
      | parent_group_id                      | admitted_name | owner_type | owner_id                             |
      | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | road-runner   | REPOSITORY | 6f73a6dd-9f4e-4b47-8615-e38b68d01a4c |
    And exactly one result with outcome "ADMITTED" and those aggregate facts is emitted only after that transaction commits
    And the namespace_group, namespace_group_catalog, catalog_repository, namespace_sibling_reservation, vanilla_repository_provisioning, and repository_governance_metadata rows remain unchanged from the validated source snapshot
    And admission inspects no permission-grant, SSH-key, or Git state
    And no readiness verification is requested and READY is neither inferred nor persisted
    When the exact same admission is requested again by that stable RepositoryId
    Then exactly one result with outcome "REPLAYED" is emitted with aggregate facts identical to the "ADMITTED" result
    And the second invocation performs zero inserts, updates, or deletes and leaves exactly one authoritative row and one stable-ID sibling reservation
    And every source-evidence row remains identical to the snapshot validated by the first invocation

  @REQ-SQLITE-010 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Migrate direct Repository grants from legacy-row foreign keys to stable RepositoryId authority
    Given a real file-backed pre-migration SQLite catalog contains exactly this legacy catalog_repository path-projection row
      | repository_id                        | group_path           | name        | canonical_path                   |
      | 6f73a6dd-9f4e-4b47-8615-e38b68d01a4c | engineering/platform | road-runner | engineering/platform/road-runner |
    And current_repository_permission_grant has a repository_id foreign key to catalog_repository and contains exactly these direct grants
      | principal_id | repository_id                        | permission      |
      | alice        | 6f73a6dd-9f4e-4b47-8615-e38b68d01a4c | REPOSITORY_READ |
      | alice        | 6f73a6dd-9f4e-4b47-8615-e38b68d01a4c | REPOSITORY_PUSH |
    When the production additive current-state Identity-and-Access grant migration is applied
    Then current_repository_permission_grant contains each pre-migration principal_id, repository_id, and permission tuple unchanged exactly once and no other grant
    And current_repository_permission_grant has no foreign key to the legacy cross-context catalog_repository path projection
    And its principal_id, repository_id, and permission columns remain NOT NULL
    And its permission check remains closed to exactly "REPOSITORY_READ" and "REPOSITORY_PUSH"
    And its primary key remains exactly (principal_id, repository_id, permission)
    When catalog setup in the migrated database creates stable parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d" at current canonical route "engineering/platform"
    And creates exactly this complete authoritative Repository row in namespace_repository_catalog without a catalog_repository row for its RepositoryId
      | RepositoryId                         | parent GroupId                       | exact RepositoryName | RepositoryKind | RepositoryState   |
      | 8b0f1464-c642-4d4f-b110-68d6ec729c0a | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | coyote               | VANILLA        | RECOVERY_REQUIRED |
    And the production current Repository-permission command saves for creator principal "alice" first "REPOSITORY_READ" and then "REPOSITORY_PUSH" by stable RepositoryId "8b0f1464-c642-4d4f-b110-68d6ec729c0a"
    And the production current Repository-permission query reads both permissions for that creator by the same stable RepositoryId
    Then it returns exactly these two direct grants
      | principal_id | RepositoryId                         | permission      |
      | alice        | 8b0f1464-c642-4d4f-b110-68d6ec729c0a | REPOSITORY_READ |
      | alice        | 8b0f1464-c642-4d4f-b110-68d6ec729c0a | REPOSITORY_PUSH |
    And current_repository_permission_grant contains the two unchanged migrated grants plus those two authoritative-only grants, each exactly once
    And catalog_repository still contains exactly the unchanged pre-migration path-projection row and no row for RepositoryId "8b0f1464-c642-4d4f-b110-68d6ec729c0a"

  @REQ-SQLITE-011 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Begin one authorized online VANILLA Repository creation and replay its exact recovery result
    Given a real migrated file-backed SQLite catalog contains stable parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d" at current canonical route "engineering/platform"
    And canonical local-administrator principal UUID "86bbc59a-fdb8-47f7-9254-ece0389a637d" is currently authorized for "CREATE_REPOSITORY" against that non-null stable parent GroupId
    And the online VANILLA Repository creation command has exactly these canonical facts
      | canonical UUID idempotency key       | exact principal ID                   | stable parent GroupId                 | exact RepositoryName |
      | 2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4 | 86bbc59a-fdb8-47f7-9254-ece0389a637d | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | road-runner          |
    And no target row exists initially in any durable state below
      | authoritative creation state                                                                                                            | legacy or subordinate state                                                                                                    |
      | namespace_repository_catalog; namespace_stable_sibling_reservation; current_repository_permission_grant; vanilla_repository_creation_wal | catalog_repository; route-keyed namespace_sibling_reservation; vanilla_repository_provisioning; repository_governance_metadata |
    When that command begins online VANILLA Repository creation
    Then the exact principal is reauthorized for "CREATE_REPOSITORY" against the current non-null stable parent GroupId before the writer transaction
    And the server's versioned request-fingerprint port deterministically computes one value with lowercase prefix "sha256:" followed by exactly 64 lowercase hexadecimal digits from only these canonical contract facts
      | operation                 | contract version | principal ID                         | parent GroupId                       | exact RepositoryName | RepositoryKind |
      | CREATE_VANILLA_REPOSITORY | 1                | 86bbc59a-fdb8-47f7-9254-ece0389a637d | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | road-runner          | VANILLA        |
    And contract version 1 canonical bytes are exactly this 227-byte compact UTF-8 JSON in the fixed member order shown, with no byte-order mark, whitespace, newline, or type metadata
      """json
      {"operation":"CREATE_VANILLA_REPOSITORY","contractVersion":1,"principalId":"86bbc59a-fdb8-47f7-9254-ece0389a637d","parentGroupId":"a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d","repositoryName":"road-runner","repositoryKind":"VANILLA"}
      """
    And SHA-256 over exactly those 227 bytes is "sha256:487d0154df656cf2fc440e9c51e57cb116f2db3482b57a56d9ed6c621557ed63"
    And the production process manager obtains the fingerprint only through the specialized request-fingerprint port whose adapter emits those bytes with a maintained Jackson Core JsonGenerator
    And that adapter uses neither ObjectOutputStream nor Serializable, emits no type metadata, and uses no manual byte framing, raw JSON literals, or structured-string concatenation
    And the fingerprint input excludes every value below
      | excluded value                                                                                                                                |
      | idempotency key, generated RepositoryId, route, authorization evidence, timestamps, and server or adapter configuration                       |
    And one SQLite writer transaction allocates exactly one canonical RepositoryId and atomically commits this exact current state
      | durable record                  | exact committed facts                                                                                                                                                                                          |
      | Repository aggregate            | allocated RepositoryId; parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d"; RepositoryName "road-runner"; RepositoryKind "VANILLA"; RepositoryState "RECOVERY_REQUIRED"                            |
      | stable sibling reservation      | parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d"; exact name "road-runner"; owner type "REPOSITORY"; allocated RepositoryId                                                                          |
      | creator direct Repository grant | principal ID "86bbc59a-fdb8-47f7-9254-ece0389a637d"; allocated RepositoryId; "REPOSITORY_READ"                                                                                                             |
      | creator direct Repository grant | principal ID "86bbc59a-fdb8-47f7-9254-ece0389a637d"; allocated RepositoryId; "REPOSITORY_PUSH"                                                                                                             |
    And that same transaction commits exactly one vanilla_repository_creation_wal row
      | WAL fact group       | exact persisted values                                                                                                                                                                                                                                                                                                 |
      | request contract     | idempotency_key "2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4"; contract_version 1; computed request_fingerprint; principal_id "86bbc59a-fdb8-47f7-9254-ece0389a637d"; parent_group_id "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d"; repository_name "road-runner"; repository_kind "VANILLA" |
      | exact recovery result | allocated repository_id; canonical_route "engineering/platform/road-runner"; status "INTENT"; result_repository_state "RECOVERY_REQUIRED"; exact initial monotonic revision                                                                                                                                   |
    And only after that transaction commits exactly one recovery result is emitted
      | outcome | RepositoryId               | parent GroupId                       | exact RepositoryName | RepositoryKind | RepositoryState   | canonical route                   |
      | STARTED | the allocated RepositoryId | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | road-runner          | VANILLA        | RECOVERY_REQUIRED | engineering/platform/road-runner |
    Given the first process-manager and request-fingerprint adapter instances are discarded
    And fresh process-manager and request-fingerprint adapter instances are reconstructed against the same SQLite file
    When the exact same command is invoked a second time with the same canonical idempotency key and every request fact unchanged
    Then the exact principal is reauthorized again for "CREATE_REPOSITORY" against the current non-null stable parent GroupId
    And the fresh versioned request-fingerprint port recomputes exactly the same 227-byte canonical UTF-8 vector and exact digest "sha256:487d0154df656cf2fc440e9c51e57cb116f2db3482b57a56d9ed6c621557ed63"
    And one SQLite snapshot validates the exact aggregate, stable reservation, two creator grants, and WAL contract version, fingerprint, request facts, route, result state, and revision
    And exactly one result with outcome "REPLAYED" is emitted whose recovery-result fields are identical to the "STARTED" result
    And the second invocation performs zero inserts, updates, or deletes and leaves exactly these record counts without duplicates
      | durable record                         | exact count |
      | Repository aggregate                   | 1           |
      | stable sibling reservation             | 1           |
      | creator direct Repository grants       | 2           |
      | VANILLA Repository creation WAL INTENT | 1           |
    And across both invocations no catalog_repository, route-keyed namespace_sibling_reservation, vanilla_repository_provisioning, or repository_governance_metadata row is written
    And across both invocations no SSH-key, hosted-Git, or readiness boundary is invoked, and READY is neither inferred nor persisted

  @REQ-SQLITE-012 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Reject same-key online VANILLA creation when canonical request facts change
    Given a real migrated file-backed SQLite catalog contains these current stable parents
      | parent role | stable parent GroupId                 | current canonical route |
      | original    | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | engineering/platform    |
      | alternate   | b2c3d4e5-6f70-4a8b-9c0d-2e3f4a5b6c7d | engineering/runtime     |
    And REQ-SQLITE-011 has fully committed one online VANILLA creation INTENT and its recovery result for exactly these retained command facts
      | operation                 | contract version | canonical UUID idempotency key       | exact principal ID                   | stable parent GroupId                 | exact RepositoryName | RepositoryKind | retained request fingerprint                                                    |
      | CREATE_VANILLA_REPOSITORY | 1                | 2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4 | 86bbc59a-fdb8-47f7-9254-ece0389a637d | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | road-runner          | VANILLA        | sha256:487d0154df656cf2fc440e9c51e57cb116f2db3482b57a56d9ed6c621557ed63 |
    And that committed baseline has one allocated Repository aggregate in RECOVERY_REQUIRED, its stable sibling reservation, exactly its two creator READ and PUSH grants, and one INTENT WAL exact-result row
    And its committed recovery result retains that allocated RepositoryId and canonical route "engineering/platform/road-runner"
    And each same-key command below is evaluated independently against a fresh copy of that fully committed baseline using fresh process-manager and request-fingerprint adapter instances
      | changed canonical fact | canonical UUID idempotency key       | exact principal ID                   | stable parent GroupId                 | exact RepositoryName |
      | principal ID           | 2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4 | d3a4414b-62bc-4682-81c0-760020315215 | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | road-runner          |
      | parent GroupId         | 2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4 | 86bbc59a-fdb8-47f7-9254-ece0389a637d | b2c3d4e5-6f70-4a8b-9c0d-2e3f4a5b6c7d | road-runner          |
      | exact RepositoryName   | 2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4 | 86bbc59a-fdb8-47f7-9254-ece0389a637d | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | coyote               |
    And each command changes exactly its named canonical fact while retaining every other command fact
    And current authorization explicitly allows "CREATE_REPOSITORY" for each supplied principal against its supplied non-null stable parent GroupId
    And each fresh copy's database-file bytes and logical aggregate, reservation, two-grant, and WAL state are captured before invocation
    When each changed command invokes online VANILLA Repository creation
    Then each supplied principal is reauthorized for "CREATE_REPOSITORY" against its supplied stable parent GroupId before the idempotency comparison
    And for each command the fresh versioned request-fingerprint port uses the contract-version-1 Jackson Core JsonGenerator codec to recompute a valid fingerprint with lowercase prefix "sha256:" followed by exactly 64 lowercase hexadecimal digits
    And every recomputed fingerprint differs from retained fingerprint "sha256:487d0154df656cf2fc440e9c51e57cb116f2db3482b57a56d9ed6c621557ed63"
    And each invocation terminates with exact OnlineVanillaRepositoryCreationIntegrityException reason "REQUEST_FINGERPRINT_CONFLICT" and idempotency key "2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4"
    And each invocation emits zero recovery results and zero onNext signals before termination
    And the RepositoryId allocator is invoked zero times for every changed command
    And each invocation performs zero inserts, updates, or deletes and makes zero downstream external calls
    And only the required current-authorization decision, local canonical fingerprint computation, and read-only SQLite idempotency comparison occur
    And each exception message is exactly "Online VANILLA Repository creation integrity failure: REQUEST_FINGERPRINT_CONFLICT" and contains no idempotency key, principal ID, parent GroupId, RepositoryName, fingerprint, canonical route, RepositoryId, SQL text, or database path
    And after each termination the database file is byte-for-byte identical to that fresh copy's pre-invocation snapshot
    And the original Repository aggregate, stable sibling reservation, two creator grants, and INTENT WAL row retain exactly their pre-invocation logical values and counts
    And no invocation follows a fallback path or generates, substitutes, or retries with a new idempotency key

  # REQ-SQLITE-014 precedes the promoted REQ-SQLITE-013 scenario on purpose: that scenario's
  # sealed promotion-evidence check binds its block to the end of this file, so newer scenarios
  # are appended before it rather than after it.
  @REQ-SQLITE-014 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: The runtime admits the authoritative namespace catalog database owner-only
    Given an installation data directory "homelab" holding no namespace catalog database
    When the namespace catalog adapter admits its authoritative schema in that directory
    Then the namespace catalog database file is a regular file readable and writable only by its owner
    When the adapter creates root group "platform" and reads it back through the catalog query
    Then the read-back reports exactly the root group "platform"
    And the namespace catalog database file is a regular file readable and writable only by its owner
    Given the namespace catalog database in that directory has permissions "rw-r--r--"
    When the namespace catalog adapter admits its authoritative schema in that directory
    Then the namespace catalog database file is a regular file readable and writable only by its owner
    And root group "platform" is still readable through the catalog query
    And the exact current authorization query never admits a schema or changes database permissions

  @REQ-SQLITE-013 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Migrate current Group grants from canonical routes to stable GroupId authority
    Given Identity and Access owns each current positive Group permission grant as the tuple (principal_id, stable GroupId, permission)
    And Namespace Catalog publishes stable GroupId, current parent ancestry, canonical-route projection, and exact route-to-ID resolution through the bounded-context ACL
    And their co-location in one SQLite file transfers neither grant ownership nor the Group aggregate to the other bounded context
    And a real file-backed pre-migration SQLite catalog has foreign-key enforcement enabled and contains current_group_permission_grant with exactly these ordered columns
      | ordinal | column name      | declared type | nullability | primary-key ordinal |
      | 0       | principal_id     | TEXT          | NOT NULL    | 1                   |
      | 1       | permission_scope | TEXT          | NOT NULL    | 2                   |
      | 2       | permission       | TEXT          | NOT NULL    | 3                   |
    And its permission CHECK is closed to exactly "REPOSITORY_CREATE" and "REPOSITORY_READ" and its primary key is exactly (principal_id, permission_scope, permission)
    And it has exactly one foreign key from permission_scope to namespace_group(path) with default NO ACTION update and delete behavior
    And its sole grant lookup index is non-unique current_group_permission_scope_lookup ordered exactly (permission_scope, permission, principal_id)
    And its Namespace Catalog and matching legacy Group paths contain exactly this stable hierarchy
      | Group role  | stable GroupId                       | parent GroupId or SQL NULL             | exact slug  | exact canonical route                 | legacy namespace_group.path             | legacy parent_path or SQL NULL |
      | engineering | e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6 | SQL NULL                               | engineering | engineering                           | engineering                             | SQL NULL                       |
      | platform    | a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d | e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6 | platform    | engineering/platform                  | engineering/platform                    | engineering                    |
      | security    | 7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a | a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d | security    | engineering/platform/security         | engineering/platform/security           | engineering/platform           |
    And the legacy grant table contains exactly these five tuples inserted in this deliberately different order
      | insertion ordinal | principal_id | permission_scope                  | permission        | exact mapped GroupId                  |
      | 1                 | bob          | engineering/platform/security     | REPOSITORY_READ   | 7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a |
      | 2                 | carol        | engineering/platform              | REPOSITORY_READ   | a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d |
      | 3                 | alice        | engineering                       | REPOSITORY_CREATE | e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6 |
      | 4                 | carol        | engineering                       | REPOSITORY_READ   | e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6 |
      | 5                 | erin         | engineering/platform/security     | REPOSITORY_READ   | 7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a |
    And these unrelated authorities are captured independently before migration
      | authority                         | exact retained state                                                                                                                                                                                                 |
      | Repository aggregate              | RepositoryId "22222222-3333-4444-5555-666666666666"; parent GroupId "7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a"; exact name "key-service"; VANILLA; READY                                        |
      | direct Repository grant            | (carol, 22222222-3333-4444-5555-666666666666, REPOSITORY_READ) exactly once                                                                                                               |
      | catalog and creation authorities   | ordered catalog_repository, reservations, provisioning, governance, vanilla_repository_creation_wal, and current_repository_permission_grant schemas and rows                            |
      | other Identity and Access state    | ordered principal, credential, SSH-key, and audit schemas and rows                                                                                                                       |
      | hosted Git authority               | exact repository directories, objects, refs, symbolic HEAD values, and bytes                                                                                                             |
    And byte-for-byte sqlite_master SQL, ordered grant tuples, table metadata, foreign keys, primary key, index metadata, Group rows, and every unrelated authority snapshot are retained as the rollback oracle
    When the production current Group permission-grant migration is applied
    Then exactly one SQLite transaction validates, maps, rebuilds, proves, swaps, checks, and commits the migration
    And each distinct permission_scope is compared byte-for-byte without case folding, normalization, or prefix matching and resolves to exactly one existing namespace_group_catalog GroupId
    And no GroupId is generated, parsed, hashed, or otherwise derived from route text
    And before the legacy table is removed the migration proves source count 5 equals target count 5 and both source-minus-mapped-target and mapped-target-minus-source sets are empty
    And current_group_permission_grant contains exactly these stable tuples once each and no other tuple
      | principal_id | group_id                             | permission        |
      | alice        | e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6 | REPOSITORY_CREATE |
      | bob          | 7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a | REPOSITORY_READ   |
      | carol        | a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d | REPOSITORY_READ   |
      | carol        | e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6 | REPOSITORY_READ   |
      | erin         | 7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a | REPOSITORY_READ   |
    And the rebuilt table contains exactly these ordered columns
      | ordinal | column name  | declared type | nullability | primary-key ordinal |
      | 0       | principal_id | TEXT          | NOT NULL    | 1                   |
      | 1       | group_id     | TEXT          | NOT NULL    | 2                   |
      | 2       | permission   | TEXT          | NOT NULL    | 3                   |
    And its permission CHECK remains closed to exactly "REPOSITORY_CREATE" and "REPOSITORY_READ" and its primary key is exactly (principal_id, group_id, permission)
    And the grant table carries exactly one permission constraint: the exact closed predicate admitting both "REPOSITORY_CREATE" and "REPOSITORY_READ"; no additional column or table constraint can reject either admitted value for any valid principal and GroupId, and an independent acceptance oracle behaviorally probes both admitted permissions without reusing production's SQL-text predicate
    And it has zero foreign keys, including none to namespace_group, namespace_group_catalog, or any other table
    And its sole grant lookup index is non-unique current_group_permission_group_lookup ordered exactly (group_id, permission, principal_id)
    And SQLite metadata reports every primary-key and lookup-index key term with "BINARY" collation and ascending order, reports no expression key, and reports the explicit lookup index as non-partial
    And current_group_permission_scope_lookup, every migration-only table or index, and every old or temporary grant schema object are absent
    And PRAGMA foreign_keys returns 1, PRAGMA foreign_key_check returns no row, and PRAGMA integrity_check returns exactly "ok"
    And the three namespace_group rows, three namespace_group_catalog rows, and every unrelated authority remain exactly equal to their pre-migration snapshots with zero migration DML or external mutation
    And the migration emits no domain event, migration WAL, audit evidence, outbox item, queue message, authorization decision, or route-history fact
    Given Namespace Catalog then adds this fourth current stable Group without adding a namespace_group row
      | Group role | stable GroupId                       | parent GroupId                       | exact slug | exact canonical route | legacy namespace_group.path |
      | runtime    | b2c3d4e5-6f70-4a8b-9c0d-2e3f4a5b6c7d | e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6 | runtime    | engineering/runtime   | absent                      |
    When the production current Group-permission command writes these grants using only the supplied stable GroupId
      | principal_id | GroupId                              | permission        |
      | dana         | b2c3d4e5-6f70-4a8b-9c0d-2e3f4a5b6c7d | REPOSITORY_READ   |
      | dana         | b2c3d4e5-6f70-4a8b-9c0d-2e3f4a5b6c7d | REPOSITORY_CREATE |
    Then the production exact current Group-permission query by that same GroupId returns exactly those two tuples
    And independent Java command construction and direct database insertion of "REPOSITORY_PUSH" are both rejected and leave Dana's exact READ and CREATE tuples unchanged
    And no namespace_group row, permission_scope tuple, canonical-route grant, or compatibility fallback is fabricated for the fourth Group
    When the production nearest inherited READ query receives principal "carol" and target GroupId "7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a"
    Then it recursively follows only current parent_group_id values, joins grants only by group_id, and returns the nearer GroupId "a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d" rather than the root GroupId
    And the same query for principal "mallory" emits empty without route fallback or authorization provenance
    When the compatibility repository-creation boundary receives exact canonical route "engineering/platform/security" for principal "alice"
    Then Namespace Catalog resolves that route exactly once to target GroupId "7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a" before the Identity and Access CREATE query
    And that query receives only principal "alice", that target GroupId, and "REPOSITORY_CREATE" and returns nearest granted ancestor GroupId "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"
    When repository detail for RepositoryId "22222222-3333-4444-5555-666666666666" is authorized for "carol"
    Then one coherent SQLite snapshot checks her direct Repository READ before her nearest inherited Group READ and selects the direct Repository grant
    And stable GroupId provenance remains internal and no grant identity, route, permission scope, or authorization basis is exposed by the repository detail
    When schema initialization is replayed against the stable database containing all seven current Group-grant tuples
    Then it performs zero tuple-changing DML and leaves the exact stable table SQL, seven tuples, CHECK, primary key, no-foreign-key shape, and current_group_permission_group_lookup unchanged
    When production schema initialization opens a fresh empty database
    Then it creates current_group_permission_grant directly in the exact empty stable form and never creates permission_scope or current_group_permission_scope_lookup as intermediate authority
    When a separate fresh database with the exact legacy table, CHECK, primary key, foreign key, and non-unique ordered legacy index contains zero grant tuples and is migrated
    Then it commits the exact empty stable form, stable lookup index, passing foreign-key and integrity checks, and no migration residue
    Given each rejection fixture below is prepared independently from a fresh copy of the pre-migration file and differs only by the stated source condition
      | rejection fixture             | sole source condition                                                                                                                                                                                |
      | unmapped route                | add valid legacy path and READ scope "engineering/research" with no stable row at that exact canonical route                                                                                         |
      | case mismatch                 | add valid legacy path and READ scope "Engineering" while the stable canonical route remains "engineering"                                                                                           |
      | normalization mismatch        | add valid legacy path and READ scope "engineering/platform/" while the stable canonical route remains "engineering/platform"                                                                        |
      | ambiguous route               | add stable GroupId "f3e4d5c6-b7a8-49c0-8d1e-2f3a4b5c6d7e" as a second row claiming exact canonical route "engineering/platform"                                                                      |
      | wrong column name             | replace permission_scope with group_path                                                                                                                                                              |
      | wrong column type             | declare permission_scope as BLOB rather than TEXT                                                                                                                                                     |
      | wrong column nullability      | allow principal_id to be SQL NULL                                                                                                                                                                     |
      | wrong column order            | declare permission before permission_scope                                                                                                                                                            |
      | missing column                | omit permission                                                                                                                                                                                       |
      | extra column                  | add migrated_at TEXT NOT NULL                                                                                                                                                                         |
      | wrong primary key             | use (permission_scope, principal_id, permission)                                                                                                                                                       |
      | legacy principal collation    | exact legacy columns but principal_id TEXT COLLATE NOCASE                                                                                                                                             |
      | legacy scope collation        | exact legacy columns but permission_scope TEXT COLLATE RTRIM                                                                                                                                           |
      | legacy descending primary key | otherwise exact legacy primary key with principal_id DESC first                                                                                                                                       |
      | stable principal collation    | otherwise exact stable shape with principal_id TEXT COLLATE NOCASE                                                                                                                                    |
      | stable GroupId collation      | otherwise exact stable shape with group_id TEXT COLLATE RTRIM                                                                                                                                         |
      | stable descending primary key | otherwise exact stable primary key with principal_id DESC first                                                                                                                                       |
      | stable lookup collation       | otherwise exact stable lookup index with group_id COLLATE NOCASE                                                                                                                                      |
      | stable descending lookup      | otherwise exact stable lookup index with group_id DESC                                                                                                                                                 |
      | altered permission CHECK      | admit REPOSITORY_PUSH in addition to REPOSITORY_CREATE and REPOSITORY_READ                                                                                                                             |
      | extra stable permission CHECK | replace the source grant table with an otherwise exact empty stable shape containing the admitted two-value CHECK plus CHECK(length(permission) = 15); the empty table passes SQLite integrity, but the extra CHECK would reject valid REPOSITORY_CREATE and therefore must be rejected as an unexpected stable shape before use |
      | missing foreign key           | omit the permission_scope to namespace_group(path) foreign key                                                                                                                                        |
      | unexpected foreign key        | add a second integrity-valid foreign key from principal_id to namespace_group(path)                                                                                                                    |
      | missing lookup index          | drop current_group_permission_scope_lookup                                                                                                                                                             |
      | unique lookup index           | recreate current_group_permission_scope_lookup as UNIQUE                                                                                                                                              |
      | wrong-order lookup index      | recreate current_group_permission_scope_lookup as (permission, permission_scope, principal_id)                                                                                                        |
      | residual migration table      | retain table current_group_permission_grant_migration before initialization                                                                                                                            |
      | source foreign-key failure    | with enforcement temporarily off remove the legacy security path while retaining its grants and exact stable mapping, then restore foreign_keys so foreign_key_check reports the violation             |
      | source integrity failure      | with CHECK enforcement temporarily ignored insert REPOSITORY_PUSH, then restore enforcement so integrity_check reports the violation                                                                  |
    And each fresh rejection copy retains its complete pre-attempt sqlite_master SQL, ordered tuples, foreign-key and primary-key metadata, index definitions, legacy and stable Group rows, and unrelated-authority snapshot
    When the production migration is attempted independently against every rejection fixture
    Then every attempt terminates with typed category "GROUP_PERMISSION_GRANT_MIGRATION_FAILED" and exact safe message "Current Group permission-grant migration failed"
    And every failure cause chain contains no principal, route, GroupId, permission tuple, SQL, schema text, JDBC URL, database path, authorization reasoning, or source-condition detail
    And every attempt completely restores that copy's pre-attempt legacy table SQL, tuples, foreign key, primary key, lookup-index presence, uniqueness, order and definition, Group rows, and unrelated authorities
    And no attempt retains a temporary table, old table, stable partial copy, stable lookup index, generated or derived GroupId, fallback mapping, retry, compensating write, or external effect
    And every table shape other than absent, the exact legacy form, or the exact stable form is treated as an unexpected fourth shape and fails closed without guessed repair
    And after replacement permission_scope remains only in the production migrator's exact legacy-source branch and pre-migration fixtures, never in a current grant fact, port, command, writer, point query, nearest-ancestor query, repository-creation authorization query, or repository-detail authorization SQL
    And migration, stable writes, and stable queries use short JDBC work on the existing bounded SQLite scheduler while production reactive chains call no block, blockLast, internal subscribe, Future.get, or unbounded materialization
    And this requirement introduces no deny or override semantics, role, permission cache, route history, legacy-table removal beyond replacement of the grant shape, event sourcing, event store, migration WAL, outbox, queue, public API or browser behavior, packaged or deployed migration claim, release claim, or ADR-0017 completion claim
    And status advancement from @not-implemented requires this ordered evidence
      | check | required evidence                                                                                                                                                                                                                                                                                                                                                                        |
      | 1    | before production edits, reactor test-compile and the narrow REQ-SQLITE-010, REQ-NS-002/003, REQ-WEB-027, repository-creation, browsing, and ref-discovery semantic baselines pass                                                                                                                                                |
      | 2    | every step is bound and a preserved meaningful RED from real production behavior proves permission_scope, the namespace_group foreign key, and route-keyed current authorization remain; undefined glue, parser success, schema smoke, or an oracle defect is not RED                                                               |
      | 3    | focused REQ-SQLITE-013, the complete independent migration and authorization regression matrix, test compilation, affected and full reactor verification, and aggregate Cucumber and javaspec coverage pass on pinned evidence                                                                                                         |
      | 4    | inventory and ARC42/C4 were synchronized and independent pre-promotion review passed before promotion; completion remains withheld until a fresh independent final review passes on the exact promoted revision |
    And this Gherkin authoring, official parser and inventory result, and bounded Cucumber dry-run are requirement evidence only, request no dataset recording, cannot substitute for the meaningful production RED, and cannot upgrade implementation status
