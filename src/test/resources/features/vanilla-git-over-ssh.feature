@UC-VANILLA-GIT-OVER-SSH
Feature: Use a provisioned vanilla Git repository over restricted SSH
  A single-node operator can provision an ungoverned repository while the application is stopped,
  and collaborators can exchange commits with standard Git clients after the application starts.
  This MVP accepts exactly one ref update per push and is intended only for small repositories.
  Accepted-key identity remains defined by REQ-SSH-ID-001 through REQ-SSH-ID-004; restricted-shell
  and unsafe-path rejection remain defined by REQ-SSH-SVC-003 and REQ-SSH-SVC-004. These scenarios
  use those capabilities without duplicating their negative behavior matrices.

  @REQ-REPO-004 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Provision one ungoverned vanilla repository idempotently while the service is stopped
    Given the application service is stopped
    And a fresh installation data directory is readable, writable, and searchable only by its operating-system owner
    And OpenSSH public-key file "alice-ed25519.pub" contains one valid key for principal "alice"
    When the operator runs the OS-local provisioning command with:
      | data directory   | the fresh installation data directory       |
      | repository path  | engineering/platform/road-runner            |
      | writer principal | alice                                       |
      | public-key file  | alice-ed25519.pub                            |
    Then the command succeeds and reports one stable repository UUID
    And the catalog maps canonical path "engineering/platform/road-runner" to that exact repository UUID
    And the current direct repository grants contain exactly:
      | principal | repository                   | permission      |
      | alice     | the reported repository UUID | REPOSITORY_READ |
      | alice     | the reported repository UUID | REPOSITORY_PUSH |
    And the exact public key from "alice-ed25519.pub" is active and identifies principal "alice"
    And one empty bare repository exists for that repository UUID with symbolic "HEAD" targeting "refs/heads/main"
    And the installation data remains accessible only to its operating-system owner
    And no governance profile is selected or bound and no governance metadata exists for that repository UUID
    And a different valid OpenSSH public-key file "different-ed25519.pub" is available only for the conflict check
    When the operator attempts these replays against the provisioned data:
      | invocation         | writer principal | public-key file      | expected outcome                         |
      | exact replay       | alice            | alice-ed25519.pub     | same repository UUID and no changes      |
      | conflicting writer | bob              | alice-ed25519.pub     | fail closed without any change           |
      | conflicting key    | alice            | different-ed25519.pub | fail closed without any change           |
    Then the exact replay returns the originally reported repository UUID
    And each conflicting invocation is rejected
    And there remains exactly one catalog mapping, one writer principal, one active key, two direct grants, and one bare repository for that repository UUID
    And the complete catalog, principal, key, grant, governance, repository-ref, and repository-object state is unchanged after every replay

  @REQ-SSH-SVC-007 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Resolve an online READY VANILLA Repository for SSH without a legacy catalog row
    Given REQ-REPO-005 has committed its exact READY result to a real migrated file-backed SQLite catalog
    And that catalog contains exactly one complete authoritative Repository row
      | RepositoryId                         | parent GroupId                       | exact RepositoryName | RepositoryKind | RepositoryState |
      | c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9 | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | road-runner          | VANILLA        | READY           |
    And current parent GroupId "a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d" has exact canonical route "engineering/platform"
    And canonical Repository route "engineering/platform/road-runner" is derived only from that exact parent route and exact RepositoryName "road-runner"
    And vanilla_repository_creation_wal contains exactly this corroborating completion record
      | operation                 | canonical idempotency key                | contract version | request fingerprint                                                              | principal ID                         | allocated RepositoryId                  | stable parent GroupId                 | exact RepositoryName | RepositoryKind | canonical route snapshot             | status    | result RepositoryState | revision | blocked reason |
      | CREATE_VANILLA_REPOSITORY | 2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4 | 1                | sha256:487d0154df656cf2fc440e9c51e57cb116f2db3482b57a56d9ed6c621557ed63 | 86bbc59a-fdb8-47f7-9254-ece0389a637d | c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9 | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | road-runner          | VANILLA        | engineering/platform/road-runner     | COMPLETED | READY                  | 2        | SQL NULL       |
    And accepted-key identity has identified principal ID "86bbc59a-fdb8-47f7-9254-ece0389a637d" for restricted SSH request admission
    And current_repository_permission_grant contains exactly one row matching these direct READ facts
      | principal ID                         | RepositoryId                         | permission      |
      | 86bbc59a-fdb8-47f7-9254-ece0389a637d | c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9 | REPOSITORY_READ |
    And catalog_repository contains neither a row for RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9" nor a row for canonical route "engineering/platform/road-runner"
    When restricted SSH command validation accepts "git-upload-pack 'engineering/platform/road-runner.git'" for that principal
    Then one short query-only SQLite route snapshot resolves the validated canonical route from the current parent route and exact RepositoryName
    And that route snapshot uses the complete authoritative Repository row as current-state evidence and the exact WAL row only as corroboration of completed readiness
    And the same route snapshot discovers and reads the retained catalog_repository and vanilla_repository_provisioning only as bounded overlap evidence for the requested RepositoryId and canonical route
    And it finds zero route or identity claims in those retained tables for this authoritative no-legacy case
    And it selects source "AUTHORITATIVE" and never selects or falls back to source "LEGACY"
    And it returns exactly one canonical RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9"
    And only after that unique resolution a fresh query-only current-permission lookup authorizes principal ID "86bbc59a-fdb8-47f7-9254-ece0389a637d" for direct "REPOSITORY_READ" by that exact RepositoryId
    And that separate permission query reads only current_repository_permission_grant
    And the restricted SSH admission result carries that canonical RepositoryId for upload-pack
    And neither query reads any governance profile, binding, metadata, or state or performs any SQLite write
    And neither authorization nor hosted-storage access uses the route or any filesystem path
    And no hosted-Git storage adapter or real SSH listener is invoked, and the complete durable SQLite state remains unchanged
    And the legacy catalog_repository-backed data provisioned while the service is stopped remains regression-covered by existing REQ-SSH-SVC-005 and REQ-SSH-SVC-006
    And RECOVERY_REQUIRED repositories, creation-WAL mismatch, authoritative-and-legacy overlap, GOVERNED repositories, direct-grant revocation, and full SSH-listener end-to-end behavior remain separate requirement scenarios

  @REQ-SSH-SVC-008 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Clone an online-created READY VANILLA Repository through the real restricted SSH listener
    Given a fresh installation data directory is readable, writable, and searchable only by its operating-system owner
    And the production online creation path specified by REQ-SQLITE-011 followed by the production completion path specified by REQ-REPO-005 has created exactly one Repository with these facts
      | principal ID                         | RepositoryId                         | stable parent GroupId                 | exact RepositoryName | canonical route                   | RepositoryKind | RepositoryState |
      | 86bbc59a-fdb8-47f7-9254-ece0389a637d | c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9 | a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d | road-runner          | engineering/platform/road-runner | VANILLA        | READY           |
    And namespace_repository_catalog contains exactly that complete authoritative Repository row
    And vanilla_repository_creation_wal contains its exact frozen request and result with status "COMPLETED", result RepositoryState "READY", contract version 1, revision 2, and SQL NULL blocked reason
    And current_repository_permission_grant contains exactly these current direct grants for that RepositoryId
      | principal ID                         | permission      |
      | 86bbc59a-fdb8-47f7-9254-ece0389a637d | REPOSITORY_READ |
      | 86bbc59a-fdb8-47f7-9254-ece0389a637d | REPOSITORY_PUSH |
    And UUID-addressed hosted storage already contains only derived directory "YzBhODAxMmUtN2Y0Yi00ZDNhLTllNjItMWI1YzhmMDdhNGQ5.git" under the configured hosted-storage root, exactly URL-safe Base64 without padding of the RepositoryId UUID text plus ".git"
    And that existing directory is a non-symlink bare format-version-1 reftable repository with symbolic "HEAD" targeting "refs/heads/main" and zero tenant refs and objects
    And catalog_repository and vanilla_repository_provisioning contain zero rows, and no governance profile, binding, metadata, or state exists
    And accepted-key identity immutably maps the exact active public key from "alice-ed25519.pub" to principal ID "86bbc59a-fdb8-47f7-9254-ece0389a637d"
    And the installation data contains a persistent SSH host key
    And the restricted SSH listener is configured to bind and advertise the same captured available loopback endpoint
    And one isolated clean client workspace outside the installation data uses a standard external Git CLI with OpenSSH and the private key corresponding to "alice-ed25519.pub"
    And before cloning that isolated client deliberately configures "init.defaultBranch=master" in its Git configuration and reads back exact value "master" as a negative control
    And that client uses fixed transport username "git" and pins the persistent host-key fingerprint for the captured endpoint with strict known-host verification
    And no server data path, object alternate, or other direct access to the installation data or hosted-storage root is supplied to that client
    When the application starts against that installation data
    Then the real restricted SSH listener binds and advertises the captured loopback endpoint
    And the exact advertised clone URI uses scheme "ssh", fixed username "git", that endpoint, and URI path "/~/engineering/platform/road-runner.git"
    When the external client runs "git clone" from that exact advertised URI
    Then the exact clone invocation contains no "--initial-branch" and no branch-selection option or per-invocation configuration that selects "main"
    And the standard Git/OpenSSH client requests Git protocol v2 by negotiating the exact SSH environment pair "GIT_PROTOCOL=version=2"
    And the restricted listener accepts only that supported exact environment pair, propagates only "version=2" to JGit UploadPack, and never accepts or propagates arbitrary environment content
    And the clone crosses the advertised TCP socket and SSH transport and succeeds as an empty clone
    And public-key authentication identifies immutable principal ID "86bbc59a-fdb8-47f7-9254-ece0389a637d" from the accepted active key
    And restricted command parsing accepts only the complete request "git-upload-pack '~/engineering/platform/road-runner.git'" for this clone
    And one query-only authoritative route snapshot derives canonical route "engineering/platform/road-runner" from the current parent route and exact RepositoryName, matches the complete "VANILLA" and "READY" Repository row with its exact "COMPLETED" and "READY" WAL corroboration, and returns RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9"
    And only after that unique resolution a separate fresh query-only current-permission lookup authorizes the principal's direct "REPOSITORY_READ" grant by that exact RepositoryId
    And upload-pack opens only the already-established hosted repository for that RepositoryId without provisioning, repairing, or resolving any storage path supplied by the client
    And through that protocol-v2 session JGit UploadPack advertises remote "HEAD" as unborn with symref target "refs/heads/main"
    And runtime query evidence reports resolution source "AUTHORITATIVE", zero legacy route or identity claims, zero legacy selection or fallback, and zero governance queries
    And the local clone's symbolic "HEAD" branch is "main"
    And no hook, fixture, or post-clone command rewrites the local symbolic "HEAD"
    And that "main" branch is selected despite the isolated client's verified "init.defaultBranch=master" negative control, proving the server's protocol-v2 unborn "HEAD" symref advertisement is authoritative
    And the local clone's "origin" points to the exact advertised clone URI
    And the server repository remains unborn with symbolic "HEAD" targeting "refs/heads/main" and zero tenant refs and objects
    And the complete authoritative catalog, creation WAL, direct grants, accepted-key mapping, persistent host key, and hosted repository state remain unchanged
    And no SQLite write, hosted-storage mutation, receive-pack, shell, or server filesystem path disclosure occurs
    And push, process restart, REST behavior, and branch-listing or tag-listing API behavior remain outside this requirement

  @REQ-SSH-SVC-005 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Standard Git clients exchange commits through the real restricted SSH endpoint
    Given owner-only installation data contains the empty ungoverned repository "engineering/platform/road-runner" provisioned for writer principal "alice"
    And that data contains an active key for "alice", exact direct "REPOSITORY_READ" and "REPOSITORY_PUSH" grants, and a persistent SSH host key
    And the SSH endpoint is configured to bind to "127.0.0.1:29418" and advertise "127.0.0.1:29418"
    And two clean client workspaces use a standard external Git CLI with a private key whose public key is active for principal "alice"
    And each client connects with the fixed transport username "git"
    And each client enables strict known-host verification for "127.0.0.1:29418" using the persistent host-key fingerprint
    When the application starts against that installation data
    Then a real restricted SSH socket listens at the configured bind address
    And the exact advertised clone URI is "ssh://git@127.0.0.1:29418/~/engineering/platform/road-runner.git"
    When the first client clones the empty repository from that advertised URI
    And the first client creates commit "Add road-runner README" on "main" and pushes only "refs/heads/main"
    Then the push succeeds and "refs/heads/main" identifies that commit
    When the second client clones from the same advertised URI
    Then its "main" branch contains commit "Add road-runner README"
    When the first client creates descendant commit "Extend road-runner README" and again pushes only "refs/heads/main"
    And the second client executes "git pull --ff-only"
    Then the second client fast-forwards to commit "Extend road-runner README"
    And every repository read checks "alice"'s current direct "REPOSITORY_READ" grant by stable repository UUID
    And every push checks "alice"'s current direct "REPOSITORY_PUSH" grant by stable repository UUID
    And no governance profile, binding, metadata, or repository governance state is queried during startup or Git operations
    And every client operation crosses the advertised TCP and SSH socket without direct access to the server data
    And the Git sessions expose neither a shell nor a server filesystem path

  @REQ-SSH-SVC-006 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Graceful restart preserves identity, authorization, and Git data
    Given the application is configured to bind to "127.0.0.1:29418" and advertise "127.0.0.1:29418"
    And it serves the ungoverned repository "engineering/platform/road-runner" from an owner-only persistent data volume
    And that data volume contains the persistent SSH host key, canonical catalog mapping, active client key, and exact direct repository grants
    And two one-ref pushes have created commits "Add road-runner README" and "Extend road-runner README" on "refs/heads/main"
    And an external Git client pins the current host-key fingerprint with strict known-host verification and connects as "git" with the private key corresponding to the accepted public key for principal "alice"
    And the host-key fingerprint, canonical path-to-UUID mapping, active key, exact direct permissions, and complete hosted ref and object inventories are captured
    When the application stops gracefully
    And a new application process starts against the same data volume with the same bind and advertised addresses
    Then the host-key fingerprint is unchanged
    And canonical path "engineering/platform/road-runner" maps to the same repository UUID
    And "alice"'s active key and exact direct "REPOSITORY_READ" and "REPOSITORY_PUSH" grants are unchanged
    And every hosted ref and object is identical to the captured inventories
    And no governance profile, binding, metadata, or repository governance state has been created or queried
    When the same external Git client clones again from "ssh://git@127.0.0.1:29418/~/engineering/platform/road-runner.git" without changing its strict known-host entry
    Then the new clone contains commit "Extend road-runner README" on "main"
    When that clone creates descendant commit "Verify graceful restart" and pushes only "refs/heads/main"
    And a workspace of that same external Git client retained from before the restart executes "git pull --ff-only"
    Then the retained workspace fast-forwards to commit "Verify graceful restart"
    And the post-restart clone, pull, and push each use the unchanged host key, accepted public-key identity, and current direct repository grants
