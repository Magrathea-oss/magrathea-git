# ADR 0006 — Embed a Java SSH endpoint with separate network exposure

## Status
Proposed — Needs Review

Decision lifecycle status remains Proposed — Needs Review. At full, the bounded in-process vanilla Git-over-SSH slice in [REQ-SSH-SVC-005 and REQ-SSH-SVC-006](../../src/test/resources/features/vanilla-git-over-ssh.feature) is **implemented-and-validated** at the production Spring/host-socket and graceful-restart boundaries. REQ-SSH-SVC-012 validates a published rootless Podman bridge over an isolated installation. Docker Engine bridge validation remains open. The unresolved acceptance and security checks below prevent this evidence from promoting the ADR lifecycle status.

## Context
The SSH endpoint must integrate public-key identity, authorization, canonical namespace resolution, restricted Git service dispatch, and bounded repository execution. An embedded Java SSH library could keep these integrations in process, but Spring Boot 4/Java 21 compatibility, security behavior, and operational isolation have not been demonstrated.

## Decision
Prototype an embedded Java SSH server in the initial application process, with Apache MINA SSHD as the leading library candidate. Expose SSH on a dedicated configurable TCP port distinct from HTTPS; do not tunnel Git SSH through the HTTP port.

Do not accept the candidate for production until a spike verifies:
- Java 21 and Spring Boot 4 dependency compatibility and pinned versions
- public-key authentication and session-signature validation
- complete disabling of shell, PTY, subsystem, forwarding, and arbitrary exec features
- host-key loading, rotation, approved algorithms, audit, timeouts, and connection limits
- streaming integration with bounded JGit execution, cancellation, backpressure, and resource cleanup; and
- security maintenance history and vulnerability response.

The public port numbers, process privileges, host networking, ingress/firewall design, and whether SSH must later move to a separate process remain open.

## Consequences
The prototype can use in-process application ports and avoid an external SSH daemon integration layer. A library vulnerability or SSH workload can affect the shared process. Failed compatibility or security criteria require reconsidering the library or process topology before acceptance.

## Alternatives Considered
- External OpenSSH with a forced command: viable and retained if embedding fails the spike; it improves process isolation but adds operating-system integration and identity handoff.
- A separate Java SSH process: deferred until isolation or scaling evidence justifies remote contracts and deployment overhead.
- Sharing the HTTPS listener: rejected because SSH and HTTPS are distinct protocols and operational endpoints.

## Evidence

Implementation evidence was refreshed on 2026-08-02 at full: 
- The root [`pom.xml`](../../pom.xml) pins Java 21, Spring Boot 4.1.0, and Apache MINA SSHD 2.16.0. [`ProductionSshGitServer`](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/ProductionSshGitServer.java) is the explicit Spring-managed Apache MINA lifecycle and starts only with `magrathea.ssh-git.enabled=true` on a dedicated SSH listener, separate from HTTP.
- The assembled listener admits only fixed username `git` with an active public key and exposes only strictly parsed upload-pack/receive-pack exec. Password, keyboard-interactive, GSS, host-based, shell, PTY, subsystem, forwarding, agent, arbitrary global-request, and filesystem surfaces are disabled. The canonical advertised URI uses `/~/`; the parser removes only the corresponding precise `~/` transport marker before validating a canonical namespace path.
- Repository resolution and authorization use direct stable-UUID catalog permission queries. Reads check current `REPOSITORY_READ`; pushes check current `REPOSITORY_PUSH` at service admission and recheck it in pre-receive. Request, upload-pack, and receive-pack work run on separate bounded schedulers. [`OwnerOnlySshGitRuntimeLayout`](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OwnerOnlySshGitRuntimeLayout.java) keeps persistent data and the host key owner-only while holding the installation lock.
- [REQ-SSH-SVC-005](../../src/test/resources/features/vanilla-git-over-ssh.feature) real-socket evidence used external Git 2.55 and OpenSSH 10.4 with strict known-host verification. It validated empty clone, commit, one-ref push of `main`, second clone, descendant one-ref push, and `pull --ff-only`, with zero governance queries. This vanilla path requires no governance profile, binding, governance data, or governance query.
- [REQ-SSH-SVC-006](../../src/test/resources/features/vanilla-git-over-ssh.feature) exercised two genuine child-JVM generations against the same owner-only persistent data. The second generation preserved host fingerprint, repository UUID, active key, exact grants, refs, and objects; reused the unchanged strict `known_hosts` entry; and completed post-restart clone, push, and pull. The focused restart scenario passed three consecutive repetitions.
- The [`Dockerfile`](../../Dockerfile) copies only the exact `*-executable.jar`, runs as UID/GID `10001`, persists `/var/lib/magrathea-git`, exposes `2222` and `8080`, and uses explicit `MAGRATHEA_SSH_GIT_*` container environment configuration from [`application.yml`](../../bootstrap-application/src/main/resources/application.yml). Enabling SSH without a safe advertised host fails closed. External host-socket acceptance does not validate Docker bridge networking; a built-container external Git clone/push/pull through the published bridge port has not been validated.
- Evidence remains **needs-review** for host-key rotation, approved algorithm policy, SSH audit, rate limiting, session limiting, independent security review, and the wider security-maintenance/operational-isolation criteria in the Decision. Current MVP limits are one provisioned writer, exactly one ref per push, small repositories, no crash-during-promotion recovery, no multi-ref atomicity, and no high availability.

Background architecture references:

- [C4 workspace](../c4/workspace.dsl)
- domain research and MVP model analysis (internal)

## Development web integration (2026-11-18)

The existing running listener's advertised URI is now projected into authorized
repository-detail HAL as `urn:magrathea-git:rel:clone-ssh`. The web Code control
copies its SSH URL or a quoted clone command. Git-authoritative empty-state
instructions support first push without changing SSH authentication, key custody,
transport username, authorization, quarantine, or ref-update policy. A web login-free
posture does not grant key-free SSH access. See [REQ-WEB-033/034 evidence and
verification status](../reports/repository-first-push.md).

The running listener reports the SHA256 fingerprint of its loaded public host key in the local startup log, together with the advertised host and port. Code points the operator to that independent copy before the first SSH connection. The existing client establishes trust through its normal known-host verification. [REQ-WEB-150 evidence](../reports/repository-first-push.md#verify-the-ssh-host-before-cloning).

## Relative shallow fetch

`REQ-SSH-SVC-013` adds native Git upload-pack behind the same bounded SSH worker for the negotiated protocol-v2 relative-depth request. The embedded listener and application authorization remain in process. The child starts directly with server-controlled arguments in the already admitted repository and releases the upload slot when the client disconnects. A rootless runtime using UID 10001 and Git 2.53.0 verifies the current JAR over loopback. The decision lifecycle remains Proposed — Needs Review. [Native and packaged evidence](../reports/repository-first-push.md#deepen-an-existing-shallow-clone).

## Exact Unix storage modes

`REQ-SSH-SVC-016/017` cover the installation storage lifecycle of the
embedded listener. Startup rejects special permission bits. On Unix, each
pass reads UID and full mode together without following links. Post-request
maintenance repairs drift and performs a separate complete verification.
[Packaged storage evidence](../reports/historical-graphical-cutover.md#validate-exact-unix-storage-modes).
