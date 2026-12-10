# ADR 0005 — Restrict SSH to public-key Git service dispatch

## Status
Accepted

Decision lifecycle status is Accepted. At full, the bounded single-node vanilla Git-over-SSH path in [REQ-REPO-004, REQ-SSH-SVC-005, and REQ-SSH-SVC-006](../../src/test/resources/features/vanilla-git-over-ssh.feature) is **implemented-and-validated** at the production Spring/host-socket and graceful-restart boundaries. [REQ-SSH-SVC-012](../reports/open-development-web-access.md#verify-the-rootless-container-bridge) validates external HTTPS and Git on a rootless Podman bridge. Docker Engine bridge evidence remains open. These implementation notes do not change the accepted decision or claim broader SSH and deployment hardening is complete.

## Context
Git clients invoke server-side Git services through SSH exec requests. The required transport username is always `git`, so it cannot identify the application principal. Passing the exec string to a shell would create command- and path-injection risks.

## Decision
Accept only the exact SSH username `git`. Authenticate using an active SSH public key and map the accepted key to one application principal. Disable password and `none` authentication.

After authentication, accept only a strict grammar for:
- `git-upload-pack '<repository-path>'`; and
- `git-receive-pack '<repository-path>'`.

Never invoke a shell or concatenate a command line. Reject interactive shell, PTY, arbitrary exec, subsystems, forwarding, environment injection, and every unallowlisted Git service.

For each request: validate the username, authenticate key and session signature, parse the allowlisted command, canonicalize and resolve the repository path to a stable identity, authorize the current principal and operation, then execute the Git service. Default deny, and do not disclose a private repository or advertise its refs before read authorization.

Path handling must reject traversal, absolute paths, control/NUL characters, unsafe separators or normalization, and symlink escape. Mutations must be reauthorized at execution time.

## Consequences
Clone, fetch, and push work with standard SSH Git clients while the endpoint exposes no general shell. Key enrollment, revocation, host-key management, algorithm policy, rate limiting, and audit are mandatory operational concerns. The web-authentication bootstrap used to manage keys remains undecided.

## Alternatives Considered
- Use SSH username as application identity: rejected because the username is fixed to `git`.
- Dispatch through an operating-system shell: rejected because it expands the endpoint into a command-injection boundary.
- Permit password authentication or interactive SSH: rejected because neither is required for Phase 1 Git transport.

## Evidence

Implementation evidence was refreshed on 2026-08-02 at full: 
- The production Spring assembly in [`ProductionSshGitServer`](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/ProductionSshGitServer.java) explicitly starts Apache MINA SSHD only when `magrathea.ssh-git.enabled=true`. It fixes the transport username to `git`, enables only accepted public-key authentication, strictly dispatches only upload-pack or receive-pack, and rejects password, keyboard-interactive, GSS, host-based, shell, PTY, subsystem, forwarding, agent, arbitrary global-request, and filesystem surfaces.
- [`SshGitServiceRequest`](../../ssh-transport-reactive-application/src/main/java/works/magrathea/git/ssh/transport/application/SshGitServiceRequest.java) accepts the precise transport-relative `~/` marker produced by the canonical `/~/` clone URI, then delegates to strict canonical path validation. [`SqliteUngovernedSshGitCatalogAdapter`](../../ssh-transport-reactive-infrastructure/src/main/java/works/magrathea/git/ssh/transport/infrastructure/SqliteUngovernedSshGitCatalogAdapter.java) resolves that path to a stable repository UUID and performs current direct `REPOSITORY_READ` and `REPOSITORY_PUSH` checks; push permission is checked both at service admission and again in pre-receive.
- Request handling, upload-pack, and receive-pack use separate bounded schedulers. Persistent installation data, the SSH host key, catalog/key databases, refs, and objects remain owner-only under the held [`OwnerOnlyInstallationLock`](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/OwnerOnlyInstallationLock.java).
- [REQ-SSH-SVC-005](../../src/test/resources/features/vanilla-git-over-ssh.feature) real-socket evidence used external Git 2.55 and OpenSSH 10.4 with strict known-host verification. It validated an empty clone, a commit and one-ref push of `refs/heads/main`, a second clone, a descendant one-ref push, and `git pull --ff-only`; all reads and pushes used current direct stable-UUID grants and recorded zero governance queries. No governance profile, binding, governance data, or governance query is required for this vanilla path.
- [REQ-SSH-SVC-006](../../src/test/resources/features/vanilla-git-over-ssh.feature) used two genuine child-JVM generations against the same persistent data. It preserved the host-key fingerprint, stable repository UUID, accepted key, exact grants, and complete ref/object inventories, reused the unchanged strict `known_hosts` entry, and completed post-restart clone, push, and pull. The focused restart scenario passed three consecutive repetitions.
- [REQ-SSH-SVC-008](../reports/repository-first-push.md#clone-an-authoritative-online-created-empty-repository) validates an empty online READY clone after creation through the exact group-grant boundary and owner-only storage migration. The listener resolves the authoritative ID, checks current direct READ, and advertises the server's unborn `main`. The strict client and a separate native Git reference both select that branch.
- [REQ-SSH-SVC-011](../reports/repository-first-push.md#clone-a-repository-with-an-unborn-default-and-published-refs) covers the online READY path after a native push leaves the default unborn. Protocol-v2 clone keeps the actual symbolic branch name and JGit supplies the published refs and objects under current stable-ID READ admission. Native Git lists and fetches the same ref after a process restart.
- [REQ-SSH-SVC-012](../reports/open-development-web-access.md#verify-the-rootless-container-bridge) verifies the exact executable in the production image runtime stage. The isolated rootless bridge publishes HTTPS and SSH. After container replacement, the same owner-only mount retains the creation response, SSH host key and Git objects, and native clients clone, push and pull through the advertised port.
- [REQ-GIT-IMPORT-006](../reports/external-git-import-inventory.md#transfer-a-verified-bundle-to-a-new-vanilla-repository) qualifies a resumed native transfer of a verified SHA-1 bundle with a 128 MiB source blob in the packaged development posture. The rejected multi-ref push leaves the destination object database empty. One-ref pushes preserve the exact four source refs, and a later SSH mirror verifies the source's symbolic default and reachable objects.
- The [`Dockerfile`](../../Dockerfile) copies the exact `*-executable.jar`, runs as UID/GID `10001`, uses `/var/lib/magrathea-git`, and exposes `2222` and `8080`; [`application.yml`](../../bootstrap-application/src/main/resources/application.yml) makes the `MAGRATHEA_SSH_GIT_*` container environment settings explicit, and startup fails closed when SSH is enabled without a safe advertised host. Docker Engine validation of the published bridge port remains open.
- Current scope is one provisioned writer, exactly one ref per push, and small repositories. Host-key rotation, approved algorithm policy, SSH audit, rate limits, session limits, independent security review, crash-during-promotion recovery, multi-ref atomicity, Docker bridge E2E, and high availability remain unresolved and are not implied by the validated MVP.

- [REQ-SSH-SVC-014](../reports/repository-first-push.md#clone-shallow-and-fetch-complete-history) verifies absolute shallow depths and unshallow fetch through the same stable-ID READ admission after restart. [REQ-SSH-SVC-013](../reports/repository-first-push.md#deepen-an-existing-shallow-clone) serves relative fetch through native upload-pack after that same admission. The child receives the opened repository directory and the original v2 packets.

Background architecture references:

- SSH public-key identity (internal)
- SSH Git command dispatch (internal)
- authorization boundaries (internal)
