# ADR 0011 — Adopt a strict WebFlux hypermedia and problem transport boundary

## Status
Accepted

Architecture evidence state: Partially implementation-informed. This LATE evidence refresh leaves the Accepted decision unchanged. [REQ-AUTH-002 through REQ-AUTH-004](../../src/test/resources/features/stateless-local-and-oidc-security.feature) now provide implemented-and-validated evidence for the LOCAL discovery and credential-exchange slices and the LOCAL and OIDC bearer-admission transport slices. The broader API contract and operational behavior remain partial.

## Context
Magrathea Git needs one discoverable HTTP API contract without moving domain rules, authorization policy, or blocking work into inbound adapters. The contract must remain compatible with the reactive orchestration selected by ADR 0001 and the blocking-work isolation required by ADR 0003.

HAL provides a familiar JSON convention for links and embedded representations, but its last Internet-Draft expired. Its media-type status must not be overstated. Problem responses need one stable, safe structure, and Jakarta Validation needs a narrow responsibility that does not duplicate domain or application policy.

## Decision
Use Spring WebFlux and Reactor as the only HTTP runtime. Do not introduce the Servlet API, Spring MVC runtime, `HttpSession`, blocking controller or adapter code, or `.block()` in production request paths. Inbound adapters follow `extract -> delegate -> response`; synchronous Argon2, key, filesystem, SQLite, Git, and similar work crosses explicit dedicated bounded scheduler and queue boundaries as required by ADR 0003. Prefer a thin HAL representation assembler if a framework HATEOAS dependency would import MVC or lacks the required WebFlux behavior.

Expose `/api` as the discovery entry point. Successful resource representations use `application/hal+json`, with `_links` and optional `_embedded` according to the documented HAL shape. **`application/hal+json` is an adopted/documented convention and is NOT currently IANA-registered (checked 2026-07-16).** HAL's cited Internet-Draft is expired and is not an IETF standard. RFC 8288 Web Linking semantics nevertheless apply, and relation tokens use the IANA Link Relation Types registry where their semantics fit. Magrathea-specific relations are URI relation names of the form `urn:magrathea-git:rel:<kebab-case-name>`, not custom bare tokens.

Clients begin at `/api` and follow links rather than treating paths outside that entry point as a promised construction scheme. A returned resource includes `self`. Safe navigation and mutation links are emitted only when the current principal may presently attempt them under current resource state and policy. Links are advisory affordances, not authorization grants. Omission does not replace server-side authorization, and every followed request is authenticated and authorized again; mutations are reauthorized against current state at execution time. `_embedded` is a representation optimization, not canonical resource authority.

Represent API errors as RFC 9457 `application/problem+json`. Use stable problem type identifiers `urn:magrathea-git:problem:<code>` and an opaque correlation-only `instance` of the form `urn:uuid:<correlation-id>`. Keep titles, status mappings, and safe extension shapes deterministic. Do not expose stack traces, database or Git paths, hashes, token or key material, account existence, rejected secret values, or internal authorization reasoning.

Apply these disclosure and status boundaries:

- missing or invalid authentication returns a generic 401 with a standards-compliant `WWW-Authenticate` challenge;
- a valid admitted principal denied a non-concealed global operation receives 403;
- absent and unreadable repository, group, and other concealed resources use the same 404 problem type, title, and body shape;
- malformed JSON, body-size or JSON type failures, and transport-shape violations use 400;
- syntactically valid input rejected by a domain invariant normally uses 422; and
- current-state, precondition, or uniqueness conflicts normally use 409.

Restrict Jakarta Validation 3.1 to transport DTO shape: requiredness, lexical syntax, lengths, bounded collection cardinality, container elements, and pure cascaded shape. Validation entries use a safe RFC 9457 extension `errors[{pointer,code,message}]`. Validators are deterministic, bounded, side-effect free, and perform no repository or service calls, blocking, authentication, authorization, uniqueness checks, or domain-state decisions. Domain constructors and policies own invariants; application and domain command boundaries own state-dependent checks and authorization; persistence constraints remain last-resort integrity controls whose diagnostics never escape.

## Consequences
The API has one reactive transport model, a discoverable link contract, a consistent safe error contract, and an explicit division between transport validation, domain meaning, state conflicts, and security policy. Clients can evolve by following authorized links without receiving a promise that link presence grants access.

Representation assembly and problem mapping require deliberate consistency. Every mutation still incurs current authorization and precondition checks. REQ-AUTH-003 validates the LOCAL bearer-admission security filter over live-socket production WebFlux requests and validates bounded token-signature/profile work and SQLite principal resolution. REQ-AUTH-004 now validates the corresponding OIDC admission boundary over the live production WebFlux socket: valid exact bindings reach `/api`, malformed or invalid credentials receive one generic no-store problem 401 with a Bearer challenge, and valid inactive or unmapped bindings receive one uniform no-store problem 403 without identity-state mutation. Neither slice validates scheduler saturation, controlled overload, or event-loop availability; those remain explicit [REQ-REACTIVE-001](../../src/test/resources/features/stateless-local-and-oidc-security.feature) gaps.

The implementation evidence is limited to the named authentication slices. Broader routes, DTO validation, authorized hypermedia affordances, mutation reauthorization, concealment mappings, and `REQ-API-001..003` remain outside this evidence boundary.

## Alternatives Considered
- Spring MVC or a mixed MVC/WebFlux runtime: rejected because it weakens the strict reactive boundary and introduces ambiguous threading and session behavior.
- Treat HAL or `application/hal+json` as an IETF/IANA standard: rejected because the HAL draft expired and the exact media type was absent from the IANA registry when checked on 2026-07-16.
- Return path-oriented JSON without discovery links: rejected because clients would have to construct and couple themselves to non-promised routes.
- Treat emitted links as authorization capabilities: rejected because links can become stale and cannot replace execution-time authorization.
- Put domain, uniqueness, repository, or authorization checks in Jakarta validators: rejected because validators must remain bounded transport-shape checks.
- Return framework exception payloads or RFC 7807-specific behavior: rejected in favor of the current RFC 9457 contract and controlled disclosure.

The first capability set does not include HAL Forms, CURIEs, templated links, JSON:API, custom bare relation tokens, automatic client path construction, or canonical authority derived from `_embedded` content. Servlet/MVC compatibility and I/O or domain rules inside validators are also non-goals.

## Evidence
Decision basis checked on 2026-07-16:

- `/home/paperboy/.llm-wiki/wiki/analyses/magrathea-git-api-and-authentication-decision-package.md`
- `/home/paperboy/.llm-wiki/wiki/concepts/hal-web-linking-contract.md`
- `/home/paperboy/.llm-wiki/wiki/concepts/authorized-hypermedia-affordances.md`
- `/home/paperboy/.llm-wiki/wiki/concepts/rfc-9457-api-problem-details.md`
- `/home/paperboy/.llm-wiki/wiki/concepts/jakarta-validation-transport-boundary.md`
- `/home/paperboy/.llm-wiki/wiki/sources/SRC-2026-07-16-001.md` — RFC 8288
- `/home/paperboy/.llm-wiki/wiki/sources/SRC-2026-07-16-002.md` — IANA Link Relation Types registry
- `/home/paperboy/.llm-wiki/wiki/sources/SRC-2026-07-16-029.md` — IANA Media Types registry observation
- `/home/paperboy/.llm-wiki/wiki/sources/SRC-2026-07-16-030.md` — expired JSON HAL Internet-Draft status

Implementation evidence refreshed and checked on 2026-07-17:

- The production [security assembly](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java) remains WebFlux-only and uses `NoOpServerSecurityContextRepository`. A no-credential live-socket `GET /api` remains anonymous REQ-AUTH-002 HAL discovery. Any presented Authorization, `access_token` query, or `access_token` cookie credential enters admission; only an Authorization Bearer token is an accepted carrier.
- The [REQ-AUTH-003 live-socket harness](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/LocalBearerAdmissionAcceptanceHarness.java) sends successful and rejected HTTP requests to the actual production Spring Boot WebFlux listener. A valid bearer reaches the production `/api` handler; rejected credentials receive one generic no-store `application/problem+json` 401 with `WWW-Authenticate: Bearer`. A later no-credential request remains anonymous and byte-equivalent to the original discovery response, providing request-scoped, non-persistent-context evidence.
- Blocking token signature/profile validation runs on the finite `local-access-validation-*` scheduler in the production [decoder](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/LocalAccessTokenDecoder.java). Durable current-principal lookup runs on the separately bounded `local-login-sqlite-*` scheduler in the production [SQLite repository](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/SqliteLocalCredentialExchangeRepository.java). This establishes bounded scheduling configuration and observed functional use, not saturation behavior.
- The [REQ-AUTH-004 live-socket harness](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/OidcBearerAdmissionAcceptanceHarness.java) sends all admitted and rejected OIDC bearer requests to the actual production Spring Boot WebFlux listener. The production [OIDC security assembly](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OidcAuthenticationConfiguration.java) is stateless, retains no security context, exposes only its authenticated `GET /api` route, and does not assemble the LOCAL credential route, a session/cookie context, or OAuth client login.
- The production [issuer client](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/TrustedOidcIssuerClient.java) obtains exact discovery metadata and issuer-owned JWKS only through certificate-validated HTTPS. Acceptance validates the 2-second connect, 3-second response, and 256-KiB decoded-body bounds; cache expiry at no more than 15 minutes with no stale-key use; coalesced concurrent refresh; a 10-second throttle including failed refreshes; and zero retrieval of token-provided `jku` or `x5u` URLs.
- The production [OIDC decoder](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/OidcAccessTokenDecoder.java), [authentication manager](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OidcBearerAuthenticationManager.java), and durable [binding repository](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/SqliteExternalPrincipalBindingRepository.java) admit only a completely validated token followed by the current active exact external-subject binding. An admitted request carries only the server-created binding authority; no token claim becomes a grant. Invalid-token 401 responses are uniform, and inactive/unmapped 403 responses are uniform and leave the durable binding snapshot unchanged.
- `./mvnw -pl acceptance-tests -am -Dtest=ReqAuth001AcceptanceTest,ReqAuth002AcceptanceIT,ReqAuth003AcceptanceIT,ReqAuth004AcceptanceIT -Dsurefire.failIfNoSpecifiedTests=false test -Dstyle.color=never` passes the REQ-AUTH-001/002/003 regressions and all 7/7 REQ-AUTH-004 examples. REQ-AUTH-004 executes 147 concrete Gherkin steps plus 7 hooks = 154 executions; the Maven selection reports 300 tests, zero failures, zero errors, and 279 skipped. Captured log SHA-256: `3c2899bbcebb25de54799cbbd724ecc038334e54369b2b2326d928abe4906e91`.
- `./mvnw -pl bootstrap-application dependency:tree -Dscope=test -Dstyle.color=never -Dincludes=org.springframework:spring-webmvc,jakarta.servlet:jakarta.servlet-api,javax.servlet:javax.servlet-api,org.springframework.boot:spring-boot-starter-web,org.springframework.security:spring-security-oauth2-client,org.springframework.boot:spring-boot-starter-oauth2-client,org.springframework.security:spring-security-oauth2-authorization-server,org.springframework.boot:spring-boot-starter-oauth2-authorization-server,org.springframework.security:spring-security-oauth2-resource-server,org.springframework.security:spring-security-oauth2-jose,org.springframework:spring-webflux,org.springframework.boot:spring-boot-starter-webflux` reports WebFlux, OAuth2 Resource Server, and JOSE only from that selected set: no Spring MVC, Jakarta/Javax Servlet API, OAuth client, or OAuth authorization server. Captured log SHA-256: `73b769a9e247d8b563076e3cadc9040784477c0f2e7d1254e5761516dad3d10e`.
- `./mvnw verify -Dstyle.color=never` passes all 26 reactor projects with 2,250 acceptance-test reports, zero failures, zero errors, and 2,202 skipped. The same run passes the focused `ExternalSubjectKeySpec` 1/1. Captured log SHA-256: `040568fe61b8322e6edbbf49a4b769b28b6894d4dc140e5ba4caba45dc31fdef`.
- [ARC42 chapter 9](../arc42/09-architecture-decisions.adoc) was reread for lifecycle and evidence consistency. Its owner-maintained index is not changed by this ADR-body refresh. Complete pre-bind mode and TLS startup validation (`REQ-SEC-001`), reactive saturation (`REQ-REACTIVE-001`), and recovery (`REQ-AUTH-005`) remain explicit gaps. The operational UI or CLI for external-binding enrollment is also absent; REQ-AUTH-004 validates read-only admission from operator-prepared durable bindings, not their provisioning workflow.

## Related ADRs
- [ADR 0001](0001-platform-and-product-architecture-constraints.md)
- [ADR 0002](0002-organize-as-co-deployed-bounded-contexts.md)
- [ADR 0003](0003-isolate-synchronous-repository-work-from-reactive-orchestration.md)
- [ADR 0004](0004-separate-metadata-and-git-storage-authority.md)
- [ADR 0012](0012-select-one-stateless-local-or-oidc-security-mode.md)
