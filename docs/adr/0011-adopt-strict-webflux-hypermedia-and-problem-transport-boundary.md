# ADR 0011 — Adopt a strict WebFlux hypermedia and problem transport boundary

## Status
Accepted

Architecture state: Planned. This decision records the approved EARLY pre-code API transport baseline. It is not implemented, and no production-behavior or semantic-validation evidence is claimed.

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

Representation assembly and problem mapping require deliberate consistency. Every mutation still incurs current authorization and precondition checks. Bounded scheduler capacity, rejection behavior, and event-loop availability need executable operational validation before implementation can be described as complete.

This decision does not implement the API. It does not establish route, DTO, assembler, validator, security-filter, or end-to-end behavior evidence.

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

No implementation or executable validation evidence exists for this planned baseline.

## Related ADRs
- [ADR 0001](0001-platform-and-product-architecture-constraints.md)
- [ADR 0002](0002-organize-as-co-deployed-bounded-contexts.md)
- [ADR 0003](0003-isolate-synchronous-repository-work-from-reactive-orchestration.md)
- [ADR 0004](0004-separate-metadata-and-git-storage-authority.md)
- [ADR 0012](0012-select-one-stateless-local-or-oidc-security-mode.md)
