# ADR 0012 — Select one stateless LOCAL or OIDC security mode

## Status
Accepted

Architecture evidence state: Implementation-informed for the named security slices. This LATE evidence refresh leaves the Accepted decision unchanged. [REQ-AUTH-002 through REQ-AUTH-005](../../src/test/resources/features/stateless-local-and-oidc-security.feature) provide implemented-and-validated production evidence for LOCAL credential exchange, LOCAL and OIDC stateless bearer admission, and the bounded offline LOCAL recovery and fail-closed runtime boundary described below. [REQ-SEC-001 and REQ-REACTIVE-001](../../src/test/resources/features/stateless-local-and-oidc-security.feature) now also provide implemented-and-validated evidence: REQ-SEC-001's 12-row validator matrix plus a real production startup-refusal case, and REQ-REACTIVE-001's three-work-type held-work/event-loop/saturation boundary. The current startup hook rejects `NONE` plus cleartext `0.0.0.0` before HTTP bind; Java 21 packaged LOCAL loopback API+SSH behavior is recorded in the R-101 report. `OidcPreBindValidator` checks URI/audience/host consistency but does not fetch OIDC metadata/JWKS before bind. Normal signing-key rotation policy, external-binding enrollment operations, broader current-state authorization, and broader operations/cancellation/load evidence remain planned.

## Context
Magrathea Git needs a secure default for a single self-hosted installation and an external identity-provider option without combining incompatible trust roots. A session-based browser login, disabled-security mode, or partially configured resource server would make authentication behavior dependent on deployment accidents rather than one explicit security contract.

OIDC identity tokens describe authentication to an OAuth client; they are not API access tokens. The API therefore needs a strict resource-server boundary, while local authentication needs a separate installation-bound token profile. Both modes must converge on immutable local principal identity and current server-side authorization rather than embedding mutable permissions in credentials.

## Decision
Configure exactly one case-sensitive mode: `LOCAL` or `OIDC`. `LOCAL` is the default. The modes are mutually exclusive in configuration and runtime behavior. There is no `NONE`, disabled-security, mixed local-plus-OIDC, session, cookie, trusting-forwarded-HTTP, or fallback mode.

ADR-0018 adds one explicitly enabled, separately acknowledged single-operator open-web
posture for development. It shares LOCAL identity custody and current grant authorization,
but does not compose credential exchange or bearer admission. It is never a missing-mode
fallback and cannot be combined with enabled LOCAL bearer or OIDC authentication.
`REQ-AUTH-007` and `REQ-SEC-003` validate this bounded exception; see
[open-development evidence](../reports/open-development-web-access.md).

The API is stateless. In the authenticated postures, every protected request presents a bearer access token, and the complete token profile is validated on every request before principal admission. Security context is request-scoped and non-persistent. Do not create an `HttpSession`, authentication cookie, refresh token, or server-side bearer-token session. After authentication, resolve an immutable local principal ID and authorize against current application and resource state. Token claims and hypermedia links do not grant repository actions; mutations are reauthorized at execution time.

### `LOCAL` mode

Bind to `127.0.0.1` by default. Cleartext HTTP is permitted only while every listener is bound to an IP loopback address. A hostname, wildcard address, private LAN address, or forwarded header does not make a listener loopback. Non-loopback service requires direct application TLS.

Require completed one-shot local-administrator initialization and valid installation data and signing-key permissions before protected traffic can be served. The live LOCAL runtime acquires the owner-only installation lock before assembling identity components and holds it for the complete application-context lifecycle; the packaged offline recovery command therefore cannot run while that runtime is live. Refuse runtime startup when a durable recovery intent, prepared replacement key, or SQLite recovery residue shows that recovery is incomplete. Accept only the installation-specific local bearer-token profile defined by ADR 0013. Reject external issuer and JWKS configuration so that external and local trust roots cannot be mixed.

### `OIDC` mode

Act only as an OAuth 2 resource server. Require one exact HTTPS issuer, one exact nonempty API audience, and a nonempty configured asymmetric algorithm allowlist whose default is `RS256,ES256`. Acquire metadata and JWKS over certificate-validated HTTPS from the configured issuer, require exact issuer metadata consistency and an HTTPS issuer-owned JWKS location, and bind validation to configured issuer, audience, algorithms, and issuer-owned keys. Bound each metadata or JWKS exchange to a 2-second connect timeout, one 3-second response deadline including TLS and body, and a 256-KiB decoded body.

Accept only signed JWT access tokens conforming to the RFC 9068 profile:

- exact header type `at+jwt` or `application/at+jwt`
- required `iss`, `sub`, `aud`, `exp`, `client_id`, `iat`, and `jti` claims
- exact configured issuer and expected audience
- an allowlisted asymmetric algorithm and trusted issuer key, rejecting RSA keys below 2048 bits and requiring P-256 for ES256
- expiration and issued-at validation; and
- maximum `exp-iat` of 60 minutes by default, configurable only from 5 minutes through 24 hours, with clock skew of 30 seconds by default and configurable only from 0 through 60 seconds.

Reject a future `iat` beyond skew, an expired token, excessive token lifetime, `alg=none`, symmetric/asymmetric confusion, an unconfigured algorithm, an untrusted key, and every ID token even when its signature would otherwise validate. Cache metadata and JWKS for no more than 15 minutes and never use either after expiry. Coalesce concurrent acquisition or refresh work for the issuer. An unknown `kid` may cause at most one refresh per request from the configured issuer metadata/JWKS location, and issuer refresh attempts, including failures, are throttled to one in 10 seconds. Never follow or retrieve token-provided `jku` or `x5u`; unavailable, stale, or unverifiable keys fail closed.

Resolve external identity only by the exact case-sensitive `(iss, sub)` pair after standards-compliant JWT JSON decoding. Compare both values as exact Unicode scalar sequences; do not URI-normalize `iss` or Unicode-normalize either value. A current durable active pair maps to an operator-created immutable local principal UUID. Do not auto-provision or link by `sub` alone, username, email, display name, groups, roles, or entitlements. A malformed or invalid token receives one generic no-store 401 with a Bearer challenge. A cryptographically valid but unmapped or inactive pair receives the same generic no-store 403 used for a principal without global API admission; either denial leaves principal and binding state unchanged. R1 authorization derives no grant from `scope`, `groups`, `roles`, or `entitlements`.

OIDC mode assembles no LOCAL password, bootstrap, credential-exchange, recovery, or signing-token route and rejects locally signed bearer tokens. It creates no session or cookie security context. The API does not run `oauth2Login`, process authorization responses, issue external tokens, or accept ID tokens as bearer credentials.

### Startup and network boundary

Validate security configuration and installation state before binding any listener. Fail closed before network bind for:

- missing or unknown mode, mode text with incorrect case, or settings that enable or configure both trust modes
- wildcard or non-loopback cleartext HTTP
- non-loopback service with missing or unreadable direct TLS material, TLS below 1.2, or an unsupported key/certificate state
- invalid issuer, audience, algorithm allowlist, token lifetime, or clock-skew bounds
- failed issuer metadata consistency or initial HTTPS JWKS acquisition in `OIDC` mode
- incomplete installation or local-administrator state in `LOCAL` mode, including recovery intent, prepared-key, or SQLite recovery residue
- insecure installation data or private-key permissions, symlinked secret material, or a platform on which owner-only ACL enforcement is unsupported; and
- a configuration belonging to the inactive mode.

Direct application TLS is the first supported non-loopback trust boundary. Reverse-proxy TLS termination and trusted-forwarded-header policy are deferred.

## Consequences
Every deployment has one explicit authentication trust root, and every protected request is independently authenticated. `LOCAL` provides a safe loopback-first installation mode; `OIDC` provides strict interoperable access-token validation without turning the API into a login client or authorization server. Stable local principal IDs keep authorization independent of mutable identity claims.

Strict startup checks can make the service unavailable when issuer metadata, keys, TLS material, permissions, or installation state cannot be established. That is intentional fail-closed behavior. OIDC deployments must obtain provider-specific issuer, audience, RFC 9068 token profile, algorithm, lifetime, external-binding, certificate, and public-origin values before an OIDC or non-loopback slice can proceed.

The LOCAL slice implements and validates credential exchange, token issuance, the bearer filter/decoder, durable immutable-principal resolution, and a request-scoped non-persistent security context. The OIDC slice now implements and validates live-socket resource-server admission using real trusted HTTPS metadata/JWKS acquisition, the exact configured RFC 9068 profile, and read-only durable active `(iss, sub)` binding resolution to an immutable internal UUID. It also validates generic 401 handling for malformed or invalid credentials, uniform 403 handling without mutation for inactive or unmapped pairs, and the absence of LOCAL routes, session/cookie persistence, OAuth client login, and claim-derived grants in the assembled OIDC runtime.

REQ-AUTH-005 additionally implements and validates the packaged stopped-service LOCAL recovery boundary, full-lifecycle installation locking, incomplete-recovery refusal before listener bind, old-token invalidation, and the continued absence of online recovery routes. The detailed credential, P-256 replacement, crash-resume, audit, and non-leakage evidence is recorded in ADR 0013.

`REQ-SEC-001` separately implements and validates its 12-row exact-mode/transport/TLS/OIDC validator matrix plus one real production failure-before-bind scenario. The production hook also passes a Java 21 LOCAL loopback packaged runtime. The pre-bind OIDC validator currently checks HTTPS URI shape, audience, and host consistency only; live metadata/JWKS acquisition before bind, successful non-loopback TLS deployment, and broader operations remain unvalidated. `REQ-REACTIVE-001` separately implements and validates its declared three held-work executor, same-event-loop heartbeat, controlled queue-exhaustion, and safe-completion cases. These bounded requirements do not establish broader deployment/TLS operations or generalized cancellation/load/capacity behavior. Normal signing-key rotation, broader current-state authorization, and operational external-binding enrollment remain gaps; operator preparation of the binding database is acceptance-fixture setup, not an enrollment UI or CLI.

## Alternatives Considered
- A `NONE` or disabled-security mode: rejected because it creates an unauthenticated production path.
- Mixed `LOCAL` and `OIDC` authentication: rejected because ambiguous trust roots enable fallback and hidden-backdoor behavior.
- Server sessions, cookies, or persistent security contexts: rejected because the API contract requires per-request bearer-token validation.
- Accept OIDC ID tokens as API credentials: rejected because ID tokens target clients rather than this resource server.
- Dynamic or multiple issuers, opaque-token introspection, token exchange, or token-controlled key URLs: rejected from the first capability set to keep trust configuration exact and fail closed.
- `oauth2Login` in the API: rejected because it is a browser relying-party/session boundary, not stateless resource-server behavior.
- Trust reverse-proxy headers for transport security in the first slice: deferred until a separate proxy trust and TLS-termination decision exists.

The first capability set does not include an OAuth authorization server or OpenID Provider, hosted login UI, BFF login, refresh tokens, logout blacklist, durable browser token storage, DPoP, mTLS sender-constrained tokens, local fallback in OIDC mode, claim-based auto-provisioning, or scope-to-action authorization.

## Evidence
Decision basis checked on 2026-07-16:

- API and authentication decision package analysis (internal)
- stateless OAuth resource-server boundary (internal)
- JWT access-token identity and validation (internal)
- WebFlux HAL OIDC responsibility boundaries (internal)
- RFC 9068 (primary source)
- RFC 8725 (primary source)
- Spring Security reactive resource-server guidance (primary source)

Implementation evidence refreshed and checked on 2026-07-17:

- For [REQ-AUTH-003](../../src/test/resources/features/stateless-local-and-oidc-security.feature), every successful or rejected credential-bearing request is a live-socket HTTP `GET /api` against the actual production Spring Boot WebFlux listener. The separate anonymous request with no Authorization header, `access_token` query parameter, or `access_token` cookie remains REQ-AUTH-002 discovery and does not invoke credential admission.
- The production [bearer converter and security chain](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java) route any Authorization/query/cookie credential presentation into admission, accept only the Authorization Bearer carrier, and reject query and cookie carriers. `NoOpServerSecurityContextRepository`, disabled HTTP Basic/form login/logout/request cache, and the acceptance check that a subsequent no-credential request remains anonymous provide evidence against a persistent context or alternate path.
- The production [current-key decoder](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/LocalAccessTokenDecoder.java) verifies a real ES256 signature against only the current installation P-256 public key and opaque `kid`. It requires exactly header set `{alg,typ,kid}` with `typ=magrathea-local-access+jwt` and exactly claim set `{iss,sub,aud,iat,nbf,exp,jti}`; exact installation issuer, one installation API audience, and canonical immutable-administrator UUID subject; integer dates with `nbf=iat`; exactly 900 seconds from `iat` to `exp`; 30-second future and expiry skew; and a canonical unpadded base64url `jti` decoding to at least 16 bytes. Missing, additional, malformed, non-current, wrong-signature, wrong-algorithm, and role/permission/scope-grant variants fail before admission.
- The production [authentication manager](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalBearerAuthenticationManager.java) resolves a validated subject through the application port and durable SQLite current-principal lookup before creating an authority-free request principal. The acceptance harness deletes the active login binding and proves the same otherwise-valid token is then rejected with the generic `application/problem+json` 401 and `WWW-Authenticate: Bearer` response.
- Signature/profile work runs on the bounded `local-access-validation-*` scheduler; SQLite principal resolution runs on the separate bounded `local-login-sqlite-*` scheduler. This REQ-AUTH-003 slice is not itself REQ-REACTIVE-001 saturation or event-loop-availability current REQ-REACTIVE-001 provides that evidence separately for its three declared blocking-work types.

### REQ-AUTH-004 — implemented and validated

- All admitted and rejected OIDC bearer cases use real live-socket HTTP `GET /api` requests through the actual production Spring Boot WebFlux listener. The [OIDC security assembly](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OidcAuthenticationConfiguration.java) permits only the server-created bound-principal authority, uses `NoOpServerSecurityContextRepository`, and does not assemble the LOCAL credential adapter/routes, session-backed context, or OAuth client login.
- The production [trusted issuer client](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/TrustedOidcIssuerClient.java) acquires discovery metadata and JWKS through real HTTPS authenticated by the configured owner-only trust store. It requires exact metadata-issuer consistency and an HTTPS issuer-host-owned JWKS URI. The [acceptance harness](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/OidcBearerAdmissionAcceptanceHarness.java) validates a 2-second connect timeout, one 3-second response deadline including TLS and body, and a 256-KiB decoded-body limit for both metadata and JWKS.
- Metadata and JWKS cache entries expire no later than 15 minutes. Exact-expiry tests fetch changed data, and failed over-expiry fetches return no stale keys. Concurrent unknown-`kid` calls share one in-flight refresh. Refresh attempts, including failures, are throttled to one per issuer in 10 seconds; an individual request causes no more than one refresh. Only configured issuer metadata/JWKS is contacted, with zero retrievals from token-provided `jku` and `x5u` trap URLs.
- The production [decoder](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/OidcAccessTokenDecoder.java) accepts only signed compact RFC 9068 access tokens with exact `typ=at+jwt` or `typ=application/at+jwt`, configured RS256 or ES256, a matching current issuer-owned key, and RSA modulus size of at least 2048 bits or P-256 for ES256. It requires `iss`, `sub`, `aud`, `exp`, `client_id`, `iat`, and `jti`; `client_id` and `jti` are nonempty strings; issuer comparison and configured audience matching are exact; `iat` may be at most 30 seconds in the future; `exp-iat` must be positive and at most 60 minutes; and expiry is accepted through the configured 30-second skew.
- Acceptance admits five profiles: all four RS256/ES256 and `at+jwt`/`application/at+jwt` combinations plus one otherwise valid token expired by 29 seconds. It rejects wrong issuer case, trailing slash, and URI-equivalent spelling; wrong audience; each missing required claim; empty `client_id`/`jti`; future `iat`; nonpositive or excessive lifetime; expiry beyond skew; unsigned, HS256, foreign-signature, issuer-owned 1024-bit RSA, and ID-token profiles; and an unknown key after one controlled refresh.
- The decoded exact `(iss, sub)` is carried by [ExternalSubjectKey](../../identity-access-domain/src/main/java/works/magrathea/git/identity/access/domain/ExternalSubjectKey.java) without case folding, URI normalization, or Unicode normalization. The read-only [SQLite repository](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/SqliteExternalPrincipalBindingRepository.java) compares both UTF-8 values byte-exactly and resolves only a durable active pair to its immutable internal UUID. Lowercase `å`, canonically equivalent decomposed `A` plus combining ring, an unmapped claim-rich subject, and an inactive subject all receive the same generic no-store 403, without a Bearer challenge or durable mutation.
- Malformed or profile-invalid bearer credentials receive the same generic no-store `application/problem+json` 401 and `WWW-Authenticate: Bearer`; binding resolution occurs only after successful decoding. The authentication object exposes only the resolved UUID and one server-created binding authority, or an opaque authority-free no-admission marker. Username, email, display name, group, role, scope, entitlement, and other token claims create no principal, binding, or grant.
- `./mvnw -pl acceptance-tests -am -Dtest=ReqAuth001AcceptanceTest,ReqAuth002AcceptanceIT,ReqAuth003AcceptanceIT,ReqAuth004AcceptanceIT -Dsurefire.failIfNoSpecifiedTests=false test -Dstyle.color=never` passes all regressions and 7/7 REQ-AUTH-004 examples. REQ-AUTH-004 executes 147 concrete Gherkin steps plus 7 hooks = 154 executions; the Maven selection reports 300 tests, zero failures, zero errors, and 279 skipped. Captured log :.
- `./mvnw -pl bootstrap-application dependency:tree -Dscope=test -Dstyle.color=never -Dincludes=org.springframework:spring-webmvc,jakarta.servlet:jakarta.servlet-api,javax.servlet:javax.servlet-api,org.springframework.boot:spring-boot-starter-web,org.springframework.security:spring-security-oauth2-client,org.springframework.boot:spring-boot-starter-oauth2-client,org.springframework.security:spring-security-oauth2-authorization-server,org.springframework.boot:spring-boot-starter-oauth2-authorization-server,org.springframework.security:spring-security-oauth2-resource-server,org.springframework.security:spring-security-oauth2-jose,org.springframework:spring-webflux,org.springframework.boot:spring-boot-starter-webflux` reports WebFlux, OAuth2 Resource Server, and JOSE only from that selected set: no Spring MVC, Jakarta/Javax Servlet API, OAuth client, or OAuth authorization server. Captured log :.
- `./mvnw verify -Dstyle.color=never` passes all 26 reactor projects with 2,250 acceptance-test reports, zero failures, zero errors, and 2,202 skipped; the same run passes `ExternalSubjectKeySpec` 1/1. Captured log :.

### REQ-AUTH-005 — implemented and validated

- The packaged [LOCAL administrator command](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAdminCommand.java) dispatches exact `local-admin recover --data-dir... --secret-stdin` input through stdin and the exact no-flag form through `ConsoleSecretSource`, before and instead of web startup. The [offline session](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/OfflineLocalAdministratorRecoverySession.java) owns the installation lock for the complete operation.
- The production [LOCAL runtime assembly](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java) acquires that same owner-only installation lock before identity beans and holds it through context shutdown. A separate JVM cannot acquire it while a real live-socket runtime is serving, and a packaged recovery attempt is refused without changing installation bytes. The production [recovery-state check](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/LocalAdministratorRecoveryState.java) rejects an intent, prepared key, or SQLite journal/WAL/shared-memory residue before the listener binds.
- After completed recovery, a fresh production LOCAL runtime rejects the predecessor token with the generic no-store 401 and Bearer challenge. Real live-socket discovery followed by JSON exchanges rejects the old credential with the generic 401 and accepts the replacement credential; its ES256 token carries the new current opaque `kid`. Functional and annotated production mappings contain no recovery or password-reset route, and method-appropriate candidate probes are indistinguishable from an unmapped control without mutation.
- `./mvnw -pl acceptance-tests -am -Dtest=ReqAuth005AcceptanceIT -Dsurefire.failIfNoSpecifiedTests=false test -Dstyle.color=never` passes the selected authoritative scenario with 26/26 concrete steps; the Surefire report records 158 discovered tests, 157 skipped by selection, zero failures, and zero errors. The current `./mvnw verify -Dstyle.color=never` evidence passes all 26 reactor projects with 2,250 acceptance-test reports, zero failures, and zero errors.
- [ARC42 chapter 9](../arc42/09-architecture-decisions.adoc) was reread but remains owned by the ARC42 workflow. At the dated 2026-07-17 evidence checkpoint, complete fail-before-bind mode/transport validation and reactive saturation remained gaps; that checkpoint is retained as historical context rather than current status.
- Current status checked on 2026-08-02 at full: the authoritative feature and the current [`ReqSec001AcceptanceTest`](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqSec001AcceptanceTest.java) and [`ReqReactive001AcceptanceTest`](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqReactive001AcceptanceTest.java) Surefire reports record 12/12 and 3/3 active examples respectively, with zero failures and zero errors. This implements and validates those requirements only at the declared boundaries above. Broader deployment/TLS operations, generalized cancellation and load/capacity evidence, normal signing-key rotation, and an operational UI or CLI for external-binding enrollment remain gaps.

## Related ADRs
- [ADR 0001](0001-platform-and-product-architecture-constraints.md)
- [ADR 0003](0003-isolate-synchronous-repository-work-from-reactive-orchestration.md)
- [ADR 0004](0004-separate-metadata-and-git-storage-authority.md)
- [ADR 0005](0005-restrict-ssh-to-public-key-git-service-dispatch.md)
- [ADR 0011](0011-adopt-strict-webflux-hypermedia-and-problem-transport-boundary.md)
- [ADR 0013](0013-enroll-and-recover-the-local-administrator-offline.md)

### External identity administration

The OS owner manages the current external binding with the packaged `oidc-binding` command. An exact pair keeps its assigned UUID across disable and restore. The OIDC reader checks current state on every request. Code Review and Namespace Catalog retain responsibility for their resource permissions. [Operator workflow and evidence](../reports/external-reviewer-identity.md).
