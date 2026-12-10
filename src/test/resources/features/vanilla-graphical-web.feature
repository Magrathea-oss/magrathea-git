@UC-VANILLA-GRAPHICAL-WEB
Ability: Manage the namespace-catalog group/subgroup hierarchy and hosted repositories through the REST API
  Web clients and the same-origin single-page application manage root groups, nested
  subgroups, and hosted repositories through bounded, one-level REST endpoints. Every
  group and repository is a stable UUID-backed aggregate root; the canonical route is
  derived routing/display data and is resolved to stable GroupId or repository identity
  before any authorization decision. HAL affordances describe what the current
  principal may presently attempt, while the server remains the authority, and
  rejected requests return stable safe RFC 9457 problems.

  # NOTE (re-author): this feature file was re-authored to focus on the
  # namespace-catalog group/subgroup REST API + HATEOAS + safe problems layer, per the
  # gherkin-writer delegation for branch javaspec-reqweb005. It replaces the earlier
  # graphical-release draft (REQ-WEB-004..009) whose overlapping create/409/denied/404/
  # one-level-navigation scenarios are now specified here at the REST endpoint level.
  # Out-of-scope graphical scenarios (LOCAL sign-in, online vanilla repository creation,
  # repository browsing, and GitHub-like presentation) were removed from this REST
  # feature and must be reconciled by bdd-java-planner/arc42 against ADR 0017 before
  # committing; the derived appendix/README were already stale and did not list REQ-WEB-004..009.
  # REST endpoints are now implemented and validated for REQ-WEB-010..017 and REQ-WEB-019:
  # story-driven commit 1f8ffe6 (real-routing validated: each acceptance suite binds WebTestClient to the real
  # NamespaceCatalogRestHandler RouterFunction routes, so every request is routed by the real path templates);
  # spec-driven Group aggregate GREEN a636e1c + 38f850e.
  # Acceptance suites green (one scenario per suite, all steps passing): 010/10, 011/10, 012/9, 013/9, 014/11,
  # 015/9, 016/8, 017/12, 019/8; full surefire BUILD SUCCESS.
  # REQ-WEB-018 is @partial: HATEOAS link wiring exists in NamespaceCatalogRestHandler but has NO dedicated
  # acceptance suite yet (evidence only via the REQ-WEB-010/011 link steps). This is an EXPLICIT user-approved
  # deferral; it must not be claimed validated until a dedicated REQ-WEB-018 acceptance suite exists.
  # REQ-WEB-020 was re-authored (per gherkin-writer delegation) as a real management capability:
  # the same-origin SPA renders create forms for a root group, a subgroup, and a repository and
  # submits them to the live REST API via the advertised create-root-group/create-subgroup/
  # create-repository HATEOAS affordances, then reloads the live listing to show the new item.
  # Login is excluded only to speed up real local tests via a labelled test-only process-memory
  # bearer substitution with no login UI. The SPA create forms, live HATEOAS submission, and
  # post-create live reload retain real observed evidence: real-backend Cucumber acceptance is
  # GREEN at 1 scenario/27 steps (ReqWeb020ManagementAcceptanceHarness + ReqWeb020ManagementSteps),
  # and deployed-browser E2E passes 22/22 (browser-validation-report.json, image
  # magrathea-git:0.1.0-reqweb020-final ad0fecf779f6). The historical independent
  # requirements-quality-reviewer PASS at f2b3c4b (baseline BL-REQWEB020-SPA-UI-v1, matrix
  # SATISFIED, no findings) is retained as evidence for that bounded SPA/HAL behavior.
  # BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1 (SHA-256
  # feb69ebaac03517e19a351abc1b05c7dadae0ed235485a37f608ed958cbaeaca) explicitly supersedes
  # that historical review as the repository-aggregate-conformance and requirement-status authority.
  # REQ-WEB-020 is therefore @partial: the live UI/HAL behavior is real, while complete hosted
  # VANILLA Repository aggregate creation, Git provisioning, grants, lifecycle state, and recovery
  # are absent. The packaged static-serving, security, and Cucumber integration exercises the
  # real-backend 27-step management acceptance suite; the earlier TEST-ONLY layout-only run
  # (1 scenario/19 steps, packaged-runtime commit 4b8ebb4; independent visual check commit 05d3da2)
  # remains superseded and is NOT production promotion evidence for REQ-WEB-020.
  #
  # NOTE (reconciliation, gherkin-writer): REQ-WEB-020 was re-worded to be executable against the
  # real backend HAL (NamespaceCatalogRestHandler/web-experience-adapter, branch javaspec-reqweb005).
  # The group detail representation advertises ONLY self + child-groups-navigation + create-subgroup;
  # create-repository and repositories-navigation live on the repository-listing/detail surface only
  # (REQ-WEB-021/028), so the group-representation Given no longer claims them. The catalog now starts
  # EMPTY and engineering -> engineering/platform -> engineering/platform/road-runner are created
  # sequentially through the advertised create-root-group/create-subgroup/create-repository affordances,
  # resolving the prior create-vs-seeded 409 conflict. The "VANILLA" transport marker was removed
  # because real backend repository representations expose no kind field; that evidence gap does not
  # alter the accepted Repository aggregate-root target or its immutable RepositoryKind. The
  # governance/policy/pull-request suppression is re-expressed as an AUTHORIZATION-FILTERED behavior:
  # the SPA renders no such affordance unless the current HAL representation advertises the relation.
  # The historical @implemented-and-validated promotion at f2b3c4b under BL-REQWEB020-SPA-UI-v1 is
  # superseded for aggregate conformance and current status by BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1.

  # Domain facts reused from authoritative contracts:
  # - GroupId is a stable immutable UUID; slug grammar is [A-Za-z0-9][A-Za-z0-9._-]{0,63}.
  # - Scope is sealed: the installation-root scope for root groups vs a parent GroupId for subgroups.
  # - Canonical route is derived from immutable ancestor slugs + own slug; never authorization identity.
  # - Bounded one-level navigation: immediate children only, never a recursive descendant tree.
  # - One shared sibling slug namespace per parent scope (a child group and a repository cannot share a slug).
  # - Route -> stable GroupId resolution happens BEFORE authorization; authorization by stable GroupId at execution time.
  # - HAL links use self + urn:magrathea-git:rel:<kebab-case>; mutation links are authorization-filtered affordances.

  # Repository REST facts reused from authoritative contracts:
  # - RepositoryId is a stable immutable UUID; repository name grammar is [A-Za-z0-9][A-Za-z0-9._-]{0,99} (bounded transport shape).
  # - Canonical path is derived from immutable ancestor slugs + the admitted repository name; never authorization identity.
  # - One shared sibling namespace per parent scope: a repository name and a child-group slug collide and map to HTTP 409.
  # - Stable repository identity is resolved BEFORE authorization for fetch (REQ-NS-003); absent/unreadable -> concealed safe 404.
  # - In LOCAL mode only the sole immutable admin holds CREATE_REPOSITORY/READ_REPOSITORY; non-admins get LIST_REPOSITORIES only.
  # - Repository listing is bounded one-level HAL (self + create-repository affordance); detail uses self + repositories-navigation/create.

  # NOTE (repository REST slice, roadmap step 2): this file extends REQ-WEB-010..020
  # with the repository REST surface REQ-WEB-021..029 — list/create/fetch repositories
  # under the namespace-catalog REST handler, shared-sibling 409, stable-identity fetch
  # before authorization, authorization-filtered repository HATEOAS links, and reactive
  # WebFlux codec serialization. Historical story-driven commit 01dd03b wires real acceptance
  # glue/suites that bind WebTestClient to the real RouterFunction routes (RED -> GREEN:
  # ReqWeb028 1 undefined -> 13/13 passed; 37 scenarios green across 34 suites; full reactor
  # BUILD SUCCESS). That real-route, ServerResponse, status/media-type/body and Jackson-codec
  # evidence is retained for the bounded external behavior. BL-REPOSITORY-AGGREGATE-CONFORMANCE-v1
  # supersedes the earlier blanket status conclusion because it is not Repository aggregate evidence.
  # REQ-WEB-021, REQ-WEB-024..026, and REQ-WEB-028..029 remain @implemented-and-validated for
  # their bounded external behavior. REQ-WEB-022 retains its bounded in-process creation evidence.
  # REQ-WEB-023 verifies the authoritative stored parent after creation and keeps namesake
  # repositories distinct in different group scopes. Its separate JAR probe exercises restart.
  #
  # REQ-WEB-027 is @implemented-and-validated: stable identity precedes the current
  # principal+RepositoryId ACL; evaluation is direct-first, then nearest inherited, and
  # parent and route projection occurs only post-Allow.

  @REQ-WEB-010 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: List root groups as a bounded one-level page
    Given the authenticated local-administrator UUID "86bbc59a-fdb8-47f7-9254-ece0389a637d" is the sole administrator
    And the installation root scope is the namespace scope for root groups
    And the root group "engineering" exists with stable GroupId "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"
    When the administrator requests the root-group listing
    Then the response lists only root groups with their stable GroupIds and canonical routes
    And the listing is bounded and states whether it is complete or truncated
    And it contains only immediate root groups and never a recursive descendant tree
    And a client reaches deeper groups by following links one level at a time

  @REQ-WEB-011 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Fetch one group by stable GroupId after route-to-identity resolution
    Given the group "engineering/platform/security" has stable GroupId "7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a"
    And an inbound canonical route may locate a parent but authorization uses the resolved GroupId, not the route
    When the administrator requests the group by its stable GroupId
    Then the representation is authorized against the stable GroupId at execution time before any projection is built
    And it presents the stable GroupId, the admitted slug, and the canonical route derived from ancestor slugs and its own slug
    And it contains only the immediate child groups and immediate repositories of that group
    And it contains no recursive descendant tree
    And it advertises only capability links the current principal may presently attempt

  @REQ-WEB-012 @functional-requirement @implemented-and-validated
  Scenario: Create a root group under the administrator-only installation-root scope
    Given the authenticated local-administrator UUID "86bbc59a-fdb8-47f7-9254-ece0389a637d" holds root-group creation authorization for the installation-root scope
    When the administrator creates root group "engineering" with the admitted root slug "engineering"
    Then the response returns one stable immutable UUID "GroupId" that is the root-group aggregate identity
    And the root group's scope is the installation-root scope
    And its canonical route is derived from the immutable root slug and the installation-root scope
    And the root slug "engineering" satisfies the admitted grammar "[A-Za-z0-9][A-Za-z0-9._-]{0,63}"
    And the shared sibling namespace under the installation-root scope reserves the admitted slug "engineering" for the child group

  @REQ-WEB-013 @functional-requirement @implemented-and-validated
  Scenario: List immediate subgroups of a parent one level at a time
    Given root group "engineering" has stable GroupId "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"
    And subgroup "engineering/platform" exists below that root
    When the administrator requests the immediate subgroups of "engineering"
    Then the response lists only the immediate child groups of "engineering"
    And each subgroup carries its own stable GroupId and immutable parent GroupId "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"
    And the listing is bounded and states whether it is complete or truncated
    And it never embeds a recursive descendant tree

  @REQ-WEB-014 @functional-requirement @implemented-and-validated
  Scenario: Create a subgroup under a stable parent with immutable v0.1 parent and slug
    Given root group "engineering" has stable GroupId "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"
    And the authenticated local administrator currently holds subgroup-creation authorization for that stable parent GroupId
    When the administrator creates subgroup "platform" under "engineering"
    Then subgroup "platform" receives its own stable GroupId and immutable parent GroupId "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"
    And the shared sibling namespace under parent GroupId "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6" reserves the admitted slug "platform" for the child group
    And the admitted slug "platform" satisfies the grammar "[A-Za-z0-9][A-Za-z0-9._-]{0,63}"
    And the subgroup's canonical route is derived from the immutable ancestor slugs and its own slug
    And every nested creation is authorized again against the stable parent GroupId at execution time
    And the model has no business-defined fixed depth and permits arbitrary nesting through one-level navigation

  @REQ-WEB-015 @functional-requirement @implemented-and-validated
  Scenario: Reject a duplicate slug within the shared sibling namespace
    Given root group "engineering" has stable GroupId "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"
    And one child group and one repository share one sibling slug namespace under that stable parent scope
    And subgroup "engineering/platform" already reserves the admitted slug "platform"
    When the administrator attempts to create another child reserving the admitted slug "platform" under the same parent scope
    Then the attempt is rejected with a 409 sibling-conflict problem
    And no duplicate group identity, reservation, or canonical route is created
    And no silent normalization, renaming, or type-based fallback resolves the conflict

  @REQ-WEB-016 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Deny group creation to a principal without current authorization
    Given the installation runs in "LOCAL" mode with exactly one immutable local-administrator UUID
    And the installation-root scope is the namespace scope for root groups
    And root group "engineering" has stable GroupId "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"
    When an anonymous or non-administrator principal attempts to create a root group or a subgroup
    Then the attempt is denied without creating a group, a reservation, or any route data
    And no browser-held principal name, namespace path, prior page, or previously emitted capability link is used as authorization evidence

  @REQ-WEB-017 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Conceal absent and unreadable groups behind one generic safe 404 problem
    Given authenticated principal "alice" submits a request for an absent group or an unreadable private group
    When the API rejects the request
    Then the response status is 404
    And its media type is "application/problem+json"
    And its type is "urn:magrathea-git:problem:resource-not-found"
    And its title and safe extension shape are stable for that problem type
    And its instance is only an opaque "urn:uuid:<correlation-id>"
    And the response is indistinguishable for an absent group and an unreadable group
    And the response contains no stack trace, database or Git path, hash, token, key material, account-existence detail, or internal authorization reasoning

  @REQ-WEB-018 @functional-requirement @non-functional-requirement @partial
  Scenario: Advertise HATEOAS links that are authorization-filtered affordances
    Given the configured public origin is "https://git.example.test"
    And authenticated principal "alice" may read the group "engineering/platform" but may not administer the installation
    When "alice" requests a group representation
    Then the representation's "_links" object contains a "self" link using the configured public origin
    And every advertised link uses either a registered relation or a "urn:magrathea-git:rel:<kebab-case-name>" relation
    And it advertises only resources and actions "alice" may presently attempt
    And it omits the installation-administration link
    And each mutation link is only an authorized affordance, not an authorization grant
    And following a link repeats authentication, resolution, and execution-time authorization against current state
    And omitting a link never acts as the enforcement boundary

  @REQ-WEB-019 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Serialize group representations through reactive WebFlux codecs
    Given the namespace-catalog REST endpoints are served by a Spring WebFlux reactive application
    When the administrator requests a group representation or listing
    Then the response is produced by reactive codecs with media type "application/hal+json" for discovery and "application/json" for group payloads
    And one group fetch emits one result and one group-navigation request emits one bounded page
    And production code does not block an event-loop thread and performs no internal subscribe or block
    And blocking persistence or projection work runs behind its dedicated bounded scheduler

  @REQ-WEB-020 @functional-requirement @non-functional-requirement @partial
  Scenario: Manage the namespace catalog and hosted repositories through live create forms and HAL affordances
    Given the same-origin Magrathea Git single-page application and its HAL/RFC 9457 API are served from one browser origin "https://git.example.test"
    And the principal is represented by a labelled test-only process-memory bearer substitution because login is excluded to speed up real local tests
    And the catalog starts empty with no root group, subgroup, or repository seeded
    And the current root-groups HAL representation advertises the "urn:magrathea-git:rel:create-root-group" affordance because the principal may create root groups
    And a group detail representation advertises only "urn:magrathea-git:rel:child-groups-navigation" and "urn:magrathea-git:rel:create-subgroup" because the principal may navigate and create subgroups, and never advertises "urn:magrathea-git:rel:create-repository" or "urn:magrathea-git:rel:repositories-navigation" on a group detail
    And a group repository-listing surface advertises "urn:magrathea-git:rel:repositories-navigation" and "urn:magrathea-git:rel:create-repository" because the principal may list and create repositories, per REQ-WEB-021 and REQ-WEB-028
    When the collaborator opens the namespace catalog and manages the group/subgroup hierarchy and hosted repositories through the web REST API
    Then the single-page application follows the advertised child-groups-navigation and repositories-navigation links one level at a time and never constructs a route where a link is advertised
    And it renders a create form for a root group, a create form for a subgroup, and a create form for a repository, each backed only by an advertised create-* HAL affordance and implemented frontend behavior
    And submitting the root-group form posts to the advertised create-root-group affordance and creates root group "engineering"
    And submitting the subgroup form posts to the advertised create-subgroup affordance and creates subgroup "engineering/platform"
    And submitting the repository form posts to the advertised create-repository affordance and creates repository "engineering/platform/road-runner"
    And each form submission follows the advertised HAL link and never constructs a route where a link is advertised
    And after each create the single-page application reloads the live listing and shows the newly created group or repository among the live items
    And the live listings come from the current HAL representations without production hardcoded data or a silent sample-data fallback
    And the shell presents each data state truthfully and usefully:
      | state               | presentation                                                          |
      | loading             | retained page context and an explicit progress indication              |
      | empty               | an explanation that the live collection contains no items              |
      | unavailable/offline | a safe retryable message rather than sample data or a blank shell       |
      | truncated           | an explicit indication that more live items exist beyond the bounded page |
    And any forge capability not backed by an advertised current HAL relation and implemented frontend behavior, including issues, merge requests, CI/CD, activity, stars, notifications, administration, and settings, is visibly disabled or text-labelled "Planned" with no working link, handler, or fabricated count
    And semantic landmarks, visible keyboard focus, readable contrast, correct link and button semantics, and non-pointer-only interaction make the shell accessible
    And desktop and mobile layouts preserve the current context, useful content, and truthful capability state without overlap or obscured controls
    And any icon is an original or generic local asset with reviewable provenance, never copied GitHub or GitLab branding, a vendor mark, or trade dress
    And Chrome executes the exact packaged script while retaining the test-only bearer in JavaScript process memory and sending it only in the Authorization header
    And no bearer is persisted in browser storage, cookies, URLs, service-worker caches, refresh state, or a server-side session
    And a page reload or close loses the memory-only test substitution and requires a fresh test-only substitution before any protected request
    And the shell provides no login interface or alternative authentication mechanism because login is excluded to speed up real local tests
    And it renders no governance, policy, or pull-request affordance for a repository unless the current HAL representation advertises the corresponding relation, because authorization filters links and capabilities not backed by an advertised current HAL relation and implemented frontend behavior are visibly disabled or text-labelled "Planned" with no working link, handler, or fabricated count

  @REQ-WEB-283 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Sign in to the packaged LOCAL browser and open the native Git commit
    Given the packaged LOCAL runtime uses an initialized administrator and its accepted SSH key
    When a clean browser opens the LOCAL shell
    Then the advertised sign-in form protects the catalog
    When the operator submits invalid LOCAL credentials
    Then the browser reports a generic denial and clears the password field
    When the operator signs in with the installed LOCAL credentials
    And the operator creates a root group, subgroup, and repository through the browser
    And native Git pushes a commit through the signed-in repository's advertised SSH address
    Then the signed-in browser shows the exact Git commit without storing browser credentials
    When the runtime restarts and the operator reloads the exact commit page
    Then the next LOCAL sign-in restores the same protected Git commit
    And signing out protects the same page again

  @REQ-WEB-284 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Recover an interrupted repository creation in the packaged LOCAL browser
    The executable journey runs against the direct application and the rootless production image.
    The image run uses trusted HTTPS and SSH through the published bridge ports.
    Given the packaged LOCAL installation has one administrator and an accepted Git key
    When the operator signs in and opens a nested repository creation form
    Then browsing the nested catalog on the packaged LOCAL origin shows breadcrumbs and immediate children only
    When hosted Git storage fails while the operator creates a repository
    Then the browser keeps the submitted name and the catalog retains one pending creation
    When a replacement packaged runtime starts over the same installation with hosted Git storage restored
    Then startup completes the same pending repository before another browser request
    And the operator replays the original form and opens the same repository from the refreshed group
    When the administrator signs in again and pushes through the recovered SSH address
    Then the browser and a fresh native Git clone show the exact published commit
    When native Git advances the default branch after Code captures its commit
    Then Code displays the captured tree, plain-text README and latest commit using bounded reads
    And a fresh Code visit shows the new native Git snapshot without advertising Code Review before a review grant

  @REQ-WEB-300 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Rehearse historical cutover through the packaged development and LOCAL browsers
    The same journey runs against the direct executable and the rootless production image.
    The image run uses trusted HTTPS and native SSH against replacement containers.
    Given a stopped installation has a path-only hierarchy, legacy Group grants, a hosted repository and an unrelated stable Group
    And the selected packaging mode is used for the original installation
    When the operator backs up the former hosted layout and migrates the restored copy through the packaged commands
    Then the no-login browser traverses the migrated hierarchy and displays the original native Git snapshot
    And a native Git client clones that snapshot through the advertised SSH address and advances the same historical repository
    When the operator restarts the restored copy in LOCAL mode and opens the original pinned page
    Then the page requires sign-in and reopens the same historical commit for the original administrator
    When the operator creates a VANILLA sibling from the migrated group and publishes to it with native Git
    Then another LOCAL restart retains both Git histories, the exact creation result and the original backup

  @REQ-WEB-301 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario Outline: Serialize competing subgroup and repository claims under one stable parent
    Given the packaged <posture> installation has an empty stable parent in SQLite <journal> mode
    When a subgroup and a VANILLA repository request the same sibling name while SQLite has a held writer
    Then exactly one command returns a creation receipt and the other returns a sibling conflict
    And the stable reservation and durable effects belong only to the winning UUID
    When a new packaged process restarts over the same installation
    Then the winner retains its UUID and the competing command remains rejected without additional effects

    Examples:
      | posture  | journal |
      | LOCAL    | DELETE  |
      | no-login | DELETE  |
      | LOCAL    | WAL     |
      | no-login | WAL     |

  @REQ-WEB-021 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: List repositories of a group as a bounded one-level HAL page
    Given the authenticated local-administrator UUID "86bbc59a-fdb8-47f7-9254-ece0389a637d" is the sole administrator
    And root group "engineering" has stable GroupId "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"
    And subgroup "engineering/platform" has stable GroupId "a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d"
    And repository "engineering/platform/road-runner" exists in that subgroup with stable repositoryId "11111111-2222-3333-4444-555555555555"
    When the administrator requests the repository listing of the subgroup "engineering/platform"
    Then the response lists only immediate repositories of that subgroup with their stable repositoryIds, names, and canonical routes
    And the listing is bounded and states whether it is complete or truncated through a "page" object
    And it contains only immediate repositories and never a recursive descendant tree
    And each repository summary carries a "self" link to its stable repository identity
    And the listing advertises the "urn:magrathea-git:rel:create-repository" mutation affordance only because the administrator may create repositories
    And a client reaches deeper repositories or groups by following links one level at a time

  @REQ-WEB-022 @functional-requirement @partial
  Scenario: Create one READY VANILLA Repository or replay its exact result through the stable-parent REST route
    Given root group "engineering" has stable GroupId "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"
    And subgroup "engineering/platform" has stable GroupId "a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d" and current canonical route "engineering/platform"
    And admitted repository name "road-runner" satisfies the bounded transport grammar "[A-Za-z0-9][A-Za-z0-9._-]{0,99}"
    And the production Spring WebFlux RouterFunction is exercised in process with production LOCAL security, a real file-backed SQLite catalog, and real UUID-addressed JGit hosted storage
    And this acceptance boundary uses neither a packaged application nor a live network socket
    And production LOCAL security authenticates principal UUID "86bbc59a-fdb8-47f7-9254-ece0389a637d" as the sole source of the request principal
    And current authorization permits that principal to "CREATE_REPOSITORY" against stable parent GroupId "a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d"
    When the administrator sends the first "POST /api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d/repositories" request
    And the request carries exactly one "Idempotency-Key" header with canonical lowercase hyphenated UUID "2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4"
    And its exact JSON body is
      """json
      {"name":"road-runner"}
      """
    Then the thin handler extracts the principal UUID only from security, the stable parent GroupId only from the route, the idempotency key only from that header, and the exact repository name only from the body
    And the server fixes operation "CREATE_VANILLA_REPOSITORY", contract version 1, and RepositoryKind "VANILLA" without accepting a client or Repository Governance fallback for those facts
    And the handler performs only extraction, exactly one ready-creation coordinator delegation, and response mapping
    And the first coordination uses current "CREATE_REPOSITORY" authorization against the stable parent GroupId at every required execution boundary
    And one SQLite writer transaction atomically begins exactly one RECOVERY_REQUIRED Repository aggregate with that immutable parent GroupId and name, one stable reservation in the shared sibling namespace, direct "REPOSITORY_READ" and "REPOSITORY_PUSH" creator grants, and one creation WAL intent
    And the WAL result fixes canonical path "engineering/platform/road-runner" derived from the immutable ancestor slugs plus the admitted name
    And the real JGit adapter receives only the allocated stable RepositoryId, provisions exactly one UUID-addressed hosted repository, and verifies its readiness
    And only after that verification one SQLite writer transaction atomically changes the Repository aggregate to READY and its WAL result to COMPLETED at revision 2
    And the fresh creation performs no Repository Governance or legacy call or write
    And no 201 response is emitted before the READY aggregate and COMPLETED revision-2 WAL commit
    And the first response status is 201 Created with media type "application/json"
    And its "Location" header is exactly "/api/repositories/c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9"
    And its one deterministic JSON body contains exactly these members and only the stable "self" link
      | JSON member      | exact value                                               |
      | repositoryId     | c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9                    |
      | parentGroupId    | a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d                    |
      | name             | road-runner                                               |
      | repositoryKind   | VANILLA                                                   |
      | repositoryState  | READY                                                     |
      | canonicalPath    | engineering/platform/road-runner                          |
      | _links.self.href | https://git.example.test/api/repositories/c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9 |
      | _links.self.templated | false |
    When that completed first response is lost before the client observes it
    And the same authenticated principal repeats the exact method, route, sole idempotency-key header, and byte-for-byte request body
    Then the coordinator reauthorizes the principal for current "CREATE_REPOSITORY" against the stable parent GroupId and uses REQ-REPO-007 completed-result replay
    And the repeated response has the identical 201 status, "application/json" media type, "Location" header, and byte-for-byte JSON body
    And the replay performs zero additional effect of every kind below
      | additional effect                                                            |
      | RepositoryId allocation                                                       |
      | SQLite insert, update, or delete                                               |
      | direct Repository grant write                                                 |
      | JGit or hosted-repository provisioning                                        |
      | hosted-repository readiness verification                                      |
      | Repository Governance or legacy call or write                                 |
      | duplicate aggregate, reservation, grant, WAL, or hosted-repository creation   |
    And after both requests the real stores contain exactly this single creation result
      | durable or hosted result                              | exact count |
      | READY Repository aggregate                            | 1           |
      | stable Repository sibling reservation                 | 1           |
      | existing stable Group sibling reservation             | 1           |
      | direct REPOSITORY_READ and REPOSITORY_PUSH grant pair | 1           |
      | COMPLETED revision-2 creation WAL                     | 1           |
      | UUID-addressed hosted JGit repository                 | 1           |
    And same-key changed-facts, missing or malformed "Idempotency-Key", sibling, parent, and infrastructure problem mappings, actual restart, failure recovery, scheduled reconciliation, UI or browser behavior, and packaged or live-socket validation remain separate later requirements and are neither exercised nor inferred here

  @REQ-WEB-023 @functional-requirement @implemented-and-validated
  Scenario: Create a repository below several subgroup levels with a derived canonical path
    Given root group "engineering" has stable GroupId "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"
    And subgroup "engineering/platform" has stable GroupId "a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d"
    And subgroup "engineering/platform/security" has stable GroupId "7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a"
    When the administrator creates repository "key-service" under "engineering/platform/security"
    Then the repository has the canonical path "engineering/platform/security/key-service"
    And it is listed in the "engineering/platform/security" group
    And its immutable parent GroupId is "7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a"
    And the canonical path is derived from the immutable ancestor slugs "engineering", "platform", and "security" plus the admitted name
    And the created repository and its reservation are stored under the returned stable parent identity
    When the administrator creates the same repository name under "engineering/platform"
    Then the two group listings and repository details retain distinct repository identities and canonical paths

  @REQ-WEB-024 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Reject a duplicate repository name within the shared sibling namespace
    Given subgroup "engineering/platform" has stable GroupId "a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d"
    And one child group and one repository share one sibling slug namespace under that stable parent scope
    And repository "engineering/platform/road-runner" already reserves the admitted name "road-runner"
    When the administrator attempts to create another repository reserving the admitted name "road-runner" under the same parent scope
    Then the attempt is rejected with a 409 sibling-conflict problem
    And its media type is "application/problem+json"
    And its type is "urn:magrathea-git:problem:sibling-conflict"
    And its title and safe extension shape are stable for that problem type
    And no duplicate repository identity, reservation, or canonical path is created
    And no silent normalization, renaming, or type-based fallback resolves the conflict
    And a child-group slug and a repository name cannot both reserve the same sibling under one parent scope

  @REQ-WEB-025 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Deny repository creation to a principal without current authorization
    Given the installation runs in "LOCAL" mode with exactly one immutable local-administrator UUID
    And an authenticated non-administrator principal is granted only LIST_REPOSITORIES and never CREATE_REPOSITORY or READ_REPOSITORY
    And subgroup "engineering/platform" has stable GroupId "a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d"
    When the non-administrator attempts to create a repository under that stable parent group
    Then the attempt is denied without creating a repository, a reservation, or any canonical route data
    And the response status is 403 with media type "application/problem+json"
    And its type is "urn:magrathea-git:problem:forbidden"
    And no browser-held principal name, namespace path, prior page, or previously emitted capability link is used as authorization evidence

  @REQ-WEB-026 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Conceal absent and unreadable repositories behind one generic safe 404 problem
    Given authenticated principal "alice" submits a request for an absent repository or an unreadable private repository
    And "alice" has no READ_REPOSITORY capability for that repository
    When the API rejects the request
    Then the response status is 404
    And its media type is "application/problem+json"
    And its type is "urn:magrathea-git:problem:resource-not-found"
    And its title and safe extension shape are stable for that problem type
    And its instance is only an opaque "urn:uuid:<correlation-id>"
    And the response is indistinguishable for an absent repository and an unreadable repository
    And no repository storage path or canonical route is used as authorization evidence
    And the response contains no stack trace, database or Git path, hash, token, key material, account-existence detail, or internal authorization reasoning

  @REQ-WEB-027 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Fetch one repository by stable identity after route-to-identity resolution before authorization
    Given an inbound canonical route, stable-identity route, or prior link resolves to one stable RepositoryId before read authorization and no route or storage path is authorization identity
    And parent route "engineering/platform/security" currently resolves to stable GroupId "7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a" below ancestor GroupIds "a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d" and "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"
    And the current SQLite catalog contains these fixed repository candidates:
      | catalog shape      | RepositoryId                         | authoritative facts                                                                                                                      | legacy projection                                                                                                                                                | allowed canonical route                                  |
      | authoritative-only | 22222222-3333-4444-5555-666666666666 | parent GroupId "7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a"; exact name "key-service"; kind "VANILLA"; state "READY" | absent                                                                                                                                                           | engineering/platform/security/key-service                |
      | legacy-only        | 33333333-4444-4555-8666-777777777777 | absent                                                                                                                                   | exact parent route "engineering/platform/security"; exact name "archive-service"; exact canonical route "engineering/platform/security/archive-service" | engineering/platform/security/archive-service            |
      | exact overlap      | 44444444-5555-4666-8777-888888888888 | parent GroupId "7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a"; exact name "mirror-service"; kind "VANILLA"; state "READY" | the same RepositoryId, parent route, exact name, and canonical route                                                                                              | engineering/platform/security/mirror-service             |
    And one separately authorized overlap-mismatch fixture is selected from the existing REQ-SQLITE-008 matrix without repeating that matrix here
    And for every fixed repository candidate the Repository-read ACL accepts only the authenticated principal and RepositoryId and evaluates this direct-first matrix from one coherent current SQLite snapshot per GET:
      | principal             | current direct "REPOSITORY_READ" | current inherited group "REPOSITORY_READ"                                                         | expected decision | internal allowed provenance                                                   |
      | direct-reader         | present for the RepositoryId       | absent                                                                                            | Allowed           | direct Repository grant                                                       |
      | inherited-reader      | absent                             | ancestor GroupIds "a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d" and "e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6" | Allowed           | nearest inherited GroupId "a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d"            |
      | both-reader           | present for the RepositoryId       | parent GroupId "7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a"                                           | Allowed           | direct Repository grant                                                       |
      | local-admin-revoked   | absent after committed revocation  | absent after committed revocation                                                                | Denied            | none                                                                          |
      | no-grant-reader       | absent                             | absent                                                                                            | Denied            | none                                                                          |
    And "local-admin-revoked" retains a previously advertised repository link, the LOCAL-administrator designation, and a legacy group-level "READ_REPOSITORY" capability after revocation, but none is a current Repository read grant
    And "direct-reader" has a current direct Repository read grant for the overlap-mismatch fixture so denial cannot mask its integrity failure
    When each fixed principal performs a fresh repository-detail GET for every fixed RepositoryId, with "local-admin-revoked" following the previously advertised link
    And "no-grant-reader" performs the same GET for absent RepositoryId "55555555-6666-4777-8888-999999999999"
    And "direct-reader" performs the same GET for the overlap-mismatch fixture
    Then every existing request resolves exactly one stable RepositoryId before authorization and the absent request resolves no repository identity
    And every existing candidate invokes the current Repository-read ACL exactly once with only authenticated principal plus RepositoryId
    And each ACL snapshot checks current direct "REPOSITORY_READ" first, otherwise the nearest current inherited group "REPOSITORY_READ" by stable parent and ancestor GroupId provenance, otherwise returns Denied
    And every decision and its internal allowed provenance match the fixed principal matrix, including direct precedence when both grants exist
    And inherited GroupId provenance remains internal to the ACL snapshot and neither it nor any allowed provenance becomes a second authorization key
    And no canonical route, storage path, parent GroupId, LOCAL-administrator designation, legacy group capability, or previously advertised link is an authorization key or fallback grant
    And only an Allowed decision permits the web flow to resolve the parent GroupId and canonical route for detail and navigation projection
    And the authoritative-only projection preserves its exact parent, name, kind, and state and derives its canonical route from the current parent route
    And the legacy-only projection remains readable without fabricating authoritative kind or state, while an exact authoritative/legacy overlap emits one detail and never a duplicate as specified by REQ-SQLITE-005 and REQ-SQLITE-007
    And each allowed detail presents its exact "repositoryId", "name", "parentGroupId", and derived "canonicalPath"
    And each allowed detail advertises "urn:magrathea-git:rel:code-tree" and "urn:magrathea-git:rel:commits" as current authorization-filtered affordances
    And no grant provenance, inherited GroupId, authorization basis, or internal decision reason appears in an allowed response or problem response
    And under one fixed problem-instance fixture every Denied and absent result is a byte-for-byte and shape-identical concealed safe 404 governed by REQ-WEB-026
    And every Denied or absent request performs zero parent resolution, canonical-route derivation, detail or navigation projection, and Git work after the identity lookup and ACL decision, when present
    And the overlap mismatch fails closed as specified by REQ-SQLITE-008 with no detail emission, legacy fallback, or Git work
    And every detail or advertised-affordance GET reauthenticates the principal and reevaluates current authorization, so a link never grants access
    And the future "urn:magrathea-git:rel:repository-refs" affordance remains specified separately by REQ-WEB-030
    And each allowed detail contains no recursive descendant tree

  @REQ-WEB-028 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Advertise repository HATEOAS links that are authorization-filtered affordances
    Given the configured public origin is "https://git.example.test"
    And the authenticated local administrator may read and create repositories
    And authenticated principal "alice" may list repositories but may not create or read repository details
    When the administrator requests a repository detail and "alice" requests the same repository listing
    Then the detail representation's "_links" object contains a "self" link using the configured public origin
    And it advertises "urn:magrathea-git:rel:repositories-navigation" and "urn:magrathea-git:rel:create-repository" only because the administrator may read/list/create repositories
    And the listing requested by "alice" omits the "urn:magrathea-git:rel:create-repository" affordance because she may not create repositories
    And every advertised link uses either a registered relation or a "urn:magrathea-git:rel:<kebab-case-name>" relation
    And each mutation link is only an authorized affordance, not an authorization grant
    And following a link repeats authentication, resolution, and execution-time authorization against current state
    And omitting a link never acts as the enforcement boundary

  @REQ-WEB-029 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Serialize repository representations through reactive WebFlux codecs
    Given the namespace-catalog REST endpoints are served by a Spring WebFlux reactive application
    When the administrator requests a repository representation or listing
    Then the response is produced by reactive codecs with media type "application/hal+json" for the repository listing and "application/json" for repository payloads
    And one repository fetch emits one result and one repository-listing request emits one bounded page
    And production code does not block an event-loop thread and performs no internal subscribe or block
    And blocking persistence or projection work runs behind its dedicated bounded scheduler

  @REQ-WEB-030 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Discover the actual default branch and bounded branches and tags through HAL
    Given the configured public origin is "https://git.example.test"
    And repository "engineering/platform/road-runner" has stable repositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9" and canonicalPath "engineering/platform/road-runner"
    And authenticated principal "alice" currently holds "REPOSITORY_READ" permission for that stable repositoryId
    And the read-authorized repository detail advertises "urn:magrathea-git:rel:repository-refs" at the stable RepositoryId route "https://git.example.test/api/repositories/c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9/refs{?branchLimit,tagLimit}"
    And any repository representation available without current "REPOSITORY_READ" permission omits the "urn:magrathea-git:rel:repository-refs" relation
    And distinct labels "D", "F", "L", "T", and "P" identify the fixtures' full exact Git object IDs
    And the real server-managed Git repository has symbolic "HEAD" targeting born branch "refs/heads/develop" at "D", another branch "refs/heads/feature/navigation" at "F", and at least one further branch
    And it has lightweight tag "refs/tags/v1" directly and recursively peeled to commit "L"
    And it has annotated tag "refs/tags/v2" directly targeting tag object "T" and recursively peeled to commit "P"
    When "alice" follows the advertised repository-refs GET URI template with branchLimit 2 and tagLimit 2 instead of constructing a route
    Then the production Spring WebFlux RouterFunction handles that GET and delegates to the REQ-REPO-006 application behavior and real JGit-backed hosted repository
    And the endpoint reauthenticates "alice" and reauthorizes current "REPOSITORY_READ" permission against the stable repositoryId before Git is accessed
    And the response status is 200 with media type "application/hal+json"
    And the HAL document identifies repositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9" and canonicalPath "engineering/platform/road-runner"
    And its born default branch is exactly
      | full ref name        | short name | full commit OID |
      | refs/heads/develop   | develop    | D               |
    And that default is discovered from the repository's actual symbolic "HEAD" rather than a hardcoded "refs/heads/main" constant
    And its "branches" bounded page has limit 2, hasMore true, and exactly this full-ref-ascending sequence
      | full ref name                  | short name         | full commit OID | default |
      | refs/heads/develop             | develop            | D               | true    |
      | refs/heads/feature/navigation  | feature/navigation | F               | false   |
    And its "tags" bounded page has limit 2, hasMore false, and exactly this full-ref-ascending sequence
      | full ref name | short name | form        | full direct OID | full peeled OID | peeled type |
      | refs/tags/v1   | v1         | lightweight | L               | L               | commit       |
      | refs/tags/v2   | v2         | annotated   | T               | P               | commit       |
    And every returned object ID is its fixture label's full exact OID without abbreviation
    And neither bounded page nor the HAL document exposes a total branch, tag, or ref count
    And the HAL "_links" use the configured public origin and contain "self", "urn:magrathea-git:rel:code-tree", "urn:magrathea-git:rel:commits", and "urn:magrathea-git:rel:repository-detail" relations for that stable repositoryId
    And every advertised relation is an authorization-filtered affordance rather than an authorization grant, and following it repeats current authorization
    And exactly one Mono emits one combined response without an internal subscribe, block, or unbounded collection
    And discovery changes no repository ref, ref target, Git object, catalogue fact, or authorization fact
    And authentication, authorization, validation, bounded-limit, concurrent-change, and hosted-storage failures produce stable safe "application/problem+json" responses without a partial page, implementation detail, storage path, or raw JGit exception
    And successful and problem representations expose no raw JGit type or resource
    And branch or tag selector UI and every ref creation, update, or deletion remain outside this requirement

  @REQ-WEB-031 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Reject a completed repository-creation key when only the exact repository name changes
    Given subgroup "engineering/platform" has stable GroupId "a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d" and current canonical route "engineering/platform"
    And the REQ-WEB-022 production Spring WebFlux RouterFunction is exercised in process with production LOCAL security, a real file-backed SQLite catalog, and real UUID-addressed JGit hosted storage
    And this acceptance boundary uses neither a packaged application nor a live network socket
    And production LOCAL security authenticates principal UUID "86bbc59a-fdb8-47f7-9254-ece0389a637d" as the sole source of the request principal
    And current authorization permits that principal to "CREATE_REPOSITORY" against stable parent GroupId "a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d"
    And REQ-WEB-022 has completed exactly one first "POST /api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d/repositories" request with exactly one canonical "Idempotency-Key" header "2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4" and exact body {"name":"road-runner"}
    And its original exact response is retained byte-for-byte with status 201 Created, media type "application/json", Location "/api/repositories/c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9", and the deterministic JSON body specified by REQ-WEB-022
    And the original completed state contains exactly one READY Repository aggregate, one stable sibling reservation, the direct "REPOSITORY_READ" and "REPOSITORY_PUSH" creator grants, one COMPLETED revision-2 creation WAL, and one UUID-addressed hosted JGit repository for RepositoryId "c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9"
    And the real SQLite file and the UUID-addressed hosted repository bytes are captured after that completed state
    And valid exact RepositoryName "coyote" satisfies grammar "[A-Za-z0-9][A-Za-z0-9._-]{0,99}" and differs from "road-runner" without changing any other canonical request fact
    When the same authenticated principal sends exactly one changed-name request through that production route
    And it retains the exact method, route, and sole canonical "Idempotency-Key" header of the completed request
    And its exact JSON body is
      """json
      {"name":"coyote"}
      """
    Then the thin handler is entered exactly once and performs only extraction, exactly one ready-creation coordinator delegation, and response mapping, with no handler or coordinator retry
    And that sole coordination reauthorizes the principal for current "CREATE_REPOSITORY" against stable parent GroupId "a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d" before any request-fingerprint or retained-key comparison
    And the existing REQ-SQLITE-012 behavior recomputes a valid different contract-version-1 fingerprint and terminates with exact OnlineVanillaRepositoryCreationIntegrityException reason "REQUEST_FINGERPRINT_CONFLICT"
    And no READY creation result, onNext signal, 201 response, Location header, or repository success body is emitted for the changed-name request
    And the web adapter deterministically maps that typed conflict to one 409 response with media type "application/problem+json"
    And the RFC 9457 problem document contains exactly these stable safe members
      | member   | required value                                                     |
      | type     | urn:magrathea-git:problem:idempotency-conflict                     |
      | title    | Idempotency Conflict                                               |
      | status   | 409                                                                |
      | detail   | The idempotency key was already used for a different request.      |
      | instance | one opaque urn:uuid:<correlation-id>                               |
    And neither the problem document nor any response header exposes an idempotency-key value, principal ID, parent GroupId, requested or retained RepositoryName, request fingerprint, method or route, RepositoryId, SQL text or schema, SQLite or Git path, stack trace, raw exception type or reason, or internal authorization or comparison reasoning
    And the changed-name request performs zero of every prohibited effect below
      | prohibited effect                                                                                         |
      | RepositoryId allocation                                                                                   |
      | SQLite insert, update, or delete, including any direct Repository grant write                            |
      | JGit or hosted-repository provisioning, mutation, or readiness verification                              |
      | Repository Governance call or write                                                                       |
      | legacy catalog_repository, route-keyed namespace_sibling_reservation, or vanilla_repository_provisioning write |
      | fallback or generation, substitution, retry, or persistence of a replacement idempotency key             |
      | duplicate aggregate, reservation, grant, WAL, hosted repository, governance, or legacy effect            |
    And the original READY aggregate, stable sibling reservation, two creator grants, COMPLETED revision-2 WAL, and hosted repository retain exactly their pre-conflict values and counts
    And the SQLite file and UUID-addressed hosted repository bytes remain byte-for-byte identical to their captured completed-state snapshots
    When the same authenticated principal subsequently repeats the exact original method, route, sole idempotency-key header, and byte-for-byte body {"name":"road-runner"}
    Then the coordinator reauthorizes current "CREATE_REPOSITORY" against the stable parent GroupId and uses REQ-REPO-007 completed-result replay
    And the subsequent response has the identical 201 status, "application/json" media type, Location header, and byte-for-byte JSON body captured from the original response
    And the subsequent exact replay performs zero additional effects of every kind prohibited for the changed-name request
    And the original completed logical state, SQLite file bytes, and UUID-addressed hosted repository bytes remain unchanged after that replay, proving the conflict did not poison exact replay
    And changed-principal and changed-parent public variants, missing, duplicate, or malformed "Idempotency-Key", sibling, parent, and infrastructure problem mappings, restart, failure recovery, reconciliation, browser or UI behavior, and packaged or live-socket validation remain separate requirements and are neither exercised nor inferred here

  @REQ-WEB-032 @functional-requirement @non-functional-requirement @implemented-and-validated
  Scenario: Reject invalid repository-creation Idempotency-Key header shapes before application work
    Given subgroup "engineering/platform" has stable GroupId "a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d" and current canonical route "engineering/platform"
    And the REQ-WEB-022 production Spring WebFlux RouterFunction is exercised in process with production LOCAL security, a real file-backed SQLite catalog, and real UUID-addressed JGit hosted storage
    And this acceptance boundary uses neither a packaged application nor a live network socket
    And production LOCAL security authenticates principal UUID "86bbc59a-fdb8-47f7-9254-ece0389a637d" as the sole source of the request principal
    And the real catalog and UUID-addressed hosted-storage bytes and all logical counts are captured before the requests
    And each repository-creation request below carries the exact valid name-only JSON body
      """json
      {"name":"road-runner"}
      """
    When the administrator independently sends each table row once through the stable-parent route "POST /api/groups/a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d/repositories", where "[absent]" means that no header field value is sent
      | Idempotency-Key header form                         | first value                          | second value                         |
      | absent                                              | [absent]                             | [absent]                             |
      | duplicate identical canonical values                | 2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4 | 2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4 |
      | one malformed non-UUID value                        | not-a-uuid                           | [absent]                             |
      | one syntactically valid noncanonical uppercase UUID | 2D6F1C8A-23E4-4A5B-8C6D-7E8F9012A3B4 | [absent]                             |
    Then production LOCAL security authenticates every request and the router syntactically parses the stable parent GroupId route
    And each request enters the production handler exactly once
    And Idempotency-Key header-shape validation rejects each request before any body-to-command mapping or application coordination
    And for each request the adapter performs only extraction, validation, and problem mapping, without blocking or internally subscribing
    And each request returns status 400 with media type "application/problem+json" using the REQ-API-003 invalid-request-shape vocabulary
    And each problem document contains exactly these five RFC 9457 members
      | member   | exact value                                                            |
      | type     | urn:magrathea-git:problem:invalid-request-shape                         |
      | title    | Invalid Request Shape                                                   |
      | status   | 400                                                                     |
      | detail   | The request does not match the expected repository-creation schema.     |
      | instance | one opaque urn:uuid:<correlation-id>                                    |
    And no problem document contains an "errors" extension or any sixth member
    And apart from the opaque "instance", all safe members are identical across the four header forms
    And except for the opaque correlation UUID carried by the problem "instance", no response body or header reveals which header form was supplied, its presence, value count or value, any request or domain UUID (including a principal UUID, parent GroupId, Idempotency-Key value, or RepositoryId), a parser diagnostic, a cause, any request or body fragment, the principal or parent, a key or fingerprint, a SQL or Git path, an exception, a stack trace, or internal validation, authorization, or coordination reasoning
    And no response carries an "Idempotency-Key", "Location", or "Retry-After" header
    And all four requests together perform zero instances of every prohibited downstream work or outcome
      | prohibited downstream work or outcome                                                     |
      | ready-creation coordinator delegation                                                      |
      | authorization-port call                                                                    |
      | request-fingerprint computation                                                            |
      | RepositoryId allocation                                                                    |
      | Namespace Catalog SQLite read, insert, update, delete, grant, WAL, or sibling-reservation operation |
      | JGit access, hosted-repository provisioning or mutation, or readiness verification         |
      | Repository Governance or legacy call or write                                              |
      | Idempotency-Key default, generation, substitution, or persistence                           |
      | onNext signal, Repository READY transition, 201 response, Location, or success-body emission |
    And the real catalog and UUID-addressed hosted-storage bytes and every logical count remain unchanged after all four requests
    And anonymous-authentication behavior, a malformed body or name, a malformed stable-parent route, changed-principal or changed-parent completed-key variants, sibling, parent, or infrastructure problem mappings, restart, recovery, or reconciliation, UI or browser behavior, and packaged-application or live-socket validation remain separate requirements and are neither exercised nor inferred here
