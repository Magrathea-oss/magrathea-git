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
