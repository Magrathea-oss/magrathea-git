@UC-REPOSITORY-COLLABORATION
Ability: Create and browse hosted repositories
  Collaborators need a repository catalogue and code views that reflect the Git repository
  without treating catalogue metadata as the authority for Git objects and refs.

  @REQ-REPO-001 @functional-requirement @implemented-and-validated @depends-on-REQ-GOV-001
  Scenario: Create a repository in an authorized group
    Given the group "engineering/platform" exists
    And principal "alice" may create repositories in "engineering/platform"
    And "alice" has deliberately selected an exact governance profile family, version, and semantic hash
    When "alice" creates the repository "road-runner"
    Then repository "engineering/platform/road-runner" is available in the catalogue
    And its SSH clone location uses the fixed transport username "git"
    And the repository remains non-writable until its selected profile bootstrap is verified

  @REQ-REPO-005 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Complete online VANILLA creation only after UUID-addressed Git and current grants are verified
    Given REQ-SQLITE-011 has committed one exact online VANILLA Repository creation INTENT with these frozen request and result facts
      | WAL fact                 | exact value                                                                 |
      | operation                | CREATE_VANILLA_REPOSITORY                                                   |
      | canonical idempotency key | 2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4                                      |
      | contract version         | 1                                                                           |
      | request fingerprint      | sha256:487d0154df656cf2fc440e9c51e57cb116f2db3482b57a56d9ed6c621557ed63     |
      | principal ID             | 86bbc59a-fdb8-47f7-9254-ece0389a637d                                        |
      | stable parent GroupId    | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d                                      |
      | allocated RepositoryId   | c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9                                      |
      | exact RepositoryName     | road-runner                                                                 |
      | RepositoryKind           | VANILLA                                                                     |
      | canonical route snapshot | engineering/platform/road-runner                                            |
      | WAL status and revision  | INTENT at revision 1                                                        |
      | result RepositoryState   | RECOVERY_REQUIRED                                                           |
    And that begin commit contains exactly this creation-specific current state
      | durable record                  | exact current facts                                                                                                                                                                                               |
      | Repository aggregate            | RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9"; parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d"; RepositoryName "road-runner"; RepositoryKind "VANILLA"; RepositoryState "RECOVERY_REQUIRED" |
      | stable sibling reservation      | parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d"; exact name "road-runner"; owner type "REPOSITORY"; the same RepositoryId                                                               |
      | creator direct Repository grant | principal ID "86bbc59a-fdb8-47f7-9254-ece0389a637d"; the same RepositoryId; "REPOSITORY_READ"                                                                                                           |
      | creator direct Repository grant | principal ID "86bbc59a-fdb8-47f7-9254-ece0389a637d"; the same RepositoryId; "REPOSITORY_PUSH"                                                                                                           |
      | creation WAL                    | the exact frozen request fingerprint and recovery result above                                                                                                                                                     |
    And UUID-addressed hosted storage for RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9" is exactly the established directory "YzBhODAxMmUtN2Y0Yi00ZDNhLTllNjItMWI1YzhmMDdhNGQ5.git" under the configured hosted-storage root, derived as URL-safe Base64 without padding of the RepositoryId UUID text plus ".git"
    And that established derived hosted Git directory is initially absent
    When the online VANILLA completion process loads that exact INTENT and frozen result by its canonical idempotency key
    Then principal "86bbc59a-fdb8-47f7-9254-ece0389a637d" is reauthorized for "CREATE_REPOSITORY" against current stable parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d" immediately before any hosted-Git mutation
    And the Namespace-owned Git anti-corruption layer passes only RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9" to the real JGit adapter bounded to its configured hosted-storage root
    And no route, principal, grant, or governance-profile fact crosses that boundary or enters hosted storage
    And that adapter idempotently provisions and verifies exactly this compatible hosted repository
      | verified property | exact value                                                                                     |
      | storage address   | directory "YzBhODAxMmUtN2Y0Yi00ZDNhLTllNjItMWI1YzhmMDdhNGQ5.git" under the configured hosted-storage root; exactly URL-safe Base64 without padding of the RepositoryId UUID text plus ".git" |
      | path safety       | the derived ".git" directory is not a symbolic link                                                                                                                     |
      | repository shape  | bare repository; repository format version 1; reftable ref storage                                                                                                        |
      | symbolic HEAD     | refs/heads/main                                                                                                                                                             |
      | tenant refs       | empty                                                                                                                                                                       |
      | tenant objects    | empty                                                                                                                                                                       |
    And the configured hosted-storage root contains only derived directory "YzBhODAxMmUtN2Y0Yi00ZDNhLTllNjItMWI1YzhmMDdhNGQ5.git" for that RepositoryId, with neither raw UUID directory "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9" nor any second directory
    And the trusted storage verification returned by that adapter carries exactly RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9"
    And after storage verification, principal "86bbc59a-fdb8-47f7-9254-ece0389a637d" is reauthorized again for "CREATE_REPOSITORY" against the same current stable parent GroupId immediately before catalog completion
    And one short SQLite writer transaction reloads and matches exactly this completion evidence
      | completion evidence         | required match                                                                                                                                                           |
      | creation INTENT             | the same idempotency key, contract version, fingerprint, immutable request facts, frozen result, status "INTENT", and revision 1                                      |
      | Repository aggregate        | the same RepositoryId, parent GroupId, exact RepositoryName, RepositoryKind "VANILLA", and RepositoryState "RECOVERY_REQUIRED"                                      |
      | stable sibling reservation  | the same parent GroupId and exact name reserved for owner type "REPOSITORY" and the same RepositoryId                                                                 |
      | current Repository grants   | exactly the creator's current "REPOSITORY_READ" and "REPOSITORY_PUSH" grants for the same RepositoryId                                                              |
      | trusted storage verification | the same RepositoryId and the verified non-symlink, bare format-version-1 reftable repository with symbolic HEAD "refs/heads/main" and empty tenant refs and objects |
    And only after every match that transaction constructs this complete RepositoryReadinessVerification
      | RepositoryId                         | parent GroupId                       | exact RepositoryName | RepositoryKind |
      | c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9 | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | road-runner          | VANILLA        |
    And the transaction executes the Repository aggregate's RECOVERY_REQUIRED-to-READY domain transition with that verification
    And only while the WAL still has status "INTENT", the exact frozen fingerprint, and revision 1, that transaction atomically commits this exact state
      | durable record       | exact committed change                                                                                                                |
      | Repository aggregate | RepositoryState becomes "READY" and every identity and immutable fact remains unchanged                                               |
      | creation WAL         | status becomes "COMPLETED"; result RepositoryState becomes "READY"; revision becomes 2; every other frozen request and result fact remains unchanged |
    And no creation result is emitted before that transaction commits
    And only after the commit exactly one result with outcome "READY" is emitted with the same RepositoryId, parent GroupId, exact RepositoryName, RepositoryKind, and canonical route
    And after that READY result the existing LocalBareHostedRepositoryReadAdapter resolves RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9" to that same derived ".git" repository, where a bounded history read of unborn "refs/heads/main" fails with typed reason "INVALID_REF" rather than "STORAGE_UNAVAILABLE"
    And the existing LocalBareSshGitProtocolAdapter opens upload-pack for that same RepositoryId and completes successfully when client input is only the Git flush packet "0000"
    And neither compatibility check provisions storage, and afterward the configured hosted-storage root still contains only derived directory "YzBhODAxMmUtN2Y0Yi00ZDNhLTllNjItMWI1YzhmMDdhNGQ5.git"
    And no governance metadata, SSH-key mapping, catalog_repository row, route-keyed namespace_sibling_reservation, or vanilla_repository_provisioning row is created or changed
    And fixed transport username assignment, clone URI publication, REST exposure, and full SSH-listener end-to-end validation remain later requirements and are not inferred from this completion

  @REQ-REPO-008 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Automatically complete one pending VANILLA creation after application-context reconstruction
    Given a first fully production-wired application context opens a fresh real file-backed SQLite database and an initially empty real hosted-storage root
    And through that context REQ-SQLITE-011 has committed exactly this online VANILLA begin state at revision 1
      | durable record                  | exact committed state                                                                                                                                                                                               |
      | Repository aggregate            | RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9"; parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d"; RepositoryName "road-runner"; RepositoryKind "VANILLA"; RepositoryState "RECOVERY_REQUIRED" |
      | stable sibling reservation      | the same parent GroupId and exact name reserved for owner type "REPOSITORY" and the same RepositoryId                                                                                                              |
      | creator direct Repository grants | principal ID "86bbc59a-fdb8-47f7-9254-ece0389a637d" has exactly "REPOSITORY_READ" and "REPOSITORY_PUSH" for the same RepositoryId                                                                                |
      | creation WAL                    | canonical idempotency key "2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4"; contract version 1; RepositoryKind "VANILLA"; status "INTENT"; result RepositoryState "RECOVERY_REQUIRED"; revision 1; blocked reason absent     |
    And current Identity and Access state authorizes retained principal "86bbc59a-fdb8-47f7-9254-ece0389a637d" for "CREATE_REPOSITORY" against retained stable parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d"
    And a controlled acceptance fault is armed only after trusted hosted-Git verification returns and before any SQLite completion transaction begins
    When the first context delegates canonical idempotency key "2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4" to the existing REQ-REPO-005 online completion path
    Then the retained principal is reauthorized for current "CREATE_REPOSITORY" against the retained stable parent immediately before Git collaboration
    And the Namespace-owned Git anti-corruption layer passes only retained RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9" to the real JGit adapter
    And that adapter provisions and verifies the exact compatible UUID-addressed repository at derived directory "YzBhODAxMmUtN2Y0Yi00ZDNhLTllNjItMWI1YzhmMDdhNGQ5.git" under the configured hosted-storage root according to the established REQ-REPO-005 contract
    And the controlled fault terminates completion after that verification and before the completion transaction
    And no READY result or onNext signal is emitted
    And the real SQLite database retains exactly the preceding aggregate, reservation, grant pair, and INTENT WAL values and counts, with no READY aggregate or COMPLETED WAL state
    When the first fully production-wired application context is closed
    Then every application, port, adapter, scheduler, and lifecycle instance owned by that first context is discarded
    When a fresh fully production-wired application context opens the same SQLite database file and the same hosted-storage root
    Then no first-context object, cached result, in-memory queue, route, or raw filesystem path acts as recovery authority
    And the production Bootstrap startup lifecycle automatically triggers one cold Namespace Catalog reconciler and owns its sole runtime subscription
    And application code neither subscribes nor blocks, and the reconciliation chain preserves 0..1 `Mono` cardinality
    And the production SQLite discovery adapter uses the existing reconciliation index, deterministic ordering, and LIMIT 1 to return at most one immutable candidate
    And for this state that 0..1 `Mono` emits exactly one candidate containing only canonical idempotency key "2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4", selected by this exact contract
      | candidate predicate       | exact required value |
      | contract version          | 1                    |
      | RepositoryKind            | VANILLA              |
      | WAL status                | INTENT               |
      | result RepositoryState    | RECOVERY_REQUIRED    |
      | monotonic revision        | 1                    |
      | blocked reason            | absent               |
    And the candidate exposes no principal, parent, route, grant provenance, raw filesystem path, SQL detail, or duplicate retained-intent snapshot
    When the startup reconciler delegates that discovered key exactly once to the existing REQ-REPO-005 online completion path
    Then that completion path reloads and matches the same retained intent, aggregate, reservation, and grant pair under the established REQ-SQLITE-011 and REQ-REPO-005 contracts
    And it reauthorizes retained principal "86bbc59a-fdb8-47f7-9254-ece0389a637d" for current "CREATE_REPOSITORY" against retained stable parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d" immediately before Git collaboration
    And only retained RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9" crosses the UUID-only Git boundary
    And the real JGit adapter verifies the same already present compatible repository without provisioning a second directory or changing its refs or objects
    And the completion path reauthorizes the same retained principal again for current "CREATE_REPOSITORY" against the same retained stable parent immediately before SQLite completion
    And one short SQLite writer transaction atomically commits only these changes to the same durable identities
      | durable record       | exact committed change                                                                                                                                       |
      | Repository aggregate | the same aggregate changes from "RECOVERY_REQUIRED" to "READY" while every identity and immutable fact remains unchanged                                  |
      | creation WAL         | the same row changes from "INTENT" to "COMPLETED", its result changes from "RECOVERY_REQUIRED" to "READY", and its revision changes from 1 to 2          |
    And no completion result is emitted before that transaction commits
    And only after commit exactly one result with outcome "READY" is emitted for the same RepositoryId, parent GroupId, exact RepositoryName, RepositoryKind, and canonical route "engineering/platform/road-runner"
    And across the failed first completion and startup reconciliation the durable and hosted authorities contain exactly these totals
      | retained authority or effect                         | exact total                                                                 |
      | Repository aggregate                                 | 1; the same RepositoryId in READY                                            |
      | stable sibling reservation                           | 1; the same parent, name, owner type, and RepositoryId                       |
      | creator direct Repository grants                     | 2; the same READ and PUSH pair                                               |
      | VANILLA creation WAL                                 | 1; the same key at COMPLETED and READY revision 2                            |
      | UUID-addressed hosted repository directory           | 1; the same derived directory                                                |
      | READY post-commit result                              | 1                                                                           |
    And startup reconciliation performs zero RepositoryId allocation, begin transaction, reservation insert, grant write, WAL insert, second Git provisioning or Git mutation, governance query or write, and legacy write
    And no catalog_repository, route-keyed namespace_sibling_reservation, vanilla_repository_provisioning, or repository_governance_metadata row is created or changed
    And within this startup boundary empty discovery completes the 0..1 Mono without mutation, and the controlled post-Git completion failure terminates without a false READY result
    And detailed empty-discovery, authorization-denial, retained-intent mismatch, aggregate mismatch, reservation mismatch, grant mismatch, hosted-storage mismatch, blocked or corrupt row, incompatible-storage, and completion-failure matrices remain later requirements
    And this scenario proves application-context reconstruction only, not a separate JVM, process, packaged application, container, crash, or deployment restart
    And scheduled or multi-intent reconciliation, polling, batching, backoff, public REST or HAL, browser behavior, live-socket validation, changed-principal or changed-parent variants, new security semantics, and release claims are not exercised or inferred

  @REQ-REPO-009 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover one pending VANILLA creation across graceful sequential JVM processes
    Given a parent acceptance oracle owns fresh private filesystem identities for the production installation lock, real file-backed SQLite database, and real UUID-addressed JGit hosted-storage root
    And bounded immutable oracle inputs select the exact contract-version-1 pending creation used by REQ-REPO-008 for RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9"
    And each child launch obeys this acceptance transport contract
      | concern            | required process evidence                                                                                                                                         |
      | invocation         | a direct Java 21 ProcessBuilder argument vector without a shell                                                                                                    |
      | inherited settings | unsafe ambient Java options, Spring configuration and profile overrides, authentication or credential inputs, and proxy settings are removed unless explicitly admitted |
      | input              | only the shared installation paths and bounded immutable oracle inputs                                                                                             |
      | time               | finite bounds for startup, recovery, normal shutdown, output draining, and cleanup                                                                                 |
      | output             | stdout and stderr are drained without deadlock into finite sanitized buffers rather than accumulated without bound                                                |
      | cleanup            | forced termination is cleanup only and invalidates successful evidence                                                                                             |
    And each child may emit only bounded sanitized logs and one versioned immutable test evidence record containing its phase, operating-system PID and start evidence, opaque correlation, outcome, and non-sensitive counts or state names
    And no child output, environment dump, log, evidence record, exception, or report exposes credentials, bearer values, signing or SSH keys, raw private paths, JDBC URLs, SQL, idempotency keys, principal identities, grant provenance, stack traces, command lines, or argument vectors
    When the parent launches child JVM A with that direct argument vector
    Then child A has an operating-system PID distinct from the parent and a recorded start instant
    And child A starts the production Spring application with LOCAL wiring, acquires the real owner-only installation lock, and opens the fresh SQLite database and hosted-storage root
    When child A establishes the REQ-REPO-008 pending state through the existing REQ-SQLITE-011 begin and REQ-REPO-005 completion collaborators
    Then a child-A-only acceptance fault occurs exactly once after current authorization and trusted real-JGit verification and before the real SQLite completion port
    And child A emits no READY result or onNext signal
    And the durable and hosted authorities retain exactly this concise REQ-REPO-008 recovery boundary
      | retained authority                 | exact post-A state                                                                                                      |
      | Repository aggregate               | 1; the same RepositoryId in RECOVERY_REQUIRED with every immutable fact unchanged                                      |
      | stable sibling reservation         | 1; the exact REQ-REPO-008 parent, name, owner type, and RepositoryId                                                    |
      | creator direct Repository grants   | 2; the exact retained REPOSITORY_READ and REPOSITORY_PUSH pair                                                         |
      | contract-version-1 creation WAL    | 1; the same row at INTENT, result RECOVERY_REQUIRED, and revision 1                                                    |
      | UUID-addressed hosted repository   | 1; the same compatible derived directory already verified by real JGit                                                |
      | READY result                       | 0                                                                                                                       |
    When child A closes its production Spring application context normally
    Then child A releases every context-owned scheduler, adapter, file, SQLite, JGit, and installation-lock resource
    And child A exits successfully within its bound without forced termination and leaves no descendant process
    When the parent independently acquires the same production installation lock after child A has exited
    Then the parent verifies the exact post-A recovery boundary directly from SQLite and JGit rather than trusting child A's evidence record
    And the parent records a bounded immutable comparison of the compatible hosted repository's directory, refs, objects, and content bytes
    When the parent releases that installation lock
    And only then the parent launches child JVM B with a direct ProcessBuilder argument vector
    Then child B has a different operating-system PID, a later start instant, and no lifetime overlap with child A
    And child B opens the same installation-lock, SQLite-database, and hosted-storage filesystem identities used by child A
    And from child A into child B only the parent-supplied installation paths and bounded immutable oracle inputs are reused; no product object, Spring context, bean, adapter, scheduler, subscription, cached result, queue, fault state, or child-A evidence record is passed to B or acts as recovery authority
    And child B uses production Spring and LOCAL wiring without the acceptance fault, a data initializer, or any explicit reconciler or completion invocation
    When child B reaches the production ApplicationReadyEvent lifecycle
    Then that lifecycle alone owns the sole runtime subscription and recovers the exact candidate through the established REQ-REPO-008 discovery and completion contract
    And the existing completion path changes the same RepositoryId from RECOVERY_REQUIRED to READY and its same WAL row from INTENT revision 1 to COMPLETED with result READY at revision 2
    And exactly one READY result is observed only after that completion commit
    When child B closes its production Spring application context normally
    Then child B releases every context-owned scheduler, adapter, file, SQLite, JGit, and installation-lock resource
    And child B exits successfully within its bound without forced termination and leaves no descendant process
    When the parent opens the released durable authorities independently without using either child evidence record as product evidence
    Then it verifies exactly this final state
      | retained authority                 | exact final evidence                                                                                                    |
      | Repository aggregate               | 1; the same RepositoryId in READY with every immutable fact unchanged                                                  |
      | stable sibling reservation         | 1; the same parent, name, owner type, and RepositoryId                                                                 |
      | creator direct Repository grants   | 2; the same REPOSITORY_READ and REPOSITORY_PUSH pair                                                                   |
      | contract-version-1 creation WAL    | 1; the same row at COMPLETED, result READY, and revision 2                                                             |
      | UUID-addressed hosted repository   | 1; the same compatible derived directory                                                                               |
    And the final hosted repository has the same refs, objects, and content bytes recorded after child A, with no second provisioning or Git mutation
    And there is no duplicate Repository aggregate, reservation, grant, creation WAL, hosted directory, or recovery effect
    And the parent finds no catalog_repository, route-keyed namespace_sibling_reservation, vanilla_repository_provisioning, or repository_governance_metadata row created or changed and no legacy or governance durable effect
    And this scenario proves only a graceful sequential separate-JVM/process restart of the existing REQ-REPO-008 production capability on the acceptance classpath
    And abrupt crash, forced kill, power loss, corrupt shutdown, host reboot, and filesystem-failure behavior are not exercised or inferred
    And packaged application, container, deployment, live-socket, scheduled or batched reconciliation, polling, multi-intent, detailed negative matrices, security changes, legacy cutover, and release behavior are not exercised or inferred

  @REQ-REPO-010 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover one pending VANILLA creation through serial fixed-delay reconciliation
    Given one production-wired application context opens a private real file-backed SQLite catalog and a private real hosted-storage root
    And that catalog retains exactly this contract-version-1 pending VANILLA creation
      | retained fact                 | exact value                                                                  |
      | operation                     | CREATE_VANILLA_REPOSITORY                                                    |
      | canonical idempotency key     | 7f3a2c91-0d64-4e87-b5a2-91c0d6e4f738                                       |
      | contract version              | 1                                                                            |
      | request fingerprint           | the established exact contract-version-1 fingerprint for this retained request |
      | retained principal ID         | 4d3e2f10-9a87-4c65-b321-7e8d9c0a1f24                                       |
      | stable parent GroupId         | b6c7d8e9-f012-4a34-8567-89abcdef0123                                       |
      | allocated RepositoryId        | 9f8e7d6c-5b4a-4321-9876-0fedcba98765                                       |
      | exact RepositoryName          | signal-garden                                                                |
      | RepositoryKind                | VANILLA                                                                      |
      | canonical route snapshot      | engineering/reliability/signal-garden                                        |
      | Repository aggregate state    | RECOVERY_REQUIRED                                                            |
      | creation WAL status and result | INTENT and RECOVERY_REQUIRED at revision 1                                  |
      | blocked reason                | SQL NULL                                                                     |
    And the same catalog contains exactly this matching current state
      | durable record                     | exact current facts                                                                                                                                                                                                     |
      | Repository aggregate                | 1; the same RepositoryId, parent GroupId, RepositoryName, RepositoryKind, and RECOVERY_REQUIRED state                                                                                                                    |
      | stable sibling reservation          | 1; the same parent GroupId and exact name reserved for owner type REPOSITORY and the same RepositoryId                                                                                                                  |
      | creator direct Repository grants    | 2; retained principal ID "4d3e2f10-9a87-4c65-b321-7e8d9c0a1f24" has exactly REPOSITORY_READ and REPOSITORY_PUSH for the same RepositoryId                                                                              |
      | contract-version-1 creation WAL     | 1; the same key, fingerprint, immutable request and result facts, INTENT status, RECOVERY_REQUIRED result, revision 1, and SQL NULL blocked reason                                                                       |
    And current Identity and Access state authorizes retained principal "4d3e2f10-9a87-4c65-b321-7e8d9c0a1f24" for "CREATE_REPOSITORY" against retained stable parent GroupId "b6c7d8e9-f012-4a34-8567-89abcdef0123"
    And UUID-addressed hosted storage contains exactly one real compatible JGit repository for RepositoryId "9f8e7d6c-5b4a-4321-9876-0fedcba98765" at derived directory "OWY4ZTdkNmMtNWI0YS00MzIxLTk4NzYtMGZlZGNiYTk4NzY1.git" under that private root, satisfying the established REQ-REPO-005 storage contract
    And production scheduling is configured through its normal path with one positive finite fixed delay and bounded context-owned timing resources
    And that same normal production configuration supplies one positive finite maximum cycle duration
    And a one-shot acceptance-only completion decorator observes and delegates the real collaborators, is armed to fail only after the exact intent load, both current stable-parent authorizations, and real compatible JGit verification but before real SQLite completion, and delegates unchanged thereafter
    And an acceptance-only cycle-source observer/decorator delegates the real cold source unchanged, never supplies or advances production timing, is armed only to hold cycle 4's later empty discovery source beyond that maximum duration, and distinguishes cancellation notification from actual source quiescence
    When that context publishes exactly one production ApplicationReadyEvent
    Then Bootstrap starts exactly one outer recurring reconciliation subscription for that context
    And Bootstrap is the sole production subscription boundary, while application reconciliation code neither subscribes nor blocks
    And without manual reconciler or completion invocation cycle 1 begins immediately by lazily using the existing cold single-candidate reconciliation Mono with 0..1 cardinality
    And the production SQLite discovery uses the existing reconciliation index, deterministic ordering, and LIMIT 1 to emit only canonical idempotency key "7f3a2c91-0d64-4e87-b5a2-91c0d6e4f738"
    And the unchanged completion path reloads that exact intent, reauthorizes the retained principal against the current stable parent before Git, passes only RepositoryId "9f8e7d6c-5b4a-4321-9876-0fedcba98765" for real compatible JGit verification, and reauthorizes again immediately before SQLite completion
    And the one-shot decorator raises its controlled failure before the real SQLite completion is invoked
    And cycle 1 terminates with no completion result, no READY result, and no false successful outcome
    And the real catalog still contains exactly the same aggregate, reservation, direct grant pair, and INTENT WAL row at RECOVERY_REQUIRED revision 1 with every immutable fact and count unchanged
    When the complete configured fixed delay has elapsed from the terminal signal of cycle 1
    Then cycle 2 starts no earlier than that terminal signal plus the configured delay, with no intervening or overlapping cycle
    And its fresh cold 0..1 reconciliation independently rediscovers only the same canonical key through the existing indexed deterministic LIMIT 1 query and delegates it exactly once
    And the unchanged completion path repeats both current stable-parent authorizations and verifies the same compatible real JGit repository using only the same RepositoryId, without provisioning or Git mutation
    And one short SQLite writer transaction advances only the same aggregate to READY and the same WAL row to COMPLETED with result READY at revision 2
    And only after that commit cycle 2 emits exactly one READY result for the same RepositoryId, parent GroupId, RepositoryName, RepositoryKind, and canonical route
    When another complete configured fixed delay has elapsed from the terminal signal of cycle 2
    Then cycle 3 starts no earlier than that terminal signal plus the configured delay and never overlaps cycle 2
    And the same indexed deterministic LIMIT 1 discovery is empty, so cycle 3 completes with zero candidate, zero completion delegation, zero result, and zero mutation
    When another complete configured fixed delay has elapsed from the terminal signal of cycle 3
    Then cycle 4 starts no earlier than that terminal signal plus the configured delay, is the only cycle in flight, and lazily subscribes to a fresh real cold reconciliation source
    And the same indexed deterministic LIMIT 1 discovery is empty, while the acceptance-only observer keeps cycle 4's real cold source held and in flight before its terminal signal beyond the configured maximum cycle duration without replacing production timing or collaborators
    When cycle 4 reaches the configured production maximum cycle duration while that real cold source remains held
    Then exactly one sanitized operational outcome reports code "DEADLINE_EXCEEDED" and class "timed-out-draining" for cycle 4, with no completion result, READY result, or false successful outcome
    And cancellation notification is evidence only, is not treated as source quiescence, does not end cycle 4's in-flight exclusion, and does not start the fixed-delay clock
    When bounded acceptance observation continues for longer than one complete configured fixed delay while cycle 4's source remains held and in flight
    Then cycle 5 does not start, no cycle overlaps cycle 4, and no second deadline outcome is emitted
    When the acceptance-only observer releases cycle 4's real cold source
    Then that real cold source actually quiesces independently of its earlier cancellation notification, with zero candidate, completion delegation, result, READY outcome, or durable mutation, and only that quiescence boundary ends cycle 4 for recurrence timing
    When one complete configured fixed delay has elapsed from cycle 4's actual source-quiescence boundary
    Then cycle 5 starts no earlier than that boundary plus the configured delay, is the only cycle in flight, and lazily subscribes to a fresh cold 0..1 reconciliation
    And the same indexed deterministic LIMIT 1 discovery is empty, so cycle 5 completes with zero candidate, zero completion delegation, zero result, zero mutation, and zero deadline outcome
    And bounded sanitized acceptance evidence records exactly these per-cycle observations
      | cycle | start relative to the ready event or preceding safe recurrence boundary | candidates | completion delegations | current authorizations | real JGit verifications | READY results | deadline outcomes | observed outcome and source boundary                  |
      | 1     | immediate after the production ready event                            | 1          | 1                      | 2                      | 1                        | 0             | 0                 | controlled failure; quiescent at terminal signal     |
      | 2     | after a complete fixed delay from cycle 1 terminal signal             | 1          | 1                      | 2                      | 1                        | 1             | 0                 | successful completion; quiescent at terminal signal  |
      | 3     | after a complete fixed delay from cycle 2 terminal signal             | 0          | 0                      | 0                      | 0                        | 0             | 0                 | empty completion; quiescent at terminal signal       |
      | 4     | after a complete fixed delay from cycle 3 terminal signal             | 0          | 0                      | 0                      | 0                        | 0             | 1                 | timed-out-draining; quiescent only after release     |
      | 5     | after a complete fixed delay from cycle 4 actual source quiescence    | 0          | 0                      | 0                      | 0                        | 0             | 0                 | empty completion; quiescent at terminal signal       |
    And after cycle 5 the real authorities and observed recovery effects have exactly these totals
      | retained authority or effect                | exact total and final state                                                                           |
      | Repository aggregate                        | 1; the same RepositoryId in READY with immutable facts unchanged                                     |
      | stable sibling reservation                  | 1; the same parent, name, owner type, and RepositoryId                                                |
      | creator direct Repository grants            | 2; the same REPOSITORY_READ and REPOSITORY_PUSH pair                                                 |
      | contract-version-1 creation WAL             | 1; the same key at COMPLETED and READY revision 2                                                    |
      | UUID-addressed hosted repository            | 1; the same compatible repository with refs, objects, and bytes unchanged                            |
      | committed and emitted READY recovery result | 1                                                                                                     |
      | recurring cycles started                    | 5; exactly cycles 1 through 5                                                                         |
      | sanitized deadline operational outcome      | 1; cycle 4 only, with code DEADLINE_EXCEEDED and class timed-out-draining, never recovery authority |
      | overlapping cycles                          | 0                                                                                                     |
    And scheduled reconciliation performs exactly zero RepositoryId allocation, online creation-begin operation, reservation insert, grant write, WAL insert, Git provisioning or mutation, governance query or write, legacy write, domain event, outbox, durable queue, or compensating effect
    And every cycle observes at most one candidate and at most one result and uses no fixed-rate tick, overlap, recursion, immediate retry, retry-backoff, busy loop, candidate collection, or bounded or unbounded batch Flux
    And deadline expiration neither starts a successor nor becomes retry or retry-backoff; recurrence resumes only after actual source quiescence and the ordinary complete fixed delay
    And the bounded timing resources execute no SQLite, JGit, or filesystem blocking work, and timing, counters, logs, and evidence records are never persisted or consumed as recovery authority
    And operational logs identify only the stable reconciliation capability and cycle outcome class, emit the cycle 4 DEADLINE_EXCEEDED timed-out-draining outcome exactly once, and expose no idempotency key, principal, parent, repository identity, name, route, grant provenance, raw path, JDBC URL, SQL, credential, bearer, key material, exception stack, source internals, or scheduler internals
    When the production application context closes while the recurring lifecycle is waiting after cycle 5
    Then the pending future cycle 6 is cancelled and the outer subscription and bounded timing resources are disposed
    And a bounded observation lasting longer than the configured delay sees no cycle 6 or later cycle, and cleanup-induced termination cannot count as successful scheduled evidence
    And context shutdown leaves no scheduler thread, SQLite or JGit handle, lock, or descendant process
    And the `@not-implemented` status cannot advance until current pinned test compilation and the focused REQ-REPO-005/008/009 plus REQ-SQLITE-011/012 baseline pass, the fully bound meaningful scheduled-retry RED remains preserved, a separate fully bound meaningful deadline/draining no-overlap RED is demonstrated before deadline production correction, focused and reactor semantic and coverage evidence is current, Gherkin and ARC42/C4 are synchronized, and independent pre-promotion and final same-revision reviews pass
    And this source refinement, parser and inventory validation, and Cucumber dry-run are requirement evidence only and cannot count as that deadline RED or upgrade status
    And the finite deadline is failure containment only, not retry, retry-backoff, hard termination, or a recovery SLO, and does not prove physical termination of non-cooperative JDBC, JGit, filesystem, or driver work
    And batching or multi-intent processing, physical termination of non-cooperative work, active-close races, detailed timeout, driver, scheduler-saturation, or repeated-timeout matrices, detailed authorization, mismatch, corruption, storage, or repeated-failure negatives, abrupt crash or kill, power loss, corrupt shutdown, host reboot, filesystem failure, packaged application, container or orchestrator, supported deployment, security changes, legacy cutover, and release behavior are not exercised or inferred

  @REQ-REPO-011 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Reconcile at most two pending VANILLA creations serially in each scheduled cycle
    Given production configuration admits "maximum-candidates-per-cycle" only as an integer in the closed interval 1 through 32 before readiness
    And these exact normal-path configuration cases select one immutable mode for the application context
      | supplied configuration                                                                                          | effective maximum | selected reconciliation source                                      | readiness boundary                                      |
      | reconciliation schedule omitted                                                                                | 1                 | the exact unchanged REQ-REPO-010 cold Mono with 0..1 cardinality    | the context may reach readiness                          |
      | maximum omitted from an otherwise explicit schedule with fixed delay PT3S and maximum cycle duration PT30S    | 1                 | the exact unchanged REQ-REPO-010 cold Mono with 0..1 cardinality    | the context may reach readiness                          |
      | maximum supplied as 1                                                                                          | 1                 | the exact unchanged REQ-REPO-010 cold Mono with 0..1 cardinality    | the context may reach readiness                          |
      | maximum supplied as 2                                                                                          | 2                 | one finite serial batch Flux with 0..2 cardinality                  | the context may reach readiness                          |
      | maximum supplied as non-integer "two"                                                                         | none              | none                                                                | binding fails before any ready event or subscription     |
      | maximum supplied as 0                                                                                          | none              | none                                                                | validation fails before any ready event or subscription  |
      | maximum supplied as 33                                                                                         | none              | none                                                                | validation fails before any ready event or subscription  |
      | maximum supplied as overflowing integer 2147483648                                                             | none              | none                                                                | binding fails before any ready event or subscription     |
    And the exercised production context uses the supplied maximum 2, fixed delay PT3S, maximum cycle duration PT30S, bounded context-owned timing resources, a private real file-backed SQLite catalog, and a private real hosted-storage root
    And the real catalog retains exactly these three distinct contract-version-1 online VANILLA creations, inserted in order C, A, B while the existing SQL order by RepositoryId then canonical idempotency key is A, B, C
      | candidate | insertion ordinal | deterministic SQL ordinal | canonical idempotency key                 | allocated RepositoryId                 |
      | C         | 1                 | 3                         | c9999999-9999-4999-8999-999999999999      | 99999999-9999-4999-8999-999999999999   |
      | A         | 2                 | 1                         | a1111111-1111-4111-8111-111111111111      | 11111111-1111-4111-8111-111111111111   |
      | B         | 3                 | 2                         | b5555555-5555-4555-8555-555555555555      | 55555555-5555-4555-8555-555555555555   |
    And those retained creations have these exact distinct immutable facts
      | candidate | request fingerprint                                                            | retained principal ID                  | stable parent GroupId                  | exact RepositoryName | canonical route snapshot                    |
      | A         | sha256:495fc55da8a76b01010fd93be9110a6361a31919b5d3110454939636f2d40b0d | a0a0a0a0-0a0a-4a0a-8a0a-a0a0a0a0a0a0 | 0a111111-1111-4a11-8a11-111111111111   | amber-lantern       | engineering/alpha/amber-lantern             |
      | B         | sha256:9c3d307ed6bfa8e87ef94a4dff1a2118d8496e25275dee7474610b03f5519d34 | b0b0b0b0-0b0b-4b0b-8b0b-b0b0b0b0b0b0 | 0b555555-5555-4b55-8b55-555555555555   | brass-orchard       | engineering/beta/brass-orchard               |
      | C         | sha256:e0cb8ae9cb495585634e38a774aad685e331866a9442f626fb5424b9ba7f39f4 | c0c0c0c0-0c0c-4c0c-8c0c-c0c0c0c0c0c0 | 0c999999-9999-4c99-8c99-999999999999   | cobalt-harbor       | engineering/gamma/cobalt-harbor              |
    And each candidate has exactly this matching current SQLite state with no other creation state
      | durable record                  | exact per-candidate state                                                                                                                                                                                                                 | exact total |
      | Repository aggregate            | its allocated RepositoryId, stable parent GroupId, exact RepositoryName, VANILLA kind, and RECOVERY_REQUIRED state                                                                                                                       | 3           |
      | stable sibling reservation      | its stable parent GroupId and exact RepositoryName reserved for owner type REPOSITORY and its same RepositoryId                                                                                                                         | 3           |
      | creator direct Repository grants | its retained principal has exactly REPOSITORY_READ and REPOSITORY_PUSH for its same RepositoryId                                                                                                                                         | 6           |
      | creation WAL                    | operation CREATE_VANILLA_REPOSITORY; its canonical key, contract version 1, exact fingerprint and immutable request and result facts; INTENT status; RECOVERY_REQUIRED result; revision 1; SQL NULL blocked reason                       | 3           |
    And current Identity and Access state authorizes each retained principal for CREATE_REPOSITORY against that candidate's retained stable parent GroupId
    And hosted storage contains exactly these three already-compatible UUID-addressed real JGit repositories and no other hosted repository
      | candidate | RepositoryId                         | exact derived directory                                                |
      | A         | 11111111-1111-4111-8111-111111111111 | MTExMTExMTEtMTExMS00MTExLTgxMTEtMTExMTExMTExMTEx.git                   |
      | B         | 55555555-5555-4555-8555-555555555555 | NTU1NTU1NTUtNTU1NS00NTU1LTg1NTUtNTU1NTU1NTU1NTU1.git                   |
      | C         | 99999999-9999-4999-8999-999999999999 | OTk5OTk5OTktOTk5OS00OTk5LTg5OTktOTk5OTk5OTk5OTk5.git                   |
    And each derived directory is the URL-safe Base64 without padding of its RepositoryId UUID text plus ".git" and is a non-symbolic-link bare format-version-1 reftable repository with symbolic HEAD "refs/heads/main" and empty tenant refs and objects
    And a one-shot acceptance-only decorator targets only candidate B's first completion attempt, observes and delegates every real intent load, authorization, and UUID-only JGit verification, then fails before invoking real SQLite completion and delegates unchanged thereafter
    And acceptance-only observers record subscriptions, demand, signals, actual source termination, fixed-delay boundaries, and excluded effects while delegating the real cold sources unchanged and never supplying production timing or recovery authority
    When the context publishes exactly one production ApplicationReadyEvent
    Then Bootstrap starts exactly one outer recurring reconciliation subscription and no second lifecycle, timer, tick stream, or production subscription boundary
    And cycle 1 begins immediately through one finite cold batch Flux that emits from zero through two post-commit READY results
    And every candidate lookup is a fresh key-only cold Mono with 0..1 cardinality using the existing reconciliation index, the deterministic SQL order above, and LIMIT 1
    And the batch requests and completes one lookup and one candidate at a time, with no list or result collection, key or result retention, prefetch, fan-out, parallel flatMap, flatMapSequential eager subscription, concurrent Git or SQLite work, or work beyond maximum 2
    And one positive finite deadline and one actual-source-quiescence fence enclose the whole batch rather than each candidate, and no cycle may overlap another
    And cycle 1 observes this exact signal and collaboration order
      | order | exact observation                                                                                                                                                                                                                       |
      | 1     | a fresh lookup Mono is subscribed and emits only candidate A's canonical key                                                                                                                                                               |
      | 2     | A reloads its exact intent, performs its first current stable-parent authorization, passes only A's RepositoryId to real JGit for compatible verification, and performs its second current authorization                                  |
      | 3     | A's real short SQLite completion commits only A's aggregate as READY and A's WAL as COMPLETED with result READY at revision 2                                                                                                             |
      | 4     | only after A's commit, A's completion Mono emits one READY result with onNext                                                                                                                                                                |
      | 5     | A's READY onNext does not terminate the candidate; A's completion Mono then signals onComplete                                                                                                                                              |
      | 6     | only after both A's READY onNext and following onComplete is a fresh lookup Mono generated and subscribed; it emits only candidate B's canonical key                                                                                       |
      | 7     | B reloads its exact intent, performs its first current stable-parent authorization, passes only B's RepositoryId to real JGit for compatible verification, and performs its second current authorization                                  |
      | 8     | the one-shot decorator raises its controlled error after those real collaborations and before B's real SQLite completion is invoked                                                                                                        |
    And cycle 1's finite batch Flux actually terminates with onError after forwarding A's truthful READY result, and the whole-cycle operational outcome is exactly FAILED_SAFELY rather than successful, empty, delayed-error, or READY
    And the batch is non-atomic: A remains durably READY with its WAL COMPLETED and READY at revision 2, while B and C remain unchanged at RECOVERY_REQUIRED with INTENT and RECOVERY_REQUIRED at revision 1
    And cycle 1 emits no READY result for B, never generates or subscribes a lookup for C, performs no rollback or compensation for A, and starts no immediate retry
    When cycle 1's actual batch-source onError has closed the whole-batch quiescence fence and the complete PT3S ordinary fixed delay has elapsed
    Then cycle 2 starts no earlier than that actual terminal boundary plus the full delay, with no intervening or overlapping cycle
    And cycle 2 observes this exact fresh serial order
      | order | exact observation                                                                                                                                                                                                                       |
      | 1     | a fresh SQLite-backed lookup Mono is subscribed and rediscovers candidate B rather than using scheduler memory                                                                                                                             |
      | 2     | B reloads its exact intent, performs both current stable-parent authorizations around UUID-only compatible real JGit verification, and its real SQLite completion commits B as READY and its WAL as COMPLETED and READY at revision 2       |
      | 3     | only after B's commit, B's completion Mono emits one READY result with onNext and then signals onComplete                                                                                                                                  |
      | 4     | only after both B's READY onNext and following onComplete is a fresh lookup Mono generated and subscribed; it emits only candidate C's canonical key                                                                                       |
      | 5     | C reloads its exact intent, performs both current stable-parent authorizations around UUID-only compatible real JGit verification, and its real SQLite completion commits C as READY and its WAL as COMPLETED and READY at revision 2       |
      | 6     | only after C's commit, C's completion Mono emits one READY result with onNext and then signals onComplete                                                                                                                                  |
      | 7     | reaching maximum 2 terminates the finite batch Flux with onComplete and outcome COMPLETED without generating or subscribing a third lookup                                                                                                  |
    When cycle 2's actual batch-source onComplete has closed the whole-batch quiescence fence and another complete PT3S ordinary fixed delay has elapsed
    Then cycle 3 starts no earlier than that actual terminal boundary plus the full delay and subscribes exactly one fresh SQLite-backed lookup Mono
    And that lookup is empty and signals onComplete without onNext, so cycle 3 stops early with zero completion attempt, zero result, zero mutation, no second empty lookup, and outcome EMPTY
    When the production application context closes while the recurring lifecycle is waiting after cycle 3's actual terminal boundary
    Then the pending cycle 4 is cancelled, the sole outer subscription and bounded timing resources are disposed, and a bounded observation beyond PT3S sees no cycle 4 or later cycle
    And bounded acceptance evidence records exactly these cycle observations
      | cycle | lookup subscriptions | completion attempts | READY results | actual batch terminal | sanitized outcome class |
      | 1     | 2                    | A, B                | A             | onError               | FAILED_SAFELY            |
      | 2     | 2                    | B, C                | B, C          | onComplete            | COMPLETED                |
      | 3     | 1                    | none                | none          | onComplete            | EMPTY                    |
    And bounded acceptance evidence records exactly these global totals
      | observed fact                           | exact total |
      | matching ready events                   | 1           |
      | outer recurring subscriptions           | 1           |
      | cycles started                          | 3           |
      | cold lookup Mono subscriptions          | 5           |
      | candidate A completion attempts         | 1           |
      | candidate B completion attempts         | 2           |
      | candidate C completion attempts         | 1           |
      | current stable-parent authorizations    | 8           |
      | real UUID-only JGit verifications       | 4           |
      | committed and emitted READY results     | 3           |
      | maximum candidate completions in flight | 1           |
      | overlapping cycles                      | 0           |
      | deadline outcomes                       | 0           |
    And after cycle 3 the real SQLite and hosted-Git authorities contain exactly these totals and no duplicate identity
      | retained authority                     | exact final state                                                                                                                                                       |
      | Repository aggregates                  | 3; the original A, B, and C RepositoryIds are READY with every immutable fact unchanged                                                                               |
      | stable sibling reservations            | 3; each original parent, exact name, owner type, and RepositoryId is unchanged                                                                                         |
      | creator direct Repository grants       | 6; each original principal retains exactly its REPOSITORY_READ and REPOSITORY_PUSH pair                                                                               |
      | contract-version-1 creation WAL rows   | 3; each original key and frozen request is COMPLETED with result READY at revision 2 and SQL NULL blocked reason                                                       |
      | UUID-addressed hosted repositories     | 3; each original compatible derived repository retains the same directory, repository shape, symbolic HEAD, refs, objects, and bytes                                  |
      | committed and emitted READY results    | 3; exactly one truthful post-commit result for each original candidate                                                                                                |
    And reconciliation performs exactly zero new RepositoryId allocation, online creation-begin operation, aggregate or reservation insert, grant write, WAL insert, Git provisioning or mutation, legacy write, governance query or write, domain event, outbox, durable queue, compensating effect, or fourth-candidate effect
    And the whole-batch deadline and actual-quiescence fence remain failure containment only; no deadline fires here, and timing, ordinals, counters, logs, evidence records, and scheduler memory never become discovery or recovery authority
    And operational output emits only the stable outcome classes FAILED_SAFELY, COMPLETED, and EMPTY and exposes no candidate count, batch maximum, key, ID, principal, parent, name, route, grant provenance, path, JDBC or SQL detail, credential, exception text or stack, source detail, or scheduler internal
    And REQ-REPO-011 is promoted only after the pinned fully bound RED, focused and combined recovery, affected and full reactor, aggregate coverage, and independent pre-promotion evidence pass, while completion remains withheld until inventory and ARC42/C4 are synchronized and a final same-revision review passes
    And this source authoring, parser and inventory validation, and Cucumber dry-run are requirement evidence only, cannot count as the meaningful production RED, and cannot upgrade status
    And batch atomicity or rollback, skip-on-error, dead letter, fairness or starvation prevention, throughput or latency targets, production-load suitability of 32, more than three pending candidates, detailed timeout, cancellation, non-cooperation, saturation, repeated-failure, authorization, mismatch, corruption, or storage matrices are not exercised or inferred
    And abrupt crash or kill, power loss, corrupt shutdown, filesystem or backup recovery, multiple application instances, multi-node scheduling, leader election, leases, distributed locks, packaged application, container or orchestrator, supported deployment, public REST or HAL, browser, live socket, security changes, legacy cutover, ADR-0017 completion, release, or recovery SLO behavior are not exercised or inferred

  @REQ-REPO-012 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Deny scheduled VANILLA recovery after current stable-parent grant revocation and complete only after restoration
    Given one production-wired application context opens a private real file-backed SQLite catalog and a private real hosted-storage root
    And that catalog retains exactly this contract-version-1 pending online VANILLA creation
      | retained fact                  | exact value                                                                      |
      | operation                      | CREATE_VANILLA_REPOSITORY                                                        |
      | canonical idempotency key      | c4d2a1b0-7e65-4f43-9a21-8b6c5d4e3f20                                           |
      | contract version               | 1                                                                                |
      | request fingerprint            | the established exact contract-version-1 fingerprint for these retained facts   |
      | retained principal ID          | 2a4c6e80-1357-4bdf-9ace-02468bdf1357                                           |
      | stable parent GroupId          | d1e2f3a4-b5c6-47d8-89e0-f1a2b3c4d5e6                                           |
      | allocated RepositoryId         | 6f5e4d3c-2b1a-4987-86d5-c4b3a291807f                                           |
      | exact RepositoryName           | quiet-harbor                                                                     |
      | RepositoryKind                 | VANILLA                                                                          |
      | canonical route snapshot       | engineering/recovery/quiet-harbor                                                |
      | Repository aggregate state     | RECOVERY_REQUIRED                                                                |
      | creation WAL status and result | INTENT and RECOVERY_REQUIRED at revision 1                                       |
      | blocked reason                 | SQL NULL                                                                         |
    And the same catalog contains exactly this matching current state and no other creation state
      | durable record                      | exact current facts                                                                                                                                                                                                                   | exact total |
      | Repository aggregate                 | the retained RepositoryId, stable parent GroupId, exact RepositoryName, VANILLA kind, and RECOVERY_REQUIRED state                                                                                                                     | 1           |
      | stable sibling reservation           | the same stable parent GroupId and exact name reserved for owner type REPOSITORY and the same RepositoryId                                                                                                                            | 1           |
      | creator direct Repository grants     | retained principal ID "2a4c6e80-1357-4bdf-9ace-02468bdf1357" has exactly REPOSITORY_READ and REPOSITORY_PUSH for the same RepositoryId                                                                                               | 2           |
      | contract-version-1 creation WAL      | the same key, fingerprint, immutable request and result facts, INTENT status, RECOVERY_REQUIRED result, revision 1, and SQL NULL blocked reason                                                                                       | 1           |
      | current stable-parent creation grant | principal ID "2a4c6e80-1357-4bdf-9ace-02468bdf1357"; group_id "d1e2f3a4-b5c6-47d8-89e0-f1a2b3c4d5e6"; permission REPOSITORY_CREATE                                                                                                  | 1           |
    And UUID-addressed hosted storage contains exactly one real compatible JGit repository for RepositoryId "6f5e4d3c-2b1a-4987-86d5-c4b3a291807f" at derived directory "NmY1ZTRkM2MtMmIxYS00OTg3LTg2ZDUtYzRiM2EyOTE4MDdm.git" under that private root
    And that derived directory is the URL-safe Base64 without padding of the RepositoryId UUID text plus ".git" and is a non-symbolic-link bare format-version-1 reftable repository with symbolic HEAD "refs/heads/main" and empty tenant refs and objects
    And production reconciliation uses the exact unchanged REQ-REPO-010 default/configured-1 single-candidate mode, one positive finite maximum cycle duration, the ordinary fixed delay PT3S, and bounded context-owned timing resources
    And acceptance-only observers delegate the real SQLite, current-authorization, JGit, completion, cold-source, timing, and lifecycle collaborators unchanged while recording bounded calls, signals, quiescence, logical snapshots, catalog main-file bytes, and complete hosted-tree relative paths, types, lengths, and SHA-256 values
    When acceptance orchestration commits deletion of only this current Group permission grant before the production ready event
      | principal_id                         | group_id                             | permission        |
      | 2a4c6e80-1357-4bdf-9ace-02468bdf1357 | d1e2f3a4-b5c6-47d8-89e0-f1a2b3c4d5e6 | REPOSITORY_CREATE |
    Then the retained principal, stable Group and parent chain, Repository aggregate, reservation, direct Repository grants, creation WAL, hosted repository, credentials, and every unrelated current grant remain unchanged
    And current stable-Group authorization has no positive REPOSITORY_CREATE grant for that retained principal and stable parent group_id
    And LOCAL-administrator identity, the canonical route, permission_scope, prior capability, direct Repository grants, and legacy tables provide no fallback creation authority
    And after the revocation commit and before lifecycle start, acceptance captures the exact post-revocation logical, SQLite main-file, and complete hosted-tree preservation baseline
    When that context publishes exactly one production ApplicationReadyEvent
    Then Bootstrap starts exactly one outer recurring reconciliation subscription and no second lifecycle, subscription boundary, timer, or retained candidate
    And cycle 1 begins immediately through a fresh subscription to the existing cold single-candidate reconciliation Mono with 0..1 candidate and 0..1 result cardinality
    And the production indexed deterministic LIMIT 1 SQLite discovery freshly emits only canonical idempotency key "c4d2a1b0-7e65-4f43-9a21-8b6c5d4e3f20"
    And the online completion path reloads the exact revision-1 INTENT once and performs its first fresh current query using only retained principal ID "2a4c6e80-1357-4bdf-9ace-02468bdf1357", stable parent group_id "d1e2f3a4-b5c6-47d8-89e0-f1a2b3c4d5e6", and permission REPOSITORY_CREATE
    And that query emits no positive grant, so the existing typed authorization denial occurs before any second authorization, JGit provisioning or readiness verification, or SQLite completion transaction
    And cycle 1 records exactly one lookup subscription, candidate, completion delegation, intent load, and current stable-parent authorization query, with zero second authorization, JGit invocation, completion invocation, result, or READY outcome
    And cycle 1's real cold source actually terminates with onError, closes its quiescence fence, and causes the lifecycle to report exactly one operational outcome with class FAILED_SAFELY
    And that FAILED_SAFELY output identifies only the stable reconciliation capability and outcome class and exposes no key, ID, principal, parent, name, route, permission or grant provenance, path, JDBC or SQL detail, Git detail, credential, exception text, stack trace, source detail, or scheduler internal
    And at post-denial quiescence before grant restoration, the post-revocation and post-denial logical snapshots are identical for every retained authority
      | retained authority                     | exact preserved state                                                                                                                                        |
      | Repository aggregate                   | 1; the same RepositoryId in RECOVERY_REQUIRED with every identity and immutable fact unchanged                                                              |
      | stable sibling reservation             | 1; the same parent GroupId, exact name, owner type, and RepositoryId                                                                                           |
      | creator direct Repository grants       | 2; the same REPOSITORY_READ and REPOSITORY_PUSH pair                                                                                                          |
      | contract-version-1 creation WAL        | 1; the same key and frozen facts at INTENT, RECOVERY_REQUIRED, revision 1, and SQL NULL blocked reason                                                        |
      | current stable-parent creation grant   | 0; only the deliberately revoked tuple remains absent                                                                                                         |
      | Group hierarchy and unrelated SQLite state | every row and value remains unchanged                                                                                                                     |
    And the catalog main-file bytes and the complete hosted-repository relative-path, type, length, and SHA-256 tree are byte-identical to that post-revocation preservation baseline
    And denial creates no block marker, denial record, retry counter, replacement key or RepositoryId, aggregate or reservation change, grant change, WAL change, Git ref or object change, filesystem artifact, audit record, event, outbox, queue item, legacy row, governance row, or compensating effect
    And only cycle 1's actual terminal and quiescence boundary starts the complete ordinary PT3S delay, with no immediate retry, retry-backoff, special denial delay, overlap, or scheduler-held recovery authority
    When acceptance orchestration independently restores only the same committed current Group permission grant after cycle 1 quiesces and while that ordinary delay is pending
    Then the restoration commit changes no retained creation fact, supplies no candidate, key, result, or production recovery authority, and neither resets nor shortens the pending delay
    When the complete PT3S ordinary delay has elapsed from cycle 1's actual terminal and quiescence boundary
    Then cycle 2 starts no earlier than that boundary plus the full delay and freshly subscribes to the same cold 0..1 reconciliation source
    And a fresh indexed deterministic LIMIT 1 SQLite lookup rediscovers the same canonical key rather than using retained candidate or scheduler memory
    And the completion path reloads the same revision-1 INTENT and performs two fresh positive current REPOSITORY_CREATE queries for the same retained principal and stable parent group_id, first before JGit and again immediately before SQLite completion
    And only original RepositoryId "6f5e4d3c-2b1a-4987-86d5-c4b3a291807f" crosses the Namespace-owned Git anti-corruption boundary
    And the real JGit adapter verifies that same compatible UUID-addressed repository without provisioning, ref mutation, object mutation, content mutation, or a second hosted directory
    And after the second positive authorization one real short SQLite transaction atomically commits only these changes
      | durable record       | exact committed change                                                                                                                                                       |
      | Repository aggregate | the same aggregate changes from RECOVERY_REQUIRED to READY while every identity and immutable fact remains unchanged                                                         |
      | creation WAL         | the same row changes from INTENT to COMPLETED, its result changes from RECOVERY_REQUIRED to READY, and its revision changes from 1 to 2 while every frozen fact remains unchanged |
    And no completion result is emitted before that commit, and only after commit exactly one READY result is emitted for the original RepositoryId, parent GroupId, RepositoryName, RepositoryKind, and canonical route
    When another complete PT3S ordinary delay has elapsed from cycle 2's actual terminal and quiescence boundary
    Then cycle 3 freshly subscribes, its indexed LIMIT 1 lookup is empty, and it completes with zero candidate, delegation, result, READY outcome, or mutation and one bounded EMPTY outcome
    When the production application context closes during the following ordinary delay
    Then the pending cycle 4 is prevented, the sole outer subscription and timer resources are disposed, and bounded observation beyond PT3S sees no cycle 4 or later cycle
    And bounded acceptance evidence records exactly these per-cycle and global totals
      | observed fact                            | cycle 1       | cycle 2   | cycle 3 | total |
      | fresh lookup subscriptions               | 1             | 1         | 1       | 3     |
      | completion delegations and intent loads  | 1             | 1         | 0       | 2     |
      | current stable-parent authorization queries | 1          | 2         | 0       | 3     |
      | real JGit verifications                  | 0             | 1         | 0       | 1     |
      | real SQLite completion transactions      | 0             | 1         | 0       | 1     |
      | committed and emitted READY results      | 0             | 1         | 0       | 1     |
      | sanitized scheduled outcomes             | FAILED_SAFELY | COMPLETED | EMPTY   | 3     |
      | outer recurring subscriptions            | 1             | 0         | 0       | 1     |
      | maximum reconciliations in flight        | 1             | 1         | 1       | 1     |
    And after cycle 3 the same aggregate is READY, the same WAL is COMPLETED with READY at revision 2, the same current stable-parent grant is restored, and every identity, immutable fact, reservation, direct Repository grant, unrelated current grant, and hosted-tree byte remains exact
    And scheduled reconciliation performs zero RepositoryId allocation, online creation-begin operation, aggregate or reservation insert, direct Repository or current Group grant write, creation-WAL insert, Git provisioning or mutation, legacy or governance effect, domain event, audit write, outbox, durable queue, compensation, or duplicate completion
    And every cycle remains one cold Mono with 0..1 candidate and 0..1 result, maximum in-flight reconciliation one, and no fixed-rate tick, overlap, collection, internal subscribe, block, blockLast, Future.get, or unbounded materialization
    And Bootstrap remains the sole subscription boundary, timing resources perform no SQLite, JGit, filesystem, or current-grant blocking work, and all such blocking work remains behind the existing bounded schedulers
    And COMPLETED and EMPTY output is as bounded and non-disclosing as FAILED_SAFELY, while timing, counters, observations, logs, and evidence records never become product discovery, authorization, or recovery authority
    And the `@not-implemented` status may advance only through these ordered preconditions
      | order | mandatory precondition                                                                                                                                                                                                                                                                                                                                             |
      | 1     | current pinned reactor test-compile plus focused REQ-REPO-005, REQ-REPO-008, REQ-REPO-009, REQ-REPO-010, REQ-REPO-011, REQ-SQLITE-013, and relevant creation-authorization semantic baselines pass before production edits                                                                                   |
      | 2     | before production edits, fully bound production Spring, real file-backed SQLite, and real JGit execution preserves a meaningful RED in which LOCAL-administrator fallback reaches JGit, completion, or READY after the stable-parent grant removal; undefined glue, a test-only authorization replacement, or an oracle-only assertion is invalid |
      | 3     | after the smallest coherent GREEN correction, focused REQ-REPO-012, all named recovery and stable-grant regressions, test compilation, affected and full reactor verification, and aggregate Cucumber plus javaspec coverage pass                                                                                       |
      | 4     | inventory and ARC42/C4 are synchronized and an independent pre-promotion review passes on the same evidence boundary                                                                                                                                                                                              |
      | 5     | only REQ-REPO-012 is promoted, with no broader ADR-0017, security, deployment, or release claim                                                                                                                                                                                                                    |
      | 6     | LATE documentation is reconciled and a fresh independent final review passes on the exact same promoted revision                                                                                                                                                                                                  |
    And this source authoring, official parser and inventory validation, and bounded Cucumber dry-run are requirement evidence only, remain intentionally undefined or skipped without glue, cannot count as the meaningful production RED, and cannot upgrade status
    And denial at the second authorization, revocation during JGit verification, inherited-grant variants, changed principal or parent, inactive principal, repeated denial, retained-intent, aggregate, reservation, or direct-grant mismatch, blocked or corrupt rows, and incompatible or failed SQLite or Git storage are not exercised or inferred
    And batch mode, timeout, cancellation, fatal or scheduler-saturation behavior, abrupt crash or process behavior, filesystem or backup recovery, packaged application, public REST or HAL, browser, live socket, supported deployment, broader security behavior, recovery SLO, ADR-0017 completion, and release behavior are not exercised or inferred

  @REQ-REPO-013 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Deny scheduled VANILLA recovery when current creation authority is revoked after real JGit verification
    Given one production-wired application context opens a private real file-backed SQLite catalog and a private real hosted-storage root
    And that catalog retains exactly this contract-version-1 pending online VANILLA creation
      | retained fact                  | exact value                                                                    |
      | operation                      | CREATE_VANILLA_REPOSITORY                                                      |
      | canonical idempotency key      | e13a7c90-4b62-4d85-9f31-a0c2e4b6d8f0                                         |
      | contract version               | 1                                                                              |
      | request fingerprint            | the established exact contract-version-1 fingerprint for these retained facts |
      | retained principal ID          | 3b5d7f91-2468-4ace-8bdf-13579bdf2468                                         |
      | stable parent GroupId          | e2f3a4b5-c6d7-48e9-80f1-a2b3c4d5e6f7                                         |
      | allocated RepositoryId         | 7a6b5c4d-3e2f-4981-87d6-c5b4a3928170                                         |
      | exact RepositoryName           | still-water                                                                    |
      | RepositoryKind                 | VANILLA                                                                        |
      | canonical route snapshot       | engineering/recovery/still-water                                               |
      | Repository aggregate state     | RECOVERY_REQUIRED                                                              |
      | creation WAL status and result | INTENT and RECOVERY_REQUIRED at revision 1                                     |
      | blocked reason                 | SQL NULL                                                                       |
    And the same catalog contains exactly this matching current state and no other creation state
      | durable record                      | exact current facts                                                                                                                                                                                                                 | exact total |
      | Repository aggregate                 | the retained RepositoryId, stable parent GroupId, exact RepositoryName, VANILLA kind, and RECOVERY_REQUIRED state                                                                                                                   | 1           |
      | stable sibling reservation           | the same stable parent GroupId and exact name reserved for owner type REPOSITORY and the same RepositoryId                                                                                                                          | 1           |
      | creator direct Repository grants     | retained principal ID "3b5d7f91-2468-4ace-8bdf-13579bdf2468" has exactly REPOSITORY_READ and REPOSITORY_PUSH for the same RepositoryId                                                                                           | 2           |
      | contract-version-1 creation WAL      | the same key, fingerprint, immutable request and result facts, INTENT status, RECOVERY_REQUIRED result, revision 1, and SQL NULL blocked reason                                                                                     | 1           |
      | current stable-parent creation grant | principal_id "3b5d7f91-2468-4ace-8bdf-13579bdf2468"; group_id "e2f3a4b5-c6d7-48e9-80f1-a2b3c4d5e6f7"; permission REPOSITORY_CREATE                                                                                             | 1           |
    And UUID-addressed hosted storage contains exactly one real compatible JGit repository for RepositoryId "7a6b5c4d-3e2f-4981-87d6-c5b4a3928170" at derived directory "N2E2YjVjNGQtM2UyZi00OTgxLTg3ZDYtYzViNGEzOTI4MTcw.git" under that private root
    And that derived directory is the URL-safe Base64 without padding of the RepositoryId UUID text plus ".git" and is a non-symbolic-link bare format-version-1 reftable repository with symbolic HEAD "refs/heads/main" and empty tenant refs and objects
    And production reconciliation uses the exact unchanged REQ-REPO-010 default/configured-one single-candidate mode, one positive finite maximum cycle duration, the ordinary fixed delay PT3S, and bounded context-owned timing resources
    And a one-shot acceptance interleaving decorator wraps only the hosted-readiness collaboration, delegates the real JGit publisher, withholds its exact emitted verification until the delegate completes and the admitted grant deletion commits, and delegates unchanged thereafter
    And acceptance-only observation delegates every other real SQLite, current-authorization, completion, cold-source, timing, and lifecycle collaborator unchanged and records only bounded calls, signals, actual quiescence, logical snapshots, SQLite main-file bytes, and complete hosted-tree relative paths, types, lengths, and SHA-256 values
    And after every setup commit and before lifecycle start acceptance captures quiescent snapshot S0 with that exact grant-present logical state, its SQLite main-file bytes, and its complete hosted tree
    When that context publishes exactly one production ApplicationReadyEvent
    Then Bootstrap starts exactly one outer recurring reconciliation subscription and no second lifecycle, subscription boundary, timer, or retained candidate
    And cycle 1 begins immediately through a fresh subscription to the existing cold single-candidate reconciliation Mono with 0..1 candidate and 0..1 result cardinality
    And the production indexed deterministic LIMIT 1 SQLite discovery freshly emits only canonical idempotency key "e13a7c90-4b62-4d85-9f31-a0c2e4b6d8f0"
    And the online completion path reloads that exact revision-1 INTENT once and subscribes its first fresh current point query using only retained principal ID "3b5d7f91-2468-4ace-8bdf-13579bdf2468", stable parent group_id "e2f3a4b5-c6d7-48e9-80f1-a2b3c4d5e6f7", and permission REPOSITORY_CREATE
    And that first query observes the exact current tuple and allows before any hosted-readiness collaboration
    And the underlying real JGit delegate receives only RepositoryId "7a6b5c4d-3e2f-4981-87d6-c5b4a3928170", performs one bounded compatible read-only verification, emits its exact successful verification to the decorator, releases its JGit resources, and signals onComplete without provisioning or changing any Git object, ref, file, or metadata
    And the decorator records the delegate onNext and onComplete separately while withholding that value from its production-visible publisher, so it has not re-emitted the verification and production has not yet subscribed the second current query
    And quiescent snapshot J1 after the underlying delegate completion is logically and SQLite-main-file byte-identical to S0, and its complete hosted tree is identical to S0
    When after J1 and before any decorated re-emission the acceptance interleaving decorator commits exactly one deletion through the real current-grant authority and captures quiescent snapshot S1
      | principal_id                         | group_id                             | permission        |
      | 3b5d7f91-2468-4ace-8bdf-13579bdf2468 | e2f3a4b5-c6d7-48e9-80f1-a2b3c4d5e6f7 | REPOSITORY_CREATE |
    Then S1 differs logically from J1 only by absence of that one tuple, while every aggregate, reservation, direct Repository grant, creation-WAL fact, Group hierarchy value, and unrelated SQLite value remains exact
    And only after the deletion commit and S1 capture the decorator re-emits the delegate's unchanged verification exactly once without constructing or editing it, causing production to subscribe its separately deferred second current point query
    And that distinct fresh second query uses only the same exact tuple, observes its committed absence, and raises the existing typed authorization denial
    And cycle 1 subscribes to zero SQLite completion publisher, performs zero completion transaction, and emits zero completion result or READY result
    And cycle 1's real cold source actually terminates with onError and reaches quiescence before the lifecycle reports exactly one sanitized FAILED_SAFELY outcome
    And that FAILED_SAFELY output identifies only the stable reconciliation capability and outcome class and exposes no key, ID, principal, parent, name, route, permission or grant provenance, path, JDBC or SQL detail, Git detail, credential, exception text, stack trace, source detail, or scheduler internal
    And quiescent post-denial snapshot S2 is logically and SQLite-main-file byte-identical to S1
    And S1 and S2 retain exactly this deliberate-deletion state
      | retained authority                        | exact preserved state                                                                                                                      |
      | Repository aggregate                      | 1; the same RepositoryId in RECOVERY_REQUIRED with every identity and immutable fact unchanged                                            |
      | stable sibling reservation                | 1; the same parent GroupId, exact name, owner type, and RepositoryId                                                                        |
      | creator direct Repository grants          | 2; the same REPOSITORY_READ and REPOSITORY_PUSH pair                                                                                        |
      | contract-version-1 creation WAL           | 1; the same key and frozen facts at INTENT, RECOVERY_REQUIRED, revision 1, and SQL NULL blocked reason                                      |
      | current stable-parent creation grant      | 0; only the deliberately deleted tuple is absent                                                                                            |
      | Group hierarchy and unrelated SQLite state | every row and value remains unchanged                                                                                                      |
    And the complete hosted-tree relative paths, types, lengths, and SHA-256 values are identical at S0, J1, S1, and S2
    And denial creates no replacement key or RepositoryId, block marker, denial record, retry counter, aggregate or reservation change, direct grant or WAL change, Git or filesystem change, audit record, event, outbox, queue item, legacy row, governance row, or compensating effect
    And only cycle 1's actual terminal and quiescence boundary starts the complete ordinary PT3S delay, with no immediate retry, retry-backoff, special denial delay, overlap, or scheduler-held recovery authority
    When after cycle 1 has actually quiesced and before that full delay expires acceptance independently commits exactly one restoration of the same tuple through the real current-grant authority and captures quiescent logical snapshot S3
    Then S3 differs from S2 only by restoration of that tuple and logically equals the admitted S0 recovery plan, without claiming SQLite physical-byte equality after delete and reinsert
    And restoration supplies production no candidate, key, intent, result, timer, or recovery authority, and neither resets nor shortens the pending delay
    When the complete PT3S ordinary delay has elapsed from cycle 1's actual terminal and quiescence boundary
    Then cycle 2 starts no earlier than that boundary plus the full delay and freshly subscribes to the same cold 0..1 reconciliation source
    And a fresh indexed deterministic LIMIT 1 SQLite lookup rediscovers only the original canonical key, and the completion path reloads the same revision-1 INTENT rather than using decorator or scheduler memory
    And cycle 2 performs two distinct fresh current point queries for the same exact tuple, first before JGit and again immediately before SQLite completion, and each query observes the independently restored grant and allows
    And the now-unarmed decorator delegates unchanged while the real JGit adapter performs a second compatible read-only verification using only original RepositoryId "7a6b5c4d-3e2f-4981-87d6-c5b4a3928170", without provisioning or changing any hosted path, ref, object, content, or metadata
    And after the second positive authorization one real short SQLite transaction atomically commits only these changes
      | durable record       | exact committed change                                                                                                                                                       |
      | Repository aggregate | the same aggregate changes from RECOVERY_REQUIRED to READY while every identity and immutable fact remains unchanged                                                         |
      | creation WAL         | the same row changes from INTENT to COMPLETED, its result changes from RECOVERY_REQUIRED to READY, and its revision changes from 1 to 2 while every frozen fact remains unchanged |
    And no completion result is emitted before that commit, and only after commit exactly one READY result names the original RepositoryId while the lifecycle reports one bounded READY outcome without private detail
    And quiescent snapshot S4 differs logically from S3 only by that aggregate-READY and WAL-COMPLETED result-READY revision-2 transition, while the restored grant, every other SQLite value, and the complete hosted tree remain exact
    When another complete PT3S ordinary delay has elapsed from cycle 2's actual terminal and quiescence boundary
    Then cycle 3 freshly subscribes, its indexed LIMIT 1 lookup is empty, and it completes with zero candidate, delegation, intent load, current query, JGit verification, completion, result, READY outcome, or mutation and one bounded EMPTY outcome
    And quiescent snapshot S5 is logically and SQLite-main-file byte-identical to S4, and its complete hosted tree remains identical to S0
    When the production application context closes during the following ordinary delay
    Then the pending cycle 4 is prevented, the sole outer subscription and timer resources are disposed, and bounded observation beyond PT3S sees no cycle 4 or later cycle
    And bounded acceptance evidence records exactly these totals and order
      | observed fact                                 | exact total or sequence                          |
      | fresh indexed lookup subscriptions            | 3                                                |
      | completion delegations and exact intent loads  | 2                                                |
      | fresh current stable-parent point queries      | 4; allow, deny, allow, allow                     |
      | real UUID-only JGit verifications              | 2                                                |
      | acceptance-only current-grant writes           | 1 exact deletion and 1 exact restoration        |
      | real SQLite completion transactions            | 1                                                |
      | committed and emitted READY results            | 1                                                |
      | sanitized scheduled outcomes                   | FAILED_SAFELY, READY, EMPTY                      |
      | outer recurring subscriptions                  | 1                                                |
      | maximum reconciliations in flight              | 1                                                |
    And after cycle 3 the same aggregate is READY, the same WAL is COMPLETED with result READY at revision 2, the same current stable-parent grant is restored, and every identity, immutable fact, reservation, direct Repository grant, unrelated current grant, and hosted-tree byte remains exact
    And apart from the admitted acceptance-only delete and restore and the intended completion transition, reconciliation performs zero RepositoryId allocation, online creation-begin operation, aggregate or reservation insert, direct Repository or current Group grant write, creation-WAL insert, Git provisioning or mutation, legacy or governance effect, domain event, audit write, outbox, durable queue, compensation, or duplicate completion
    And every cycle remains one cold Mono with 0..1 candidate and 0..1 result, maximum in-flight reconciliation one, and no fixed-rate tick, overlap, collection, internal subscribe, block, blockLast, Future.get, or unbounded materialization
    And Bootstrap remains the sole production subscription boundary, timing resources execute no SQLite, current-grant, JGit, or filesystem blocking work, and all such production work remains behind the existing bounded schedulers
    And the acceptance interleaving uses reactive composition and one bounded acceptance-only blocking scheduler rather than an internal subscribe, block, sleep, timing race, fake verification, or replacement authority
    And operational outcome output for READY and EMPTY is as bounded and non-disclosing as FAILED_SAFELY, while timing, counters, snapshots, observations, logs, and evidence records never become product discovery, authorization, or recovery authority
    And the `@not-implemented` status may advance only through these ordered preconditions
      | order | mandatory precondition                                                                                                                                                                                                                                                                                                                                           |
      | 1     | current pinned reactor test-compile plus focused REQ-REPO-005, REQ-REPO-010, REQ-REPO-012, REQ-SQLITE-013, and current creation-authorization semantic suites pass before acceptance edits                                                                                                                            |
      | 2     | the initial fully bound REQ-REPO-013 run uses production Spring, real file-backed SQLite current-grant and catalog authorities, and real JGit; GREEN is recorded as ALREADY_IMPLEMENTED validation-only evidence with no production or POM edit, while any semantic RED is preserved and re-admitted before production edits |
      | 3     | focused REQ-REPO-013, named recovery regressions, test compilation, affected and full reactor verification, and aggregate Cucumber plus javaspec coverage pass, and the diff proves no production or POM change                                                                                                     |
      | 4     | inventory and ARC42/C4 are synchronized and an independent pre-promotion requirements-quality review passes on the same evidence boundary                                                                                                                                                                        |
      | 5     | only REQ-REPO-013 is promoted and the status transition is sealed without a broader ADR-0017, security, deployment, release, or completion claim                                                                                                                                                                  |
      | 6     | LATE documentation is reconciled and a fresh independent final review passes on the exact same promoted revision                                                                                                                                                                                                  |
    And this source authoring, official io.cucumber:gherkin:36.1.0 parser and inventory validation, and bounded Cucumber dry-run with undefined or skipped steps and no REQ-REPO-013 glue are requirement evidence only, cannot count as a semantic RED or GREEN, and cannot upgrade status
    And first-authorization denial or revocation before JGit remains the distinct REQ-REPO-012 purpose; inherited creation, changed principal or parent, inactive principal, fallback authority, repeated grant toggling or denial, and broader policy semantics are not exercised or inferred
    And any intent, aggregate, reservation, direct-grant, WAL, identity, key, or RepositoryId mismatch or corruption, missing or duplicate row, incompatible or mutating hosted storage, JGit or SQLite failure, completion conflict, and deletion or restoration failure are not exercised or inferred
    And batch mode, multiple candidates, timeout, cancellation, fatal or saturation behavior, retry or backoff, repeated failure, active-close race, load, capacity, recovery SLO, abrupt crash or process behavior, filesystem or backup recovery, packaged application, public REST or HAL, browser, SSH, live socket, container, deployment, multi-node ownership, lease, leader election, HA, residual legacy migration, governance behavior, ADR-0017 completion, release, and project completion are not exercised or inferred
    And no production hook, observer, grant mutation, domain change, Java or Maven change, new port, store, table, state, event, audit mechanism, outbox, queue, block marker, retry counter, compensation, event sourcing, or distributed transaction is authorized by this requirement

  @REQ-REPO-007 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Replay the exact completed online VANILLA creation result without another effect
    Given a real file-backed SQLite catalog retains stable parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d" at canonical route "engineering/platform"
    And REQ-REPO-005 has committed exactly one contract-version-1 online VANILLA creation WAL row at COMPLETED and READY revision 2 with these retained request and result facts
      | WAL fact                   | exact retained value                                                       |
      | operation                  | CREATE_VANILLA_REPOSITORY                                                   |
      | canonical idempotency key  | 2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4                                      |
      | contract version           | 1                                                                           |
      | request fingerprint        | sha256:487d0154df656cf2fc440e9c51e57cb116f2db3482b57a56d9ed6c621557ed63     |
      | principal ID               | 86bbc59a-fdb8-47f7-9254-ece0389a637d                                        |
      | stable parent GroupId      | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d                                      |
      | exact RepositoryName       | road-runner                                                                 |
      | RepositoryKind             | VANILLA                                                                     |
      | result RepositoryId        | c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9                                      |
      | result canonical route     | engineering/platform/road-runner                                            |
      | WAL status                 | COMPLETED                                                                   |
      | result RepositoryState     | READY                                                                       |
      | monotonic revision         | 2                                                                           |
    And the same catalog contains exactly this matching completed creation state
      | durable record                     | exact current facts                                                                                                                                                                                               |
      | READY Repository aggregate          | RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9"; parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d"; RepositoryName "road-runner"; RepositoryKind "VANILLA"; RepositoryState "READY" |
      | immutable stable sibling reservation | parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d"; exact name "road-runner"; owner type "REPOSITORY"; the same RepositoryId                                                                      |
    And current Identity and Access state authorizes principal "86bbc59a-fdb8-47f7-9254-ece0389a637d" for "CREATE_REPOSITORY" against that stable parent GroupId
    And after REQ-REPO-005 completed, current direct Repository grants for principal "86bbc59a-fdb8-47f7-9254-ece0389a637d" and RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9" independently changed from the completion-time pair "REPOSITORY_READ" and "REPOSITORY_PUSH" to exactly one retained "REPOSITORY_READ" grant, with "REPOSITORY_PUSH" revoked
    And the real UUID-addressed hosted repository verified by REQ-REPO-005 remains at derived directory "YzBhODAxMmUtN2Y0Yi00ZDNhLTllNjItMWI1YzhmMDdhNGQ5.git" under the configured hosted-storage root
    And the original production creation-process and application objects and their request-fingerprint and SQLite adapter instances are discarded
    And fresh production creation-process, request-fingerprint, and SQLite adapter instances are reconstructed against the same SQLite database file
    When online VANILLA creation is invoked again with exactly these unchanged canonical command facts
      | canonical UUID idempotency key       | exact principal ID                   | stable parent GroupId                 | exact RepositoryName | RepositoryKind |
      | 2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4 | 86bbc59a-fdb8-47f7-9254-ece0389a637d | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | road-runner          | VANILLA        |
    Then the current principal is reauthorized for "CREATE_REPOSITORY" against current stable parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d" before the replay decision
    And the fresh versioned request-fingerprint adapter recomputes the exact contract-version-1 fingerprint "sha256:487d0154df656cf2fc440e9c51e57cb116f2db3482b57a56d9ed6c621557ed63" from those unchanged canonical facts
    And one coherent read-only SQLite snapshot validates all of this completed state together
      | durable evidence                     | exact required match                                                                                                                                                                          |
      | retained WAL request                 | the same idempotency key, operation, contract version, fingerprint, principal ID, stable parent GroupId, exact RepositoryName, and RepositoryKind "VANILLA"                                  |
      | retained WAL completed result        | the same RepositoryId and canonical route; status "COMPLETED"; result RepositoryState "READY"; monotonic revision 2                                                                        |
      | READY Repository aggregate           | the same RepositoryId, stable parent GroupId, exact RepositoryName, RepositoryKind "VANILLA", and RepositoryState "READY"                                                                  |
      | immutable stable sibling reservation | the same stable parent GroupId and exact name reserved for owner type "REPOSITORY" and the same RepositoryId                                                                                 |
    And the replay neither reads nor compares current direct Repository grants in that snapshot as creation-WAL facts or other immutable completed evidence
    And only after every match exactly one result is emitted with these values, identical to the retained completed result except for its replay outcome
      | outcome  | RepositoryId                         | parent GroupId                       | exact RepositoryName | RepositoryKind | RepositoryState | canonical route                   |
      | REPLAYED | c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9 | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | road-runner          | VANILLA        | READY           | engineering/platform/road-runner |
    And after that result the current direct Repository grants remain unchanged: principal "86bbc59a-fdb8-47f7-9254-ece0389a637d" still has exactly one grant for RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9", "REPOSITORY_READ", and no "REPOSITORY_PUSH" grant
    And the replay performs or invokes zero of every repeated effect below
      | repeated effect                                                                                                                |
      | RepositoryId allocation                                                                                                        |
      | SQLite insert, update, or delete                                                                                                |
      | Identity-and-Access grant write                                                                                                 |
      | JGit or hosted-repository provisioning call                                                                                     |
      | hosted-repository readiness call                                                                                                |
      | Repository Governance call or write                                                                                             |
      | legacy catalog_repository, route-keyed namespace_sibling_reservation, or vanilla_repository_provisioning write                  |
      | duplicate aggregate, reservation, WAL, grant, hosted-repository, governance, or legacy effect                                  |
    And all durable logical state retains exactly its pre-invocation values and counts after the result is emitted
    And endpoint cutover, restart validation, and reconciliation remain later requirements and are not exercised or inferred by this replay

  @REQ-REPO-006 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Discover the actual default branch and bounded branch and tag windows from Git authority
    Given the catalogue currently resolves route "engineering/platform/road-runner" to stable RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9"
    And current "REPOSITORY_READ" permission allows principal "alice" for that RepositoryId
    And that RepositoryId addresses one real server-managed reftable repository admitted under configured profile "hosted-ref-limits-v1"
    And that profile has these exact inclusive ceilings
      | governed quantity                   | configured ceiling |
      | total refs                          | 1024               |
      | recursive annotated-tag peel depth | 8                  |
      | each traversed tag-object size      | 16384 bytes        |
      | requested branch window             | 64                 |
      | requested tag window                | 64                 |
    And distinct labels "D", "F", "M", "L", "T", and "P" identify the fixtures' full exact Git object IDs
    And the Git-authoritative reference state is exactly
      | ref form        | exact ref name                | symbolic target    | direct or resolved OID | direct type | recursively peeled OID | final type |
      | symbolic HEAD   | HEAD                          | refs/heads/develop | D                      | commit      | D                      | commit     |
      | branch          | refs/heads/develop            | none               | D                      | commit      | D                      | commit     |
      | branch          | refs/heads/feature/navigation | none               | F                      | commit      | F                      | commit     |
      | branch          | refs/heads/main               | none               | M                      | commit      | M                      | commit     |
      | lightweight tag | refs/tags/v1.0.0              | none               | L                      | commit      | L                      | commit     |
      | annotated tag   | refs/tags/v2.0.0              | none               | T                      | tag         | P                      | commit     |
    When "alice" requests one repository-reference snapshot for route "engineering/platform/road-runner" with these windows
      | requested window | limit |
      | branches         | 2     |
      | tags             | 2     |
    Then current "REPOSITORY_READ" authorization resolves that route to RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9" before Git is accessed
    And only that RepositoryId crosses the UUID-only Git port
    And no route, principal, permission, or catalogue fact enters hosted storage
    And exactly one Mono emits one combined immutable snapshot whose nested default-branch, branch, and tag values are also immutable
    And the default branch is "refs/heads/develop", discovered from symbolic "HEAD" rather than hardcoded "refs/heads/main"
    And the branch window is exactly this full-ref-ascending sequence
      | exact full ref name                | full commit OID | default |
      | refs/heads/develop                 | D               | true    |
      | refs/heads/feature/navigation      | F               | false   |
    And the branch window hasMore value is true even though the default branch is marked within that bounded window
    And the tag window is exactly this ascending sequence
      | exact full ref name | form            | full direct OID | full recursively peeled OID | final type |
      | refs/tags/v1.0.0    | lightweight     | L               | L                           | commit     |
      | refs/tags/v2.0.0    | annotated       | T               | P                           | commit     |
    And the tag window hasMore value is false
    And every returned object ID is its fixture label's full exact OID without abbreviation
    And the snapshot exposes no total branch, tag, or ref counts
    And before materialization and immediately before emission the Git adapter captures and recaptures every response-determining HEAD and ref name, symbolic target, full direct and peeled OID, and reftable update index
    And those captures match exactly
    And only after all Git resources close does the unchanged capture permit exactly one snapshot emission
    And every repository ref, ref target, update index, and Git object remains unchanged by discovery
    And configured limits reject each condition below without emitting a snapshot or either partial window
      | rejected condition                                     | first rejected value or mismatch                                                         |
      | requested branch window exceeds its ceiling            | 65                                                                                       |
      | requested tag window exceeds its ceiling               | 65                                                                                       |
      | total refs exceed the admitted repository ceiling      | 1025                                                                                     |
      | recursive annotated-tag peel depth exceeds its ceiling | 9                                                                                        |
      | a traversed tag object exceeds its byte ceiling        | 16385 bytes                                                                              |
      | response-determining state changes before recapture    | any HEAD or ref name, symbolic target, full direct or peeled OID, or update index differs |
    And exhaustive boundary and competing-mutation matrices and the owner-level tamper hard-allocation guarantee remain later requirements
    And REST, HAL, UI, ref mutation, ahead-behind calculation, branch protection, releases, and signature verification are outside this requirement

  @REQ-REPO-002 @functional-requirement @implemented-and-validated
  Scenario: Browse a tree and README from one authorized commit snapshot
    Given the catalogue resolves "engineering/platform/road-runner" to its stable repository identity
    And current "REPOSITORY_READ" permission allows principal "alice" for that repository identity
    And Git symbolic "HEAD" points to "refs/heads/main" at commit "A"
    And root file "README.md" at commit "A" contains "README at A"
    And root file "README.md" at commit "B" contains "README at B"
    When "alice" browses the root tree of "engineering/platform/road-runner"
    And "refs/heads/main" moves from commit "A" to commit "B" before the README is opened
    And "alice" opens root file "README.md" from that browse
    Then each read is authorized with principal "alice", the stable repository identity, and current "REPOSITORY_READ" before hosted Git is accessed
    And the tree and README results both identify commit "A"
    And the tree contains the exact root entry "README.md"
    And the opened README contains "README at A" rather than "README at B"
    And the tree result is bounded and states whether it is complete or truncated
    And neither browsing read changes a repository ref

  @REQ-REPO-003 @functional-requirement @implemented-and-validated
  Scenario: Browse bounded all-parent commit history without changing refs
    Given the catalogue resolves "engineering/platform/road-runner" to its stable repository identity
    And current "REPOSITORY_READ" permission allows principal "alice" for that repository identity
    And exact ref "refs/heads/main" points to merge commit "M"
    And commit "B" has parent "A"
    And commit "S" has parent "A"
    And merge commit "M" has parents "B" and "S"
    And unrelated commit "U" is not reachable from commit "M"
    When "alice" requests bounded commit history from exact ref "refs/heads/main"
    Then the read is authorized with principal "alice", the stable repository identity, and current "REPOSITORY_READ" before hosted Git is accessed
    And the result is anchored to captured tip commit "M"
    And the result contains commits "M", "B", "S", and "A" exactly once each
    And merged side-history commit "S" is included
    And unrelated commit "U" is excluded
    And the result does not exceed its configured bound and states whether it is complete or truncated
    And all repository refs and their targets are unchanged by the history read

  @REQ-REPO-014 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Contain a scheduled corrupt reservation-owner plan and complete it only after delayed repair
    Given one production-wired application context opens a private real file-backed SQLite catalog and a private real hosted-storage root with foreign-key and schema enforcement enabled
    And that catalog contains stable parent GroupId "f3a4b5c6-d7e8-49f0-81a2-b3c4d5e6f708" at canonical route "engineering/recovery"
    And current Identity and Access state contains exactly this stable-parent creation authority
      | principal_id                         | group_id                             | permission        |
      | 4c6e8a02-3579-4bdf-9ace-2468ace02468 | f3a4b5c6-d7e8-49f0-81a2-b3c4d5e6f708 | REPOSITORY_CREATE |
    When acceptance invokes the production online VANILLA begin operation with exactly these canonical command and allocation facts
      | canonical idempotency key              | retained principal ID                | stable parent GroupId                 | exact RepositoryName | RepositoryKind | allocated RepositoryId               |
      | f14b8d02-5c73-4e96-8a42-b1d3f5e7c9a1 | 4c6e8a02-3579-4bdf-9ace-2468ace02468 | f3a4b5c6-d7e8-49f0-81a2-b3c4d5e6f708 | quiet-harbor         | VANILLA        | 8b7c6d5e-4f30-4982-87e6-d5c4b3a29180 |
    Then that production begin operation commits exactly one contract-version-1 pending creation with canonical route snapshot "engineering/recovery/quiet-harbor" and the established exact request fingerprint for those facts
    And the real catalog contains exactly this matching recovery plan and no other creation state
      | durable record                      | exact current facts                                                                                                                                                                                                                 | exact total |
      | Repository aggregate                 | RepositoryId "8b7c6d5e-4f30-4982-87e6-d5c4b3a29180"; parent GroupId "f3a4b5c6-d7e8-49f0-81a2-b3c4d5e6f708"; RepositoryName "quiet-harbor"; kind VANILLA; state RECOVERY_REQUIRED                    | 1           |
      | stable sibling reservation           | the same parent GroupId and exact name; owner type REPOSITORY; owner ID is the same retained RepositoryId                                                                                                                           | 1           |
      | creator direct Repository grants     | retained principal "4c6e8a02-3579-4bdf-9ace-2468ace02468" has exactly REPOSITORY_READ and REPOSITORY_PUSH for the retained RepositoryId                                                                                           | 2           |
      | contract-version-1 creation WAL      | the same key, fingerprint, immutable request and result facts; status INTENT; result RECOVERY_REQUIRED; revision 1; SQL NULL blocked reason                                                                                        | 1           |
      | current stable-parent creation grant | the exact admitted principal_id, group_id, and REPOSITORY_CREATE tuple                                                                                                                                                              | 1           |
    And the committed begin state contains no replacement identity or key, legacy or governance row, block marker, retry counter, event, audit record, outbox, queue item, or unrelated mutation
    When acceptance prepares exactly one real compatible JGit repository only for retained RepositoryId "8b7c6d5e-4f30-4982-87e6-d5c4b3a29180" at UUID-derived directory "OGI3YzZkNWUtNGYzMC00OTgyLTg3ZTYtZDVjNGIzYTI5MTgw.git" under that private root
    Then that directory is the URL-safe Base64 without padding of the canonical RepositoryId text plus ".git" and is a non-symbolic-link bare format-version-1 reftable repository with symbolic HEAD "refs/heads/main" and empty tenant refs and objects, and the private root contains no other hosted entry
    And acceptance captures quiescent pre-corruption snapshot B0 of every catalog row and value plus complete hosted-tree relative paths, types, lengths, and SHA-256 values
    When acceptance performs one guarded acceptance-only compare-and-set update of only that exact reservation from owner tuple "(REPOSITORY, 8b7c6d5e-4f30-4982-87e6-d5c4b3a29180)" to "(GROUP, 9c8d7e6f-5031-4a93-98f7-e6d5c4b3a291)" while foreign-key and schema enforcement remain enabled
    Then exactly one reservation row changes, the parent GroupId and exact name remain unchanged, SQLite integrity checking succeeds, and foreign-key checking reports no violation
    And no Group exists or is inserted for fresh distinct canonical UUID "9c8d7e6f-5031-4a93-98f7-e6d5c4b3a291", which is schema-valid only as the deliberately corrupt reservation owner ID
    And quiescent corrupt snapshot C0 differs logically from B0 only by that one composite owner tuple, without claiming SQLite file-byte equality across the deliberate commit, while its complete hosted tree is identical to B0
    And the aggregate, creation WAL, direct Repository grants, hierarchy, current stable-parent authorization, hosted repository, and every unrelated fact remain exact, so this one composite tuple is the only admitted mismatch
    And production reconciliation uses the exact unchanged REQ-REPO-010 default/configured-one single-candidate path, one positive finite maximum cycle duration, the ordinary fixed delay PT3S, and bounded context-owned timing resources
    And acceptance-only observers delegate the real SQLite discovery, intent, current-authorization, JGit, completion, cold-source, timing, and lifecycle collaborators unchanged; scheduled-path counters start only after fixture setup, while guarded fixture controls separately record their own writes
    When that context publishes exactly one production ApplicationReadyEvent
    Then Bootstrap installs exactly one outer recurring reconciliation subscription, and cycle 1 starts immediately through a fresh subscription to the existing cold Mono with 0..1 candidate and 0..1 result cardinality
    And cycle 1's fresh indexed deterministic LIMIT 1 SQLite lookup emits only canonical key "f14b8d02-5c73-4e96-8a42-b1d3f5e7c9a1"
    And the online completion path freshly loads the exact retained revision-1 INTENT once rather than using fixture, observer, or scheduler memory
    And its first current point authorization queries only principal "4c6e8a02-3579-4bdf-9ace-2468ace02468", stable parent GroupId "f3a4b5c6-d7e8-49f0-81a2-b3c4d5e6f708", and REPOSITORY_CREATE and returns ALLOW
    And the real JGit adapter receives only retained RepositoryId "8b7c6d5e-4f30-4982-87e6-d5c4b3a29180", performs one bounded compatible read-only verification, closes its resources, and changes no Git object, ref, file, content, size, or metadata
    And immediately before completion a distinct fresh current point authorization queries that same exact tuple and also returns ALLOW
    And cycle 1 subscribes exactly once to the real SQLite completion publisher
    And inside its short writer transaction unchanged production reloads and exactly matches the supplied and retained INTENT and the retained RECOVERY_REQUIRED Repository aggregate
    And the transaction queries the reservation by retained RepositoryId or exact parent and name and observes the sole exact-parent exact-name row with owner tuple "(GROUP, 9c8d7e6f-5031-4a93-98f7-e6d5c4b3a291)" rather than "(REPOSITORY, 8b7c6d5e-4f30-4982-87e6-d5c4b3a29180)"
    And that exact failure terminates with typed OnlineVanillaRepositoryCompletionIntegrityException reason COMPLETION_EVIDENCE_MISMATCH, while acceptance independently proves its reservation provenance and never treats the generic reason as field provenance
    And the first completion transaction rolls back before aggregate or creation-WAL completion, commits no durable change, and emits zero completion or READY result
    And quiescent post-failure snapshot F1 retains exactly this corrupt recovery plan
      | retained authority                    | exact preserved state                                                                                                                   |
      | Repository aggregate                  | 1; the same RepositoryId in RECOVERY_REQUIRED with every identity and immutable fact unchanged                                         |
      | stable sibling reservation            | 1; the same parent GroupId and exact name with corrupt owner tuple GROUP and fresh distinct UUID                                       |
      | creator direct Repository grants      | 2; the same REPOSITORY_READ and REPOSITORY_PUSH pair                                                                                   |
      | contract-version-1 creation WAL       | 1; the same key and frozen facts at INTENT, RECOVERY_REQUIRED, revision 1, and SQL NULL blocked reason                                 |
      | current stable-parent creation grant  | 1; the same exact tuple that allowed both cycle-1 queries                                                                               |
      | Group hierarchy and unrelated catalog | every row and value remains unchanged, including absence of a Group for the corrupt owner UUID                                         |
    And F1 is logically identical to C0, its SQLite main-file bytes equal C0 after quiescence, and its complete hosted-tree relative paths, types, lengths, and SHA-256 values equal B0 and C0
    And cycle 1 creates no replacement identity or key, compensating delete, automatic reservation repair, block marker, retry counter, denial or audit record, event, outbox, queue item, legacy or governance row, Git mutation, or other production effect
    And only after cycle 1's real cold source terminates with onError and reaches actual quiescence does the lifecycle emit exactly one sanitized FAILED_SAFELY outcome
    And all lifecycle operational output and logs, including FAILED_SAFELY and the later READY and EMPTY outcomes, disclose no idempotency key, principal, parent GroupId, RepositoryId, repository name, route, owner tuple, raw path, SQL or JDBC detail, Git detail, credential, exception, reason, stack trace, source detail, or scheduler internal
    And that actual terminal and quiescence boundary starts the complete ordinary positive PT3S fixed delay, with no immediate retry, mismatch-specific delay, overlap, second subscription, retry or backoff, or persisted failure classification
    When after cycle 1 has actually quiesced and before that full ordinary delay expires acceptance independently performs one guarded acceptance-only compare-and-set repair from exact corrupt tuple "(GROUP, 9c8d7e6f-5031-4a93-98f7-e6d5c4b3a291)" to "(REPOSITORY, 8b7c6d5e-4f30-4982-87e6-d5c4b3a29180)"
    Then exactly one reservation row changes while foreign-key and schema enforcement remain enabled, integrity checks pass, and quiescent repaired snapshot R1 differs logically from F1 only by restoration of that exact owner tuple while every hosted-tree byte remains identical
    And production reconciliation performs no reservation write and receives no repair result, key, candidate, timer, shortened delay, or recovery authority from acceptance
    When the complete PT3S ordinary delay has elapsed from cycle 1's actual terminal and quiescence boundary
    Then cycle 2 starts no earlier than that boundary plus the full delay and freshly subscribes to the same cold single-candidate Mono
    And one fresh indexed LIMIT 1 lookup rediscovers only the original key and completion freshly reloads the same retained revision-1 INTENT
    And cycle 2 performs two distinct fresh current point queries for the same exact principal, stable parent GroupId, and REPOSITORY_CREATE tuple, and both return ALLOW
    And the real JGit adapter performs its second compatible read-only verification using only original RepositoryId "8b7c6d5e-4f30-4982-87e6-d5c4b3a29180" and changes no hosted path, ref, object, content, size, or metadata
    And cycle 2 subscribes exactly once to the same real SQLite completion publisher, whose short transaction reloads the same exact intent and aggregate and now matches the restored exact reservation
    And that transaction atomically commits only these same-identity transitions
      | durable record       | exact committed change                                                                                                                                                       |
      | Repository aggregate | the same aggregate changes from RECOVERY_REQUIRED to READY while its RepositoryId and every identity and immutable fact remain unchanged                                     |
      | creation WAL         | the same row changes from INTENT to COMPLETED, its result changes from RECOVERY_REQUIRED to READY, and its revision changes from 1 to 2 while every frozen fact remains unchanged |
    And no completion result is emitted before commit, and only after commit exactly one READY result names original RepositoryId "8b7c6d5e-4f30-4982-87e6-d5c4b3a29180" while the lifecycle emits one sanitized READY outcome
    And quiescent snapshot C2 differs logically from R1 only by that aggregate-READY and WAL-COMPLETED result-READY revision-2 transition, while the exact repaired reservation, grants, unrelated catalog values, and complete hosted tree remain unchanged
    When another complete PT3S ordinary delay has elapsed from cycle 2's actual terminal and quiescence boundary
    Then cycle 3 freshly subscribes, performs one indexed LIMIT 1 lookup, observes empty, and emits one sanitized EMPTY outcome with zero candidate, intent load, authorization, JGit verification, completion subscription, result, or mutation
    And quiescent snapshot E3 is logically and SQLite-main-file byte-identical to C2 and its complete hosted tree remains identical to B0
    When the production application context closes during the following ordinary delay
    Then pending cycle 4 is prevented, the sole outer subscription and timer resources are disposed, and bounded observation beyond PT3S sees no cycle 4 or later cycle
    And bounded acceptance evidence records exactly these totals and order, with scheduled production counters starting after fixture setup
      | observed fact                              | exact total or sequence                  |
      | fresh indexed lookup subscriptions         | 3                                        |
      | exact intent loads                         | 2                                        |
      | fresh current authorization queries        | 4; ALLOW, ALLOW, ALLOW, ALLOW            |
      | real compatible UUID-only JGit verifications | 2                                      |
      | real SQLite completion subscriptions       | 2; one rollback, then one atomic commit  |
      | acceptance-only reservation corruption     | 1                                        |
      | acceptance-only guarded reservation repair | 1                                        |
      | committed and emitted READY results        | 1                                        |
      | sanitized scheduled outcomes               | FAILED_SAFELY, READY, EMPTY              |
      | outer recurring subscriptions              | 1                                        |
      | maximum reconciliations in flight          | 1                                        |
    And after cycle 3 the original aggregate is READY, the original WAL is COMPLETED with READY at revision 2, the exact reservation is repaired to the original RepositoryId, the creator direct grant pair and current stable-parent grant remain exact, and the hosted tree equals B0
    And apart from the admitted acceptance-only corruption and repair and the intended atomic completion, reconciliation performs zero RepositoryId allocation, begin operation, aggregate or reservation insert, grant or creation-WAL insert, Git provisioning or mutation, legacy or governance effect, event, audit write, outbox, queue, compensation, or duplicate completion
    And every cycle preserves Mono 0..1 cardinality and maximum in-flight one without fixed-rate ticks, overlap, collection, internal subscribe, block, blockLast, Future.get, or unbounded materialization
    And Bootstrap remains the sole production subscription boundary, timing resources perform no SQLite, current-authorization, JGit, or filesystem blocking work, and all such production work remains behind the existing bounded schedulers
    And the validation-only `@not-implemented` status may advance only through these ordered preconditions
      | order | mandatory precondition                                                                                                                                                                                                                                                                                                                                                                                                             |
      | 1     | current pinned reactor test-compile plus focused REQ-REPO-005, REQ-REPO-010, REQ-REPO-012, REQ-REPO-013, REQ-SQLITE-011, REQ-SQLITE-013, and current creation-authorization baselines pass before acceptance edits; every historical evidence validator remains byte-pinned to its historical source and status boundary                               |
      | 2     | the initial fully bound REQ-REPO-014 run uses production Spring, real file-backed SQLite with enforcement enabled, real current authorization, and real JGit; GREEN is recorded as ALREADY_IMPLEMENTED_VALIDATION_ONLY evidence with no production or POM edit, while any semantic RED is preserved and re-admitted before production edits                              |
      | 3     | focused REQ-REPO-014, all named recovery regressions, reactor test compilation, affected and full reactor verification, and aggregate Cucumber plus javaspec coverage pass, and the diff proves zero production, POM, schema, or configuration change                                                                                                             |
      | 4     | inventory and ARC42/C4, including planned view ScheduledVanillaReconciliationReservationOwnerMismatch, are synchronized and an independent pre-promotion requirements-quality review passes on the same evidence boundary                                                                                                                                        |
      | 5     | only REQ-REPO-014 is promoted and its status transition is sealed without a broader ADR-0017, security, deployment, release, or completion claim                                                                                                                                                                                                                  |
      | 6     | LATE documentation is reconciled and a fresh independent final review passes on the exact same promoted revision                                                                                                                                                                                                                                                  |
    And this source authoring, official io.cucumber:gherkin:36.1.0 parser and inventory validation, and bounded Cucumber dry-run with undefined or skipped steps and no REQ-REPO-014 glue are requirement evidence only, cannot count as a semantic RED or GREEN, and cannot upgrade status
    And REQ-REPO-005 remains the lower-level exact completion-integrity purpose; this requirement reuses it without duplicating it and documents only scheduled containment, terminal-relative delay, externally repaired corrupt-plan rediscovery, and same-identity completion
    And the single admitted composite owner substitution excludes every second mismatch; any missing or duplicate row; every parent, name, owner-type-only, or owner-ID-only variant; and any key, identity, RepositoryId, intent, aggregate, direct-grant, creation-WAL, storage-address, repository-shape, ref, object, or completion-CAS mismatch or corruption
    And authorization denial or fallback, incompatible, absent, mutating, or failed Git storage, unavailable or failed SQLite storage, corruption-update or repair-CAS zero-row, multi-row, contention, rollback, or failure variants, repeated mismatch, production repair, compensation, new persistent failure state, and replacement recovery authority are not exercised or inferred
    And batch mode, multiple candidates, timeout, cancellation, fatal or saturation behavior, retry or backoff, load or capacity, active-close race, abrupt crash, kill, power loss, corrupt shutdown, backup or restore, process, package, container, deployment, multi-node, HA, public REST, HAL, browser, SSH, residual legacy migration, governance behavior, SLO, broader security, ADR-0017 completion, release, and project completion are not exercised or inferred
    And no production hook, repair routine, domain or authorization change, Java or Maven change, schema or configuration change, new port, store, table, state, event, audit mechanism, outbox, queue, block marker, retry counter, compensation, event sourcing, or distributed transaction is authorized by this requirement
  @REQ-REPO-015 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Contain a scheduled creator PUSH principal mismatch and complete only after delayed repair
    Given one production-wired application context opens a private real file-backed SQLite catalog and a private real hosted-storage root with foreign-key and schema enforcement enabled
    And that catalog contains stable parent GroupId "a4b5c6d7-e8f9-4a01-92b3-c4d5e6f70819" at canonical route "engineering/recovery"
    And current Identity and Access state contains exactly this stable-parent creation authority
      | principal_id                         | group_id                             | permission        |
      | 5d7f9b13-468a-4ce0-abdf-3579bdf13579 | a4b5c6d7-e8f9-4a01-92b3-c4d5e6f70819 | REPOSITORY_CREATE |
    When acceptance invokes the production online VANILLA begin operation with exactly these canonical command and allocation facts
      | canonical idempotency key              | retained principal ID                | stable parent GroupId                 | exact RepositoryName | RepositoryKind | allocated RepositoryId               |
      | b26d9f14-7e85-4ab8-9c64-d3f5a7b9e1c3 | 5d7f9b13-468a-4ce0-abdf-3579bdf13579 | a4b5c6d7-e8f9-4a01-92b3-c4d5e6f70819 | steady-cove          | VANILLA        | 9d8e7f60-5142-4ba4-a908-f7e6d5c4b3a2 |
    Then that production begin operation commits exactly one contract-version-1 pending creation with canonical route snapshot "engineering/recovery/steady-cove" and the established exact request fingerprint for those facts
    And the real catalog contains exactly this matching recovery plan and no other creation state
      | durable record                      | exact current facts                                                                                                                                                                                                                 | exact total |
      | Repository aggregate                 | RepositoryId "9d8e7f60-5142-4ba4-a908-f7e6d5c4b3a2"; parent GroupId "a4b5c6d7-e8f9-4a01-92b3-c4d5e6f70819"; RepositoryName "steady-cove"; kind VANILLA; state RECOVERY_REQUIRED                    | 1           |
      | stable sibling reservation           | the same parent GroupId and exact name; owner type REPOSITORY; owner ID is the same retained RepositoryId                                                                                                                           | 1           |
      | creator direct Repository grants     | retained principal "5d7f9b13-468a-4ce0-abdf-3579bdf13579" has exactly REPOSITORY_READ and REPOSITORY_PUSH for the retained RepositoryId                                                                                           | 2           |
      | contract-version-1 creation WAL      | the same key, fingerprint, immutable request and result facts; status INTENT; result RECOVERY_REQUIRED; revision 1; SQL NULL blocked reason                                                                                        | 1           |
      | current stable-parent creation grant | the exact admitted principal_id, group_id, and REPOSITORY_CREATE tuple                                                                                                                                                              | 1           |
    And the committed begin state contains no replacement identity or key, legacy or governance row, block marker, retry counter, event, audit record, outbox, queue item, or unrelated mutation
    When acceptance prepares exactly one real compatible JGit repository only for retained RepositoryId "9d8e7f60-5142-4ba4-a908-f7e6d5c4b3a2" at UUID-derived directory "OWQ4ZTdmNjAtNTE0Mi00YmE0LWE5MDgtZjdlNmQ1YzRiM2Ey.git" under that private root
    Then that directory is the URL-safe Base64 without padding of the canonical RepositoryId text plus ".git" and is a non-symbolic-link bare format-version-1 reftable repository with symbolic HEAD "refs/heads/main" and empty tenant refs and objects, and the private root contains no other hosted entry
    And acceptance captures quiescent pre-corruption snapshot B0 of every catalog row and value plus complete hosted-tree relative paths, types, lengths, and SHA-256 values
    When acceptance canonically parses retained creator UUID "5d7f9b13-468a-4ce0-abdf-3579bdf13579", fresh replacement UUID "6e8a0c24-579b-4df1-bce0-468ace02468a", and retained RepositoryId "9d8e7f60-5142-4ba4-a908-f7e6d5c4b3a2", proves the replacement differs from the creator, proves no replacement identity row or replacement PUSH destination tuple exists, and performs one guarded acceptance-only update of only principal_id on the exact creator REPOSITORY_PUSH row while enforcement remains enabled
    Then exactly one grant row changes and the retained RepositoryId still has exactly this total-two direct-grant state
      | principal_id                         | permission      |
      | 5d7f9b13-468a-4ce0-abdf-3579bdf13579 | REPOSITORY_READ |
      | 6e8a0c24-579b-4df1-bce0-468ace02468a | REPOSITORY_PUSH |
    And no identity row is inserted or interpreted for replacement UUID "6e8a0c24-579b-4df1-bce0-468ace02468a", both permission values and the retained RepositoryId remain unchanged, SQLite integrity checking succeeds, and foreign-key checking reports no violation
    And quiescent corrupt snapshot C0 differs logically from B0 only by that creator PUSH principal_id substitution, without claiming SQLite file-byte equality across the deliberate commit, while its complete hosted tree is identical to B0
    And this is one admitted field mismatch rather than separate missing-plus-extra grant cases, and the aggregate, creation WAL, reservation, hierarchy, current stable-parent authorization, hosted repository, and every unrelated fact remain exact
    And production reconciliation uses the exact unchanged REQ-REPO-010 default/configured-one single-candidate path, one positive finite maximum cycle duration, the ordinary fixed delay PT3S, and bounded context-owned timing resources
    And acceptance-only observers delegate the real SQLite discovery, intent, current-authorization, JGit, completion, cold-source, timing, and lifecycle collaborators unchanged, publish complete detail before every count or latch release, and separately record the guarded fixture writes
    When that context publishes exactly one production ApplicationReadyEvent
    Then Bootstrap installs exactly one outer recurring reconciliation subscription, and cycle 1 starts immediately through a fresh subscription to the existing cold Mono with 0..1 candidate and 0..1 result cardinality
    And cycle 1's fresh indexed deterministic LIMIT 1 SQLite lookup emits only canonical key "b26d9f14-7e85-4ab8-9c64-d3f5a7b9e1c3"
    And the online completion path freshly loads the exact retained revision-1 INTENT once rather than using fixture, observer, or scheduler memory
    And its first current point authorization queries only principal "5d7f9b13-468a-4ce0-abdf-3579bdf13579", stable parent GroupId "a4b5c6d7-e8f9-4a01-92b3-c4d5e6f70819", and REPOSITORY_CREATE and returns ALLOW
    And the real JGit adapter receives only retained RepositoryId "9d8e7f60-5142-4ba4-a908-f7e6d5c4b3a2", performs one bounded compatible read-only verification, closes its resources, and changes no Git object, ref, file, content, size, or metadata
    And immediately before completion a distinct fresh current point authorization queries that same exact principal, stable parent GroupId, and REPOSITORY_CREATE tuple and also returns ALLOW
    And cycle 1 subscribes exactly once to the real SQLite completion publisher
    And inside its short writer transaction unchanged production reloads and exactly matches the supplied and retained INTENT, the retained RECOVERY_REQUIRED Repository aggregate, and the exact stable reservation
    And the transaction queries all direct grants for the retained RepositoryId and observes exactly creator REPOSITORY_READ plus distinct-principal REPOSITORY_PUSH
      | observed principal_id                | observed permission |
      | 5d7f9b13-468a-4ce0-abdf-3579bdf13579 | REPOSITORY_READ     |
      | 6e8a0c24-579b-4df1-bce0-468ace02468a | REPOSITORY_PUSH     |
    And the existing exact grant-pair completion check raises typed OnlineVanillaRepositoryCompletionIntegrityException reason COMPLETION_EVIDENCE_MISMATCH, while acceptance independently proves the one-field substitution and never treats that generic reason as field provenance
    And the first completion transaction rolls back before aggregate or creation-WAL completion, commits no durable change, and emits zero completion or READY result
    And quiescent post-failure snapshot F1 retains exactly this corrupt recovery plan
      | retained authority                    | exact preserved state                                                                                                                            |
      | Repository aggregate                  | 1; the same RepositoryId in RECOVERY_REQUIRED with every identity and immutable fact unchanged                                                  |
      | stable sibling reservation            | 1; the same exact parent, name, owner type, and retained RepositoryId                                                                            |
      | direct Repository grants              | 2; creator REPOSITORY_READ plus distinct-principal REPOSITORY_PUSH, with the same retained RepositoryId and unchanged permissions               |
      | contract-version-1 creation WAL       | 1; the same key and frozen facts at INTENT, RECOVERY_REQUIRED, revision 1, and SQL NULL blocked reason                                          |
      | current stable-parent creation grant  | 1; the same exact tuple that allowed both cycle-1 queries                                                                                        |
      | Group hierarchy and unrelated catalog | every row and value remains unchanged, including absence of an identity row for the replacement principal                                       |
    And F1 is logically identical to C0, its SQLite main-file bytes equal C0 after quiescence, and its complete hosted-tree relative paths, types, lengths, and SHA-256 values equal B0 and C0
    And cycle 1 creates no replacement identity or key, compensating delete, automatic grant repair, block marker, retry counter, denial or audit record, event, outbox, queue item, legacy or governance row, Git mutation, or other production effect
    And only after cycle 1's real cold source terminates with onError and reaches actual quiescence does the lifecycle emit exactly one sanitized FAILED_SAFELY outcome
    And all lifecycle operational output and logs, including FAILED_SAFELY and the later READY and EMPTY outcomes, disclose no idempotency key, principal, parent GroupId, RepositoryId, repository name, route, grant tuple, raw path, SQL or JDBC detail, Git detail, credential, exception, reason, stack trace, source detail, or scheduler internal
    And that actual terminal and quiescence boundary starts the complete ordinary positive PT3S fixed delay, with no immediate retry, mismatch-specific delay, overlap, second subscription, retry or backoff, or persisted failure classification
    When after cycle 1 has actually quiesced and before that full ordinary delay expires acceptance independently proves the creator PUSH destination tuple is absent and performs one guarded acceptance-only inverse update of only principal_id from exact distinct-principal REPOSITORY_PUSH back to creator REPOSITORY_PUSH
    Then exactly one grant row changes, the retained RepositoryId again has exactly creator REPOSITORY_READ and creator REPOSITORY_PUSH with total two, enforcement remains enabled, integrity checks pass, and quiescent repaired snapshot R1 differs logically from F1 only by restoration of that PUSH principal while every hosted-tree byte remains identical
    And production reconciliation performs zero direct-grant writes and receives no repair result, key, candidate, timer, shortened delay, or recovery authority from acceptance
    When the complete PT3S ordinary delay has elapsed from cycle 1's actual terminal and quiescence boundary
    Then cycle 2 starts no earlier than that boundary plus the full delay and freshly subscribes to the same cold single-candidate Mono
    And one fresh indexed LIMIT 1 lookup rediscovers only the original key and completion freshly reloads the same retained revision-1 INTENT
    And cycle 2 performs two distinct fresh current point queries for the same exact principal, stable parent GroupId, and REPOSITORY_CREATE tuple, and both return ALLOW
    And the real JGit adapter performs its second compatible read-only verification using only original RepositoryId "9d8e7f60-5142-4ba4-a908-f7e6d5c4b3a2" and changes no hosted path, ref, object, content, size, or metadata
    And cycle 2 subscribes exactly once to the same real SQLite completion publisher, whose short transaction reloads the same exact intent, aggregate, and reservation and now matches exactly creator REPOSITORY_READ plus creator REPOSITORY_PUSH
    And that transaction atomically commits only these same-identity transitions
      | durable record       | exact committed change                                                                                                                                                       |
      | Repository aggregate | the same aggregate changes from RECOVERY_REQUIRED to READY while its RepositoryId and every identity and immutable fact remain unchanged                                     |
      | creation WAL         | the same row changes from INTENT to COMPLETED, its result changes from RECOVERY_REQUIRED to READY, and its revision changes from 1 to 2 while every frozen fact remains unchanged |
    And no completion result is emitted before commit, and only after commit exactly one READY result names original RepositoryId "9d8e7f60-5142-4ba4-a908-f7e6d5c4b3a2" while the lifecycle emits one sanitized READY outcome
    And quiescent snapshot C2 differs logically from R1 only by that aggregate-READY and WAL-COMPLETED result-READY revision-2 transition, while the exact repaired grant pair, reservation, unrelated catalog values, and complete hosted tree remain unchanged
    When another complete PT3S ordinary delay has elapsed from cycle 2's actual terminal and quiescence boundary
    Then cycle 3 freshly subscribes, performs one indexed LIMIT 1 lookup, observes empty, and emits one sanitized EMPTY outcome with zero candidate, intent load, authorization, JGit verification, completion subscription, result, or mutation
    And quiescent snapshot E3 is logically and SQLite-main-file byte-identical to C2 and its complete hosted tree remains identical to B0
    When the production application context closes during the following ordinary delay
    Then pending cycle 4 is prevented, the sole outer subscription and timer resources are disposed, and bounded observation beyond PT3S sees no cycle 4 or later cycle
    And bounded acceptance evidence records exactly these totals and order, with scheduled production counters starting after fixture setup and complete observer details published before release
      | observed fact                                | exact total or sequence                  |
      | fresh indexed lookup subscriptions           | 3                                        |
      | exact intent loads                           | 2                                        |
      | fresh current authorization queries          | 4; ALLOW, ALLOW, ALLOW, ALLOW            |
      | real compatible UUID-only JGit verifications | 2                                        |
      | real SQLite completion subscriptions         | 2; one rollback, then one atomic commit  |
      | acceptance-only PUSH principal corruption    | 1                                        |
      | acceptance-only guarded PUSH principal repair | 1                                       |
      | production direct-grant writes               | 0                                        |
      | committed and emitted READY results          | 1                                        |
      | sanitized scheduled outcomes                 | FAILED_SAFELY, READY, EMPTY              |
      | outer recurring subscriptions                | 1                                        |
      | maximum reconciliations in flight            | 1                                        |
    And after cycle 3 the original aggregate is READY, the original WAL is COMPLETED with READY at revision 2, the exact reservation and creator direct grant pair remain restored, current stable-parent authority remains exact, and the hosted tree equals B0
    And apart from the admitted acceptance-only corruption and inverse repair and the intended atomic completion, reconciliation performs zero RepositoryId allocation, begin operation, aggregate, reservation, grant, or creation-WAL insert, Git provisioning or mutation, legacy or governance effect, event, audit write, outbox, queue, compensation, or duplicate completion
    And every cycle preserves Mono 0..1 cardinality and maximum in-flight one without fixed-rate ticks, overlap, collection, internal subscribe, block, blockLast, Future.get, or unbounded materialization
    And Bootstrap remains the sole production subscription boundary, timing resources perform no SQLite, current-authorization, JGit, or filesystem blocking work, and all such production work remains behind the existing bounded schedulers
    And the validation-only `@not-implemented` status may advance only through these ordered preconditions
      | order | mandatory precondition                                                                                                                                                                                                                                                                                                                                                                                                             |
      | 1     | the current pinned BL-REPOSITORY-RECONCILIATION-CREATOR-PUSH-PRINCIPAL-MISMATCH-v1 reactor test-compile plus focused REQ-REPO-005, REQ-REPO-010, REQ-REPO-012, REQ-REPO-013, REQ-REPO-014, REQ-SQLITE-010, REQ-SQLITE-011, and REQ-SQLITE-013 baselines pass before acceptance edits                                                                 |
      | 2     | the initial fully bound REQ-REPO-015 run uses production Spring, real file-backed SQLite with enforcement enabled, real current authorization, and real JGit; GREEN is recorded as ALREADY_IMPLEMENTED_VALIDATION_ONLY evidence with no production or POM edit, while any semantic RED is preserved and re-admitted before production edits                              |
      | 3     | focused REQ-REPO-015, all named recovery regressions, reactor test compilation, affected and full reactor verification, and aggregate Cucumber plus javaspec coverage pass, and the diff proves zero production, POM, schema, or configuration change                                                                                                             |
      | 4     | inventory and ARC42/C4, including planned view ScheduledVanillaReconciliationCreatorPushPrincipalMismatch, are synchronized and an independent pre-promotion requirements-quality review passes on the same evidence boundary                                                                                                                                    |
      | 5     | only REQ-REPO-015 is promoted and its status transition is sealed without a broader ADR-0017, security, deployment, release, or completion claim                                                                                                                                                                                                                  |
      | 6     | LATE documentation is reconciled and a fresh independent final review passes on the exact same promoted revision                                                                                                                                                                                                                                                  |
    And this source authoring, official io.cucumber:gherkin:36.1.0 parser and inventory validation, and bounded Cucumber dry-run with undefined or skipped steps and no REQ-REPO-015 glue are requirement evidence only, cannot count as a semantic RED or GREEN, and cannot upgrade status
    And REQ-REPO-005 remains the lower-level exact completion-integrity purpose; this requirement reuses it without duplicating it and documents only scheduled containment, terminal-relative delay, externally repaired corrupt-plan rediscovery, and same-key same-RepositoryId completion
    And this one PUSH principal_id substitution excludes interpretation as separate missing and extra rows and excludes every other missing, extra, or duplicate grant; creator READ, permission, RepositoryId, both-grant, noncanonical-principal, principal identity or lifecycle, inactive-principal, and downstream push-access variant
    And every key, retained-principal, parent, name, kind, intent, aggregate, reservation, creation-WAL, storage-address, repository-shape, ref, object, completion-CAS, authorization-denial or fallback, incompatible or failed Git, unavailable or corrupt SQLite, and corruption-update or repair zero-row, multi-row, contention, rollback, or failure variant is outside this requirement
    And batch mode, multiple candidates, repeated mismatch, timeout, cancellation, fatal or saturation behavior, retry or backoff, load or capacity, active-close race, abrupt crash, kill, power loss, corrupt shutdown, backup or restore, process, package, container, deployment, multi-node, HA, public REST, HAL, browser, SSH, residual legacy migration, governance behavior, SLO, broader security, ADR-0017 completion, release, and project completion are not exercised or inferred
    And no production grant repair, hook, domain or authorization change, Java or Maven change, schema or configuration change, new port, store, table, state, event, audit mechanism, outbox, queue, block marker, retry counter, compensation, event sourcing, aggregate event store, or distributed transaction is authorized by this requirement

  @REQ-REPO-016 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Contain a scheduled intent WAL canonical-route mismatch and complete only after delayed repair
    Given one production-wired application context opens a private real file-backed SQLite catalog and a private real hosted-storage root with foreign-key and schema enforcement enabled
    And that catalog contains stable parent GroupId "7c8d9e0f-1021-4a32-b4c5-d6e7f8091a2b" at canonical route "engineering/recovery"
    And current Identity and Access state contains exactly this stable-parent creation authority
      | principal_id                         | group_id                             | permission        |
      | 8f9a0b1c-2d3e-4f50-a617-b8c9d0e1f2a3 | 7c8d9e0f-1021-4a32-b4c5-d6e7f8091a2b | REPOSITORY_CREATE |
    When acceptance invokes the production online VANILLA begin operation with exactly these canonical command and allocation facts
      | canonical idempotency key              | retained principal ID                | stable parent GroupId                 | exact RepositoryName | RepositoryKind | allocated RepositoryId               |
      | c3d4e5f6-7081-4a92-b3c4-d5e6f70819a2 | 8f9a0b1c-2d3e-4f50-a617-b8c9d0e1f2a3 | 7c8d9e0f-1021-4a32-b4c5-d6e7f8091a2b | gentle-bay           | VANILLA        | 3a4b5c6d-7e8f-4a90-b1c2-d3e4f5a6b7c8 |
    Then that production begin operation commits exactly one contract-version-1 pending creation with canonical route snapshot "engineering/recovery/gentle-bay" and the established exact request fingerprint for those facts
    And the real catalog contains exactly this matching recovery plan and no other creation state
      | durable record                      | exact current facts                                                                                                                                                                                                                 | exact total |
      | Repository aggregate                 | RepositoryId "3a4b5c6d-7e8f-4a90-b1c2-d3e4f5a6b7c8"; parent GroupId "7c8d9e0f-1021-4a32-b4c5-d6e7f8091a2b"; RepositoryName "gentle-bay"; kind VANILLA; state RECOVERY_REQUIRED                    | 1           |
      | stable sibling reservation           | the same parent GroupId and exact name; owner type REPOSITORY; owner ID is the same retained RepositoryId                                                                                                                           | 1           |
      | creator direct Repository grants     | retained principal "8f9a0b1c-2d3e-4f50-a617-b8c9d0e1f2a3" has exactly REPOSITORY_READ and REPOSITORY_PUSH for the retained RepositoryId                                                                                           | 2           |
      | contract-version-1 creation WAL      | the same key, fingerprint, immutable request and result facts; canonical_route "engineering/recovery/gentle-bay"; status INTENT; result RECOVERY_REQUIRED; revision 1; SQL NULL blocked reason                                         | 1           |
      | current stable-parent creation grant | the exact admitted principal_id, group_id, and REPOSITORY_CREATE tuple                                                                                                                                                              | 1           |
    And the committed begin state contains no replacement identity or key, legacy or governance row, block marker, retry counter, event, audit record, outbox, queue item, or unrelated mutation
    When acceptance prepares exactly one real compatible JGit repository only for retained RepositoryId "3a4b5c6d-7e8f-4a90-b1c2-d3e4f5a6b7c8" at UUID-derived directory "M2E0YjVjNmQtN2U4Zi00YTkwLWIxYzItZDNlNGY1YTZiN2M4.git" under that private root
    Then that directory is the URL-safe Base64 without padding of the canonical RepositoryId text plus ".git" and is a non-symbolic-link bare format-version-1 reftable repository with symbolic HEAD "refs/heads/main" and empty tenant refs and objects, and the private root contains no other hosted entry
    And acceptance captures quiescent pre-corruption snapshot B0 of every catalog row and value plus complete hosted-tree relative paths, types, lengths, and SHA-256 values
    When acceptance canonically parses retained RepositoryId "3a4b5c6d-7e8f-4a90-b1c2-d3e4f5a6b7c8", retained repository name "gentle-bay", and current parent route "engineering/recovery", derives the authoritative route "engineering/recovery/gentle-bay", and performs one guarded acceptance-only update of only canonical_route on the exact stable parent group catalog row from the current authoritative parent route to schema-valid "engineering/legacy" while foreign-key and schema enforcement remain enabled
    Then exactly one parent group catalog row changes, that row's canonical_route is now schema-valid "engineering/legacy", the creation WAL row and the retained INTENT, RECOVERY_REQUIRED result, revision 1, and SQL NULL blocked reason remain unchanged, SQLite integrity checking succeeds, and foreign-key checking reports no violation
    And no repository, reservation, or grant row changes, no other group or catalog row or value changes, and schema-valid "engineering/legacy" is deliberately the admitted parent-route drift rather than a WAL canonical_route, repository-name, storage-address, or route-derivation change
    And quiescent corrupt snapshot C0 differs logically from B0 only by that parent group canonical_route substitution, without claiming SQLite file-byte equality across the deliberate commit, while its complete hosted tree is identical to B0
    And this is one admitted parent-route drift rather than a WAL field, repository-name, storage-address, or route-derivation change, and the aggregate, creation WAL, reservation, direct Repository grants, hierarchy, current stable-parent authorization, hosted repository, and every unrelated fact remain exact
    And production reconciliation uses the exact unchanged REQ-REPO-010 default/configured-one single-candidate path, one positive finite maximum cycle duration, the ordinary fixed delay PT3S, and bounded context-owned timing resources
    And acceptance-only observers delegate the real SQLite discovery, intent, current-authorization, JGit, completion, cold-source, timing, and lifecycle collaborators unchanged, publish complete detail before every count or latch release, and separately record the guarded fixture writes
    When that context publishes exactly one production ApplicationReadyEvent
    Then Bootstrap installs exactly one outer recurring reconciliation subscription, and cycle 1 starts immediately through a fresh subscription to the existing cold Mono with 0..1 candidate and 0..1 result cardinality
    And cycle 1's fresh indexed deterministic LIMIT 1 SQLite lookup emits only canonical key "c3d4e5f6-7081-4a92-b3c4-d5e6f70819a2"
    And the online completion path freshly loads the exact retained revision-1 INTENT once rather than using fixture, observer, or scheduler memory
    And its first current point authorization queries only principal "8f9a0b1c-2d3e-4f50-a617-b8c9d0e1f2a3", stable parent GroupId "7c8d9e0f-1021-4a32-b4c5-d6e7f8091a2b", and REPOSITORY_CREATE and returns ALLOW
    And the real JGit adapter receives only retained RepositoryId "3a4b5c6d-7e8f-4a90-b1c2-d3e4f5a6b7c8", performs one bounded compatible read-only verification, closes its resources, and changes no Git object, ref, file, content, size, or metadata
    And immediately before completion a distinct fresh current point authorization queries that same exact principal, stable parent GroupId, and REPOSITORY_CREATE tuple and also returns ALLOW
    And cycle 1 subscribes exactly once to the real SQLite completion publisher
    And inside its short writer transaction unchanged production, before any DML, reloads and exactly matches the supplied and retained INTENT, the retained RECOVERY_REQUIRED Repository aggregate, and the exact stable reservation
    And the transaction re-derives the canonical route from the current authoritative parent group route "engineering/legacy" plus repository name "gentle-bay" and compares it with the persisted WAL canonical_route "engineering/recovery/gentle-bay" and observes the schema-valid mismatch
    And that exact mismatch terminates with typed OnlineVanillaRepositoryCompletionIntegrityException reason COMPLETION_EVIDENCE_MISMATCH, while acceptance independently proves the one parent-route drift and never treats that generic reason as field provenance
    And the first completion transaction rolls back before aggregate or creation-WAL completion, commits no durable change, and emits zero completion or READY result
    And quiescent post-failure snapshot F1 retains exactly this corrupt recovery plan
      | retained authority                    | exact preserved state                                                                                                                            |
      | Repository aggregate                  | 1; the same RepositoryId in RECOVERY_REQUIRED with every identity and immutable fact unchanged                                                  |
      | stable sibling reservation            | 1; the same exact parent, name, owner type REPOSITORY, and retained RepositoryId                                                              |
      | creator direct Repository grants      | 2; retained principal "8f9a0b1c-2d3e-4f50-a617-b8c9d0e1f2a3" has exactly REPOSITORY_READ and REPOSITORY_PUSH                                |
      | contract-version-1 creation WAL       | 1; the same key and frozen facts at INTENT, RECOVERY_REQUIRED, revision 1, and SQL NULL blocked reason, with canonical_route schema-valid "engineering/recovery/gentle-bay" |
      | current stable-parent creation grant  | 1; the same exact tuple that allowed both cycle-1 queries                                                                                        |
      | Group hierarchy and unrelated catalog | the parent group catalog row retains canonical_route schema-valid "engineering/legacy"; every other row and value remains unchanged |
    And F1 is logically identical to C0, its SQLite main-file bytes equal C0 after quiescence, and its complete hosted-tree relative paths, types, lengths, and SHA-256 values equal B0 and C0
    And cycle 1 creates no replacement identity or key, compensating delete, automatic route repair, block marker, retry counter, denial or audit record, event, outbox, queue item, legacy or governance row, Git mutation, or other production effect
    And only after cycle 1's real cold source terminates with onError and reaches actual quiescence does the lifecycle emit exactly one sanitized FAILED_SAFELY outcome
    And all lifecycle operational output and logs, including FAILED_SAFELY and the later READY and EMPTY outcomes, disclose no idempotency key, principal, parent GroupId, RepositoryId, repository name, route, WAL canonical_route, raw path, SQL or JDBC detail, Git detail, credential, exception, reason, stack trace, source detail, or scheduler internal
    And that actual terminal and quiescence boundary starts the complete ordinary positive PT3S fixed delay, with no immediate retry, mismatch-specific delay, overlap, second subscription, retry or backoff, or persisted failure classification
    When after cycle 1 has actually quiesced and before that full ordinary delay expires acceptance independently proves the authoritative derived route "engineering/recovery/gentle-bay", and performs one guarded acceptance-only update of only canonical_route on the exact stable parent group catalog row from schema-valid "engineering/legacy" back to "engineering/recovery" while foreign-key and schema enforcement remain enabled
    Then exactly one parent group catalog row changes, the parent group canonical_route is restored to "engineering/recovery", enforcement remains enabled, integrity checks pass, and quiescent repaired snapshot R1 differs logically from F1 only by restoration of that parent route while every hosted-tree byte remains identical
    And production reconciliation performs zero parent-route writes and receives no repair result, key, candidate, timer, shortened delay, or recovery authority from acceptance
    When the complete PT3S ordinary delay has elapsed from cycle 1's actual terminal and quiescence boundary
    Then cycle 2 starts no earlier than that boundary plus the full delay and freshly subscribes to the same cold single-candidate Mono
    And one fresh indexed LIMIT 1 lookup rediscovers only the original key and completion freshly reloads the same retained revision-1 INTENT
    And cycle 2 performs two distinct fresh current point queries for the same exact principal, stable parent GroupId, and REPOSITORY_CREATE tuple, and both return ALLOW
    And the real JGit adapter performs its second compatible read-only verification using only original RepositoryId "3a4b5c6d-7e8f-4a90-b1c2-d3e4f5a6b7c8" and changes no hosted path, ref, object, content, size, or metadata
    And cycle 2 subscribes exactly once to the same real SQLite completion publisher, whose short transaction reloads the same exact intent, aggregate, and reservation and now matches the canonical route "engineering/recovery/gentle-bay" derivable from the restored authoritative parent group route "engineering/recovery" plus the repository name "gentle-bay"
    And that transaction atomically commits only these same-identity transitions
      | durable record       | exact committed change                                                                                                                                                       |
      | Repository aggregate | the same aggregate changes from RECOVERY_REQUIRED to READY while its RepositoryId and every identity and immutable fact remain unchanged                                     |
      | creation WAL         | the same row changes from INTENT to COMPLETED, its result changes from RECOVERY_REQUIRED to READY, and its revision changes from 1 to 2 while every frozen fact, including canonical_route "engineering/recovery/gentle-bay", remains unchanged |
    And no completion result is emitted before commit, and only after commit exactly one READY result names original RepositoryId "3a4b5c6d-7e8f-4a90-b1c2-d3e4f5a6b7c8" while the lifecycle emits one sanitized READY outcome
    And quiescent snapshot C2 differs logically from R1 only by that aggregate-READY and WAL-COMPLETED result-READY revision-2 transition, while the exact restored parent route, reservation, grants, unrelated catalog values, and complete hosted tree remain unchanged
    When another complete PT3S ordinary delay has elapsed from cycle 2's actual terminal and quiescence boundary
    Then cycle 3 freshly subscribes, performs one indexed LIMIT 1 lookup, observes empty, and emits one sanitized EMPTY outcome with zero candidate, intent load, authorization, JGit verification, completion subscription, result, or mutation
    And quiescent snapshot E3 is logically and SQLite-main-file byte-identical to C2 and its complete hosted tree remains identical to B0
    When the production application context closes during the following ordinary delay
    Then pending cycle 4 is prevented, the sole outer subscription and timer resources are disposed, and bounded observation beyond PT3S sees no cycle 4 or later cycle
    And bounded acceptance evidence records exactly these totals and order, with scheduled production counters starting after fixture setup and complete observer details published before release
      | observed fact                                | exact total or sequence                  |
      | fresh indexed lookup subscriptions           | 3                                        |
      | exact intent loads                           | 2                                        |
      | fresh current authorization queries          | 4; ALLOW, ALLOW, ALLOW, ALLOW            |
      | real compatible UUID-only JGit verifications | 2                                        |
      | real SQLite completion subscriptions         | 2; one rollback, then one atomic commit  |
      | acceptance-only parent-route drift corruption | 1                                      |
      | acceptance-only guarded parent-route repair | 1                                        |
      | production parent-route repair writes        | 0                                        |
      | committed and emitted READY results          | 1                                        |
      | sanitized scheduled outcomes                 | FAILED_SAFELY, READY, EMPTY              |
      | outer recurring subscriptions                | 1                                        |
      | maximum reconciliations in flight            | 1                                        |
    And after cycle 3 the original aggregate is READY, the original WAL is COMPLETED with READY at revision 2 with canonical_route "engineering/recovery/gentle-bay", the exact reservation and creator direct grant pair remain restored, current stable-parent authority remains exact, the parent group canonical route is restored to "engineering/recovery", and the hosted tree equals B0
    And apart from the admitted acceptance-only corruption and inverse repair and the intended atomic completion, reconciliation performs zero RepositoryId allocation, begin operation, aggregate, reservation, grant, or creation-WAL insert, Git provisioning or mutation, legacy or governance effect, event, audit write, outbox, queue, compensation, or duplicate completion
    And every cycle preserves Mono 0..1 cardinality and maximum in-flight one without fixed-rate ticks, overlap, collection, internal subscribe, block, blockLast, Future.get, or unbounded materialization
    And Bootstrap remains the sole production subscription boundary, timing resources perform no SQLite, current-authorization, JGit, or filesystem blocking work, and all such production work remains behind the existing bounded schedulers
    And the validation-only `@not-implemented` status may advance only through these ordered preconditions
      | order | mandatory precondition |
      | 1     | current pinned reactor test-compile plus focused REQ-REPO-005, REQ-REPO-010, REQ-REPO-012, REQ-REPO-013, REQ-REPO-014, REQ-REPO-015, REQ-SQLITE-010, REQ-SQLITE-011, REQ-SQLITE-013, and current creation-authorization baselines pass before edits |
      | 2     | this scenario is a genuine RED: the completion transaction today never re-derives the canonical route against the current parent group route, so a fully bound REQ-REPO-016 run must fail closed with COMPLETION_EVIDENCE_MISMATCH and preserve INTENT/RECOVERY_REQUIRED, the aggregate, reservation, creator grants, and the WAL before any production change |
      | 3     | the smallest coherent production change adds the re-derivation guard in SqliteOnlineVanillaRepositoryCompletionTransaction before any DML, deriving the canonical route through the domain rule RepositoryRoute.forRepositoryName from the current authoritative parent group route plus the repository name, with the begin transaction delegating the same derivation to that domain rule; focused REQ-REPO-016, all named recovery regressions, reactor test compilation, affected and full reactor verification, and aggregate Cucumber plus javaspec coverage pass |
      | 4     | inventory and ARC42/C4, including planned view ScheduledVanillaReconciliationIntentCanonicalRouteMismatch, are synchronized and an independent pre-promotion requirements-quality review passes on the same evidence boundary |
      | 5     | only REQ-REPO-016 is promoted and its status transition is sealed without a broader ADR-0017, security, deployment, release, or completion claim |
      | 6     | LATE documentation is reconciled and a fresh independent final review passes on the exact same promoted revision |
    And this source authoring, official io.cucumber:gherkin:36.1.0 parser and inventory validation, and bounded Cucumber dry-run with undefined or skipped steps and no REQ-REPO-016 glue are requirement evidence only, cannot count as a semantic RED or GREEN, and cannot upgrade status
    And REQ-REPO-005 remains the lower-level exact completion-integrity purpose; this requirement reuses it without duplicating it and documents only scheduled containment, terminal-relative delay, externally repaired parent-route drift rediscovery, and same-key same-RepositoryId completion
    And this one admitted parent-route drift excludes interpretation as a WAL canonical_route, repository-name, storage-address, or route-derivation change and excludes every second mismatch; any missing or duplicate row; every parent, name, kind, RepositoryId, intent, aggregate, reservation, direct-grant, creation-WAL, storage-address, repository-shape, ref, object, or completion-CAS mismatch or corruption
    And authorization denial or fallback, incompatible, absent, mutating, or failed Git storage, unavailable or failed SQLite storage, corruption-update or repair-CAS zero-row, multi-row, contention, rollback, or failure variants, repeated mismatch, production repair, compensation, new persistent failure state, and replacement recovery authority are not exercised or inferred
    And batch mode, multiple candidates, timeout, cancellation, fatal or saturation behavior, retry or backoff, load or capacity, active-close race, abrupt crash, kill, power loss, corrupt shutdown, backup or restore, process, package, container, deployment, multi-node, HA, public REST, HAL, browser, SSH, residual legacy migration, governance behavior, SLO, broader security, ADR-0017 completion, release, and project completion are not exercised or inferred
    And no production change beyond the approved re-derivation guard in SqliteOnlineVanillaRepositoryCompletionTransaction delegating to the domain rule RepositoryRoute.forRepositoryName and the begin-transaction delegation to that same domain rule — no hook, repair routine, authorization change, other Java or Maven change, schema or configuration change, new port, store, table, state, event, audit mechanism, outbox, queue, block marker, retry counter, compensation, event sourcing, aggregate event store, or distributed transaction — is authorized by this requirement
