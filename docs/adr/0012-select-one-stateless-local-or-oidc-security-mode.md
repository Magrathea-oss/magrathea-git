# ADR 0012 — Select one stateless LOCAL or OIDC security mode

## Status
Accepted

Architecture evidence state: Partially implementation-informed. This LATE evidence refresh leaves the Accepted decision unchanged. [REQ-AUTH-002 and REQ-AUTH-003](../../src/test/resources/features/stateless-local-and-oidc-security.feature) now provide implemented-and-validated production evidence for LOCAL credential exchange and stateless bearer admission. OIDC mode, fail-before-bind startup trust validation, and broader authorization remain planned.

## Context
Magrathea Git needs a secure default for a single self-hosted installation and an external identity-provider option without combining incompatible trust roots. A session-based browser login, disabled-security mode, or partially configured resource server would make authentication behavior dependent on deployment accidents rather than one explicit security contract.

OIDC identity tokens describe authentication to an OAuth client; they are not API access tokens. The API therefore needs a strict resource-server boundary, while local authentication needs a separate installation-bound token profile. Both modes must converge on immutable local principal identity and current server-side authorization rather than embedding mutable permissions in credentials.

## Decision
Configure exactly one case-sensitive mode: `LOCAL` or `OIDC`. `LOCAL` is the default. The modes are mutually exclusive in configuration and runtime behavior. There is no `NONE`, disabled-security, mixed local-plus-OIDC, session, cookie, trusting-forwarded-HTTP, or fallback mode.

The API is stateless. Every protected request presents a bearer access token, and the complete token profile is validated on every request before principal admission. Security context is request-scoped and non-persistent. Do not create an `HttpSession`, authentication cookie, refresh token, or server-side bearer-token session. After authentication, resolve an immutable local principal ID and authorize against current application and resource state. Token claims and hypermedia links do not grant repository actions; mutations are reauthorized at execution time.

### `LOCAL` mode

Bind to `127.0.0.1` by default. Cleartext HTTP is permitted only while every listener is bound to an IP loopback address. A hostname, wildcard address, private LAN address, or forwarded header does not make a listener loopback. Non-loopback service requires direct application TLS.

Require completed one-shot local-administrator initialization and valid installation data and signing-key permissions before protected traffic can be served. Accept only the installation-specific local bearer-token profile defined by ADR 0013. Reject external issuer and JWKS configuration so that external and local trust roots cannot be mixed.

### `OIDC` mode

Act only as an OAuth 2 resource server. Require one exact HTTPS issuer, one exact nonempty API audience, and a nonempty configured asymmetric algorithm allowlist whose default is `RS256,ES256`. Acquire metadata and JWKS over HTTPS from the configured issuer, require issuer metadata consistency, and bind validation to configured issuer, audience, algorithms, and issuer-owned keys.

Accept only signed JWT access tokens conforming to the RFC 9068 profile:

- exact header type `at+jwt` or `application/at+jwt`;
- required `iss`, `sub`, `aud`, `exp`, `client_id`, `iat`, and `jti` claims;
- exact configured issuer and expected audience;
- an allowlisted asymmetric algorithm and trusted issuer key;
- expiration and issued-at validation; and
- maximum `exp-iat` of 60 minutes by default, configurable only from 5 minutes through 24 hours, with clock skew of 30 seconds by default and configurable only from 0 through 60 seconds.

Reject a future `iat` beyond skew, an expired token, excessive token lifetime, `alg=none`, symmetric/asymmetric confusion, an unconfigured algorithm, an untrusted key, and every ID token even when its signature would otherwise validate. Unknown `kid` may cause only a bounded refresh from the configured issuer metadata/JWKS location. Never follow token-provided `jku` or `x5u`; unavailable, stale, or unverifiable keys fail closed.

Resolve external identity only by the exact case-sensitive `(iss, sub)` pair after standards-compliant JWT JSON decoding. Compare both values as exact Unicode scalar sequences; do not URI-normalize `iss` or Unicode-normalize either value. The pair maps to an operator-created immutable local principal ID. Do not auto-provision or link by `sub` alone, username, email, display name, groups, roles, or entitlements. A cryptographically valid but unmapped or inactive pair receives the same generic 403 used for a principal without global API admission. R1 authorization derives no grant from `scope`, `groups`, `roles`, or `entitlements`.

OIDC mode rejects local password login, local enrollment or recovery through the running service, and locally signed bearer tokens. The API does not run `oauth2Login()`, process authorization responses, issue external tokens, or accept ID tokens as bearer credentials.

### Startup and network boundary

Validate security configuration and installation state before binding any listener. Fail closed before network bind for:

- missing or unknown mode, mode text with incorrect case, or settings that enable or configure both trust modes;
- wildcard or non-loopback cleartext HTTP;
- non-loopback service with missing or unreadable direct TLS material, TLS below 1.2, or an unsupported key/certificate state;
- invalid issuer, audience, algorithm allowlist, token lifetime, or clock-skew bounds;
- failed issuer metadata consistency or initial HTTPS JWKS acquisition in `OIDC` mode;
- incomplete installation or local-administrator state in `LOCAL` mode;
- insecure installation data or private-key permissions, symlinked secret material, or a platform on which owner-only ACL enforcement is unsupported; and
- a configuration belonging to the inactive mode.

Direct application TLS is the first supported non-loopback trust boundary. Reverse-proxy TLS termination and trusted-forwarded-header policy are deferred.

## Consequences
Every deployment has one explicit authentication trust root, and every protected request is independently authenticated. `LOCAL` provides a safe loopback-first installation mode; `OIDC` provides strict interoperable access-token validation without turning the API into a login client or authorization server. Stable local principal IDs keep authorization independent of mutable identity claims.

Strict startup checks can make the service unavailable when issuer metadata, keys, TLS material, permissions, or installation state cannot be established. That is intentional fail-closed behavior. OIDC deployments must obtain provider-specific issuer, audience, RFC 9068 token profile, algorithm, lifetime, external-binding, certificate, and public-origin values before an OIDC or non-loopback slice can proceed.

The LOCAL slice now implements and validates credential exchange, token issuance, the bearer filter/decoder, durable immutable-principal resolution, and a request-scoped non-persistent security context. This evidence does not implement or validate OIDC, direct-TLS bootstrap, complete mode exclusivity and inactive-mode rejection before listener bind, signing-key rotation, recovery, or broader current-state authorization.

## Alternatives Considered
- A `NONE` or disabled-security mode: rejected because it creates an unauthenticated production path.
- Mixed `LOCAL` and `OIDC` authentication: rejected because ambiguous trust roots enable fallback and hidden-backdoor behavior.
- Server sessions, cookies, or persistent security contexts: rejected because the API contract requires per-request bearer-token validation.
- Accept OIDC ID tokens as API credentials: rejected because ID tokens target clients rather than this resource server.
- Dynamic or multiple issuers, opaque-token introspection, token exchange, or token-controlled key URLs: rejected from the first capability set to keep trust configuration exact and fail closed.
- `oauth2Login()` in the API: rejected because it is a browser relying-party/session boundary, not stateless resource-server behavior.
- Trust reverse-proxy headers for transport security in the first slice: deferred until a separate proxy trust and TLS-termination decision exists.

The first capability set does not include an OAuth authorization server or OpenID Provider, hosted login UI, BFF login, refresh tokens, logout blacklist, durable browser token storage, DPoP, mTLS sender-constrained tokens, local fallback in OIDC mode, claim-based auto-provisioning, or scope-to-action authorization.

## Evidence
Decision basis checked on 2026-07-16:

- `/home/paperboy/.llm-wiki/wiki/analyses/magrathea-git-api-and-authentication-decision-package.md`
- `/home/paperboy/.llm-wiki/wiki/concepts/stateless-oauth-resource-server-boundary.md`
- `/home/paperboy/.llm-wiki/wiki/concepts/jwt-access-token-identity-and-validation.md`
- `/home/paperboy/.llm-wiki/wiki/sources/webflux-hal-oidc-responsibility-boundaries.md`
- `/home/paperboy/.llm-wiki/wiki/sources/SRC-2026-07-16-008.md` — RFC 9068
- `/home/paperboy/.llm-wiki/wiki/sources/SRC-2026-07-16-011.md` — RFC 8725
- `/home/paperboy/.llm-wiki/wiki/sources/SRC-2026-07-16-015.md` — Spring Security reactive resource-server guidance

Implementation evidence refreshed and checked on 2026-07-17:

- For [REQ-AUTH-003](../../src/test/resources/features/stateless-local-and-oidc-security.feature), every successful or rejected credential-bearing request is a live-socket HTTP `GET /api` against the actual production Spring Boot WebFlux listener. The separate anonymous request with no Authorization header, `access_token` query parameter, or `access_token` cookie remains REQ-AUTH-002 discovery and does not invoke credential admission.
- The production [bearer converter and security chain](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java) route any Authorization/query/cookie credential presentation into admission, accept only the Authorization Bearer carrier, and reject query and cookie carriers. `NoOpServerSecurityContextRepository`, disabled HTTP Basic/form login/logout/request cache, and the acceptance check that a subsequent no-credential request remains anonymous provide evidence against a persistent context or alternate path.
- The production [current-key decoder](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/LocalAccessTokenDecoder.java) verifies a real ES256 signature against only the current installation P-256 public key and opaque `kid`. It requires exactly header set `{alg,typ,kid}` with `typ=magrathea-local-access+jwt` and exactly claim set `{iss,sub,aud,iat,nbf,exp,jti}`; exact installation issuer, one installation API audience, and canonical immutable-administrator UUID subject; integer dates with `nbf=iat`; exactly 900 seconds from `iat` to `exp`; 30-second future and expiry skew; and a canonical unpadded base64url `jti` decoding to at least 16 bytes. Missing, additional, malformed, non-current, wrong-signature, wrong-algorithm, and role/permission/scope-grant variants fail before admission.
- The production [authentication manager](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalBearerAuthenticationManager.java) resolves a validated subject through the application port and durable SQLite current-principal lookup before creating an authority-free request principal. The acceptance harness deletes the active login binding and proves the same otherwise-valid token is then rejected with the generic `application/problem+json` 401 and `WWW-Authenticate: Bearer` response.
- Signature/profile work runs on the bounded `local-access-validation-*` scheduler; SQLite principal resolution runs on the separate bounded `local-login-sqlite-*` scheduler. This is not REQ-REACTIVE-001 saturation or event-loop-availability evidence.
- `./mvnw -pl acceptance-tests -am -Dtest=ReqAuth001AcceptanceTest,ReqAuth002AcceptanceIT,ReqAuth003AcceptanceIT -Dsurefire.failIfNoSpecifiedTests=false test -Dstyle.color=never` passes the REQ-AUTH-001/002 regressions and all 12/12 REQ-AUTH-003 examples: 168 concrete Gherkin steps / 180 executions including hooks. `./mvnw verify -Dstyle.color=never` then passes all 26 projects with 2,250 acceptance-test reports and zero failures or errors.
- The selected strict runtime dependency tree contains Spring WebFlux, OAuth2 Resource Server, and JOSE but no Spring MVC, Jakarta/Javax Servlet API, OAuth client, or OAuth authorization server. [ARC42 chapter 9](../arc42/09-architecture-decisions.adoc) was reread but remains owned by the ARC42 workflow.
- Explicit gaps remain: fail-before-bind startup and trust validation under `REQ-SEC-001`; reactive saturation under `REQ-REACTIVE-001`; OIDC admission under `REQ-AUTH-004`; and offline recovery under `REQ-AUTH-005`.

## Related ADRs
- [ADR 0001](0001-platform-and-product-architecture-constraints.md)
- [ADR 0003](0003-isolate-synchronous-repository-work-from-reactive-orchestration.md)
- [ADR 0004](0004-separate-metadata-and-git-storage-authority.md)
- [ADR 0005](0005-restrict-ssh-to-public-key-git-service-dispatch.md)
- [ADR 0011](0011-adopt-strict-webflux-hypermedia-and-problem-transport-boundary.md)
- [ADR 0013](0013-enroll-and-recover-the-local-administrator-offline.md)
