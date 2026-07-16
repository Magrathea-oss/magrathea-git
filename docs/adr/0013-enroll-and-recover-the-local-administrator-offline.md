# ADR 0013 — Enroll and recover the local administrator offline

## Status
Accepted

Architecture evidence state: Partial and implementation-informed. This LATE evidence refresh leaves the Accepted decision unchanged. The packaged offline initialization slice of [REQ-AUTH-001](../../src/test/resources/features/stateless-local-and-oidc-security.feature) has production-behavior and focused semantic-validation evidence, but its authoritative Gherkin deliberately retains `@not-implemented` and the observed architecture state remains `partial`. The complete production HTTP route registry/server does not exist, so the available web-startup-callback bypass evidence cannot prove the absence of bootstrap, self-registration, or online-initialization routes under the completion policy. Login, token issuance and validation, signing-key lifecycle, rotation, recovery, and the remaining decision scope are still planned.

## Context
`LOCAL` mode needs an initial administrator without a default password, network bootstrap race, hidden emergency account, or dependency on an external identity provider. The same installation must issue short-lived stateless API credentials and provide an operator recovery path that can invalidate credentials after password or signing-key compromise.

The owner of the installation data directory is necessarily a trust anchor for local bootstrap, credential recovery, and signing-key custody. Enrollment and recovery therefore belong to an OS-local stopped-service boundary, not an HTTP endpoint. Password hashing and ECDSA signing are blocking or sensitive operations that must remain outside WebFlux event loops.

## Decision
Give each installation an immutable cryptographically random installation UUID, one immutable local-administrator principal UUID, one local login binding, and installation-owned signing keys. The username is a case-sensitive login attribute and never the authorization identity. Permissions and audit refer to the immutable principal UUID.

### One-shot enrollment

Perform initial enrollment only as an offline OS-local operation while the service is stopped and the installation data directory is exclusively locked. Enrollment succeeds only when no local administrator or conflicting initialization state exists. It receives one explicit username and secret through a TTY or stdin secret channel. Never accept the password through command-line arguments, environment variables, URLs, logs, or an HTTP endpoint. Repeated or ambiguous initialization fails closed.

There is no HTTP bootstrap endpoint, default credential, local self-registration, network enrollment, or concurrent bootstrap race. Control of the owner-only installation data directory and operating-system account is the enrollment and recovery trust anchor.

The local username is 1–64 ASCII characters, is case-sensitive, and matches `[A-Za-z0-9][A-Za-z0-9._-]{0,63}`. The password is 12–128 Unicode code points with no composition rule and no silent normalization or trimming.

Store only an Argon2id PHC string using Argon2 version 19, a cryptographically random 16-byte salt, a 32-byte output, `m=65536 KiB`, `t=3`, and `p=1`. Rehash after successful verification when the configured policy increases. Perform Argon2 work on a dedicated bounded worker scheduler, never a WebFlux event loop.

Local login uses a generic constant-shape failure and performs a dummy Argon2id verification for an unknown username. A durable application-storage limiter allows five failed attempts for the exact `(canonical remote IP address, username)` pair in any rolling 15-minute window. Further attempts receive the same generic 429 with `Retry-After` until the oldest counted failure leaves the window. Successful authentication clears that pair. Do not trust forwarded client addresses in the first release.

### Installation-specific access token

After successful local authentication, issue only a short-lived bearer token signed by the installation. Its JOSE header is exactly:

- `alg=ES256`;
- `typ=magrathea-local-access+jwt`; and
- an opaque random key-version `kid`.

Its required claims are:

- `iss=urn:magrathea-git:installation:<installation-uuid>`;
- `sub=<immutable-admin-principal-uuid>`;
- `aud=urn:magrathea-git:api:<installation-uuid>`;
- integer `iat`;
- `nbf=iat`;
- bounded `exp`; and
- a cryptographically random `jti` containing at least 128 bits of entropy.

Do not embed roles or permissions. Every request validates this exact local token type, algorithm, key version, issuer, subject, audience, times, and identifier before resolving current authorization state. Token lifetime defaults to 15 minutes and is configurable only from 5 through 30 minutes. Validator clock skew defaults to 30 seconds and is configurable only from 0 through 60 seconds. There is no refresh token, session, cookie, or server-side revocation list.

### P-256 signing-key lifecycle

Generate a P-256 ECDSA key with a cryptographic random source and use it only for ES256. Never derive a signing key from the administrator password. Use deterministic ECDSA nonces where library support permits. Give each key version an opaque random `kid`.

Store the active private key as PKCS#8 under the owner-only installation data directory. On POSIX, require directory mode `0700` and private-key mode `0600`; require an equivalent owner-only ACL on other supported platforms. Public verification keys may be `0644`. Refuse broader private permissions, unsupported owner-only enforcement, symlinked secrets, and non-atomic secret replacement. Generate, write, fsync, and activate key material through atomic no-symlink operations. Invalid permissions or key state cause `LOCAL` startup to fail before network bind.

Normal rotation defaults to every 90 days. Generate and fsync the successor, atomically activate it, then destroy predecessor private material. Retain each predecessor public key only through the maximum local-token lifetime plus maximum clock skew so tokens issued immediately before rotation can finish their bounded lifetime.

### Offline recovery

Recover only through an offline OS-local operation while the service is stopped and the installation is exclusively locked. Recovery changes the credential of the existing immutable administrator; it never creates a second principal. It generates and activates a new signer, removes all previous private and public verification keys, and records a durable recovery audit marker. Removing every old public key intentionally invalidates every outstanding local token and requires reauthentication.

Lost or compromised signing material does not enable a network recovery or hidden account. Restoration of installation data and identity follows protected backup and operator recovery procedures; replacing a signer may legitimately invalidate all tokens.

## Consequences
A fresh installation has no remotely exploitable bootstrap window and no known default credential. Local API tokens are bound to one installation, principal, audience, purpose-specific type, and short lifetime. Current permissions remain server-side and take effect without waiting for token expiry.

The OS account and owner-only data directory become explicit high-value trust boundaries. Operators must protect backups, permissions, exclusive offline access, and recovery procedures. Rotation briefly requires old public verification material; emergency recovery deliberately trades continuity for immediate invalidation of all local tokens.

Argon2id, filesystem, and key work require bounded worker capacity and overload behavior. The offline initialization slice supplies partial Story-BDD evidence; login, issuance, rotation, restart, recovery, and the broader operational boundary still require validation before the decision can be described as complete.

The validated slice implements the packaged initialization command, credential hashing, filesystem protections, and one-shot SQLite persistence described in the Evidence section. It does not establish a login password verifier, token endpoint, signer or signing-key custody, rotation job, recovery tool, durable login limiter, or recovery audit record.

## Alternatives Considered
- A bootstrap HTTP endpoint or first-request administrator creation: rejected because it creates a network race and remote bootstrap attack surface.
- A default or emergency password: rejected because it creates a shared or hidden authentication path.
- Multiple local administrators or users in the first release: rejected in favor of exactly one installation administrator and immutable principal identity.
- Store plaintext, reversible passwords, or a weaker password profile: rejected in favor of the explicit Argon2id v19 PHC profile.
- Derive the signing key from the password or reuse one key across installations: rejected because credential and signing-key compromise must remain separable and tokens must be installation-specific.
- Long-lived or renewable local tokens, cookies, sessions, or a revocation list: rejected in favor of short-lived stateless access tokens and offline recovery invalidation.
- Retain old verification keys after emergency recovery: rejected because recovery must invalidate all outstanding local tokens.
- HSM or KMS custody and local MFA: deferred beyond the first capability set.

Network bootstrap, online password reset, local self-registration, multiple local principals, hidden local fallback in `OIDC` mode, automatic certificate issuance, and distributed rate limiting are non-goals for the first capability set.

## Evidence
Decision basis checked on 2026-07-16:

- `/home/paperboy/.llm-wiki/wiki/analyses/magrathea-git-api-and-authentication-decision-package.md`
- `/home/paperboy/.llm-wiki/wiki/concepts/local-installation-authentication.md`
- `/home/paperboy/.llm-wiki/wiki/concepts/jwt-access-token-identity-and-validation.md`
- `/home/paperboy/.llm-wiki/wiki/concepts/installation-signing-key-lifecycle.md`
- `/home/paperboy/.llm-wiki/wiki/sources/SRC-2026-07-16-016.md` — ECDSA and P-256/ES256 standards basis
- `/home/paperboy/.llm-wiki/wiki/sources/SRC-2026-07-16-017.md` — OWASP password-storage guidance
- `/home/paperboy/.llm-wiki/wiki/sources/SRC-2026-07-16-018.md` — RFC 9106 Argon2 guidance
- `/home/paperboy/.llm-wiki/wiki/sources/SRC-2026-07-16-024.md` — OWASP secrets lifecycle guidance
- `/home/paperboy/.llm-wiki/wiki/sources/SRC-2026-07-16-033.md` — deterministic ECDSA guidance

Implementation evidence refreshed and checked on 2026-07-16:

- The packaged bootstrap dispatches `local-admin init --data-dir ... --username ... [--secret-stdin]` before and instead of Spring web startup. The production [command adapter](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAdminCommand.java) accepts only the bounded explicit invocation, obtains the secret from an interactive console or stdin, delegates to the initialization use case, and emits only sanitized outcomes.
- The production [offline session](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/OfflineLocalAdministratorInitializationSession.java) requires an owner-only, no-symlink POSIX installation directory and an exclusive installation lock. It atomically creates the SQLite database with mode `0600` before JDBC access and refuses an existing database that is symlinked or has broader permissions.
- Initialization hashes the supplied secret as an exact Argon2id v19 PHC string with `m=65536`, `t=3`, `p=1`, a cryptographically random 16-byte salt, and a 32-byte output. Argon2 and SQLite execute on separate bounded schedulers rather than an event loop.
- One SQLite transaction guarded by singleton state creates exactly one immutable UUIDv4 administrator principal and one case-sensitive login binding. A repeat invocation refuses initialization and preserves the exact existing UUID, username, and PHC string.
- The acceptance boundary observes that the secret is absent from arguments, environment variables, command output, and raw persisted values. No default, emergency, or second account is created.
- `./mvnw -pl acceptance-tests -am -Dtest=ReqAuth001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test -Dstyle.color=never` passes the focused [ReqAuth001AcceptanceTest](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqAuth001AcceptanceTest.java): 1 scenario and 11 steps. `./mvnw verify` passes the full reactor with 2,250 acceptance reports, zero failures, and zero errors.
- This is `partial`, not completion evidence. The step asserting that no HTTP bootstrap, self-registration, or online-initialization endpoint exists observes only that local-admin command dispatch bypasses an injected web-startup callback. Because no complete production HTTP route registry/server exists, that observation cannot prove the required absence across the production API surface or prove that no HTTP handler can reach initialization. [REQ-AUTH-001](../../src/test/resources/features/stateless-local-and-oidc-security.feature) therefore retains `@not-implemented`. Login, token issuance/validation, signing and key custody, rotation, recovery, limiting, and audit remain planned.

## Related ADRs
- [ADR 0001](0001-platform-and-product-architecture-constraints.md)
- [ADR 0003](0003-isolate-synchronous-repository-work-from-reactive-orchestration.md)
- [ADR 0004](0004-separate-metadata-and-git-storage-authority.md)
- [ADR 0005](0005-restrict-ssh-to-public-key-git-service-dispatch.md)
- [ADR 0011](0011-adopt-strict-webflux-hypermedia-and-problem-transport-boundary.md)
- [ADR 0012](0012-select-one-stateless-local-or-oidc-security-mode.md)
