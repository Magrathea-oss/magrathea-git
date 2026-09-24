# Baseline Receipt — BL-REQWEB-STEP1-v1 (hash-bound)

Status: `confirmed` — initial requirements baseline for the namespace-catalog group/subgroup REST API milestone (roadmap step 1).

## Stable ID
`BL-REQWEB-STEP1-v1`

## Initial user intent
Implement the graphical-web feature (namespace-catalog) as part of a usable vanilla MVP:
- Reactive REST API with HATEOAS (`Mono`/`Flux`), Spring Boot `RouterFunction`,
- JSON serialization per Spring Boot best practices (reactive Jackson codecs via `ServerResponse.body` / `ServerRequest.bodyToMono`, **NO hand-written serializers**),
- a single-page application (SPA) frontend consuming the API (later step).

## Phased roadmap
1. group/subgroup API → 2. repository APIs → 3. web UI/SPA → 4. verify via ReqWeb acceptance tests.

## Approved scope (THIS milestone, step 1)
REQ-WEB-010..019 (group/subgroup REST endpoints):
- REQ-WEB-010 list root groups (bounded one-level, never recursive; complete/truncated)
- REQ-WEB-011 fetch one group by stable GroupId (route→GroupId resolution BEFORE authorization)
- REQ-WEB-012 create root group (installation-root scope, stable UUID GroupId, canonical route, slug grammar)
- REQ-WEB-013 list immediate subgroups one level
- REQ-WEB-014 create subgroup under stable parent (immutable v0.1 parent+slug, shared sibling slug namespace, arbitrary depth)
- REQ-WEB-015 duplicate-slug 409 in the shared child-group/repository sibling namespace
- REQ-WEB-016 denied creation (403, authorization by stable parent GroupId at execution time)
- REQ-WEB-017 concealed 404 for absent/unreadable group (RFC 9457 safe `application/problem+json`, opaque `urn:uuid` instance)
- REQ-WEB-018 HATEOAS `_links` (self + `urn:magrathea-git:rel:<kebab>`, authorization-filtered, re-authorize at execution time)
- REQ-WEB-019 JSON via reactive Spring WebFlux codecs (non-blocking, bounded, one subscription)

SPA (REQ-WEB-020) deferred to step 3. Repository APIs deferred to step 2.

## Acceptance-criterion IDs (normalized)
`REQ-WEB-010`..`REQ-WEB-020` as declared in `src/test/resources/features/vanilla-graphical-web.feature`. Each scenario carries exactly one effective status tag after feature-level inheritance.

## Quality constraints
- Spring WebFlux reactive: `Mono<T>` for 0..1, `Flux<T>`/bounded page for 0..N. NO `block`/`blockLast`/internal `subscribe`/`Future.get`/unbounded `collectList` in production application chains.
- JSON via configured Jackson reactive codecs; NO hand-written serializers, NO domain `ObjectMapper`, NO JSON concatenation.
- Thin adapters: `extract -> delegate -> response`; adapters must NOT contain domain rules, orchestration, persistence, or authorization policy.
- Domain purity: no Reactor/Spring, byte arrays, buffers, paths/files, serializers/parsers, provider APIs, ambient clock/random.
- Persistence classification: current-state repository for groups/parents/slugs; group pages = projection/read model; grants behind a typed authorization ACL. No event sourcing/outbox.
- Aggregate `Group` = final class, identity semantics, private construction; records for IDs/values/routes.
- HATEOAS `_links` authorization-filtered; re-authorize mutations at execution time (link is an affordance, not a grant).
- RFC 9457 safe problems: stable type/title/body, opaque `urn:uuid` instance, NO stack trace/path/hash/token/key material/account-existence detail/rejected secret/internal authorization reasoning.

## Exclusions
- Governance-unification ADR-0016 work: QUARANTINED (`agent/quarantine-governance-unification`, NOT VALIDATED), out of scope.
- REQ-WEB-004..009 graphical scenarios disposition CONFIRMED by user: REQ-WEB-004 (LOCAL sign-in) dropped (covered by `stateless-local-and-oidc-security` + `rest-hal`), REQ-WEB-005/006 merged into REQ-WEB-010..016, REQ-WEB-007 (online vanilla repo creation) deferred (step 2), REQ-WEB-008 (graphical browsing) deferred (step 3), REQ-WEB-009 (GitHub-like presentation) dropped (covered by `github-familiar-original-web-navigation` REQ-WEB-001..003).
- Repository APIs (step 2) and SPA (step 3) out of scope for this milestone.

## Explicit user-approved changes
1. API design DERIVED from the feature scenario contract, NOT guessed from GitLab reference.
2. Consult `bdd-java-domain-expert` before designing the API (done; model in wiki/handoff).
3. `gherkin-writer` owns `.feature` files (single source of truth).
4. `story-driven`/`spec-driven` operate in the correct worktree (`git-clean`, not the main repo).
5. Domain-expert model: `GroupId`=UUID; slug grammar `[A-Za-z0-9][A-Za-z0-9._-]{0,63}`; sealed installation-root vs group scope; canonical route from ancestor slugs; bounded one-level navigation; ONE shared sibling slug namespace per parent between child group and repository.

## Hash-bound evidence reference
- Feature contract: `src/test/resources/features/vanilla-graphical-web.feature` (REQ-WEB-010..020).
- Reviewed revision: `git-clean` branch `javaspec-reqweb005`; boundary `a963c10^..8a0e1db`.
- This receipt's own content hash: recorded on creation (see git commit + SHA-256).
