# ADR 0011 — Adopt a strict WebFlux hypermedia and problem transport boundary

## Status
Accepted

Architecture evidence state: Partially implementation-informed. This LATE evidence refresh leaves the Accepted decision unchanged. [REQ-AUTH-002 through REQ-AUTH-004](../../src/test/resources/features/stateless-local-and-oidc-security.feature) provide implemented-and-validated evidence for the LOCAL discovery and credential-exchange slices and the LOCAL and OIDC bearer-admission transport slices. [REQ-SEC-001 and REQ-REACTIVE-001](../../src/test/resources/features/stateless-local-and-oidc-security.feature) are also implemented-and-validated at their declared boundaries. REQ-SEC-001 has a 12-row validator matrix plus a real production startup-refusal case proving `NONE` mode with cleartext `0.0.0.0` leaves the HTTP port unbound; its `OidcPreBindValidator` checks URI/audience/host configuration only and does not fetch metadata/JWKS before bind. REQ-REACTIVE-001 covers its three-work-type held-work/event-loop/saturation boundary. See the current [R-101 evidence report](../reports/r101-security-startup-validation.md). [REQ-API-001 and REQ-API-003](../../src/test/resources/features/rest-hal-api-and-safe-problems.feature) are implemented-and-validated at their focused HAL-discovery and safe-problem-construction boundaries. `REQ-API-002` is implemented-and-validated for online VANILLA repository creation over the LOCAL listener. The broader API contract and broader operational, cancellation, and load behavior remain partial.

## Context
Magrathea Git needs one discoverable HTTP API contract without moving domain rules, authorization policy, or blocking work into inbound adapters. The contract must remain compatible with the reactive orchestration selected by ADR 0001 and the blocking-work isolation required by ADR 0003.

HAL provides a familiar JSON convention for links and embedded representations, but its last Internet-Draft expired. Its media-type status must not be overstated. Problem responses need one stable, safe structure, and Jakarta Validation needs a narrow responsibility that does not duplicate domain or application policy.

## Decision
Use Spring WebFlux and Reactor as the only HTTP runtime. Do not introduce the Servlet API, Spring MVC runtime, `HttpSession`, blocking controller or adapter code, or `.block` in production request paths. Inbound adapters follow `extract -> delegate -> response`; synchronous Argon2, key, filesystem, SQLite, Git, and similar work crosses explicit dedicated bounded scheduler and queue boundaries as required by ADR 0003. Prefer a thin HAL representation assembler if a framework HATEOAS dependency would import MVC or lacks the required WebFlux behavior.

Expose `/api` as the discovery entry point. Successful resource representations use `application/hal+json`, with `_links` and optional `_embedded` according to the documented HAL shape. **`application/hal+json` is an adopted/documented convention and is NOT currently IANA-registered (checked 2026-07-16).** HAL's cited Internet-Draft is expired and is not an IETF standard. RFC 8288 Web Linking semantics nevertheless apply, and relation tokens use the IANA Link Relation Types registry where their semantics fit. Magrathea-specific relations are URI relation names of the form `urn:magrathea-git:rel:<kebab-case-name>`, not custom bare tokens.

Clients begin at `/api` and follow links rather than treating paths outside that entry point as a promised construction scheme. A returned resource includes `self`. Safe navigation and mutation links are emitted only when the current principal may presently attempt them under current resource state and policy. Links are advisory affordances, not authorization grants. Omission does not replace server-side authorization, and every followed request is authenticated and authorized again; mutations are reauthorized against current state at execution time. `_embedded` is a representation optimization, not canonical resource authority.

Represent API errors as RFC 9457 `application/problem+json`. Use stable problem type identifiers `urn:magrathea-git:problem:<code>` and an opaque correlation-only `instance` of the form `urn:uuid:<correlation-id>`. Keep titles, status mappings, and safe extension shapes deterministic. Do not expose stack traces, database or Git paths, hashes, token or key material, account existence, rejected secret values, or internal authorization reasoning.

Apply these disclosure and status boundaries:

- missing or invalid authentication returns a generic 401 with a standards-compliant `WWW-Authenticate` challenge
- a valid admitted principal denied a non-concealed global operation receives 403
- absent and unreadable repository, group, and other concealed resources use the same 404 problem type, title, and body shape
- malformed JSON, body-size or JSON type failures, and transport-shape violations use 400
- syntactically valid input rejected by a domain invariant normally uses 422; and
- current-state, precondition, or uniqueness conflicts normally use 409.

Restrict Jakarta Validation 3.1 to transport DTO shape: requiredness, lexical syntax, lengths, bounded collection cardinality, container elements, and pure cascaded shape. Validation entries use a safe RFC 9457 extension `errors[{pointer,code,message}]`. Validators are deterministic, bounded, side-effect free, and perform no repository or service calls, blocking, authentication, authorization, uniqueness checks, or domain-state decisions. Domain constructors and policies own invariants; application and domain command boundaries own state-dependent checks and authorization; persistence constraints remain last-resort integrity controls whose diagnostics never escape.

## Consequences
The API has one reactive transport model, a discoverable link contract, a consistent safe error contract, and an explicit division between transport validation, domain meaning, state conflicts, and security policy. Clients can evolve by following authorized links without receiving a promise that link presence grants access.

Representation assembly and problem mapping require deliberate consistency. Every mutation still incurs current authorization and precondition checks. REQ-AUTH-003 validates the LOCAL bearer-admission security filter over live-socket production WebFlux requests and validates bounded token-signature/profile work and SQLite principal resolution. REQ-AUTH-004 now validates the corresponding OIDC admission boundary over the live production WebFlux socket: valid exact bindings reach `/api`, malformed or invalid credentials receive one generic no-store problem 401 with a Bearer challenge, and valid inactive or unmapped bindings receive one uniform no-store problem 403 without identity-state mutation. Those authentication slices do not by themselves validate scheduler saturation, controlled overload, or event-loop availability. [REQ-REACTIVE-001](../../src/test/resources/features/stateless-local-and-oidc-security.feature) now validates those concerns separately for held Argon2id verification, signing-key generation, and owner-only key replacement on dedicated bounded executors; broader cancellation and quantified load/capacity behavior remain outside that declared boundary.

The focused `REQ-API-001` and `REQ-API-003` runners exercise HAL discovery and four safe problem-construction cases through production components. The live-socket `REQ-API-002` runner obtains a real LOCAL bearer bound to the immutable principal, revokes the exact creation grant for the parent GroupId, and verifies equal safe denials for a retained link and a direct POST. Fresh projections omit the link. Restoring the grant admits the same command and yields one READY bare repository as verified by native Git. The broader mutation surface remains outside this evidence. [Runtime and native Git evidence](../reports/open-development-web-access.md#reauthorize-a-retained-repository-creation-link).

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

- API and authentication decision package analysis (internal)
- HAL web linking contract (internal)
- authorized hypermedia affordances (internal)
- RFC 9457 API problem details (internal)
- Jakarta Validation transport boundary (internal)
- RFC 8288 (primary source)
- IANA Link Relation Types registry (primary source)
- IANA Media Types registry observation (primary source)
- expired JSON HAL Internet-Draft status (primary source)

Implementation evidence refreshed and checked on 2026-07-17:

- The production [security assembly](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/LocalAuthenticationConfiguration.java) remains WebFlux-only and uses `NoOpServerSecurityContextRepository`. A no-credential live-socket `GET /api` remains anonymous REQ-AUTH-002 HAL discovery. Any presented Authorization, `access_token` query, or `access_token` cookie credential enters admission; only an Authorization Bearer token is an accepted carrier.
- The [REQ-AUTH-003 live-socket harness](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/LocalBearerAdmissionAcceptanceHarness.java) sends successful and rejected HTTP requests to the actual production Spring Boot WebFlux listener. A valid bearer reaches the production `/api` handler; rejected credentials receive one generic no-store `application/problem+json` 401 with `WWW-Authenticate: Bearer`. A later no-credential request remains anonymous and byte-equivalent to the original discovery response, providing request-scoped, non-persistent-context evidence.
- Blocking token signature/profile validation runs on the finite `local-access-validation-*` scheduler in the production [decoder](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/LocalAccessTokenDecoder.java). Durable current-principal lookup runs on the separately bounded `local-login-sqlite-*` scheduler in the production [SQLite repository](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/SqliteLocalCredentialExchangeRepository.java). This establishes bounded scheduling configuration and observed functional use, not saturation behavior.
- The [REQ-AUTH-004 live-socket harness](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/OidcBearerAdmissionAcceptanceHarness.java) sends all admitted and rejected OIDC bearer requests to the actual production Spring Boot WebFlux listener. The production [OIDC security assembly](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OidcAuthenticationConfiguration.java) is stateless, retains no security context, exposes only its authenticated `GET /api` route, and does not assemble the LOCAL credential route, a session/cookie context, or OAuth client login.
- The production [issuer client](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/TrustedOidcIssuerClient.java) obtains exact discovery metadata and issuer-owned JWKS only through certificate-validated HTTPS. Acceptance validates the 2-second connect, 3-second response, and 256-KiB decoded-body bounds; cache expiry at no more than 15 minutes with no stale-key use; coalesced concurrent refresh; a 10-second throttle including failed refreshes; and zero retrieval of token-provided `jku` or `x5u` URLs.
- The production [OIDC decoder](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/OidcAccessTokenDecoder.java), [authentication manager](../../bootstrap-application/src/main/java/works/magrathea/git/bootstrap/OidcBearerAuthenticationManager.java), and durable [binding repository](../../identity-access-reactive-infrastructure/src/main/java/works/magrathea/git/identity/access/infrastructure/SqliteExternalPrincipalBindingRepository.java) admit only a completely validated token followed by the current active exact external-subject binding. An admitted request carries only the server-created binding authority; no token claim becomes a grant. Invalid-token 401 responses are uniform, and inactive/unmapped 403 responses are uniform and leave the durable binding snapshot unchanged.
- `./mvnw -pl acceptance-tests -am -Dtest=ReqAuth001AcceptanceTest,ReqAuth002AcceptanceIT,ReqAuth003AcceptanceIT,ReqAuth004AcceptanceIT -Dsurefire.failIfNoSpecifiedTests=false test -Dstyle.color=never` passes the REQ-AUTH-001/002/003 regressions and all 7/7 REQ-AUTH-004 examples. REQ-AUTH-004 executes 147 concrete Gherkin steps plus 7 hooks = 154 executions; the Maven selection reports 300 tests, zero failures, zero errors, and 279 skipped. Captured log :.
- `./mvnw -pl bootstrap-application dependency:tree -Dscope=test -Dstyle.color=never -Dincludes=org.springframework:spring-webmvc,jakarta.servlet:jakarta.servlet-api,javax.servlet:javax.servlet-api,org.springframework.boot:spring-boot-starter-web,org.springframework.security:spring-security-oauth2-client,org.springframework.boot:spring-boot-starter-oauth2-client,org.springframework.security:spring-security-oauth2-authorization-server,org.springframework.boot:spring-boot-starter-oauth2-authorization-server,org.springframework.security:spring-security-oauth2-resource-server,org.springframework.security:spring-security-oauth2-jose,org.springframework:spring-webflux,org.springframework.boot:spring-boot-starter-webflux` reports WebFlux, OAuth2 Resource Server, and JOSE only from that selected set: no Spring MVC, Jakarta/Javax Servlet API, OAuth client, or OAuth authorization server. Captured log :.
- `./mvnw verify -Dstyle.color=never` passes all 26 reactor projects with 2,250 acceptance-test reports, zero failures, zero errors, and 2,202 skipped. The same run passes the focused `ExternalSubjectKeySpec` 1/1. Captured log :.
- [ARC42 chapter 9](../arc42/09-architecture-decisions.adoc) was reread for lifecycle and evidence consistency. Its owner-maintained index is not changed by this ADR-body refresh. At the dated 2026-07-17 evidence checkpoint, pre-bind security validation, reactive saturation, and recovery remained gaps; that checkpoint is retained as historical context rather than current status.
- Current status checked on 2026-08-02 at full: the authoritative feature and the current [`ReqSec001AcceptanceTest`](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqSec001AcceptanceTest.java) and [`ReqReactive001AcceptanceTest`](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqReactive001AcceptanceTest.java) Surefire reports record 12/12 and 3/3 active examples respectively, with zero failures and zero errors. `REQ-SEC-001` covers its declared pre-bind mode, transport, TLS-material/version, and OIDC issuer-validation cases. `REQ-REACTIVE-001` covers its declared held-work executor placement, same-event-loop heartbeat, controlled queue exhaustion, and safe release/completion cases. `REQ-AUTH-005` separately validates the bounded recovery path under ADR 0012 and ADR 0013. Broader TLS/service operations, generalized cancellation and load/capacity evidence, normal signing-key rotation, and an operational UI or CLI for external-binding enrollment remain gaps.
- At the historical 2026-08-02 checkpoint, the [REST API feature](../../src/test/resources/features/rest-hal-api-and-safe-problems.feature) marks `REQ-API-001` and `REQ-API-003` `@implemented-and-validated` and `REQ-API-002` `@not-implemented`. Current [`ReqApi001AcceptanceTest`](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqApi001AcceptanceTest.java) and [`ReqApi003AcceptanceTest`](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/ReqApi003AcceptanceTest.java) Surefire reports record one of one active scenario and four of four active examples respectively, with zero failures and zero errors. The [step glue](../../acceptance-tests/src/test/java/works/magrathea/git/acceptance/RestHalApiAndSafeProblemsSteps.java) invokes the production [`RestApiRootHandler`](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/RestApiRootHandler.java) and [`ProblemBuilder`](../../web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/ProblemBuilder.java) directly; these results validate only the focused construction boundaries and do not establish live-socket or production-`WebHandler` API completion.

- Current status checked on 2026-09-30 at the `REQ-API-004` slice: a mapped `internal-error` problem produced no server-side record, so the deployed catalog API failure was undiagnosable from the outside. `NamespaceCatalogRestHandler`, `RepositoryBrowsingRestHandler`, `PullRequestRestHandler`, and `RepositoryRefRestHandler` now build that one problem through `InternalFailureRecord`, which writes a single error-level entry carrying the response `instance` correlation identifier and the bounded underlying failure chain. The transport response stays sanitized under this decision; the record is operator-facing. Story BDD evidence: meaningful RED failed at the correlated-record assertion with every response assertion passing, focused GREEN passes 1 scenario/12 reported steps, and the 26-module acceptance reactor passes with `Tests run: 17285, Failures: 0, Errors: 0`.

## Individual review navigation under independent grants

The repository representation may advertise a path template for an already-known individual review independently of the collection relation. This is a navigation description, not a permission grant. Code Review reauthorizes the selected review on every request; the collection remains unadvertised without its own grant. The browser checks the template's origin and repository scope before expansion. The current G01 candidate has focused REQ-WEB-048 browser evidence; the affected broader reactor remains a separate gate. [Evidence](../reports/pull-request-conversation.md#g01-individual-navigation-reconciliation).

## Related ADRs
- [ADR 0001](0001-platform-and-product-architecture-constraints.md)
- [ADR 0002](0002-organize-as-co-deployed-bounded-contexts.md)
- [ADR 0003](0003-isolate-synchronous-repository-work-from-reactive-orchestration.md)
- [ADR 0004](0004-separate-metadata-and-git-storage-authority.md)
- [ADR 0012](0012-select-one-stateless-local-or-oidc-security-mode.md)

## Stable browser reads after online creation (2026-11-18)

The production LOCAL/open tree, file and history composition delegates to
`StableRepositoryBrowsingUseCases`. Its catalog context and fresh current-read
UUID ACL match the existing ref-discovery boundary; it no longer requires the
legacy route table to contain an online-created repository. At that checkpoint, compatibility
constructors retained their original contract. The injected SSH clone-link mapper
only serializes the running listener's URI after current repository-detail
admission; exact creation/replay response bytes remain unchanged.
See [first-push verification](../reports/repository-first-push.md).

## Single browsing HTTP application boundary (2026-11-19)

After the existing REST and browser stories passed through stable-ID orchestration,
the alternate route-based HTTP constructor and unused LOCAL runtime beans were removed.
`REQ-ARCH-001` guards compiled HTTP dependencies and runtime composition; `REQ-ARCH-002`
validates per-subscription current admission, identity checks and failure containment.
The route-based core and its original tests remain. This implements the existing thin-adapter
decision within the first-push roadmap increment; it is not a whole-project DDD migration.
See [bounded verification and remaining scope](../reports/domain-driven-read-boundary.md).

## Implementation continuation: fixed-commit browsing (2026-11-19)

Tree/history now accept one optional `commitId`, while exact-file keeps it required.
The inbound adapter only validates transport ambiguity and maps application results.
The stable-ID application service owns fresh context/permission orchestration and
repository/commit response checks; the Git adapter owns exact object parsing.
An exact snapshot omits the mutable `ref` property. Current error shapes and the
existing bounded reactive scheduler remain in force. This is an implementation
continuation of the accepted boundary, not a new authorization or storage decision.
See [revision-selection evidence](../reports/repository-revision-selection.md).

### Default commit history

The commits relation accepts an exact local ref or commit ID. When both parameters are absent, Git Repository captures symbolic HEAD and reads its branch history through the same authorized application boundary. The response names the actual branch and captured commit. Detached and unborn defaults produce safe problems. [Verification](../reports/repository-symbolic-default-history.md).

### Commit-detail representation

The repository detail advertises `urn:magrathea-git:rel:commit-detail` with the
required `commitId` and optional `parentId` query parameters. Both identify exact
Git commits. The adapter extracts single canonical values, delegates through the
stable read boundary and maps the resulting projection or typed problem. Git owns
the parent order and patch. [Implementation evidence](../reports/repository-commit-inspection.md)

### Same-repository revision comparison

The current repository advertises `urn:magrathea-git:rel:compare` with three
single query values, `base`, `head` and `method`. The stable application read
receives canonical commit OIDs. The response distinguishes unavailable graph
facts from exact zero counts and empty diffs. Complete downloadable text comes
from JGit. [Implementation evidence](../reports/repository-revision-comparison.md)

An authorized repository detail supplies the exact file template. Directory rows supply concrete file links when Git classifies the item as a regular or executable blob. File replies identify the same repository, commit and path in their self link. [File read link evidence](../reports/repository-directories.md#follow-the-advertised-file-link).

The dedicated file view follows the exact relation after resolving repository context. It displays the commit confirmed by that reply. The browser loads Code, Commits and Pull requests when the operator follows their destinations. [File view evidence](../reports/repository-directories.md#inspect-a-confirmed-file-revision). On a logged internal failure the browser retains the exact relation used for the failed read. The expandable file tree keeps its failed path and cursor with the affected root or folder. [File error evidence](../reports/repository-directories.md#find-an-unexpected-selected-file-error-in-the-server-log) and [tree error evidence](../reports/repository-file-tree.md#find-an-unexpected-file-tree-error-in-the-server-log).

The commit history relation offers optional current-authorized continuation tokens. They bind the captured commit, repository and window position. The browser restores the token in a commit-pinned address and delegates each page through the advertised history relation. [History paging evidence](../reports/repository-commit-inspection.md#page-through-history-for-the-captured-commit).

The browser recognizes typed transient problems for the commit history relation. An explicit retry repeats the request with its original revision selector and current READ. [History recovery evidence](../reports/repository-read-recovery.md#recover-commit-history-for-the-selected-revision). Code root, directory and history hold a validated internal error instance and repeat the current scoped read on operator retry. [Unexpected read evidence](../reports/repository-read-recovery.md#find-an-unexpected-code-or-history-error-in-the-server-log).

The Branches and Tags inventories use the same validated internal error instance. Their explicit retry follows the original inventory relation with its submitted filter scope and cursor under current READ. Git Repository decides whether the cursor is still current. [Inventory operator reference evidence](../reports/repository-read-recovery.md#find-an-unexpected-ref-inventory-error-in-the-server-log).

The combined revision search uses the same validated internal error instance and repeats the advertised query and continuation on explicit retry. Denial clears the prior results and the ref suggestions admitted by the same endpoint. [Ref search recovery evidence](../reports/repository-ref-search-pagination.md#recover-the-same-branch-and-tag-search-window).

Initial revision discovery in Code and pinned directories follows its advertised bounded ref relation on retry. It uses the same validated internal error instance and current repository READ. The already captured tree keeps its own read result. [Initial revision recovery evidence](../reports/repository-read-recovery.md#recover-the-initial-revision-selector).

Repository opening uses the validated internal error instance from the stable catalog detail. Retry follows that exact relation and preserves the requested route. Pending and denied reads keep repository metadata and section actions concealed. [Repository opening recovery evidence](../reports/open-development-web-access.md#recover-a-repository-opening-failure).

The repository breadcrumb reads the owning group and its ancestors through the
stable group detail contract. For a validated internal group read failure, the
browser retains the confirmed descendant breadcrumb and resumes with the
failed GroupId. The current group admission decision controls the result.
[Namespace context recovery evidence](../reports/open-development-web-access.md#recover-repository-namespace-context).

Statistics and Languages use the same validated instance in the affected panel. Retry repeats the original report relation under current READ. Web Experience preserves the open Git commit and presents the default-branch capture returned by the report. [Statistics recovery evidence](../reports/repository-statistics.md#recover-the-statistics-panel) and [Languages recovery evidence](../reports/repository-languages.md#recover-the-languages-panel).

The Raw view follows its advertised relation through the existing browser transport. A validated internal error or typed transient Git error admits the same pinned read on retry. Open development offers the native inline response after successful validation. [Raw recovery evidence](../reports/repository-raw-files.md#recover-the-raw-view).

File, ZIP and TAR.GZ HEAD failures on authorized attachment routes use
`application/problem+json` with a bodyless, no-store response. The
`Magrathea-Problem-Type` header carries the mapped type.
`Magrathea-Problem-Instance` carries the correlated UUID URN for an internal
error only. The browser requires matching failure status, media type and
problem type and validates the instance before displaying it. GET continues
to use the RFC 9457 problem document for the same failure.
[Download recovery evidence](../reports/repository-file-download-resume.md#recover-a-failed-download).

The selected-parent diff download reads the RFC 9457 problem from its existing
authorized GET. Retry repeats the advertised attachment for the active commit
and parent. The browser discards feedback and bytes from a superseded selection.
[Diff download recovery evidence](../reports/repository-commit-inspection.md#recover-a-selected-parent-diff-download).

The About projection uses the advertised file relation for the document selected
from the current root snapshot. A retry replays that repository UUID, commit and
path through the same read boundary. Code retains the selected listing during
recovery. [About recovery evidence](../reports/repository-profile-source.md#recover-the-about-excerpt).

The browser recognizes typed transient problems for commit inspection and comparison. An explicit retry calls the same authorized read with the selected parent or exact pair and method. The ref catalog remains a separate read. A comparison denial clears previously displayed ref suggestions. A validated internal error also shows its matching log reference and offers the same pinned retry. [Recovery evidence](../reports/repository-patch-read-recovery.md). [Unexpected read evidence](../reports/repository-patch-read-recovery.md#find-an-unexpected-patch-read-error-in-the-server-log).

### File history representation

The repository detail advertises `urn:magrathea-git:rel:file-history` after current catalog admission. The template accepts a pinned `commitId`, `path` and optional `since`, `until` and `cursor`. A page echoes its query and distinguishes complete traversal, available continuation and a hard read limit. HTTP handles parameter shape and the stable application boundary checks permission and response identity. [Implementation evidence](../reports/repository-file-history.md)

### File blame representation

The authorized repository advertises a `blame` template for a pinned commit, path, starting line and mode. Git Repository supplies immutable line origins. The HTTP handler maps the result and the browser follows its historical object IDs and paths. JGit 7.3 lacks the ignore-revision operation required by this read. The infrastructure adapter delegates attribution to native Git with fixed arguments, disabled text conversion, isolated configuration and bounded Linux resources. [Implementation evidence](../reports/repository-file-blame.md)

File History and Blame share presentation for typed failures and unexpected failures with a validated log reference. Retrying repeats their exact HAL requests under the current grant, preserving the date cursor or line window. A denial clears previous results and content actions. [File inspection recovery evidence](../reports/repository-file-inspection-recovery.md). [Unexpected read evidence](../reports/repository-file-inspection-recovery.md#find-an-unexpected-file-history-or-blame-error-in-the-server-log).

### Commit search and branch feeds

The current-authorized repository publishes templated relations for search and RSS. A search representation echoes its tip and criteria and marks completion, continuation or a hard work ceiling. Each branch feed poll verifies the exact branch and emits bounded RSS XML with configured-origin commit permalinks and a no-store response. [Verification](../reports/repository-commit-search.md)

The browser recognizes typed transient commit-search problems and repeats the same authorized query and continuation on request. It presents local messages and discards replies for superseded queries. [Window recovery evidence](../reports/repository-commit-search.md#recover-a-failed-search-window). On an unexpected search failure Web Experience shows the validated operator reference and repeats the selected file term or commit continuation under current READ. [File search evidence](../reports/repository-file-finder.md#find-an-unexpected-file-search-error-in-the-server-log) and [commit search evidence](../reports/repository-commit-search.md#find-an-unexpected-commit-search-error-in-the-server-log).

### Repository ref name search representation

The existing ref discovery route accepts one optional `q` name fragment alongside the branch and tag limits. A search reply echoes the query and includes it in the self link. Git Repository applies the filter before selecting either window. The WebFlux adapter extracts the parameter and maps the existing typed snapshot. The browser follows the authorized ref relation and uses the captured commit when selecting a result. [Implementation evidence](../reports/repository-ref-name-search.md).

The **Go to commit** form navigates to the existing pinned Code root using the full canonical object ID. The tree and history requests follow the repository's advertised links under the current read permission. Their exact-commit contracts also apply when the object has no advertised ref. [Hash navigation evidence](../reports/repository-commit-hash-navigation.md).

Ref name search returns concrete HAL `next` and `prev` links when those pages exist. The continuation binds the exact query and Git ref state to the UUID and window limits. The HTTP adapter maps stale continuations to the established concurrent-change problem. Current repository authorization precedes every hosted read. The unfiltered ref representation retains its existing shape. [Ref pagination evidence](../reports/repository-ref-search-pagination.md).

Authorized repository detail advertises the branch inventory under `repository-branches`. The branch-only page returns the symbolic default, exact tips, capture time and its continuation links. Code opens the captured tip. Compare uses the default and branch OIDs from the same observed page. [Branch inventory evidence](../reports/repository-branch-inventory.md).

Each branch-only row with a captured default commit can carry a typed `divergence` result. Git supplies exact counts or a graph outcome before the final capture check. The browser uses the counts from the inventory alongside the existing exact Compare link. [Branch distance evidence](../reports/repository-branch-inventory.md#inline-distances-from-the-default).

The branch inventory advertises `branch-pull-requests` with `sourceRef`, `sourceTip` and optional `after`. The transport extracts the principal, repository UUID and query parameters, delegates to Code Review and maps its authorized result. Each continuation retains the exact source capture, and each result links to the existing review detail. [Branch review evidence](../reports/repository-branch-inventory.md#open-pull-requests-at-the-captured-tip).

When Code Review reports a busy branch page, the HTTP adapter publishes the same 503 problem as the open review collection. The browser retries the exact captured source and cursor, and the application checks the cursor's current view permission in the page transaction. [Branch page recovery](../reports/repository-branch-inventory.md#retry-a-branch-review-page).

The related review collection for an inspected commit uses the same 503 for temporary contention. Its continuation binds the full commit OID and cursor under current review admission. The browser retries the review page within the inspected commit and its patch. [Commit review recovery](../reports/repository-commit-inspection.md#retry-related-reviews-at-a-commit).

The branch and commit review pages reuse the validated internal-error reference and the existing captured read for retry. Each attempt applies current admission and preserves the relevant Git view. [Branch reference](../reports/repository-branch-inventory.md#find-an-unexpected-branch-review-error-in-the-server-log) and [commit reference](../reports/repository-commit-inspection.md#find-an-unexpected-related-review-error-in-the-server-log).

The open pull request collection maps the typed Code Review contention outcome to the public 503 problem `review-collection-unavailable`. The browser binds retry to the same advertised collection URI and cursor. The application obtains current admission again on each request. [Collection recovery evidence](../reports/pull-request-read-boundary.md#retry-a-busy-collection-page).

The selected review detail and conversation map typed Code Review contention to the public 503 problem `review-read-unavailable`. A detail retry repeats the selected review request. A conversation retry reloads the current detail and follows its advertised relation with the same optional cursor. Each request applies current repository and individual view admission. [Review detail recovery](../reports/dedicated-review-workspace.md#retry-the-selected-review) and [conversation recovery](../reports/pull-request-conversation.md#retry-the-same-conversation-page).

An unexpected failure on the selected review read uses the existing logged internal error. The no-login workspace retains a canonical instance only from a matching HTTP 500, internal-error type and problem media type. It uses local help text for log correlation and a retry of that review. [Operator reference](../reports/dedicated-review-workspace.md#find-an-unexpected-pull-request-error-in-the-server-log).

The open collection uses the same instance validation and local operator help. Recovery follows the exact collection URI and cursor under fresh catalog and list admission. [Collection operator reference](../reports/pull-request-read-boundary.md#find-an-unexpected-collection-error-in-the-server-log).

The first collection page keeps a settled failure and its reference available for explicit retry. Web Experience owns that presentation lifecycle. Code Review applies current list admission to the same advertised collection GET when the operator retries. [First-page collection evidence](../reports/pull-request-read-boundary.md#keep-the-first-page-failure-visible).

The conversation uses the same instance validation and operator help for failure of its prerequisite detail or comment continuation. Retry reapplies the detail admission before using its relation and original cursor. [Conversation operator reference](../reports/pull-request-conversation.md#find-an-unexpected-conversation-error-in-the-server-log).

The review evidence relation uses the same problem for temporary contention during review admission or the subsequent Code Review snapshot. Retry follows the current evidence relation with the original kind and name cursor. An explicit denial removes the mounted review projection. [Evidence recovery](../reports/review-merge-requirements.md#retry-review-evidence).

The evidence view uses the same validated internal problem instance in the collapsed summary or expanded result. It retains the existing retry with the original cursor and current review admission. [Evidence error reference](../reports/review-merge-requirements.md#find-an-unexpected-evidence-error-in-the-server-log).

The line discussion read uses the same temporary problem when its current SQLite read is busy or locked. A retry follows the advertised discussion relation with the same root and reply cursor after current repository and individual review admission. [Discussion recovery](../reports/review-discussions.md#retry-the-same-discussion-page). A logged internal error uses the same discussion relation and exact retry cursor. [Discussion error reference](../reports/review-discussions.md#find-an-unexpected-discussion-error-in-the-server-log).

Assignment pages and exact candidate searches map typed Code Review contention to the same temporary problem. The browser retries the advertised reviewer resource with the original cursor or search criteria. An explicit denial triggers a fresh read of the selected detail to apply current view and management admission independently. [Reviewer recovery](../reports/development-reviewers-panel.md#retry-reviewer-reads).

An unexpected assignment or exact candidate read uses the existing validated internal problem and copyable log reference. The reference belongs to the current read. Changes to the search discard prior results and their reference. [Reviewer operator reference](../reports/development-reviewers-panel.md#find-an-unexpected-reviewer-read-error-in-the-server-log).

The recorded review files relation uses the existing `review-storage-unavailable` problem when Git storage interrupts the comparison. Web Experience retries the active review resource and inline comment cursor. Code Review checks current admission and returns the recorded comparison. [Files changed recovery](../reports/inline-review-comments.md#recover-the-recorded-comparison). A logged internal error uses the same recorded files relation and inline cursor. [Changed-files error reference](../reports/inline-review-comments.md#find-an-unexpected-changed-files-error-in-the-server-log).

A current admission denial from the recorded files relation invalidates the entire selected review projection. Web Experience checks that the same review and snapshot still own the response before clearing the workspace. [Changed-files admission evidence](../reports/inline-review-comments.md#conceal-the-review-after-a-denied-files-read).

The branch-only HTML-facing HAL response uses `Cache-Control: no-store` and carries `branchPolicy` as `profile-applied`, `no-profile` or `unavailable`. A verified result gives each exact branch row its own policy summary. The HTTP adapter maps the typed application projection. Repository Governance owns the verified push and merge rules. [Branch protection evidence](../reports/repository-branch-inventory.md#inspect-current-branch-protection).

The Branches relation accepts `activity` alongside name search. A filtered continuation includes its `activityAsOf` UTC date. The adapter delegates classification and pagination to Git Repository and maps the per-row committer date and activity result. The combined revision selector keeps its existing fields and links. [Branch activity evidence](../reports/repository-branch-inventory.md#filter-branch-activity).

The `repository-tags` template advertises a tag-only read. Its continuation binds the repository UUID, query, limit and Git tag generation. The adapter maps the typed Git target and optional annotation time. Code links use the captured peeled commit. [Tag inventory evidence](../reports/repository-tag-inventory.md).

The authorized tag-only page uses `Cache-Control: no-store` and reports `tagPolicy` as `profile-applied`, `no-profile` or `unavailable`. A verified page carries its direct push decision per exact ref in `policy.directPush`. The adapter maps the Governance projection after current READ. Each Git continuation resolves the current policy again. [Tag protection evidence](../reports/repository-tag-inventory.md#inspect-current-tag-protection).

From Tags, ZIP and TAR.GZ follow the existing source archive relations using the captured peeled commit and current repository READ. The browser checks that the selected tag window still applies before delivering the attachment. [Tag archive evidence](../reports/repository-source-archives.md#download-source-from-tags).

The tag-only projection maps `annotation.signaturePresent` from the directly referenced Git object as a Boolean. The browser labels any observed signature as unverified. The combined revision selector retains its original tag representation. [Tag signature disclosure](../reports/repository-tag-inventory.md#signature-data-on-annotated-tags).

The browser retries Branches or Tags after a recognized `storage-unavailable` problem with HTTP and declared status `503`. It reuses the existing HAL template and concrete continuation, including the branch activity date when present. The normal authorization and cursor validation still apply, and a `409` asks for a fresh search. [Ref inventory recovery](../reports/repository-read-recovery.md#recover-a-branch-or-tag-inventory-window).

The exact commit detail uses `Cache-Control: no-store` because its current branch and tag projection can change while the Git commit stays pinned. The adapter serializes either the bounded refs matched by the application or an unavailable reference status with the existing commit and parent-relative patch. [Commit reference evidence](../reports/repository-commit-inspection.md#see-the-current-branches-and-tags-at-a-commit).

The authorized commit detail advertises a concrete `commit-pull-requests` link with the exact `commitId`. The review adapter extracts the principal, stable repository UUID, exact OID and optional `after`, delegates to Code Review and presents a no-store page. The browser validates the repository, OID and cursor before rendering lifecycle and association labels. [Commit review evidence](../reports/repository-commit-inspection.md#find-related-pull-requests-at-a-commit).

The commit detail maps the Git Repository line summary and optional per-path counts onto its existing no-store response. The selected commit and direct parent govern both the patch and the counts. [Line count evidence](../reports/repository-commit-inspection.md#read-line-counts-for-the-selected-parent).

An eligible detail advertises a concrete `commit-patch` link for the same repository, commit and selected direct parent. The browser follows it on activation. The HTTP boundary delegates the read and maps the bounded result to a no-store `text/x-diff` attachment or a typed problem. [Diff download evidence](../reports/repository-commit-inspection.md#download-the-selected-parent-diff).

The commit detail includes complete numbered hunks for each path that fits the split line budget. The Git Repository projection supplies source coordinates and source text. The browser arranges the two sides and can show the unified text for any file outside that budget. [Split diff evidence](../reports/repository-commit-inspection.md#read-the-selected-parent-side-by-side).

Each confirmed rename carries its current path, previous path and JGit similarity score in the authorized commit projection. Both paths are plain display data. The attachment relation continues to identify the repository, commit and parent. [Rename evidence](../reports/repository-commit-inspection.md#inspect-renamed-paths-at-the-selected-parent).

Commit inspection attaches a generated marker when Git Repository confirms it for the affected path in the applicable committed tree. The marker controls the initial disclosure state. The same authorized response supplies the patch, and the existing complete attachment covers the same comparison. [Generated file evidence](../reports/repository-commit-inspection.md#identify-generated-paths-in-the-selected-comparison).

The history response uses `Cache-Control: no-store` for its current tag labels. The Git Repository projection identifies each bounded tag window by the exact returned commit OID. An unavailable tag observation still permits the authorized history result. [History tag evidence](../reports/repository-commit-inspection.md#see-current-tags-beside-history-commits).

### Temporary collection admission recovery, G01 candidate

A temporarily unavailable Code Review permission lookup is distinct from a denial. The repository representation may provide separate recovery relations only for that temporary state. They describe a retry target and do not assert list authorization; the collection query must resolve current authority. The browser scopes recovery to the admitted repository, preserves the selected continuation, and refreshes the authorized repository representation after a successful retry. Definitive denial does not advertise these recovery relations. [Recovery scope](../reports/pull-request-read-boundary.md#temporary-collection-admission-recovery-in-the-g01-candidate).

### Confirmed collection denial, G01 candidate

The repository detail may describe the current principal's definitive collection denial without advertising a collection relation. This presentation state is not an authorization grant. An empty decision stays unknown and a busy lookup remains temporary. The open-development console can show its existing stopped-service setup command for a confirmed denial. [Enablement evidence](../reports/development-review-enablement.md#confirmed-denial-in-the-g01-candidate).
