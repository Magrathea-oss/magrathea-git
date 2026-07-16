# ADR 0013 — Enroll and recover the local administrator offline

## Status
Accepted

Architecture evidence state: Mixed and implementation-informed. This LATE evidence refresh leaves the Accepted decision unchanged. [REQ-AUTH-002](../../src/test/resources/features/stateless-local-and-oidc-security.feature) is `implemented-and-validated` for local credential discovery and exchange: anonymous `GET /api` crosses a live Spring Boot WebFlux socket, while the discovered JSON `POST` exercises the production router, handler, use case, and infrastructure through `WebTestClient` bound to the production `WebHandler`. A successful POST has not been validated over a live socket, so this is not successful-POST network E2E evidence. [REQ-AUTH-001](../../src/test/resources/features/stateless-local-and-oidc-security.feature) deliberately remains `partial` and Gherkin-declared `@not-implemented`: its own focused scenario observes only pre-web command dispatch and does not execute route/handler-absence probes. The method-correct route probes owned by REQ-AUTH-002 are not attributed to REQ-AUTH-001. Protected-request bearer validation, key rotation, offline recovery, and the remaining decision scope are still planned.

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

Argon2id, SQLite, filesystem, and signing work require bounded worker capacity and overload behavior. REQ-AUTH-002 now validates discovery, credential verification, initial signing-key custody, token issuance, and durable exact-pair limiting. Its successful POST uses the production WebFlux handler without a live network socket; protected-request token validation, rotation, restart behavior for the complete runtime, recovery, and the broader operational boundary still require separate validation.

The packaged initialization command, credential hashing, filesystem protections, and one-shot SQLite persistence remain partial REQ-AUTH-001 evidence. That requirement's focused scenario does not execute the route/handler-absence assertions needed for completion, and REQ-AUTH-002's route probes do not close that requirement-specific gap. No rotation job, recovery tool, or recovery audit record is established.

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

### REQ-AUTH-001 — partial / not implemented

- The packaged bootstrap dispatches `local-admin init --data-dir ... --username ... [--secret-stdin]` before and instead of Spring web startup. The production [command adapter](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAdminCommand.java) accepts only the bounded explicit invocation, obtains the secret from an interactive console or stdin, delegates to the initialization use case, and emits only sanitized outcomes.
- The production [offline session](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/OfflineLocalAdministratorInitializationSession.java) requires an owner-only, no-symlink POSIX installation directory and an exclusive installation lock. It atomically creates the SQLite database with mode `0600` before JDBC access and refuses an existing database that is symlinked or has broader permissions.
- Initialization hashes the supplied secret as an exact Argon2id v19 PHC string with `m=65536`, `t=3`, `p=1`, a cryptographically random 16-byte salt, and a 32-byte output. Argon2 and SQLite execute on separate bounded schedulers rather than an event loop.
- One SQLite transaction guarded by singleton state creates exactly one immutable UUIDv4 administrator principal and one case-sensitive login binding. A repeat invocation refuses initialization and preserves the exact existing UUID, username, and PHC string. The acceptance boundary observes that the secret is absent from arguments, environment variables, command output, and raw persisted values; no default, emergency, or second account is created.
- `./mvnw -pl acceptance-tests -am -Dtest=ReqAuth001AcceptanceTest -Dsurefire.failIfNoSpecifiedTests=false test -Dstyle.color=never` passes the focused [ReqAuth001AcceptanceTest](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqAuth001AcceptanceTest.java): 1 scenario and 11 steps.
- This remains `partial`, not completion evidence. Its focused no-network-bootstrap step only observes that command dispatch bypasses an injected web-startup callback; it does not execute production route or handler-absence probes. The REQ-AUTH-002 probes below belong to that separate credential-exchange scenario and are not evidence that REQ-AUTH-001's focused scenario validates its own absence clause. REQ-AUTH-001 therefore retains `@not-implemented`.

### REQ-AUTH-002 — implemented and validated

- The production [runtime assembly](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java) creates the reactive repository, verifier, signer, use case, router, and stateless security chain. Anonymous `GET /api` is sent over a real loopback socket to a running Spring Boot application and returns `application/hal+json` with one non-templated `urn:magrathea-git:rel:local-credential-exchange` link at the configured public origin. The JSON POST follows the discovered URI through the production [WebFlux adapter](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/LocalCredentialExchangeHttpAdapter.java), but uses `WebTestClient` bound to its production `WebHandler`, not a live socket. Its successful response is a no-store HAL representation. Successful live-socket POST remains an explicit E2E gap.
- The production [exchange service](../../identity-access-reactive-application/src/main/java/works/magrathea/git/identity/access/application/LocalCredentialExchangeService.java) performs exact case-sensitive lookup and delegates known and unknown users respectively to stored-PHC and dummy [Argon2id verification](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/Argon2idLocalCredentialVerifier.java). Both use the accepted v19 `m=65536,t=3,p=1`, 16-byte-salt, 32-byte-output profile on the dedicated bounded `local-login-argon2id-*` scheduler; SQLite lookup and limiter work use the separate bounded `local-login-sqlite-*` scheduler.
- The production [SQLite exchange repository](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/SqliteLocalCredentialExchangeRepository.java) durably keys failures by canonical direct IPv4/IPv6 address and exact username with binary collation. The adapter reads the direct peer and ignores spoofed `Forwarded` and `X-Forwarded-For` values. Equivalent IPv6 forms share one pair; case-distinct usernames and different direct addresses remain independent. `BEGIN IMMEDIATE` makes concurrent fifth/sixth registration atomic: exactly one receives generic 401, one generic 429, and only five failures persist.
- Five failures close the exact pair for the rolling 15-minute window. Closing all in-memory repository state and independently reopening SQLite preserves the limit; 429 responses carry the remaining `Retry-After` delay, the pair remains closed at 14 minutes 59 seconds, and a retry after the oldest failure leaves the window receives 401 and is counted. A valid credential after four failures durably clears only its exact pair, including across repository reopen.
- The production [issuer](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/Es256LocalAccessTokenIssuer.java) emits a compact installation-specific JWT with exactly `alg=ES256`, `typ=magrathea-local-access+jwt`, an opaque random at-least-128-bit `kid`, the exact installation `iss` and `aud`, immutable-principal `sub`, integer `iat`, `nbf=iat`, 15-minute `exp`, random at-least-128-bit `jti`, and no role, permission, scope, or other claim. Acceptance parses the token and verifies its real ES256 signature with the corresponding installation public key.
- The production [signing-key store](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/InstallationSigningKeyStore.java) creates one atomic, no-symlink, mode-`0600` material file containing the exact corresponding P-256 private/public pair. Reopen preserves the key version and public key; competing initialization activates one artifact; symlinked, broader-permission, mismatched private/public, non-P-256, and tampered material fail closed.
- Known- and unknown-user failures are indistinguishable no-store `application/problem+json` RFC 9457-shaped generic 401 responses with a Bearer challenge. Limited attempts receive the generic RFC 9457-shaped 429 plus `Retry-After`. Valid and rejected secrets are absent from persisted values, URIs, headers, HAL links, logs, tokens, and responses; no session, cookie, refresh token, or server-side bearer session is created.
- The production security chain permits only `GET /api` and `POST /_internal/local-credential-exchange`; every other exchange is denied. Live method-correct probes use POST for token, initialization, and registration candidates and GET for authorization, browser-login, callback, OpenID Provider, and unrelated candidates; GET on the exchange path and POST on `/api` also deny. The exact wrong-credential POST reaches the production handler rather than an alternate security surface. These are REQ-AUTH-002 probes and are not reclassified as REQ-AUTH-001 evidence.
- The focused Surefire report classpath contains Spring WebFlux and `spring-security-oauth2-jose` but no Spring MVC, Jakarta or Javax Servlet API, Spring Boot HATEOAS, or OAuth authorization-server artifact. `./mvnw -pl bootstrap-application dependency:tree -Dscope=test -Dstyle.color=never -Dincludes=org.springframework:spring-webmvc,jakarta.servlet:jakarta.servlet-api,javax.servlet:javax.servlet-api,org.springframework.boot:spring-boot-starter-hateoas,org.springframework.security:spring-security-oauth2-authorization-server,org.springframework.security:spring-security-oauth2-jose,org.springframework:spring-webflux,org.springframework.boot:spring-boot-starter-webflux` returns the WebFlux path and none of the selected forbidden artifacts.
- `./mvnw -pl acceptance-tests -am -Dtest=ReqAuth002AcceptanceIT -Dsurefire.failIfNoSpecifiedTests=false test -Dstyle.color=never` passes the focused [ReqAuth002AcceptanceIT](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqAuth002AcceptanceIT.java) and its [production-path harness](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/LocalCredentialExchangeAcceptanceHarness.java): 1 scenario / 35 concrete Gherkin steps, 36 executions including one hook. The latest focused log SHA-256 is `b97e17776618d9c05196f7c9bbd1982f4ff79846269c903c3e48aa8b2cd93d87`. A fresh `./mvnw verify -Dstyle.color=never` passes all 26 reactor projects; its captured log SHA-256 is `cc446336d37eb468333736df14c7574ff8ee584a2a53aca7e1e1776ad804b5af` and reports 2,250 acceptance-test reports, zero failures, zero errors, and 2,202 skipped.

## Related ADRs
- [ADR 0001](0001-platform-and-product-architecture-constraints.md)
- [ADR 0003](0003-isolate-synchronous-repository-work-from-reactive-orchestration.md)
- [ADR 0004](0004-separate-metadata-and-git-storage-authority.md)
- [ADR 0005](0005-restrict-ssh-to-public-key-git-service-dispatch.md)
- [ADR 0011](0011-adopt-strict-webflux-hypermedia-and-problem-transport-boundary.md)
- [ADR 0012](0012-select-one-stateless-local-or-oidc-security-mode.md)
