@UC-VANILLA-GRAPHICAL-WEB
Ability: Manage the namespace-catalog group/subgroup hierarchy through the REST API
  Web clients and the same-origin single-page application manage root groups and
  nested subgroups through bounded, one-level REST endpoints. Every group is a stable
  UUID-backed aggregate root; the canonical route is derived routing/display data and
  is resolved to stable GroupId before any authorization decision. HAL affordances
  describe what the current principal may presently attempt, while the server remains
  the authority, and rejected requests return stable safe RFC 9457 problems.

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
  # REQ-WEB-020 is @not-implemented: the same-origin SPA frontend is deferred to a later slice.

  # Domain facts reused from authoritative contracts:
  # - GroupId is a stable immutable UUID; slug grammar is [A-Za-z0-9][A-Za-z0-9._-]{0,63}.
  # - Scope is sealed: the installation-root scope for root groups vs a parent GroupId for subgroups.
  # - Canonical route is derived from immutable ancestor slugs + own slug; never authorization identity.
  # - Bounded one-level navigation: immediate children only, never a recursive descendant tree.
  # - One shared sibling slug namespace per parent scope (a child group and a repository cannot share a slug).
  # - Route -> stable GroupId resolution happens BEFORE authorization; authorization by stable GroupId at execution time.
  # - HAL links use self + urn:magrathea-git:rel:<kebab-case>; mutation links are authorization-filtered affordances.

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

  @REQ-WEB-020 @functional-requirement @non-functional-requirement @not-implemented
  Scenario: Have the same-origin single-page application consume the group REST API
    Given the packaged installation serves the Magrathea Git single-page application and its HAL/RFC 9457 API from the same browser origin "https://git.example.test"
    When the single-page application opens a group page
    Then it navigates the namespace by following one-level links and never requests a recursive group tree
    And it renders breadcrumbs from the visible root to the current group and immediate child groups and repositories
    And it retains the returned bearer token only in JavaScript process memory and sends it only as an Authorization bearer credential
    And a page reload or close loses the memory-only bearer and requires sign-in again before any protected request
    And it renders no Governance, Policy, or pull-request link for "VANILLA" repositories
