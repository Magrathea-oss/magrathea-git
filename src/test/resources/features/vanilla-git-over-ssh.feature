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
    And the administrator could create it only with the current creation grant for that stable parent group
    And namespace_repository_catalog contains exactly that complete authoritative Repository row
    And vanilla_repository_creation_wal contains its exact frozen request and result with status "COMPLETED", result RepositoryState "READY", contract version 1, revision 2, and SQL NULL blocked reason
    And current_repository_permission_grant contains exactly these current direct grants for that RepositoryId
      | principal ID                         | permission      |
      | 86bbc59a-fdb8-47f7-9254-ece0389a637d | REPOSITORY_READ |
      | 86bbc59a-fdb8-47f7-9254-ece0389a637d | REPOSITORY_PUSH |
    And UUID-addressed hosted storage already contains only derived directory "YzBhODAxMmUtN2Y0Yi00ZDNhLTllNjItMWI1YzhmMDdhNGQ5.git" under the configured hosted-storage root, exactly URL-safe Base64 without padding of the RepositoryId UUID text plus ".git"
    And that existing directory is a non-symlink bare format-version-1 reftable repository with symbolic "HEAD" targeting "refs/heads/main" and zero tenant refs and objects
    And the former "repositories" storage root contains one distinct owner-only bare repository whose exact directory tree must be preserved
    And both storage roots contain different owner-only receive-pack quarantine attempts and one exactly matching attempt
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
    And startup migrates the former "repositories" repository and merges the receive-pack quarantine subtrees into hosted storage, deduplicating only byte-identical same-name attempts while preserving every other path, byte, and mode before removing the former root
    And the exact advertised clone URI uses scheme "ssh", fixed username "git", that endpoint, and URI path "/~/engineering/platform/road-runner.git"
    When the external client runs "git clone" from that exact advertised URI
    Then the exact clone invocation contains no "--initial-branch" and no branch-selection option or per-invocation configuration that selects "main"
    And the standard Git/OpenSSH client requests Git protocol v2 by negotiating the exact SSH environment pair "GIT_PROTOCOL=version=2"
    And the restricted listener passes only "version=2" to the Git protocol adapter and ignores other environment entries
    And the clone crosses the advertised TCP socket and SSH transport and succeeds as an empty clone
    And public-key authentication identifies immutable principal ID "86bbc59a-fdb8-47f7-9254-ece0389a637d" from the accepted active key
    And restricted command parsing accepts only the complete request "git-upload-pack '~/engineering/platform/road-runner.git'" for this clone
    And one query-only authoritative route snapshot derives canonical route "engineering/platform/road-runner" from the current parent route and exact RepositoryName, matches the complete "VANILLA" and "READY" Repository row with its exact "COMPLETED" and "READY" WAL corroboration, and returns RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9"
    And only after that unique resolution a separate fresh query-only current-permission lookup authorizes the principal's direct "REPOSITORY_READ" grant by that exact RepositoryId
    And upload-pack opens only the already-established hosted repository for that RepositoryId without provisioning, repairing, or resolving any storage path supplied by the client
    And through that protocol-v2 session the listener advertises remote "HEAD" as unborn with symref target "refs/heads/main"
    And runtime query evidence reports resolution source "AUTHORITATIVE", zero legacy route or identity claims, zero legacy selection or fallback, and zero governance queries
    And the local clone's symbolic "HEAD" branch is "main"
    And no hook, fixture, or post-clone command rewrites the local symbolic "HEAD"
    And that "main" branch is selected despite the isolated client's verified "init.defaultBranch=master" negative control, proving the server's protocol-v2 unborn "HEAD" symref advertisement is authoritative
    And the local clone's "origin" points to the exact advertised clone URI
    And the server repository remains unborn with symbolic "HEAD" targeting "refs/heads/main" and zero tenant refs and objects
    And both migrated receive-pack quarantine attempts remain unchanged after the clone
    And the complete authoritative catalog, creation WAL, direct grants, accepted-key mapping, persistent host key, and hosted repository state remain unchanged
    And no SQLite write, hosted-storage mutation, receive-pack, shell, or server filesystem path disclosure occurs
    And push, process restart, REST behavior, and branch-listing or tag-listing API behavior remain outside this requirement

  @REQ-SSH-SVC-011 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Clone an online-created repository whose symbolic default is still unborn
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And a native SSH push publishes a first commit on a branch other than the unborn default
    Then protocol-v2 clone keeps the native unborn default and downloads the pushed branch
    And filtered ref listing and native Git fetch still retrieve the exact branch after restart

  @REQ-SSH-SVC-018 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Discover archived symbolic refs using native Git over restricted SSH
    Given the packaged installation hosts archived symbolic refs with the default branch <default>
    When native Git lists the archive through its advertised SSH address
    Then protocol v2 advertises the exact resolved symbolic targets and object IDs that native Git advertises
    And each listing in one v2 session includes symbolic targets only when requested
    And upload-pack hidden refs and legacy protocol behavior follow native Git
    And a native clone fetches the selected history and leaves the hosted refs and objects unchanged

    Examples:
      | default |
      | born    |
      | unborn  |

  @REQ-SSH-SVC-015 @functional-requirement @implemented-and-validated
  Scenario: Keep a repository name ending in .git distinct at its advertised SSH address
    Given a packaged development installation with the administrator's SSH key enrolled
    When the operator creates sibling VANILLA repositories named "upstream-objects" and "upstream-objects.git"
    Then native Git publishes and clones a different commit through each advertised SSH address

  @REQ-SSH-SVC-013 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Deepen a native shallow clone relative to its existing boundary
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And native Git publishes a default and a topic history to the SSH address shown in Code
    Then relative fetch moves the existing shallow boundary by one commit like native Git
    When the development service restarts before Git removes the shallow boundary
    Then a further relative fetch advances the same boundary by one more commit
    And disconnecting during relative negotiation releases the upload slot
    And current READ still gates relative fetch and denial preserves both histories

  @REQ-SSH-SVC-014 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Clone a shallow branch and recover its complete history through restricted SSH
    Given an initialized single-operator installation explicitly enables and acknowledges open web access
    When a clean browser opens the packaged application without a bearer through its shell entry paths
    And the operator creates a root group, subgroup, and repository through the browser
    And native Git publishes a default and a topic history to the SSH address shown in Code
    Then a depth-one clone and an absolute depth-two fetch retain the exact default-branch shallow boundaries
    And cloning the topic at depth one selects only its published branch
    When the development service restarts before Git removes the shallow boundary
    Then unshallow fetch and the no-login web read the same complete default history
    And the read operations preserve the hosted graph and current READ still gates fetch

  @REQ-SSH-SVC-019 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Clone a hosted shallow archive with a detached HEAD over restricted SSH
    Given the packaged installation hosts a shallow archive with only a detached HEAD
    When native Git clones the archive using protocol version <version> through its advertised SSH address
    Then the clone matches the native control's detached HEAD, shallow boundary and reachable objects
    And the archive retains its exact Git objects, unnamed tip and shallow boundary
    When the current SSH principal loses repository READ
    Then the same Git transport refuses another read of the archive

    Examples:
      | version |
      | 0       |
      | 2       |

  @REQ-SSH-SVC-012 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Use an online-created repository through a rootless container bridge after restart
    Given the packaged runtime image provisions an isolated owner-only installation and SSH key
    When the development runtime starts as its non-root user with bridge-published HTTPS and SSH ports
    And the no-login HTTPS catalog creates a ready VANILLA repository beside the offline one
    Then native Git clones and pushes through the advertised bridge port with strict host verification
    And the runtime records JGit filesystem attributes in private container storage
    When a replacement container starts on the same installation and bridge ports
    Then repeating the original creation request returns the exact retained result
    And the same native Git clients clone, push and fast-forward to the exact commit after restart
    And the runtime records JGit filesystem attributes in private container storage

  @REQ-SSH-SVC-010 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Refuse conflicting hosted trees without losing either repository copy
    Given the isolated production SSH runtime has different owner-only bare trees with the same RepositoryId in both storage roots and one unrelated later-sorted legacy repository
    When the production SSH runtime starts against those conflicting storage roots
    Then startup refuses the exact storage conflict before binding and preserves both roots and both conflicting trees for a safe retry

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

  @REQ-SSH-SVC-009 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Online hosted repository storage keeps the owner-only installation layout
    Given an installation data directory "homelab" holding no hosted repository storage
    When the online path provisions bare hosted storage for repository "road-runner-repository"
    Then the hosted repositories root and its provisioned repository tree are owner-only for their node type
    And the provisioned repository is a bare format-version-one reftable store whose HEAD targets refs/heads/main
    And its reftable markers allow native Git to discover the same symbolic HEAD
    Given the hosted repository tree of repository "road-runner-repository" has directory permissions "rwxr-xr-x" and file permissions "rw-r--r--"
    And the hosted repository still uses its original reftable layout without discovery markers
    When the online path provisions bare hosted storage for repository "road-runner-repository"
    Then the hosted repositories root and its provisioned repository tree are owner-only for their node type
    And provisioning creates no ref and writes no tenant object
    And its reftable markers allow native Git to discover the same symbolic HEAD

  @REQ-SSH-SVC-016 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Apply exact owner-only permissions efficiently after an SSH Git request
    Given a running packaged SSH Git installation with compliant entries and permission drift
    When native Git lists the empty repository through its advertised SSH address
    Then the installation has exact owner-only modes and retains the original compliant change timestamps

  @REQ-SSH-SVC-017 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Validate and repair a large SSH installation with bounded heap
    Given an isolated owner-only SSH installation contains 196608 private files
    When the production storage layout opens and maintains the installation in a Java process with a 24 MiB heap
    Then it repairs broadened permissions and validates the complete tree
    And repair restores a private directory's read permission before enumerating its children
    And it refuses a symlink without changing the external target
    And startup refuses special permission bits on private files and directories without changing their modes
