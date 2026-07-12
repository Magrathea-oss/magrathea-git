# ADR 0006 — Embed a Java SSH endpoint with separate network exposure

## Status
Proposed — Needs Review

## Context
The SSH endpoint must integrate public-key identity, authorization, canonical namespace resolution, restricted Git service dispatch, and bounded repository execution. An embedded Java SSH library could keep these integrations in process, but Spring Boot 4/Java 21 compatibility, security behavior, and operational isolation have not been demonstrated.

## Decision
Prototype an embedded Java SSH server in the initial application process, with Apache MINA SSHD as the leading library candidate. Expose SSH on a dedicated configurable TCP port distinct from HTTPS; do not tunnel Git SSH through the HTTP port.

Do not accept the candidate for production until a spike verifies:
- Java 21 and Spring Boot 4 dependency compatibility and pinned versions;
- public-key authentication and session-signature validation;
- complete disabling of shell, PTY, subsystem, forwarding, and arbitrary exec features;
- host-key loading, rotation, approved algorithms, audit, timeouts, and connection limits;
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
- [C4 workspace](../c4/workspace.dsl)
- `/home/paperboy/.llm-wiki/wiki/analyses/magrathea-git-domain-research-and-mvp-model.md`
